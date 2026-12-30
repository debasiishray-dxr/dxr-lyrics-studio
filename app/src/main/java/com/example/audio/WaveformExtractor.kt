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
    val waveformPeaks: List<Float>,
    val bassPeaks: List<Float> = emptyList(),
    val midPeaks: List<Float> = emptyList(),
    val treblePeaks: List<Float> = emptyList(),
    val beatTimesMs: List<Long> = emptyList()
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
        val bassArr = FloatArray(barCount) { 0.10f }
        val midArr = FloatArray(barCount) { 0.10f }
        val trebleArr = FloatArray(barCount) { 0.08f }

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
                    extractRawPcmPeaks(extractor, totalUs, peaks, bassArr, midArr, trebleArr)
                } else {
                    extractDecodedPeaks(extractor, format, mime, totalUs, peaks, bassArr, midArr, trebleArr)
                }
            }
        } catch (_: Exception) {
            // Keep safe baseline peaks if a rare container fails waveform probing
        } finally {
            runCatching { extractor.release() }
        }

        // Normalize peaks to [0.10f, 1.0f] so quiet recordings still read crisply on timeline
        val safeDurationMs = durationMs.coerceAtLeast(3000L)
        val normalized = normalizeCurve(peaks, 0.10f)
        val normalizedBass = normalizeCurve(bassArr, 0.08f)
        val normalizedMid = normalizeCurve(midArr, 0.08f)
        val normalizedTreble = normalizeCurve(trebleArr, 0.06f)
        val beatTimesMs = detectBeatTimes(normalizedBass, normalized, safeDurationMs)

        ExtractedAudioMetadata(
            displayName = displayName,
            durationMs = safeDurationMs,
            waveformPeaks = normalized,
            bassPeaks = normalizedBass,
            midPeaks = normalizedMid,
            treblePeaks = normalizedTreble,
            beatTimesMs = beatTimesMs
        )
    }

    private fun normalizeCurve(raw: FloatArray, floor: Float): List<Float> {
        val maxVal = raw.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
        return raw.map { value ->
            val ratio = (value / maxVal).coerceIn(0f, 1f)
            (floor + ratio * (1f - floor)).coerceIn(floor, 1f)
        }
    }

    private fun detectBeatTimes(
        bass: List<Float>,
        overall: List<Float>,
        durationMs: Long
    ): List<Long> {
        if (bass.size < 6) return emptyList()
        val beats = mutableListOf<Long>()
        val stepMs = durationMs.toFloat() / (bass.size - 1).coerceAtLeast(1)
        var lastBeatMs = -500L
        for (i in 1 until bass.size - 1) {
            val energy = bass[i] * 0.72f + overall[i] * 0.28f
            val prev = bass[i - 1] * 0.72f + overall[i - 1] * 0.28f
            val next = bass[i + 1] * 0.72f + overall[i + 1] * 0.28f
            val winStart = (i - 4).coerceAtLeast(0)
            val winEnd = (i + 4).coerceAtMost(bass.size - 1)
            var localSum = 0f
            for (j in winStart..winEnd) {
                localSum += bass[j] * 0.72f + overall[j] * 0.28f
            }
            val localAvg = localSum / (winEnd - winStart + 1)
            val tMs = (i * stepMs).toLong()
            if (energy >= prev && energy >= next && energy > localAvg * 1.16f && energy > 0.42f && tMs - lastBeatMs >= 260L) {
                beats.add(tMs)
                lastBeatMs = tMs
            }
        }
        return beats
    }

    private fun extractRawPcmPeaks(
        extractor: MediaExtractor,
        totalUs: Long,
        peaks: FloatArray,
        bassArr: FloatArray,
        midArr: FloatArray,
        trebleArr: FloatArray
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
                val stats = computePcm16Bands(buffer, 0, bytesRead)
                peaks[i] = stats.peak
                bassArr[i] = stats.bass
                midArr[i] = stats.mid
                trebleArr[i] = stats.treble
            }
        }
    }

    private data class PcmBandStats(
        val peak: Float,
        val bass: Float,
        val mid: Float,
        val treble: Float
    )

    private fun extractDecodedPeaks(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        totalUs: Long,
        peaks: FloatArray,
        bassArr: FloatArray,
        midArr: FloatArray,
        trebleArr: FloatArray
    ) {
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()

            val barCount = peaks.size
            val bufferInfo = MediaCodec.BufferInfo()

            // Sample up to 80 evenly spaced probes and interpolate across barCount for speed
            val probeCount = min(barCount, 80)
            val probePeaks = FloatArray(probeCount) { 0.15f }
            val probeBass = FloatArray(probeCount) { 0.10f }
            val probeMid = FloatArray(probeCount) { 0.10f }
            val probeTreble = FloatArray(probeCount) { 0.08f }

            for (p in 0 until probeCount) {
                val targetUs = (p.toLong() * totalUs) / probeCount
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var peak = 0f
                var bass = 0f
                var mid = 0f
                var treble = 0f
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
                            val stats = computePcm16Bands(outBuf, bufferInfo.offset, bufferInfo.size)
                            if (stats.peak > peak) peak = stats.peak
                            if (stats.bass > bass) bass = stats.bass
                            if (stats.mid > mid) mid = stats.mid
                            if (stats.treble > treble) treble = stats.treble
                            decodedFrames++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
                probePeaks[p] = peak.coerceAtLeast(0.04f)
                probeBass[p] = bass.coerceAtLeast(0.03f)
                probeMid[p] = mid.coerceAtLeast(0.03f)
                probeTreble[p] = treble.coerceAtLeast(0.02f)
            }

            // Resample probe arrays smoothly onto target barCount
            for (i in 0 until barCount) {
                val mapped = (i.toFloat() / max(1, barCount - 1)) * (probeCount - 1)
                val lo = mapped.toInt().coerceIn(0, probeCount - 1)
                val hi = (lo + 1).coerceIn(0, probeCount - 1)
                val frac = mapped - lo
                peaks[i] = probePeaks[lo] * (1f - frac) + probePeaks[hi] * frac
                bassArr[i] = probeBass[lo] * (1f - frac) + probeBass[hi] * frac
                midArr[i] = probeMid[lo] * (1f - frac) + probeMid[hi] * frac
                trebleArr[i] = probeTreble[lo] * (1f - frac) + probeTreble[hi] * frac
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }
    }

    private fun computePcm16Bands(buffer: ByteBuffer, offset: Int, size: Int): PcmBandStats {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        dup.position(offset)
        val end = min(offset + size, dup.capacity())
        var maxSample = 0
        var lpSlow = 0f
        var lpFast = 0f
        var bassAcc = 0f
        var midAcc = 0f
        var trebleAcc = 0f
        var count = 0
        var pos = offset
        // Stride by 4 bytes for fast PCM scanning + lightweight 3-band separation
        while (pos + 2 <= end) {
            val raw = dup.getShort(pos).toInt()
            val norm = raw / 32768f
            val absRaw = abs(raw)
            if (absRaw > maxSample) maxSample = absRaw
            lpSlow += 0.055f * (norm - lpSlow)
            lpFast += 0.30f * (norm - lpFast)
            val midSample = lpFast - lpSlow
            val trebleSample = norm - lpFast
            bassAcc += abs(lpSlow)
            midAcc += abs(midSample)
            trebleAcc += abs(trebleSample)
            count++
            pos += 4
        }
        val denom = count.coerceAtLeast(1).toFloat()
        return PcmBandStats(
            peak = (maxSample / 32768f).coerceIn(0f, 1f),
            bass = (bassAcc / denom).coerceIn(0f, 1f),
            mid = (midAcc / denom).coerceIn(0f, 1f),
            treble = (trebleAcc / denom).coerceIn(0f, 1f)
        )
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
