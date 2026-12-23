package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.formatSeconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class Mp4ExportSpec(
    val title: String,
    val hookText: String,
    val transcriptExcerpt: String,
    val startTimeSec: Long,
    val endTimeSec: Long,
    val durationSec: Long,
    val viralScore: Long,
    val hashtags: List<String>,
    val isRtl: Boolean = false
)

private data class DrainResult(
    val trackIndex: Int,
    val muxerStarted: Boolean,
    val samplesWritten: Int,
    val sawEndOfStream: Boolean
)

/**
 * On-device vertical 9:16 (544x960) H.264 MP4 exporter powered by Android MediaCodec & MediaMuxer.
 * Zero external server required and zero broad storage permissions needed.
 */
object LocalMp4Exporter {
    private const val TAG = "LocalMp4Exporter"
    private const val VIDEO_WIDTH = 544
    private const val VIDEO_HEIGHT = 960
    private const val FRAME_RATE = 24
    private const val VIDEO_SECONDS = 5
    private const val TOTAL_FRAMES = FRAME_RATE * VIDEO_SECONDS
    private const val BIT_RATE = 1_800_000
    private const val I_FRAME_INTERVAL = 1
    private const val TIMEOUT_US = 10_000L

    suspend fun exportClipToCacheMp4(
        context: Context,
        spec: Mp4ExportSpec,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean up stale cached renders older than 12 hours
        runCatching {
            val cutoff = System.currentTimeMillis() - 12L * 3600L * 1000L
            exportDir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        }
        val safeName = sanitizeFileName(spec.title)
        val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")
        val logoBitmap = loadCircularLogo(context)

        try {
            // Primary path: YUV420 ByteBuffer / InputImage encoder (works reliably on software
            // emulator codecs like c2.android.avc.encoder as well as hardware encoders).
            val byteBufferAttempt = runCatching {
                encodeWithByteBuffer(outFile, spec, logoBitmap) { p -> onProgress(p) }
            }

            if (byteBufferAttempt.isFailure) {
                Log.w(TAG, "ByteBuffer encoder failed, falling back to Surface encoder", byteBufferAttempt.exceptionOrNull())
                coroutineContext.ensureActive()
                outFile.delete()
                encodeWithSurface(outFile, spec, logoBitmap) { p -> onProgress(p) }
            }

            if (!outFile.exists() || outFile.length() < 1024L) {
                throw IllegalStateException("Generated MP4 file is empty or incomplete.")
            }
            onProgress(1f)
            Result.success(outFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            outFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export MP4", e)
            outFile.delete()
            Result.failure(e)
        } finally {
            logoBitmap?.recycle()
        }
    }

    private suspend fun encodeWithByteBuffer(
        outputFile: File,
        spec: Mp4ExportSpec,
        logoBitmap: Bitmap?,
        onProgress: (Float) -> Unit
    ) {
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val supportedColorFormats = runCatching {
            encoder.codecInfo
                .getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                .colorFormats
                .toSet()
        }.getOrDefault(emptySet())

        val chosenColorFormat = when {
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible in supportedColorFormats ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar in supportedColorFormats ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar in supportedColorFormats ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            else -> MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        }

        val format = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC,
            VIDEO_WIDTH,
            VIDEO_HEIGHT
        ).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, chosenColorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1
        var samplesWritten = 0
        val bufferInfo = MediaCodec.BufferInfo()
        val bitmap = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val argbPixels = IntArray(VIDEO_WIDTH * VIDEO_HEIGHT)
        val renderer = ReelFrameRenderer(spec, logoBitmap)
        val frameDurationUs = 1_000_000L / FRAME_RATE
        val useSemiPlanarFallback = chosenColorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
        val packedYuv = ByteArray(VIDEO_WIDTH * VIDEO_HEIGHT * 3 / 2)

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            for (frame in 0 until TOTAL_FRAMES) {
                coroutineContext.ensureActive()
                renderer.drawFrame(canvas, frame, TOTAL_FRAMES)
                bitmap.getPixels(argbPixels, 0, VIDEO_WIDTH, 0, 0, VIDEO_WIDTH, VIDEO_HEIGHT)

                var inputIndex = -1
                var waitAttempts = 0
                while (inputIndex < 0 && waitAttempts < 40) {
                    inputIndex = encoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex < 0) {
                        val drained = drainEncoder(
                            encoder = encoder,
                            muxer = muxer,
                            bufferInfo = bufferInfo,
                            endOfStream = false,
                            currentTrackIndex = trackIndex,
                            currentMuxerStarted = muxerStarted,
                            currentSamplesWritten = samplesWritten
                        )
                        trackIndex = drained.trackIndex
                        muxerStarted = drained.muxerStarted
                        samplesWritten = drained.samplesWritten
                        waitAttempts++
                    }
                }
                if (inputIndex < 0) {
                    throw IllegalStateException("Video encoder input buffer timed out at frame $frame.")
                }

                val inputImage = runCatching { encoder.getInputImage(inputIndex) }.getOrNull()
                val bytesQueued = if (inputImage != null && inputImage.format == ImageFormat.YUV_420_888) {
                    writeArgbToInputImage(argbPixels, inputImage, VIDEO_WIDTH, VIDEO_HEIGHT)
                    packedYuv.size
                } else {
                    if (useSemiPlanarFallback) {
                        encodeArgbToNv12(argbPixels, packedYuv, VIDEO_WIDTH, VIDEO_HEIGHT)
                    } else {
                        encodeArgbToI420(argbPixels, packedYuv, VIDEO_WIDTH, VIDEO_HEIGHT)
                    }
                    val inputBuf = encoder.getInputBuffer(inputIndex)
                        ?: throw IllegalStateException("Encoder input buffer was null.")
                    inputBuf.clear()
                    val writable = packedYuv.size.coerceAtMost(inputBuf.remaining())
                    inputBuf.put(packedYuv, 0, writable)
                    writable
                }

                encoder.queueInputBuffer(
                    inputIndex,
                    0,
                    bytesQueued,
                    frame * frameDurationUs,
                    0
                )

                val drained = drainEncoder(
                    encoder = encoder,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    currentTrackIndex = trackIndex,
                    currentMuxerStarted = muxerStarted,
                    currentSamplesWritten = samplesWritten
                )
                trackIndex = drained.trackIndex
                muxerStarted = drained.muxerStarted
                samplesWritten = drained.samplesWritten
                onProgress(((frame + 1).toFloat() / TOTAL_FRAMES.toFloat()) * 0.94f)
            }

