package com.yt.App.youtube.record

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.abs

enum class StudioRecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    STOPPED,
    PLAYING,
    PLAYBACK_PAUSED
}

data class StudioAudioState(
    val status: StudioRecordingStatus = StudioRecordingStatus.IDLE,
    val rawFilePath: String = "",
    val enhancedFilePath: String = "",
    val durationMs: Long = 0L,
    val playbackPositionMs: Long = 0L,
    val liveLevel: Float = 0f,
    val liveWaveform: List<Float> = emptyList(),
    val playingEnhanced: Boolean = true,
    val errorMessage: String? = null
)

/**
 * Single-file seamless Pause/Resume microphone recorder (AudioRecord -> 16-bit WAV),
 * Original-vs-Enhanced AudioTrack player, and MediaCodec+MediaMuxer AAC/M4A exporter.
 */
class StudioAudioEngine(private val context: Context) {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _state = MutableStateFlow(StudioAudioState())
    val state: StateFlow<StudioAudioState> = _state.asStateFlow()

    @Volatile private var recordingActive = false
    @Volatile private var recordingPaused = false
    @Volatile private var playbackActive = false
    @Volatile private var playbackPaused = false

    private var recordJob: Job? = null
    private var playJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var currentPcmBytesWritten: Long = 0L
    private var currentFile: File? = null
    private var audioFocusRequest: Any? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.status == StudioRecordingStatus.RECORDING) {
                    pauseRecording()
                } else if (_state.value.status == StudioRecordingStatus.PLAYING) {
                    pausePlayback()
                }
            }
        }
    }

    fun getRecordingsDir(): File = File(context.filesDir, "yt_studio_audio").apply { mkdirs() }

    fun loadExistingProjectAudio(rawPath: String, enhancedPath: String, durationMs: Long) {
        stopAll()
        val rawFile = rawPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
        val enhFile = enhancedPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
        val peaks = (enhFile ?: rawFile)?.let { VoiceEnhancerProcessor.extractWaveformPeaks(it, 60) } ?: emptyList()
        val calcDuration = if (rawFile != null && rawFile.length() > VoiceEnhancerProcessor.WAV_HEADER_SIZE) {
            bytesToMs(rawFile.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE)
        } else durationMs
        currentFile = rawFile
        currentPcmBytesWritten = rawFile?.let { (it.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE).coerceAtLeast(0L) } ?: 0L
        _state.value = StudioAudioState(
            status = if (rawFile != null) StudioRecordingStatus.STOPPED else StudioRecordingStatus.IDLE,
            rawFilePath = rawFile?.absolutePath ?: "",
            enhancedFilePath = enhFile?.absolutePath ?: "",
            durationMs = calcDuration,
            liveWaveform = peaks,
            playingEnhanced = enhFile != null
        )
    }

    @SuppressLint("MissingPermission")
    fun startRecording(projectId: Long, onPausedByInterruption: () -> Unit = {}) {
        stopPlayback()
        requestAudioFocus()
        val file = File(getRecordingsDir(), "rec_${projectId}_${System.currentTimeMillis()}.wav")
        try {
            FileOutputStream(file).use { it.write(ByteArray(VoiceEnhancerProcessor.WAV_HEADER_SIZE)) }
        } catch (e: Exception) {
            _state.value = _state.value.copy(errorMessage = "Storage error: ${e.message}")
            return
        }
        currentFile = file
        currentPcmBytesWritten = 0L
        recordingActive = true
        recordingPaused = false

        _state.value = StudioAudioState(
            status = StudioRecordingStatus.RECORDING,
            rawFilePath = file.absolutePath,
            enhancedFilePath = "",
            durationMs = 0L,
            liveWaveform = emptyList(),
            playingEnhanced = false,
            errorMessage = null
        )

        recordJob?.cancel()
        recordJob = engineScope.launch {
            runRecordLoop(file, onPausedByInterruption)
        }
    }

    fun pauseRecording() {
        if (!recordingActive || recordingPaused) return
        recordingPaused = true
        _state.value = _state.value.copy(status = StudioRecordingStatus.PAUSED, liveLevel = 0f)
    }

    fun resumeRecording() {
        if (!recordingActive || !recordingPaused) return
        requestAudioFocus()
        recordingPaused = false
        _state.value = _state.value.copy(status = StudioRecordingStatus.RECORDING)
    }

    fun stopRecording(): String {
        if (!recordingActive) return _state.value.rawFilePath
        recordingActive = false
        recordingPaused = false
        try {
            audioRecord?.stop()
        } catch (_: Exception) {}
        try {
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null

        val f = currentFile
        if (f != null && f.exists()) {
            val dataLen = (f.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE).coerceAtLeast(0L)
            VoiceEnhancerProcessor.writeWavHeader(f, dataLen)
            val durationMs = bytesToMs(dataLen)
            val peaks = VoiceEnhancerProcessor.extractWaveformPeaks(f, 64)
            _state.value = _state.value.copy(
                status = StudioRecordingStatus.STOPPED,
                rawFilePath = f.absolutePath,
                durationMs = durationMs,
                liveLevel = 0f,
                liveWaveform = peaks
            )
            abandonAudioFocus()
            return f.absolutePath
        }
        abandonAudioFocus()
        _state.value = _state.value.copy(status = StudioRecordingStatus.STOPPED, liveLevel = 0f)
        return _state.value.rawFilePath
    }

    @SuppressLint("MissingPermission")
    private suspend fun runRecordLoop(file: File, onPausedByInterruption: () -> Unit) {
        val sampleRate = VoiceEnhancerProcessor.SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                ?: AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
        } catch (e: Exception) {
            recordingActive = false
            _state.value = _state.value.copy(
                status = StudioRecordingStatus.IDLE,
                errorMessage = "Microphone unavailable: ${e.message}"
            )
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recordingActive = false
            _state.value = _state.value.copy(
                status = StudioRecordingStatus.IDLE,
                errorMessage = "Microphone initialization failed."
            )
            return
        }

        audioRecord = recorder
        val readBuf = ByteArray(minBuf)
        val liveBars = ArrayList<Float>(_state.value.liveWaveform)

        try {
            recorder.startRecording()
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(file.length())
                var isRecState = true
                while (recordingActive && engineScope.isActive) {
                    if (recordingPaused) {
                        if (isRecState) {
                            try { recorder.stop() } catch (_: Exception) {}
                            isRecState = false
                            // Keep header valid while paused
                            val lenNow = (file.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE).coerceAtLeast(0L)
                            VoiceEnhancerProcessor.writeWavHeader(file, lenNow)
                            raf.seek(file.length())
                            onPausedByInterruption()
                        }
                        kotlinx.coroutines.delay(50L)
                        continue
                    }
                    if (!isRecState) {
                        try {
                            recorder.startRecording()
                            isRecState = true
                        } catch (_: Exception) {
                            kotlinx.coroutines.delay(60L)
                            continue
                        }
                    }

                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        raf.write(readBuf, 0, read)
                        currentPcmBytesWritten += read
                        var maxAmp = 0
                        var i = 0
                        while (i + 1 < read) {
                            val lo = readBuf[i].toInt() and 0xFF
                            val hi = readBuf[i + 1].toInt()
                            val sample = abs(((hi shl 8) or lo).toShort().toInt())
                            if (sample > maxAmp) maxAmp = sample
                            i += 2
                        }
                        val normAmp = (maxAmp / 32768f).coerceIn(0f, 1f)
                        liveBars.add(normAmp)
                        if (liveBars.size > 72) liveBars.removeAt(0)
                        _state.value = _state.value.copy(
                            durationMs = bytesToMs(currentPcmBytesWritten),
                            liveLevel = normAmp,
                            liveWaveform = liveBars.toList()
                        )
                    }
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(errorMessage = "Recording error: ${e.message}")
        } finally {
            try { recorder.stop() } catch (_: Exception) {}
            try { recorder.release() } catch (_: Exception) {}
            audioRecord = null
            if (file.exists()) {
                val lenNow = (file.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE).coerceAtLeast(0L)
                VoiceEnhancerProcessor.writeWavHeader(file, lenNow)
            }
        }
    }

    fun startOrTogglePlayback(useEnhanced: Boolean = _state.value.playingEnhanced, startFromMs: Long = 0L) {
        if (recordingActive) return
        if (playbackActive) {
            if (playbackPaused) {
                resumePlayback()
            } else {
                pausePlayback()
            }
            return
        }
        val path = choosePlayablePath(useEnhanced) ?: return
        val file = File(path)
        if (!file.exists() || file.length() <= VoiceEnhancerProcessor.WAV_HEADER_SIZE) return

        requestAudioFocus()
        playbackActive = true
        playbackPaused = false
        val totalMs = bytesToMs(file.length() - VoiceEnhancerProcessor.WAV_HEADER_SIZE)
        _state.value = _state.value.copy(
            status = StudioRecordingStatus.PLAYING,
            playingEnhanced = useEnhanced && _state.value.enhancedFilePath.isNotBlank(),
            durationMs = totalMs,
            playbackPositionMs = startFromMs.coerceIn(0L, totalMs)
        )

        playJob?.cancel()
        playJob = engineScope.launch {
            runPlayLoop(file, startFromMs)
        }
    }

    fun switchPlaybackSource(useEnhanced: Boolean) {
        val pos = _state.value.playbackPositionMs
        val wasPlaying = playbackActive && !playbackPaused
        stopPlayback()
        _state.value = _state.value.copy(playingEnhanced = useEnhanced)
        if (wasPlaying) {
            startOrTogglePlayback(useEnhanced = useEnhanced, startFromMs = pos)
        }
    }

    fun pausePlayback() {
        if (!playbackActive) return
        playbackPaused = true
        try { audioTrack?.pause() } catch (_: Exception) {}
        _state.value = _state.value.copy(status = StudioRecordingStatus.PLAYBACK_PAUSED)
    }

    fun resumePlayback() {
        if (!playbackActive) return
        playbackPaused = false
        try { audioTrack?.play() } catch (_: Exception) {}
        _state.value = _state.value.copy(status = StudioRecordingStatus.PLAYING)
    }

    fun stopPlayback() {
        playbackActive = false
        playbackPaused = false
        playJob?.cancel()
        playJob = null
        try { audioTrack?.stop() } catch (_: Exception) {}
        try { audioTrack?.release() } catch (_: Exception) {}
        audioTrack = null
        abandonAudioFocus()
        if (!recordingActive && _state.value.rawFilePath.isNotBlank()) {
            _state.value = _state.value.copy(
                status = StudioRecordingStatus.STOPPED,
                playbackPositionMs = 0L
            )
        }
    }

    fun stopAll() {
        if (recordingActive) stopRecording()
        if (playbackActive) stopPlayback()
    }

    private suspend fun runPlayLoop(file: File, startFromMs: Long) {
        val sampleRate = VoiceEnhancerProcessor.SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        val skipPcmBytes = msToBytes(startFromMs) and -2L // align 2 bytes
        var playedBytes = skipPcmBytes
        val buf = ByteArray(4096)

        try {
            track.play()
            BufferedInputStream(FileInputStream(file), 16384).use { input ->
                input.skip(VoiceEnhancerProcessor.WAV_HEADER_SIZE.toLong() + skipPcmBytes)
                while (playbackActive && engineScope.isActive) {
                    if (playbackPaused) {
                        kotlinx.coroutines.delay(40L)
                        continue
                    }
                    val read = input.read(buf)
                    if (read <= 0) break
                    val written = track.write(buf, 0, read)
                    if (written > 0) {
                        playedBytes += written
                        _state.value = _state.value.copy(playbackPositionMs = bytesToMs(playedBytes))
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            playbackActive = false
            playbackPaused = false
            try { track.stop() } catch (_: Exception) {}
            try { track.release() } catch (_: Exception) {}
            audioTrack = null
            abandonAudioFocus()
            _state.value = _state.value.copy(
                status = StudioRecordingStatus.STOPPED,
                playbackPositionMs = 0L
            )
        }
    }

    suspend fun applyVoiceEnhancement(
        settings: VoiceEnhancementSettings,
        onProgress: (Float) -> Unit = {}
    ): String? = withContext(Dispatchers.IO) {
        val rawPath = _state.value.rawFilePath
        if (rawPath.isBlank()) return@withContext null
        val rawFile = File(rawPath)
        if (!rawFile.exists()) return@withContext null

        val outFile = File(getRecordingsDir(), "${rawFile.nameWithoutExtension}_studio.wav")
        val ok = VoiceEnhancerProcessor.processWavFile(rawFile, outFile, settings, onProgress)
        if (ok) {
            val peaks = VoiceEnhancerProcessor.extractWaveformPeaks(outFile, 64)
            _state.value = _state.value.copy(
                enhancedFilePath = outFile.absolutePath,
                playingEnhanced = true,
                liveWaveform = peaks
            )
            outFile.absolutePath
        } else null
    }

    suspend fun exportWavToUri(destUri: Uri, useEnhanced: Boolean): Boolean = withContext(Dispatchers.IO) {
        val srcPath = choosePlayablePath(useEnhanced) ?: return@withContext false
        val srcFile = File(srcPath)
        if (!srcFile.exists()) return@withContext false
        try {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(srcFile).use { input ->
                    input.copyTo(out, 16384)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun exportM4aToUri(destUri: Uri, useEnhanced: Boolean): Boolean = withContext(Dispatchers.IO) {
        val tempM4a = File(context.cacheDir, "export_${System.currentTimeMillis()}.m4a")
        return@withContext try {
            val ok = encodeWavToM4aFile(useEnhanced, tempM4a)
            if (!ok) return@withContext false
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(tempM4a).use { input -> input.copyTo(out, 16384) }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            tempM4a.delete()
        }
    }

    suspend fun encodeWavToM4aFile(useEnhanced: Boolean, outFile: File): Boolean = withContext(Dispatchers.IO) {
        val srcPath = choosePlayablePath(useEnhanced) ?: return@withContext false
        val srcFile = File(srcPath)
        if (!srcFile.exists() || srcFile.length() <= VoiceEnhancerProcessor.WAV_HEADER_SIZE) return@withContext false

        val sampleRate = VoiceEnhancerProcessor.SAMPLE_RATE
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var totalSamplesFed = 0L
            var emptyTries = 0
            val chunkBuf = ByteArray(4096)

            FileInputStream(srcFile).use { input ->
                input.skip(VoiceEnhancerProcessor.WAV_HEADER_SIZE.toLong())
                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            val read = input.read(chunkBuf, 0, minOf(chunkBuf.size, inBuf.remaining()))
                            val ptsUs = (totalSamplesFed * 1_000_000L) / sampleRate
                            if (read <= 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                inBuf.put(chunkBuf, 0, read)
                                codec.queueInputBuffer(inIdx, 0, read, ptsUs, 0)
                                totalSamplesFed += (read / 2L)
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (inputDone && ++emptyTries > 400) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            emptyTries = 0
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            emptyTries = 0
                            val outBuf = codec.getOutputBuffer(outIdx)!!
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size > 0 && muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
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

    suspend fun shareRecording(useEnhanced: Boolean, asM4a: Boolean): Intent? = withContext(Dispatchers.IO) {
        val shareDir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
        val fileToShare: File
        val mime: String
        if (asM4a) {
            fileToShare = File(shareDir, "YT_Narration_${System.currentTimeMillis()}.m4a")
            if (!encodeWavToM4aFile(useEnhanced, fileToShare)) return@withContext null
            mime = "audio/mp4"
        } else {
            val src = choosePlayablePath(useEnhanced)?.let { File(it) } ?: return@withContext null
            if (!src.exists()) return@withContext null
            fileToShare = File(shareDir, "YT_Narration_${System.currentTimeMillis()}.wav")
            src.copyTo(fileToShare, overwrite = true)
            mime = "audio/wav"
        }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fileToShare)
        Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun choosePlayablePath(useEnhanced: Boolean): String? {
        val s = _state.value
        return if (useEnhanced && s.enhancedFilePath.isNotBlank() && File(s.enhancedFilePath).exists()) {
            s.enhancedFilePath
        } else {
            s.rawFilePath.takeIf { it.isNotBlank() && File(it).exists() }
        }
    }

    private fun bytesToMs(bytes: Long): Long {
        val bytesPerSec = VoiceEnhancerProcessor.SAMPLE_RATE * 2L
        return (bytes * 1000L) / bytesPerSec
    }

    private fun msToBytes(ms: Long): Long {
        val bytesPerSec = VoiceEnhancerProcessor.SAMPLE_RATE * 2L
        return (ms * bytesPerSec) / 1000L
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            requestAudioFocusApi26(am)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun requestAudioFocusApi26(am: AudioManager) {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioFocusRequest = req
        am.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            abandonAudioFocusApi26(am)
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusListener)
        }
        audioFocusRequest = null
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun abandonAudioFocusApi26(am: AudioManager) {
        (audioFocusRequest as? AudioFocusRequest)?.let { am.abandonAudioFocusRequest(it) }
    }

    fun release() {
        stopAll()
        engineScope.cancel()
    }
}
