package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ExtractedAudioMetadata(
    val displayName: String,
    val durationMs: Long,
    val waveformPeaks: List<Float>
)

/**
 * Pure Android SDK audio metadata & waveform peak extractor supporting MP3, WAV, and M4A.
 * Uses MediaExtractor + MediaCodec with stride-based sampling across the track for fast UI feedback.
 */
object WaveformExtractor {

    suspend fun extract(
        context: Context,
        uri: Uri,
        barCount: Int = 160
    ): ExtractedAudioMetadata = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val retrieverDurationMs = resolveDurationMs(context, uri)

        var durationMs = retrieverDurationMs
        val peaks = FloatArray(barCount) { 0.12f }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }

            if (audioTrackIndex >= 0 && format != null) {
                extractor.selectTrack(audioTrackIndex)
                val formatDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION)
                } else {
                    durationMs * 1000L
                }
                if (formatDurationUs > 0L) {
                    durationMs = max(durationMs, formatDurationUs / 1000L)
                }
                val totalUs = max(formatDurationUs, durationMs * 1000L).coerceAtLeast(1_000_000L)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""

                if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                    extractRawPcmPeaks(extractor, totalUs, peaks)
                } else {
                    extractDecodedPeaks(extractor, format, mime, totalUs, peaks)
                }
            }
        } catch (_: Exception) {
            // Keep safe baseline peaks if a rare container fails waveform probing
        } finally {
            runCatching { extractor.release() }
        }

        // Normalize peaks to [0.10f, 1.0f] so quiet recordings still read crisply on timeline
        val maxPeak = peaks.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
        val normalized = peaks.map { value ->
            val ratio = (value / maxPeak).coerceIn(0f, 1f)
            (0.10f + ratio * 0.90f).coerceIn(0.10f, 1f)
        }

        ExtractedAudioMetadata(
            displayName = displayName,
            durationMs = durationMs.coerceAtLeast(3000L),
            waveformPeaks = normalized
        )
    }

    private fun extractRawPcmPeaks(
        extractor: MediaExtractor,
        totalUs: Long,
        peaks: FloatArray
    ) {
        val barCount = peaks.size
        val stepUs = totalUs / barCount
        val buffer = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until barCount) {
            val targetUs = i * stepUs
            extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            buffer.clear()
            val bytesRead = extractor.readSampleData(buffer, 0)
            if (bytesRead > 2) {
                peaks[i] = computePcm16Peak(buffer, 0, bytesRead)
            }
        }
    }

    private fun extractDecodedPeaks(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        totalUs: Long,
        peaks: FloatArray
    ) {
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()

            val barCount = peaks.size
            val stepUs = totalUs / barCount
            val bufferInfo = MediaCodec.BufferInfo()

            // Sample up to 80 evenly spaced probes and interpolate across barCount for speed
            val probeCount = min(barCount, 80)
            val probePeaks = FloatArray(probeCount) { 0.15f }

            for (p in 0 until probeCount) {
                val targetUs = (p.toLong() * totalUs) / probeCount
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var peak = 0f
                var decodedFrames = 0
                var attempts = 0

                while (decodedFrames < 2 && attempts < 14) {
                    attempts++
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            val samplePeak = computePcm16Peak(outBuf, bufferInfo.offset, bufferInfo.size)
                            if (samplePeak > peak) peak = samplePeak
                            decodedFrames++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
                probePeaks[p] = peak.coerceAtLeast(0.04f)
            }

            // Resample probePeaks smoothly onto peaks[barCount]
            for (i in 0 until barCount) {
                val mapped = (i.toFloat() / max(1, barCount - 1)) * (probeCount - 1)
                val lo = mapped.toInt().coerceIn(0, probeCount - 1)
                val hi = (lo + 1).coerceIn(0, probeCount - 1)
                val frac = mapped - lo
                peaks[i] = probePeaks[lo] * (1f - frac) + probePeaks[hi] * frac
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }
    }

    private fun computePcm16Peak(buffer: ByteBuffer, offset: Int, size: Int): Float {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        dup.position(offset)
        val end = min(offset + size, dup.capacity())
        var maxSample = 0
        var pos = offset
        // Stride by 4 bytes for fast peak scanning across channels
        while (pos + 2 <= end) {
            val s = abs(dup.getShort(pos).toInt())
            if (s > maxSample) maxSample = s
            pos += 4
        }
        return (maxSample / 32768f).coerceIn(0f, 1f)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Audio"
    }

    private fun resolveDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: 16_000L
        } catch (_: Exception) {
            16_000L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