            // Queue EOS cleanly
            var eosIndex = -1
            var eosQueueAttempts = 0
            while (eosIndex < 0 && eosQueueAttempts < 40) {
                eosIndex = encoder.dequeueInputBuffer(TIMEOUT_US)
                if (eosIndex < 0) {
                    val drained = drainEncoder(
                        encoder, muxer, bufferInfo, false, trackIndex, muxerStarted, samplesWritten
                    )
                    trackIndex = drained.trackIndex
                    muxerStarted = drained.muxerStarted
                    samplesWritten = drained.samplesWritten
                    eosQueueAttempts++
                }
            }
            if (eosIndex >= 0) {
                encoder.queueInputBuffer(
                    eosIndex,
                    0,
                    0,
                    TOTAL_FRAMES * frameDurationUs,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }

            var eosDrainAttempts = 0
            while (eosDrainAttempts < 120) {
                val drained = drainEncoder(
                    encoder, muxer, bufferInfo, true, trackIndex, muxerStarted, samplesWritten
                )
                trackIndex = drained.trackIndex
                muxerStarted = drained.muxerStarted
                samplesWritten = drained.samplesWritten
                if (drained.sawEndOfStream) break
                eosDrainAttempts++
            }

            if (!muxerStarted || samplesWritten == 0) {
                throw IllegalStateException("No encoded video frames were written to MP4.")
            }
        } finally {
            bitmap.recycle()
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            // Only call muxer.stop() when the track actually started and received frames;
            // otherwise Android MPEG4Writer logs "Stop() called but track is not started or stopped".
            if (muxerStarted && samplesWritten > 0) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private suspend fun encodeWithSurface(
        outputFile: File,
        spec: Mp4ExportSpec,
        logoBitmap: Bitmap?,
        onProgress: (Float) -> Unit
    ) {
        val format = MediaFormat.createVideoFormat(
            MediaFormat.MIMETYPE_VIDEO_AVC,
            VIDEO_WIDTH,
            VIDEO_HEIGHT
        ).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1
        var samplesWritten = 0
        var inputSurface: android.view.Surface? = null
        val bufferInfo = MediaCodec.BufferInfo()
        val renderer = ReelFrameRenderer(spec, logoBitmap)

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            for (frame in 0 until TOTAL_FRAMES) {
                coroutineContext.ensureActive()
                val canvas = inputSurface.lockCanvas(null)
                try {
                    renderer.drawFrame(canvas, frame, TOTAL_FRAMES)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                val drained = drainEncoder(
                    encoder, muxer, bufferInfo, false, trackIndex, muxerStarted, samplesWritten
                )
                trackIndex = drained.trackIndex
                muxerStarted = drained.muxerStarted
                samplesWritten = drained.samplesWritten
                onProgress(((frame + 1).toFloat() / TOTAL_FRAMES.toFloat()) * 0.94f)
            }

            encoder.signalEndOfInputStream()
            var eosDrainAttempts = 0
            while (eosDrainAttempts < 120) {
                val drained = drainEncoder(
                    encoder, muxer, bufferInfo, true, trackIndex, muxerStarted, samplesWritten
                )
                trackIndex = drained.trackIndex
                muxerStarted = drained.muxerStarted
                samplesWritten = drained.samplesWritten
                if (drained.sawEndOfStream) break
                eosDrainAttempts++
            }

            if (!muxerStarted || samplesWritten == 0) {
                throw IllegalStateException("Surface encoder produced zero frames.")
            }
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted && samplesWritten > 0) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        currentTrackIndex: Int,
        currentMuxerStarted: Boolean,
        currentSamplesWritten: Int
    ): DrainResult {
        var trackIndex = currentTrackIndex
        var muxerStarted = currentMuxerStarted
        var samplesWritten = currentSamplesWritten
        var sawEos = false

        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) TIMEOUT_US else 0L)
            when {
                status == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                }
                status >= 0 -> {
                    val encodedData: ByteBuffer? = encoder.getOutputBuffer(status)
                    if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                            samplesWritten++
                        }
                    }
                    encoder.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawEos = true
                        break
                    }
                }
                else -> break
            }
        }
        return DrainResult(trackIndex, muxerStarted, samplesWritten, sawEos)
    }

    /**
     * Writes ARGB pixels directly into a MediaCodec YUV_420_888 input Image honoring
     * each plane's exact rowStride and pixelStride (handles NV12, NV21, I420, YV12).
     */
    private fun writeArgbToInputImage(
        argb: IntArray,
        image: Image,
        width: Int,
        height: Int
    ) {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        var i = 0
        for (y in 0 until height) {
            val yRowOffset = y * yRowStride
            val uvRow = y shr 1
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride

            for (x in 0 until width) {
                val c = argb[i++]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val yVal = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                val yPos = yRowOffset + x * yPixelStride
                if (yPos < yBuf.capacity()) {
                    yBuf.put(yPos, yVal.coerceIn(16, 235).toByte())
                }

                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uvCol = x shr 1
                    val uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    val uPos = uRowOffset + uvCol * uPixelStride
                    val vPos = vRowOffset + uvCol * vPixelStride
                    if (uPos < uBuf.capacity()) {
                        uBuf.put(uPos, uVal.coerceIn(16, 240).toByte())
                    }
                    if (vPos < vBuf.capacity()) {
                        vBuf.put(vPos, vVal.coerceIn(16, 240).toByte())
                    }
                }
            }
        }
    }

    private fun encodeArgbToNv12(argb: IntArray, yuv: ByteArray, width: Int, height: Int) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        var i = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = argb[i++]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val yVal = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = yVal.coerceIn(16, 235).toByte()

                if ((y and 1) == 0 && (x and 1) == 0 && uvIndex + 1 < yuv.size) {
                    val uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIndex++] = uVal.coerceIn(16, 240).toByte()
                    yuv[uvIndex++] = vVal.coerceIn(16, 240).toByte()
                }
            }
        }
    }

    private fun encodeArgbToI420(argb: IntArray, yuv: ByteArray, width: Int, height: Int) {
        val frameSize = width * height
        val quarter = frameSize / 4
        var yIndex = 0
        var uIndex = frameSize
        var vIndex = frameSize + quarter
        var i = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = argb[i++]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val yVal = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = yVal.coerceIn(16, 235).toByte()

                if ((y and 1) == 0 && (x and 1) == 0 && vIndex < yuv.size) {
                    val uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uIndex++] = uVal.coerceIn(16, 240).toByte()
                    yuv[vIndex++] = vVal.coerceIn(16, 240).toByte()
                }
            }
        }
    }

    suspend fun saveToMoviesGallery(
        context: Context,
        sourceFile: File,
        title: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${sanitizeFileName(title)}.mp4"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipMind")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not open output stream.")
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success(uri)
            } else {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    sourceFile
                )
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun copyToDocumentUri(
        context: Context,
        sourceFile: File,
        destinationUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not open destination URI.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareMp4(context: Context, sourceFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            sourceFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    fun suggestedFileName(title: String): String = "${sanitizeFileName(title)}.mp4"

    private fun sanitizeFileName(raw: String): String {
        val ascii = raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
        return if (ascii.isBlank()) "clipmind_reel" else "clipmind_$ascii"
    }

    private fun loadCircularLogo(context: Context): Bitmap? {
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.clipmind_logo_fg)
                ?: return@runCatching null
            val target = 64
            val scaled = Bitmap.createScaledBitmap(raw, target, target, true)
            if (scaled !== raw) raw.recycle()
            val out = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            c.drawCircle(target / 2f, target / 2f, target / 2f, paint)
            scaled.recycle()
            out
        }.getOrNull()
    }
}

