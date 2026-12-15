package com.yt.App.gym

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import com.yt.App.media.SafeMediaImportManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

data class VideoProbeInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDeg: Int,
    val hasVideoTrack: Boolean,
    val hasAudioTrack: Boolean
)

/**
 * Real hardware-friendly MP4 trimmer & metadata reader using standard Android SDK
 * MediaExtractor + MediaMuxer + MediaMetadataRetriever (zero external dependencies).
 * Enforces strict <= 10 second exercise reference clips stored in app-private storage.
 */
object ExerciseVideoTrimmer {

    const val MAX_CLIP_DURATION_MS = 10_000L

    /**
     * Pure helper computing normalized [startMs, endMs] bounded within <= maxClipMs.
     */
    fun computeTrimWindowMs(
        totalDurationMs: Long,
        requestedStartMs: Long,
        maxClipMs: Long = MAX_CLIP_DURATION_MS
    ): Pair<Long, Long> {
        val safeCap = maxClipMs.coerceAtLeast(1_000L)
        if (totalDurationMs <= 0L) {
            return 0L to safeCap
        }
        if (totalDurationMs <= safeCap) {
            return 0L to totalDurationMs
        }
        val maxStart = (totalDurationMs - safeCap).coerceAtLeast(0L)
        val start = requestedStartMs.coerceIn(0L, maxStart)
        val end = (start + safeCap).coerceAtMost(totalDurationMs)
        return start to end
    }

    suspend fun probeVideo(file: File): VideoProbeInfo = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        var rotation = 0
        try {
            retriever.setDataSource(file.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        var hasVideo = false
        var hasAudio = false
        try {
            extractor.setDataSource(file.absolutePath)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) hasVideo = true
                if (mime.startsWith("audio/")) hasAudio = true
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { extractor.release() }
        }

        VideoProbeInfo(
            durationMs = durationMs,
            width = width,
            height = height,
            rotationDeg = rotation,
            hasVideoTrack = hasVideo,
            hasAudioTrack = hasAudio
        )
    }

