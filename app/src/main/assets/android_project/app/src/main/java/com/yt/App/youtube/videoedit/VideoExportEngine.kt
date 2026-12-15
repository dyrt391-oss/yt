package com.yt.App.youtube.videoedit

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min

data class VideoExportOptions(
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val videoBitrateBps: Int = 4_000_000,
    val audioBitrateBps: Int = 160_000,
    val exportActiveContentOnly: Boolean = true
)

/**
 * Full multi-track H.264 + AAC MP4 Exporter using Android native MediaCodec + MediaMuxer.
 * Composites VIDEO, TEMPLATE, TEXT/SRT, STICKER, OVERLAY, EFFECT, FILTERS, TRANSITIONS,
 * and mixes audio tracks (VIDEO audio, BG_MUSIC, SFX) respecting volume, mute, fades, and keyframes.
 */
class VideoExportEngine(
    private val context: Context,
    private val compositor: VideoCompositor
) {

    fun checkAvailableStorageMb(): Long {
        val stat = StatFs(context.filesDir.absolutePath)
        return stat.availableBytes / (1024L * 1024L)
    }

    suspend fun exportMp4(
        state: TimelineState,
        options: VideoExportOptions,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (checkAvailableStorageMb() < 80L) {
            onProgress(0f, "Insufficient storage (<80 MB free).")
            return@withContext false
        }
        val durationMs = if (options.exportActiveContentOnly) {
            state.activeContentDurationMs.coerceAtLeast(1000L)
        } else {
            state.totalDurationMs.coerceAtLeast(1000L)
        }
        val fps = options.fps.coerceIn(24, 60)
        val width = alignEven(options.width.coerceIn(480, 3840))
        val height = alignEven(options.height.coerceIn(360, 2160))

        val videoOnlyFile = File(context.cacheDir, "tmp_v_${System.currentTimeMillis()}.mp4")
        val audioOnlyFile = File(context.cacheDir, "tmp_a_${System.currentTimeMillis()}.m4a")

        return@withContext try {
            onProgress(0.02f, "Rendering timeline frames (${width}x$height @ ${fps}fps)...")
            val videoOk = encodeVideoTrack(state, width, height, fps, durationMs, options.videoBitrateBps, videoOnlyFile) { p ->
                onProgress(0.05f + p * 0.68f, "Encoding video ${(p * 100).toInt()}%...")
            }
            if (!videoOk) return@withContext false

            coroutineContext.ensureActive()
            onProgress(0.75f, "Mixing multi-track audio (Video, Overlay Video, BG Music, SFX)...")
            val hasAnyAudio = state.clips.any {
                !it.muted && !state.isTrackMuted(it.trackType) &&
                    (it.trackType == TrackType.VIDEO ||
                        it.trackType == TrackType.BG_MUSIC ||
                        it.trackType == TrackType.SFX ||
                        (it.trackType == TrackType.OVERLAY && !it.isAnimatedMedia)) &&
                    it.mediaUri.isNotBlank()
            }
            val audioOk = if (hasAnyAudio) {
                encodeMixedAudioTrack(state, durationMs, options.audioBitrateBps, audioOnlyFile)
            } else false

            coroutineContext.ensureActive()
            onProgress(0.92f, "Muxing MP4 container...")
            muxVideoAndAudio(videoOnlyFile, if (audioOk) audioOnlyFile else null, outFile)
            onProgress(1.0f, "Export complete!")
            true
        } catch (_: OutOfMemoryError) {
            compositor.clearCaches()
            onProgress(0f, "Low memory during export — try 720p/480p.")
            false
        } catch (e: Exception) {
            onProgress(0f, "Export stopped: ${e.message ?: "error"}")
            false
        } finally {
            compositor.clearCaches()
            videoOnlyFile.delete()
            audioOnlyFile.delete()
        }
    }

    private suspend fun encodeVideoTrack(
        state: TimelineState,
        width: Int,
        height: Int,
        fps: Int,
        durationMs: Long,
        bitrate: Int,
        outFile: File,
        onFrameProgress: (Float) -> Unit
    ): Boolean {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var surface: android.view.Surface? = null
        var muxerStarted = false

        return try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val info = MediaCodec.BufferInfo()
            val totalFrames = ((durationMs * fps) / 1000L).coerceAtLeast(1L)

            for (frameIdx in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val ptsMs = (frameIdx * 1000L) / fps
                val canvas = surface.lockCanvas(null)
                try {
                    compositor.renderFrame(canvas, width, height, state, ptsMs, forExport = true)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                trackIndex = drainVideoEncoder(codec, muxer, info, trackIndex, endOfStream = false) { fmt ->
                    if (!muxerStarted) {
                        val idx = muxer.addTrack(fmt)
                        muxer.start()
                        muxerStarted = true
                        idx
                    } else trackIndex
                }

                if (frameIdx % 4L == 0L) {
                    onFrameProgress(frameIdx.toFloat() / totalFrames.toFloat())
                }
            }

            codec.signalEndOfInputStream()
            drainVideoEncoder(codec, muxer, info, trackIndex, endOfStream = true) { fmt ->
                if (!muxerStarted) {
                    val idx = muxer.addTrack(fmt)
                    muxer.start()
                    muxerStarted = true
                    idx
                } else trackIndex
            }
            true
        } finally {
            try { surface?.release() } catch (_: Exception) {}
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun drainVideoEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        info: MediaCodec.BufferInfo,
        initialTrackIndex: Int,
        endOfStream: Boolean,
        ensureTrack: (MediaFormat) -> Int
    ): Int {
        var trackIndex = initialTrackIndex
        var emptyTries = 0
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || ++emptyTries > 400) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    emptyTries = 0
                    trackIndex = ensureTrack(codec.outputFormat)
                }
                outIdx >= 0 -> {
                    emptyTries = 0
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                    if (outBuf != null && info.size > 0 && trackIndex >= 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, outBuf, info)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
        return trackIndex
    }

    private suspend fun encodeMixedAudioTrack(
        state: TimelineState,
        durationMs: Long,
        bitrate: Int,
        outM4aFile: File
    ): Boolean {
        val sampleRate = 44100
        val totalSamples = ((durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(sampleRate)
        // Decode each active audio source to a temporary mono 44.1kHz PCM file to avoid RAM exhaustion
        val audioClips = state.clips.filter {
            !it.muted && !state.isTrackMuted(it.trackType) &&
                it.mediaUri.isNotBlank() &&
                (it.trackType == TrackType.VIDEO ||
                    it.trackType == TrackType.BG_MUSIC ||
                    it.trackType == TrackType.SFX ||
                    (it.trackType == TrackType.OVERLAY && !it.isAnimatedMedia))
        }
        if (audioClips.isEmpty()) return false

        val decodedSources = mutableListOf<Pair<TimelineClip, File>>()
        audioClips.forEachIndexed { idx, clip ->
            coroutineContext.ensureActive()
            val pcmFile = File(context.cacheDir, "mix_src_${idx}_${System.currentTimeMillis()}.pcm")
            if (decodeAudioToMono44100Pcm(clip.mediaUri, pcmFile)) {
                decodedSources.add(clip to pcmFile)
            } else {
                pcmFile.delete()
            }
        }
        if (decodedSources.isEmpty()) return false

        val mixTempPcm = File(context.cacheDir, "mix_final_${System.currentTimeMillis()}.pcm")
        val streams = mutableListOf<Triple<TimelineClip, File, java.io.RandomAccessFile>>()
        return try {
            val chunkSamples = 4096
            val mixAccum = FloatArray(chunkSamples)
            val byteOut = ByteArray(chunkSamples * 2)
            decodedSources.forEach { (clip, file) ->
                val raf = java.io.RandomAccessFile(file, "r")
                streams.add(Triple(clip, file, raf))
            }

            FileOutputStream(mixTempPcm).use { out ->
                var sampleCursor = 0
                val srcReadBuf = ByteArray(chunkSamples * 2)
                while (sampleCursor < totalSamples) {
                    coroutineContext.ensureActive()
                    val count = min(chunkSamples, totalSamples - sampleCursor)
                    for (k in 0 until count) mixAccum[k] = 0f

                    val chunkStartMs = (sampleCursor * 1000L) / sampleRate
                    val chunkEndMs = ((sampleCursor + count) * 1000L) / sampleRate
                    val mixCfg = state.audioMix
                    val hasVoiceOrSfxHere = mixCfg.duckMusicOnVoice && streams.any { (c, _, _) ->
                        (c.trackType == TrackType.VIDEO || c.trackType == TrackType.SFX) &&
                            !(chunkEndMs < c.startMs || chunkStartMs > c.endMs)
                    }

                    for ((clip, _, raf) in streams) {
                        if (chunkEndMs < clip.startMs || chunkStartMs > clip.endMs) continue
                        val startSampleOffset = max(0, ((clip.startMs * sampleRate) / 1000L).toInt() - sampleCursor)
                        val endSampleOffset = min(count, ((clip.endMs * sampleRate) / 1000L).toInt() - sampleCursor)
                        if (endSampleOffset <= startSampleOffset) continue

                        val timelineAtWinStartMs = ((sampleCursor + startSampleOffset) * 1000L) / sampleRate
                        val relMs = (timelineAtWinStartMs - clip.startMs).coerceAtLeast(0L)
                        val srcMs = TimelineEngine.integrateCurveSourceMs(clip, relMs)
                        val srcBytePos = ((srcMs * sampleRate) / 1000L) * 2L
                        if (srcBytePos >= raf.length()) continue

                        raf.seek(srcBytePos)
                        val needBytes = (endSampleOffset - startSampleOffset) * 2
                        val read = raf.read(srcReadBuf, 0, min(needBytes, srcReadBuf.size))
                        if (read <= 1) continue

                        val trackGain = mixCfg.gainForTrack(clip.trackType) * mixCfg.masterVolume
                        val duckMult = if (hasVoiceOrSfxHere && clip.trackType == TrackType.BG_MUSIC) {
                            mixCfg.duckAmount.coerceIn(0.1f, 1f)
                        } else 1.0f

                        val readSamples = read / 2
                        for (s in 0 until readSamples) {
                            val tMs = ((sampleCursor + startSampleOffset + s) * 1000L) / sampleRate
                            var gain = TimelineEngine.interpolateProperty(clip, KeyframeProperty.VOLUME, tMs, clip.volume) *
                                trackGain * duckMult
                            val intoClip = tMs - clip.startMs
                            val fromEnd = clip.endMs - tMs
                            if (clip.fadeInMs > 0 && intoClip < clip.fadeInMs) {
                                gain *= (intoClip.toFloat() / clip.fadeInMs.toFloat()).coerceIn(0f, 1f)
                            }
                            if (clip.fadeOutMs > 0 && fromEnd < clip.fadeOutMs) {
                                gain *= (fromEnd.toFloat() / clip.fadeOutMs.toFloat()).coerceIn(0f, 1f)
                            }
                            val lo = srcReadBuf[s * 2].toInt() and 0xFF
                            val hi = srcReadBuf[s * 2 + 1].toInt()
                            val sampleF = ((hi shl 8) or lo).toShort() / 32768f
                            mixAccum[startSampleOffset + s] += sampleF * gain
                        }
                    }

                    for (k in 0 until count) {
                        val pcm = (mixAccum[k].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                        byteOut[k * 2] = (pcm.toInt() and 0xFF).toByte()
                        byteOut[k * 2 + 1] = ((pcm.toInt() shr 8) and 0xFF).toByte()
                    }
                    out.write(byteOut, 0, count * 2)
                    sampleCursor += count
                }
            }
            encodePcmToAacM4a(mixTempPcm, sampleRate, bitrate, outM4aFile)
        } finally {
            streams.forEach { try { it.third.close() } catch (_: Exception) {} }
            decodedSources.forEach { it.second.delete() }
            mixTempPcm.delete()
        }
    }

    private fun decodeAudioToMono44100Pcm(uriString: String, outPcmFile: File): Boolean {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        return try {
            extractor = MediaExtractor()
            val f = File(uriString)
            if (f.exists()) extractor.setDataSource(f.absolutePath)
            else extractor.setDataSource(context, Uri.parse(uriString), null)

            var audioIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if ((fmt.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    audioIdx = i; format = fmt; break
                }
            }
            if (audioIdx < 0 || format == null) return false

            extractor.selectTrack(audioIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return false
            val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            var emptyTries = 0
            val ratio = srcRate.toDouble() / 44100.0

            FileOutputStream(outPcmFile).use { out ->
                while (!outDone) {
                    if (!inDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)!!
                            val sz = extractor.readSampleData(buf, 0)
                            if (sz < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (inDone && ++emptyTries > 400) break
                    } else if (outIdx >= 0) {
                        emptyTries = 0
                        val buf = codec.getOutputBuffer(outIdx)
                        if (buf != null && info.size > 0) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            buf.order(ByteOrder.LITTLE_ENDIAN)
                            val sb = buf.asShortBuffer()
                            val totalFrames = sb.remaining() / srcChannels
                            val outBytes = ByteArray(((totalFrames / ratio).toInt() + 2) * 2)
                            var outPos = 0
                            var srcPos = 0.0
                            while (srcPos < totalFrames && outPos + 1 < outBytes.size) {
                                val frameIdx = srcPos.toInt().coerceIn(0, totalFrames - 1)
                                var sum = 0
                                for (ch in 0 until srcChannels) {
                                    sum += sb.get(frameIdx * srcChannels + ch).toInt()
                                }
                                val mono = (sum / srcChannels).toShort()
                                outBytes[outPos++] = (mono.toInt() and 0xFF).toByte()
                                outBytes[outPos++] = ((mono.toInt() shr 8) and 0xFF).toByte()
                                srcPos += ratio
                            }
                            if (outPos > 0) out.write(outBytes, 0, outPos)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor?.release() } catch (_: Exception) {}
        }
    }

    private fun encodePcmToAacM4a(pcmFile: File, sampleRate: Int, bitrate: Int, outM4a: File): Boolean {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = MediaMuxer(outM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIdx = -1
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            var emptyTries = 0
            var samplesFed = 0L
            val buf = ByteArray(4096)

            FileInputStream(pcmFile).use { input ->
                while (!outDone) {
                    if (!inDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            val read = input.read(buf, 0, min(buf.size, inBuf.remaining()))
                            val ptsUs = (samplesFed * 1_000_000L) / sampleRate
                            if (read <= 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                inBuf.put(buf, 0, read)
                                codec.queueInputBuffer(inIdx, 0, read, ptsUs, 0)
                                samplesFed += (read / 2L)
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (inDone && ++emptyTries > 400) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            emptyTries = 0
                            trackIdx = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            emptyTries = 0
                            val outBuf = codec.getOutputBuffer(outIdx)!!
                            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                            if (info.size > 0 && muxerStarted) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                muxer.writeSampleData(trackIdx, outBuf, info)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                        }
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun muxVideoAndAudio(videoMp4: File, audioM4a: File?, finalMp4: File) {
        if (audioM4a == null || !audioM4a.exists()) {
            videoMp4.copyTo(finalMp4, overwrite = true)
            return
        }
        val muxer = MediaMuxer(finalMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val vExt = MediaExtractor().apply { setDataSource(videoMp4.absolutePath) }
        val aExt = MediaExtractor().apply { setDataSource(audioM4a.absolutePath) }
        try {
            vExt.selectTrack(0)
            aExt.selectTrack(0)
            val vTrack = muxer.addTrack(vExt.getTrackFormat(0))
            val aTrack = muxer.addTrack(aExt.getTrackFormat(0))
            muxer.start()

            copyExtractorTrack(vExt, muxer, vTrack)
            copyExtractorTrack(aExt, muxer, aTrack)
        } finally {
            try { vExt.release() } catch (_: Exception) {}
            try { aExt.release() } catch (_: Exception) {}
            try { muxer.stop() } catch (_: Exception) {}
            try { muxer.release() } catch (_: Exception) {}
        }
    }

    private fun copyExtractorTrack(ext: MediaExtractor, muxer: MediaMuxer, trackIdx: Int) {
        val buf = ByteBuffer.allocate(512 * 1024)
        val info = MediaCodec.BufferInfo()
        while (true) {
            val sz = ext.readSampleData(buf, 0)
            if (sz < 0) break
            info.offset = 0
            info.size = sz
            info.presentationTimeUs = ext.sampleTime
            info.flags = if ((ext.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            muxer.writeSampleData(trackIdx, buf, info)
            ext.advance()
        }
    }

    fun extractAudioFromVideoToWav(videoUriString: String, outWavFile: File): Boolean {
        val tmpPcm = File(context.cacheDir, "ext_pcm_${System.currentTimeMillis()}.pcm")
        return try {
            if (!decodeAudioToMono44100Pcm(videoUriString, tmpPcm)) return false
            val pcmLen = tmpPcm.length()
            FileOutputStream(outWavFile).use { out ->
                out.write(ByteArray(44))
                FileInputStream(tmpPcm).use { inp -> inp.copyTo(out, 16384) }
            }
            com.yt.App.youtube.record.VoiceEnhancerProcessor.writeWavHeader(outWavFile, pcmLen)
            true
        } catch (_: Exception) {
            false
        } finally {
            tmpPcm.delete()
        }
    }

    suspend fun exportMixedAudioWav(
        state: TimelineState,
        outWavFile: File,
        activeContentOnly: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        val durationMs = (if (activeContentOnly) state.activeContentDurationMs else state.totalDurationMs).coerceAtLeast(1000L)
        val tmpM4a = File(context.cacheDir, "wav_mix_${System.currentTimeMillis()}.m4a")
        val tmpPcm = File(context.cacheDir, "wav_pcm_${System.currentTimeMillis()}.pcm")
        try {
            val ok = encodeMixedAudioTrack(state, durationMs, 192_000, tmpM4a)
            if (!ok || !decodeAudioToMono44100Pcm(tmpM4a.absolutePath, tmpPcm)) return@withContext false
            val pcmLen = tmpPcm.length()
            FileOutputStream(outWavFile).use { out ->
                out.write(ByteArray(44))
                FileInputStream(tmpPcm).use { inp -> inp.copyTo(out, 16384) }
            }
            com.yt.App.youtube.record.VoiceEnhancerProcessor.writeWavHeader(outWavFile, pcmLen)
            true
        } catch (_: Exception) {
            false
        } finally {
            tmpM4a.delete()
            tmpPcm.delete()
        }
    }

    fun saveMp4ToGallery(srcMp4: File, displayTitle: String): String? {
        if (!srcMp4.exists()) return null
        val fileName = "${displayTitle.replace(Regex("[^A-Za-z0-9_\\-]"), "_")}_${System.currentTimeMillis()}.mp4"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cv = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/YT")
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(srcMp4).use { inp -> inp.copyTo(out, 32768) }
            }
            uri.toString()
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "YT").apply { mkdirs() }
            val dst = File(dir, fileName)
            srcMp4.copyTo(dst, overwrite = true)
            dst.absolutePath
        }
    }

    fun buildShareVideoIntent(mp4File: File): Intent? {
        if (!mp4File.exists()) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mp4File)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun alignEven(v: Int): Int = if (v % 2 == 0) v else v - 1
}