private class ReelFrameRenderer(
    private val spec: Mp4ExportSpec,
    private val logoBitmap: Bitmap?
) {
    private val w = 544f
    private val h = 960f
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 24f
        isFakeBoldText = true
    }
    private val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(196, 181, 253)
        textSize = 20f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val hookPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 31f
        isFakeBoldText = true
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(226, 232, 240)
        textSize = 23f
        isFakeBoldText = true
    }
    private val excerptPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(203, 213, 225)
        textSize = 20f
    }
    private val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(125, 211, 252)
        textSize = 19f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 203, 213, 225)
        textSize = 17f
        textAlign = Paint.Align.CENTER
    }

    private val hookLayout: StaticLayout = buildLayout(
        spec.hookText.ifBlank { spec.title },
        hookPaint,
        412,
        Layout.Alignment.ALIGN_CENTER
    )
    private val titleLayout: StaticLayout = buildLayout(
        spec.title,
        titlePaint,
        420,
        Layout.Alignment.ALIGN_CENTER
    )
    private val excerptLayout: StaticLayout = buildLayout(
        spec.transcriptExcerpt.take(180),
        excerptPaint,
        408,
        Layout.Alignment.ALIGN_CENTER
    )
    private val tagsText = spec.hashtags.take(4).joinToString("  ")

    fun drawFrame(canvas: Canvas, frameIndex: Int, totalFrames: Int) {
        val progress = frameIndex.toFloat() / (totalFrames - 1).coerceAtLeast(1).toFloat()
        val phase = progress * 2f * PI.toFloat()

        bgPaint.shader = LinearGradient(
            0f,
            0f,
            w,
            h,
            intArrayOf(
                Color.rgb(13, 17, 36),
                Color.rgb(46, 20, 96),
                Color.rgb(14, 42, 92)
            ),
            floatArrayOf(0f, 0.52f + 0.08f * sin(phase), 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        orbPaint.color = Color.argb(72, 124, 58, 237)
        canvas.drawCircle(110f + 42f * sin(phase), 220f + 26f * cos(phase), 170f, orbPaint)
        orbPaint.color = Color.argb(60, 56, 189, 248)
        canvas.drawCircle(440f - 36f * cos(phase), 690f + 30f * sin(phase), 190f, orbPaint)

        orbPaint.color = Color.argb(40, 255, 255, 255)
        val dotOffset = (frameIndex * 2f) % 44f
        var yDot = -20f + dotOffset
        while (yDot < h + 20f) {
            canvas.drawRoundRect(12f, yDot, 22f, yDot + 18f, 4f, 4f, orbPaint)
            canvas.drawRoundRect(w - 22f, yDot, w - 12f, yDot + 18f, 4f, 4f, orbPaint)
            yDot += 44f
        }

        if (logoBitmap != null) {
            canvas.drawBitmap(logoBitmap, 40f, 52f, null)
            canvas.drawText("ClipMind", 116f, 92f, brandPaint)
        } else {
            canvas.drawText("ClipMind Studio", 44f, 92f, brandPaint)
        }

        val badgeRect = RectF(w - 178f, 62f, w - 38f, 104f)
        cardPaint.color = Color.argb(210, 16, 185, 129)
        canvas.drawRoundRect(badgeRect, 22f, 22f, cardPaint)
        canvas.drawText("Viral ${spec.viralScore}/100", badgeRect.centerX(), badgeRect.centerY() + 7f, badgeTextPaint)

        val timeRange = "${formatSeconds(spec.startTimeSec)} – ${formatSeconds(spec.endTimeSec)}  (${spec.durationSec}s)"
        val chipRect = RectF(108f, 138f, w - 108f, 178f)
        cardPaint.color = Color.argb(135, 30, 41, 59)
        canvas.drawRoundRect(chipRect, 20f, 20f, cardPaint)
        strokePaint.color = Color.argb(120, 167, 139, 250)
        canvas.drawRoundRect(chipRect, 20f, 20f, strokePaint)
        canvas.drawText(timeRange, chipRect.centerX(), chipRect.centerY() + 7f, metaPaint)

        val hookReveal = (progress / 0.2f).coerceIn(0f, 1f)
        val hookOffset = (1f - hookReveal) * 28f
        val hookBoxHeight = (hookLayout.height + 56f).coerceIn(130f, 260f)
        val hookTop = 228f + hookOffset
        val hookRect = RectF(44f, hookTop, w - 44f, hookTop + hookBoxHeight)

        cardPaint.color = Color.argb((220 * hookReveal).toInt(), 109, 40, 217)
        canvas.drawRoundRect(hookRect, 28f, 28f, cardPaint)
        strokePaint.color = Color.argb((190 * hookReveal).toInt(), 56, 189, 248)
        canvas.drawRoundRect(hookRect, 28f, 28f, strokePaint)

        canvas.save()
        canvas.translate(hookRect.centerX() - 206f, hookRect.centerY() - hookLayout.height / 2f)
        hookPaint.alpha = (255 * hookReveal).toInt()
        hookLayout.draw(canvas)
        canvas.restore()

        val bodyReveal = ((progress - 0.1f) / 0.22f).coerceIn(0f, 1f)
        val titleTop = hookRect.bottom + 28f
        canvas.save()
        canvas.translate((w - 420f) / 2f, titleTop)
        titlePaint.alpha = (255 * bodyReveal).toInt()
        titleLayout.draw(canvas)
        canvas.restore()

        val excerptTop = titleTop + titleLayout.height + 24f
        val excerptHeight = (excerptLayout.height + 40f).coerceIn(90f, 200f)
        val excerptRect = RectF(48f, excerptTop, w - 48f, excerptTop + excerptHeight)
        cardPaint.color = Color.argb((150 * bodyReveal).toInt(), 15, 23, 42)
        canvas.drawRoundRect(excerptRect, 22f, 22f, cardPaint)
        canvas.save()
        canvas.translate(excerptRect.centerX() - 204f, excerptRect.centerY() - excerptLayout.height / 2f)
        excerptPaint.alpha = (240 * bodyReveal).toInt()
        excerptLayout.draw(canvas)
        canvas.restore()

        val waveCenterY = 768f
        val barCount = 18
        val barW = 10f
        val gap = 11f
        val totalWaveW = barCount * barW + (barCount - 1) * gap
        val startX = (w - totalWaveW) / 2f
        for (i in 0 until barCount) {
            val wave = 0.25f + 0.75f * ((sin(phase * 2.5f + i * 0.65f) + 1f) / 2f)
            val bh = 18f + 54f * wave
            val left = startX + i * (barW + gap)
            barPaint.color = if (i % 2 == 0) {
                Color.argb(235, 167, 139, 250)
            } else {
                Color.argb(235, 56, 189, 248)
            }
            canvas.drawRoundRect(left, waveCenterY - bh / 2f, left + barW, waveCenterY + bh / 2f, 6f, 6f, barPaint)
        }

        if (tagsText.isNotBlank()) {
            canvas.drawText(tagsText.take(44), w / 2f, 848f, tagPaint)
        }

        val trackRect = RectF(48f, 888f, w - 48f, 896f)
        cardPaint.color = Color.argb(80, 255, 255, 255)
        canvas.drawRoundRect(trackRect, 4f, 4f, cardPaint)
        val fillRight = trackRect.left + (trackRect.width() * progress)
        cardPaint.color = Color.rgb(139, 92, 246)
        canvas.drawRoundRect(trackRect.left, trackRect.top, fillRight, trackRect.bottom, 4f, 4f, cardPaint)

        canvas.drawText("ClipMind AI  ·  by ouchefoune hicham", w / 2f, 930f, footerPaint)
    }

    @Suppress("DEPRECATION")
    private fun buildLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Int,
        alignment: Layout.Alignment
    ): StaticLayout {
        val safe = text.ifBlank { " " }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(safe, 0, safe.length, paint, maxWidth)
                .setAlignment(alignment)
                .setLineSpacing(6f, 1.05f)
                .setIncludePad(true)
                .build()
        } else {
            StaticLayout(safe, paint, maxWidth, alignment, 1.05f, 6f, true)
        }
    }
}
