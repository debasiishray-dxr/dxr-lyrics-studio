package com.example.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.engine.LyricFontCache
import com.example.engine.LyricRenderBuffer
import com.example.engine.drawLyricFrame
import com.example.model.LyricProjectState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min

data class ExportProgressUpdate(
    val progress: Float,
    val statusMessage: String,
    val currentFrame: Int,
    val totalFrames: Int
)

data class ExportResult(
    val contentUri: Uri,
    val fileName: String,
    val resolutionLabel: String,
    val durationMs: Long
)

/**
 * 100% pure Kotlin / Android SDK multi-ratio MP4 exporter.
 * Uses MediaCodec (Surface input) + MediaMuxer sharing the exact `drawLyricFrame` renderer
 * used by the live Jetpack Compose preview, and saves into `Movies/DXR_Lyrics` via MediaStore.
 */
class Mp4VideoExporter(
    private val context: Context,
    private val fontCache: LyricFontCache
) {
    companion object {
        private const val FPS = 60
        private const val FRAME_DURATION_US = 1_000_000L / 60L
        private const val VIDEO_BITRATE = 14_000_000
        private const val AUDIO_BITRATE = 192_000
        private const val TIMEOUT_US = 15_000L
    }

    suspend fun exportProject(
        projectState: LyricProjectState,
        onProgress: (ExportProgressUpdate) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val ratio = projectState.aspectRatio
        val width = ratio.exportWidth
        val height = ratio.exportHeight
        val durationMs = projectState.totalDurationMs.coerceAtLeast(1000L)
        val durationUs = durationMs * 1000L
        val totalFrames = ceil((durationMs / 1000.0) * FPS).toInt().coerceAtLeast(1)

        val tempVideoOut = File(context.cacheDir, "dxr_export_${System.currentTimeMillis()}.mp4")
        var tempTranscodedAudio: File? = null

        try {
            // Step 1: Prepare AAC audio source if an audio track is attached (0% -> 15%)
            var preparedAudioUri: Uri? = null
            val rawAudioUriStr = projectState.audio.uriString
            if (!rawAudioUriStr.isNullOrBlank()) {
                val sourceUri = Uri.parse(rawAudioUriStr)
                onProgress(ExportProgressUpdate(0.03f, "Preparing audio track…", 0, totalFrames))
                val audioCheck = inspectAudioTrack(sourceUri)
                if (audioCheck != null) {
                    if (audioCheck.mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                        preparedAudioUri = sourceUri
                    } else {
                        onProgress(ExportProgressUpdate(0.06f, "Encoding audio to AAC…", 0, totalFrames))
                        tempTranscodedAudio = File(context.cacheDir, "dxr_audio_${System.currentTimeMillis()}.m4a")
                        transcodeAudioToAac(
                            sourceUri = sourceUri,
                            outputFile = tempTranscodedAudio,
                            maxDurationUs = durationUs,
                            onAudioProgress = { p ->
                                onProgress(
                                    ExportProgressUpdate(
                                        progress = 0.06f + p * 0.12f,
                                        statusMessage = "Encoding audio to AAC…",
                                        currentFrame = 0,
                                        totalFrames = totalFrames
                                    )
                                )
                            }
                        )
                        if (tempTranscodedAudio.exists() && tempTranscodedAudio.length() > 0L) {
                            preparedAudioUri = Uri.fromFile(tempTranscodedAudio)
                        }
                    }
                }
            }

            currentCoroutineContext().ensureActive()

            // Step 2: Encode video frames using shared drawLyricFrame + mux audio (18% -> 94%)
            encodeAndMuxMp4(
                projectState = projectState,
                width = width,
                height = height,
                totalFrames = totalFrames,
                durationUs = durationUs,
                aacAudioUri = preparedAudioUri,
                outputFile = tempVideoOut,
                onFrameProgress = { frameIdx ->
                    val frac = frameIdx.toFloat() / totalFrames.toFloat()
                    onProgress(
                        ExportProgressUpdate(
                            progress = 0.18f + frac * 0.76f,
                            statusMessage = "Rendering ${ratio.shortLabel} (${ratio.resolutionLabel}) • Frame $frameIdx/$totalFrames",
                            currentFrame = frameIdx,
                            totalFrames = totalFrames
                        )
                    )
                }
            )

            currentCoroutineContext().ensureActive()

            // Step 3: Publish to Movies/DXR_Lyrics via MediaStore (94% -> 100%)
            onProgress(
                ExportProgressUpdate(
                    progress = 0.96f,
                    statusMessage = "Saving to Movies/DXR_Lyrics…",
                    currentFrame = totalFrames,
                    totalFrames = totalFrames
                )
            )

            val fileName = buildOutputFileName(projectState)
            val savedUri = saveToMediaStore(tempVideoOut, fileName)

            onProgress(
                ExportProgressUpdate(
                    progress = 1f,
                    statusMessage = "Export complete",
                    currentFrame = totalFrames,
                    totalFrames = totalFrames
                )
            )

            ExportResult(
                contentUri = savedUri,
                fileName = fileName,
                resolutionLabel = "${ratio.shortLabel} (${ratio.resolutionLabel})",
                durationMs = durationMs
            )
        } finally {
            runCatching { tempVideoOut.delete() }
            runCatching { tempTranscodedAudio?.delete() }
        }
    }

    private suspend fun encodeAndMuxMp4(
        projectState: LyricProjectState,
        width: Int,
        height: Int,
        totalFrames: Int,
        durationUs: Long,
        aacAudioUri: Uri?,
        outputFile: File,
        onFrameProgress: (Int) -> Unit
    ) {
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var audioExtractor: MediaExtractor? = null
        var audioSourceFormat: MediaFormat? = null
        var audioTrackIndex = -1
        var videoTrackIndex = -1
        var muxerStarted = false

        try {
            if (aacAudioUri != null) {
                val extractor = MediaExtractor()
                if (aacAudioUri.scheme == "file") {
                    extractor.setDataSource(aacAudioUri.path!!)
                } else {
                    extractor.setDataSource(context, aacAudioUri, null)
                }
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                        extractor.selectTrack(i)
                        audioSourceFormat = fmt
                        audioExtractor = extractor
                        break
                    }
                }
                if (audioExtractor == null) {
                    extractor.release()
                }
            }

            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var encodedFrameCount = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                                if (audioSourceFormat != null) {
                                    audioTrackIndex = muxer.addTrack(audioSourceFormat!!)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(outIdx)
                            if (encodedData != null) {
                                val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                                if (!isConfig && bufferInfo.size > 0 && muxerStarted) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    // Stamp exact deterministic 30fps PTS so video matches audio millisecond-for-millisecond
                                    bufferInfo.presentationTimeUs = encodedFrameCount * FRAME_DURATION_US
                                    encodedFrameCount++
                                    muxer.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                }
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            val exportRenderBuffer = LyricRenderBuffer()
            try {
                // Render every 60fps frame using the EXACT shared drawLyricFrame function
                for (frameIdx in 0 until totalFrames) {
                    currentCoroutineContext().ensureActive()
                    val timestampMs = (frameIdx.toLong() * 1000L) / FPS

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawLyricFrame(
                            canvas = canvas,
                            timestampMs = timestampMs,
                            projectState = projectState,
                            fontResolver = fontCache::getTypeface,
                            renderBuffer = exportRenderBuffer
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }

                    drainEncoder(endOfStream = false)

                    if (frameIdx % 6 == 0 || frameIdx == totalFrames - 1) {
                        onFrameProgress(frameIdx + 1)
                    }
                }
            } finally {
                exportRenderBuffer.release()
            }

            drainEncoder(endOfStream = true)
            inputSurface.release()

            // Mux AAC audio track synchronized to [0, durationUs]
            val extractor = audioExtractor
            if (muxerStarted && extractor != null && audioTrackIndex >= 0) {
                val maxSampleSize = audioSourceFormat?.let {
                    if (it.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) it.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                    else 256 * 1024
                } ?: (256 * 1024)
                val audioBuf = ByteBuffer.allocate(maxSampleSize.coerceAtLeast(64 * 1024))
                val audioInfo = MediaCodec.BufferInfo()
                var basePtsUs = -1L

                while (true) {
                    currentCoroutineContext().ensureActive()
                    audioBuf.clear()
                    val sampleSize = extractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break

                    val sampleTimeUs = extractor.sampleTime
                    if (basePtsUs < 0L) basePtsUs = sampleTimeUs.coerceAtLeast(0L)
                    val normalizedPts = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                    if (normalizedPts > durationUs) break

                    audioInfo.offset = 0
                    audioInfo.size = sampleSize
                    audioInfo.presentationTimeUs = normalizedPts
                    audioInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo)
                    extractor.advance()
                }
            }
        } finally {
            runCatching { audioExtractor?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private data class AudioTrackDescriptor(
        val mime: String,
        val sampleRate: Int,
        val channelCount: Int
    )

    private fun inspectAudioTrack(uri: Uri): AudioTrackDescriptor? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    val sampleRate = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else 44100
                    val channels = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else 2
                    return AudioTrackDescriptor(mime, sampleRate, channels)
                }
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Transcodes MP3 / WAV / non-AAC audio to AAC-LC inside a temporary M4A container
     * so MediaMuxer can reliably combine any imported audio format with H.264 video.
     */
    private suspend fun transcodeAudioToAac(
        sourceUri: Uri,
        outputFile: File,
        maxDurationUs: Long,
        onAudioProgress: (Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var aacEncoder: MediaCodec? = null
        var tempMuxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            extractor.setDataSource(context, sourceUri, null)
            var trackIdx = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIdx = i
                    inputFormat = fmt
                    break
                }
            }
            if (trackIdx < 0 || inputFormat == null) return

            extractor.selectTrack(trackIdx)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return
            val sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else 2

            val isRawPcm = mime == MediaFormat.MIMETYPE_AUDIO_RAW
            if (!isRawPcm) {
                decoder = MediaCodec.createDecoderByType(mime).apply {
                    configure(inputFormat, null, null, 0)
                    start()
                }
            }

            val aacFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                channelCount
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
            }
            aacEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            tempMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var outTrack = -1
            val encInfo = MediaCodec.BufferInfo()
            val decInfo = MediaCodec.BufferInfo()

            var extractorDone = false
            var decoderDone = isRawPcm
            var encoderInputDone = false
            var encoderOutputDone = false

            var pendingPcm: ByteArray? = null
            var pendingOffset = 0
            var totalSamplesEncoded = 0L
            val bytesPerSampleFrame = channelCount * 2 // 16-bit PCM

            val rawReadBuf = if (isRawPcm) ByteBuffer.allocate(16 * 1024) else null

            while (!encoderOutputDone) {
                currentCoroutineContext().ensureActive()

                // 1. Feed source -> decoder (or read raw PCM directly)
                if (!isRawPcm && !extractorDone) {
                    val decInIdx = decoder!!.dequeueInputBuffer(TIMEOUT_US)
                    if (decInIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(decInIdx)!!
                        inBuf.clear()
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val pts = extractor.sampleTime
                        if (sampleSize < 0 || pts > maxDurationUs) {
                            decoder.queueInputBuffer(decInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            extractorDone = true
                        } else {
                            decoder.queueInputBuffer(decInIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                // 2. Pull PCM chunk if we don't have one waiting
                if (pendingPcm == null && !encoderInputDone) {
                    if (isRawPcm) {
                        if (!extractorDone) {
                            rawReadBuf!!.clear()
                            val readSize = extractor.readSampleData(rawReadBuf, 0)
                            val pts = extractor.sampleTime
                            if (readSize <= 0 || pts > maxDurationUs) {
                                extractorDone = true
                            } else {
                                val arr = ByteArray(readSize)
                                rawReadBuf.position(0)
                                rawReadBuf.get(arr, 0, readSize)
                                pendingPcm = arr
                                pendingOffset = 0
                                extractor.advance()
                            }
                        }
                    } else if (!decoderDone) {
                        val decOutIdx = decoder!!.dequeueOutputBuffer(decInfo, TIMEOUT_US)
                        if (decOutIdx >= 0) {
                            val outBuf = decoder.getOutputBuffer(decOutIdx)
                            if (outBuf != null && decInfo.size > 0) {
                                val arr = ByteArray(decInfo.size)
                                outBuf.position(decInfo.offset)
                                outBuf.get(arr, 0, decInfo.size)
                                pendingPcm = arr
                                pendingOffset = 0
                            }
                            decoder.releaseOutputBuffer(decOutIdx, false)
                            if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                decoderDone = true
                            }
                        }
                    }
                }

                // 3. Feed PCM -> AAC encoder
                if (!encoderInputDone) {
                    val encInIdx = aacEncoder.dequeueInputBuffer(TIMEOUT_US)
                    if (encInIdx >= 0) {
                        val encInBuf = aacEncoder.getInputBuffer(encInIdx)!!
                        encInBuf.clear()
                        val pcm = pendingPcm
                        if (pcm != null) {
                            val remaining = pcm.size - pendingOffset
                            val toCopy = min(remaining, encInBuf.capacity())
                            encInBuf.put(pcm, pendingOffset, toCopy)
                            val ptsUs = (totalSamplesEncoded * 1_000_000L) / sampleRate
                            totalSamplesEncoded += toCopy / bytesPerSampleFrame
                            aacEncoder.queueInputBuffer(encInIdx, 0, toCopy, ptsUs, 0)
                            pendingOffset += toCopy
                            if (pendingOffset >= pcm.size) {
                                pendingPcm = null
                                pendingOffset = 0
                            }
                            onAudioProgress((ptsUs.toFloat() / maxDurationUs.toFloat()).coerceIn(0f, 1f))
                        } else if (extractorDone && decoderDone) {
                            val ptsUs = (totalSamplesEncoded * 1_000_000L) / sampleRate
                            aacEncoder.queueInputBuffer(
                                encInIdx,
                                0,
                                0,
                                ptsUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            encoderInputDone = true
                        } else {
                            // Release slot cleanly if waiting for decoder
                            aacEncoder.queueInputBuffer(encInIdx, 0, 0, 0L, 0)
                        }
                    }
                }

                // 4. Drain AAC encoder -> temp M4A muxer
                while (true) {
                    val encOutIdx = aacEncoder.dequeueOutputBuffer(encInfo, 2_000L)
                    when {
                        encOutIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                outTrack = tempMuxer.addTrack(aacEncoder.outputFormat)
                                tempMuxer.start()
                                muxerStarted = true
                            }
                        }
                        encOutIdx >= 0 -> {
                            val encodedBuf = aacEncoder.getOutputBuffer(encOutIdx)
                            val isConfig = (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (encodedBuf != null && !isConfig && encInfo.size > 0 && muxerStarted) {
                                encodedBuf.position(encInfo.offset)
                                encodedBuf.limit(encInfo.offset + encInfo.size)
                                tempMuxer.writeSampleData(outTrack, encodedBuf, encInfo)
                            }
                            aacEncoder.releaseOutputBuffer(encOutIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encoderOutputDone = true
                                break
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // If transcoding fails on an exotic codec, fall back gracefully to video-only MP4
            runCatching { outputFile.delete() }
        } finally {
            runCatching { extractor.release() }
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { aacEncoder?.stop() }
            runCatching { aacEncoder?.release() }
            if (muxerStarted) {
                runCatching { tempMuxer?.stop() }
            }
            runCatching { tempMuxer?.release() }
        }
    }

    private fun buildOutputFileName(projectState: LyricProjectState): String {
        val safeTitle = projectState.projectTitle
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .take(24)
            .ifBlank { "DXR_Lyric" }
        val ratioTag = projectState.aspectRatio.shortLabel.replace(":", "x")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${safeTitle}_${ratioTag}_$stamp.mp4"
    }

    private fun saveToMediaStore(sourceFile: File, fileName: String): Uri {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/DXR_Lyrics")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore video entry")

            resolver.openOutputStream(itemUri)?.use { outStream ->
                FileInputStream(sourceFile).use { inStream ->
                    inStream.copyTo(outStream, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Could not open MediaStore output stream")

            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        } else {
            @Suppress("DEPRECATION")
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "DXR_Lyrics"
            )
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val destFile = File(moviesDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.TITLE, fileName)
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                @Suppress("DEPRECATION")
                put(MediaStore.Video.Media.DATA, destFile.absolutePath)
            }
            resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: Uri.fromFile(destFile)
        }
    }
}