    suspend fun extractFrameAtMs(
        file: File,
        timeMs: Long,
        maxWidthPx: Int = 640
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val raw = retriever.getFrameAtTime(
                (timeMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: return@withContext null

            if (raw.width > maxWidthPx && maxWidthPx > 0) {
                val ratio = maxWidthPx.toFloat() / raw.width.toFloat()
                val scaledH = (raw.height * ratio).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, maxWidthPx, scaledH, true)
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Trims [sourceFile] strictly to [startMs .. endMs] (<= 10 seconds) using MediaExtractor + MediaMuxer
     * and writes an optimized app-private MP4 file for [exerciseId].
     */
    suspend fun trimVideoTo10Seconds(
        context: Context,
        sourceFile: File,
        requestedStartMs: Long,
        exerciseId: Long,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val probe = probeVideo(sourceFile)
        if (!probe.hasVideoTrack) {
            return@withContext Result.failure(IllegalArgumentException("Selected file does not contain a readable video track."))
        }

        val (startMs, endMs) = computeTrimWindowMs(probe.durationMs, requestedStartMs, MAX_CLIP_DURATION_MS)
        val clipDurationMs = (endMs - startMs).coerceAtLeast(500L)

        val gymDir = SafeMediaImportManager.mediaRootDir(context, "gym")
        val targetBytes = sourceFile.length().coerceAtMost(25L * 1024L * 1024L)
        if (!SafeMediaImportManager.hasEnoughStorage(gymDir, targetBytes)) {
            return@withContext Result.failure(IllegalStateException("Insufficient storage space to save trimmed clip."))
        }

        val safeExId = if (exerciseId != 0L) exerciseId else System.currentTimeMillis()
        val outFile = File(gymDir, "gym_ex_${safeExId}_${System.currentTimeMillis()}.mp4")

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            extractor.setDataSource(sourceFile.absolutePath)
            val m = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = m
            if (probe.rotationDeg != 0) {
                runCatching { m.setOrientationHint(probe.rotationDeg) }
            }

            val trackPairs = mutableListOf<Pair<Int, Int>>() // srcIndex -> muxerIndex
            var maxBufferSize = 256 * 1024
            var hasVideoAdded = false

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    val dstIdx = runCatching { m.addTrack(format) }.getOrNull()
                    if (dstIdx != null && dstIdx >= 0) {
                        trackPairs.add(i to dstIdx)
                        if (mime.startsWith("video/")) hasVideoAdded = true
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            val req = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                            if (req > maxBufferSize) maxBufferSize = req
                        }
                    }
                }
            }

            if (trackPairs.isEmpty() || !hasVideoAdded) {
                return@withContext Result.failure(IllegalStateException("Unsupported video codec for MP4 trimming. Please pick an MP4/H.264 video."))
            }

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            val byteBuf = ByteBuffer.allocateDirect(maxBufferSize.coerceAtLeast(256 * 1024))
            val bufferInfo = MediaCodec.BufferInfo()

            m.start()
            muxerStarted = true

            // First find video sync anchor so audio & video align cleanly on trimmed clip
            val firstVideoSrc = trackPairs.firstOrNull { (src, _) ->
                extractor.getTrackFormat(src).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/")
            }?.first

            var effectiveStartUs = startUs
            if (firstVideoSrc != null && startUs > 0L) {
                extractor.selectTrack(firstVideoSrc)
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val syncPts = extractor.sampleTime
                if (syncPts in 0L..endUs) {
                    effectiveStartUs = syncPts
                }
                extractor.unselectTrack(firstVideoSrc)
            }
            val effectiveEndUs = (effectiveStartUs + MAX_CLIP_DURATION_MS * 1000L).coerceAtMost(
                if (probe.durationMs > 0L) probe.durationMs * 1000L else endUs
            )

            val totalTracks = trackPairs.size.coerceAtLeast(1)
            trackPairs.forEachIndexed { idx, (srcTrack, dstTrack) ->
                if (isCancelled()) {
                    throw InterruptedException("Video trim cancelled by user.")
                }
                extractor.selectTrack(srcTrack)
                if (effectiveStartUs > 0L) {
                    extractor.seekTo(effectiveStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                } else {
                    extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                var lastWrittenPtsUs = -1L
                while (true) {
                    if (isCancelled()) {
                        throw InterruptedException("Video trim cancelled by user.")
                    }
                    byteBuf.clear()
                    val sampleSize = extractor.readSampleData(byteBuf, 0)
                    if (sampleSize < 0) break

                    val samplePts = extractor.sampleTime
                    if (samplePts < 0L) break
                    if (samplePts > effectiveEndUs) break

                    if (samplePts >= effectiveStartUs) {
                        val relPts = (samplePts - effectiveStartUs).coerceAtLeast(0L)
                        if (relPts > lastWrittenPtsUs) {
                            bufferInfo.offset = 0
                            bufferInfo.size = sampleSize
                            bufferInfo.presentationTimeUs = relPts
                            bufferInfo.flags = extractor.sampleFlags
                            m.writeSampleData(dstTrack, byteBuf, bufferInfo)
                            lastWrittenPtsUs = relPts

                            val trackFrac = ((samplePts - effectiveStartUs).toFloat() / (clipDurationMs * 1000f).coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                            val overall = (idx.toFloat() + trackFrac) / totalTracks.toFloat()
                            onProgress(overall.coerceIn(0.02f, 0.98f))
                        }
                    }
                    extractor.advance()
                }
                extractor.unselectTrack(srcTrack)
            }

            onProgress(1f)
            if (!outFile.exists() || outFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Trimmed MP4 output was empty."))
            }
            Result.success(outFile)
        } catch (t: Throwable) {
            runCatching { outFile.delete() }
            Result.failure(t)
        } finally {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
