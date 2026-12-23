package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

data class LocalVideoInfo(
    val uri: Uri,
    val displayName: String,
    val durationSec: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDeg: Int
)

/**
 * Lossless on-device real video cutter powered by Android MediaExtractor + MediaMuxer.
 * Copies actual video + audio samples from a user-selected video (via zero-permission PickVisualMedia)
 * or direct MP4 URL between exact timestamps with zero re-encoding quality loss.
 */
object RealVideoClipper {
    private const val TAG = "RealVideoClipper"
    private const val DEFAULT_BUFFER_SIZE = 1 * 1024 * 1024 // 1 MB sample buffer

    suspend fun inspectVideo(context: Context, uri: Uri): Result<LocalVideoInfo> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L) ?: 0L
                val width = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val height = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val rotation = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0

                val displayName = resolveDisplayName(context, uri)
                Result.success(
                    LocalVideoInfo(
                        uri = uri,
                        displayName = displayName,
                        durationSec = (durationMs / 1000L).coerceAtLeast(1L),
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        rotationDeg = rotation
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to inspect video metadata", e)
                Result.failure(e)
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun extractThumbnail(
        context: Context,
        uri: Uri,
        timeSec: Long
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val timeUs = (timeSec.coerceAtLeast(0L)) * 1_000_000L
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract thumbnail at ${timeSec}s", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Cuts a real MP4 clip (video + audio) directly from [sourceUri] between [startTimeSec] and [endTimeSec].
     * Uses keyframe-aligned stream copy via MediaExtractor -> MediaMuxer for instant, lossless cutting.
     */
    suspend fun trimVideoSegment(
        context: Context,
        sourceUri: Uri,
        startTimeSec: Long,
        endTimeSec: Long,
        title: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeFileName(title)
        val outFile = File(exportDir, "${safeName}_cut_${System.currentTimeMillis()}.mp4")

        val videoExtractor = MediaExtractor()
        var audioExtractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var totalSamplesWritten = 0

        try {
            // Read rotation & actual duration first so timestamps never overflow the real file
            val meta = inspectVideo(context, sourceUri).getOrNull()
            val maxDurationMs = meta?.durationMs?.takeIf { it > 0L }
            val startMs = (startTimeSec.coerceAtLeast(0L) * 1000L).let {
                if (maxDurationMs != null) it.coerceAtMost((maxDurationMs - 1000L).coerceAtLeast(0L)) else it
            }
            val rawEndMs = (endTimeSec.coerceAtLeast(startTimeSec + 1L) * 1000L)
            val endMs = if (maxDurationMs != null) {
                rawEndMs.coerceIn(startMs + 500L, maxDurationMs)
            } else {
                rawEndMs
            }

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            val clipDurationUs = (endUs - startUs).coerceAtLeast(1L)

            setDataSourceCompat(videoExtractor, context, sourceUri)

            val videoTrackIdx = findTrackIndex(videoExtractor, "video/")
            val audioTrackIdx = findTrackIndex(videoExtractor, "audio/")
            if (videoTrackIdx < 0 && audioTrackIdx < 0) {
                throw IllegalStateException("No playable video or audio track found in selected file.")
            }

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            meta?.rotationDeg?.let { rot ->
                if (rot in listOf(0, 90, 180, 270)) {
                    runCatching { muxer.setOrientationHint(rot) }
                }
            }

            var muxVideoTrack = -1
            var maxBufferSize = DEFAULT_BUFFER_SIZE
            if (videoTrackIdx >= 0) {
                val vFormat = videoExtractor.getTrackFormat(videoTrackIdx)
                muxVideoTrack = muxer.addTrack(vFormat)
                if (vFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufferSize = maxOf(maxBufferSize, vFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
                videoExtractor.selectTrack(videoTrackIdx)
            }

            var muxAudioTrack = -1
            if (audioTrackIdx >= 0) {
                audioExtractor = MediaExtractor().also { ae ->
                    setDataSourceCompat(ae, context, sourceUri)
                }
                val aFormat = audioExtractor.getTrackFormat(audioTrackIdx)
                muxAudioTrack = muxer.addTrack(aFormat)
                if (aFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufferSize = maxOf(maxBufferSize, aFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
                audioExtractor.selectTrack(audioTrackIdx)
            }

            muxer.start()
            muxerStarted = true

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            // Anchor start time to the video's nearest preceding sync keyframe for clean decoding
            var anchorUs = startUs
            if (muxVideoTrack >= 0) {
                videoExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val actualKeyframeUs = videoExtractor.sampleTime
                if (actualKeyframeUs >= 0L) {
                    anchorUs = actualKeyframeUs
                }
                var lastProgress = 0f
                while (true) {
                    coroutineContext.ensureActive()
                    val sampleSize = videoExtractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTimeUs = videoExtractor.sampleTime
                    if (sampleTimeUs > endUs) break

                    if (sampleTimeUs >= anchorUs) {
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = (sampleTimeUs - anchorUs).coerceAtLeast(0L)
                        bufferInfo.flags = extractorFlagsToCodecFlags(videoExtractor.sampleFlags)
                        muxer.writeSampleData(muxVideoTrack, buffer, bufferInfo)
                        totalSamplesWritten++

                        val p = ((sampleTimeUs - anchorUs).toFloat() / (endUs - anchorUs).coerceAtLeast(1L).toFloat())
                            .coerceIn(0f, 1f) * if (muxAudioTrack >= 0) 0.72f else 0.96f
                        if (p - lastProgress >= 0.03f) {
                            lastProgress = p
                            onProgress(p)
                        }
                    }
                    videoExtractor.advance()
                }
            }

            // Copy real matching audio samples synchronized with anchorUs
            if (muxAudioTrack >= 0 && audioExtractor != null) {
                audioExtractor.seekTo(anchorUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val audioStartLimitUs = anchorUs
                var lastAudioPtsUs = -1L
                while (true) {
                    coroutineContext.ensureActive()
                    val sampleSize = audioExtractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTimeUs = audioExtractor.sampleTime
                    if (sampleTimeUs > endUs) break

                    if (sampleTimeUs >= audioStartLimitUs) {
                        val relPts = (sampleTimeUs - anchorUs).coerceAtLeast(0L)
                        // Enforce strictly non-decreasing PTS for MPEG4Writer stability
                        val safePts = if (relPts <= lastAudioPtsUs) lastAudioPtsUs + 1L else relPts
                        lastAudioPtsUs = safePts

                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = safePts
                        bufferInfo.flags = extractorFlagsToCodecFlags(audioExtractor.sampleFlags)
                        muxer.writeSampleData(muxAudioTrack, buffer, bufferInfo)
                        totalSamplesWritten++

                        val ap = 0.72f + (((sampleTimeUs - anchorUs).toFloat() / clipDurationUs.toFloat())
                            .coerceIn(0f, 1f) * 0.25f)
                        onProgress(ap)
                    }
                    audioExtractor.advance()
                }
            }

            if (totalSamplesWritten == 0) {
                throw IllegalStateException("No frames were found inside the selected time range.")
            }

            onProgress(1f)
            muxer.stop()
            muxerStarted = false

            if (!outFile.exists() || outFile.length() < 1024L) {
                throw IllegalStateException("Trimmed MP4 file is empty or incomplete.")
            }
            Result.success(outFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            outFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Real video trim failed", e)
            outFile.delete()
            Result.failure(e)
        } finally {
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor?.release() }
            if (muxerStarted && totalSamplesWritten > 0) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun setDataSourceCompat(extractor: MediaExtractor, context: Context, uri: Uri) {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            extractor.setDataSource(uri.toString())
        } else {
            extractor.setDataSource(context, uri, null)
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return -1
    }

    private fun extractorFlagsToCodecFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        return flags
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast("/")?.takeIf { it.isNotBlank() } ?: "video.mp4"
    }

    private fun sanitizeFileName(raw: String): String {
        val ascii = raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
        return if (ascii.isBlank()) "clipmind_reel" else "clipmind_$ascii"
    }
}
