package com.yt.App.youtube.record

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import android.view.TextureView
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream

enum class CameraRecStatus {
    IDLE,
    RECORDING,
    PAUSED,
    STOPPED
}

data class CameraRecorderState(
    val status: CameraRecStatus = CameraRecStatus.IDLE,
    val useFrontCamera: Boolean = true,
    val videoFilePath: String = "",
    val elapsedMs: Long = 0L,
    val cameraReady: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Pure Android SDK Camera2 + MediaRecorder MP4 Video Recorder paired with Studio Teleprompter.
 * Records strictly the camera hardware + microphone audio (teleprompter UI overlays are never recorded).
 */
class CameraVideoRecorder(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val _state = MutableStateFlow(CameraRecorderState())
    val state: StateFlow<CameraRecorderState> = _state.asStateFlow()

    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var mediaRecorder: MediaRecorder? = null
    private var attachedTextureView: TextureView? = null
    private var previewSurface: Surface? = null
    private var activeVideoFile: File? = null
    private var recordStartEpochMs: Long = 0L
    private var accumulatedRecordMs: Long = 0L
    private var activeSensorOrientation: Int = 270

    fun getVideosDir(): File = File(context.filesDir, "yt_studio_video").apply { mkdirs() }

    fun attachTextureView(textureView: TextureView) {
        if (attachedTextureView === textureView) {
            if (textureView.isAvailable && cameraDevice == null) {
                openCamera(textureView)
            }
            return
        }
        attachedTextureView = textureView
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                openCamera(textureView)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
        }
        if (textureView.isAvailable) {
            openCamera(textureView)
        }
    }

    fun switchLens() {
        val wasRecording = _state.value.status == CameraRecStatus.RECORDING || _state.value.status == CameraRecStatus.PAUSED
        if (wasRecording) {
            _state.value = _state.value.copy(errorMessage = "Stop current video recording before switching camera.")
            return
        }
        _state.value = _state.value.copy(useFrontCamera = !_state.value.useFrontCamera, errorMessage = null)
        attachedTextureView?.let { tv ->
            closeCamera()
            if (tv.isAvailable) openCamera(tv)
        }
    }

    fun currentRecordedElapsedMs(): Long {
        return when (_state.value.status) {
            CameraRecStatus.RECORDING -> accumulatedRecordMs + (System.currentTimeMillis() - recordStartEpochMs).coerceAtLeast(0L)
            else -> accumulatedRecordMs
        }
    }

    @SuppressLint("MissingPermission")
    fun openCamera(textureView: TextureView) {
        val mgr = cameraManager ?: return
        ensureBgThread()
        val desiredFacing = if (_state.value.useFrontCamera) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        try {
            val camId = mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
            } ?: mgr.cameraIdList.firstOrNull() ?: run {
                _state.value = _state.value.copy(cameraReady = false, errorMessage = "No camera found.")
                return
            }
            val chars = mgr.getCameraCharacteristics(camId)
            activeSensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            mgr.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    _state.value = _state.value.copy(cameraReady = true, errorMessage = null)
                    startPreviewSession(textureView)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                    _state.value = _state.value.copy(cameraReady = false)
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    _state.value = _state.value.copy(cameraReady = false, errorMessage = "Camera error ($error).")
                }
            }, bgHandler)
        } catch (e: Exception) {
            _state.value = _state.value.copy(cameraReady = false, errorMessage = "Camera open failed: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun startPreviewSession(textureView: TextureView) {
        val dev = cameraDevice ?: return
        val st = textureView.surfaceTexture ?: return
        st.setDefaultBufferSize(1280, 720)
        previewSurface?.release()
        val pSurface = Surface(st)
        previewSurface = pSurface
        try {
            captureSession?.close()
            dev.createCaptureSession(
                listOf(pSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        try {
                            val req = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(pSurface)
                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                            }
                            session.setRepeatingRequest(req.build(), null, bgHandler)
                        } catch (_: Exception) {}
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {}
                },
                bgHandler
            )
        } catch (_: Exception) {}
    }

    @Suppress("DEPRECATION")
    fun startRecording(projectId: Long, onStarted: () -> Unit = {}, onError: (String) -> Unit = {}): Boolean {
        val dev = cameraDevice
        val tv = attachedTextureView
        if (dev == null || tv == null || !tv.isAvailable) {
            val msg = "Camera preview not ready."
            _state.value = _state.value.copy(errorMessage = msg)
            onError(msg)
            return false
        }
        return try {
            closeSessionAndRecorderOnly()
            val outFile = File(getVideosDir(), "yt_cam_${projectId}_${System.currentTimeMillis()}.mp4")
            activeVideoFile = outFile
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setOutputFile(outFile.absolutePath)
            mr.setVideoEncodingBitRate(4_500_000)
            mr.setVideoFrameRate(30)
            mr.setVideoSize(1280, 720)
            mr.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44100)
            mr.setOrientationHint(activeSensorOrientation)
            mr.prepare()
            mediaRecorder = mr

            val st = tv.surfaceTexture!!
            st.setDefaultBufferSize(1280, 720)
            previewSurface?.release()
            val pSurface = Surface(st)
            previewSurface = pSurface
            val recSurface = mr.surface

            dev.createCaptureSession(
                listOf(pSurface, recSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        try {
                            val req = dev.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                                addTarget(pSurface)
                                addTarget(recSurface)
                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                            }
                            session.setRepeatingRequest(req.build(), null, bgHandler)
                            mr.start()
                            accumulatedRecordMs = 0L
                            recordStartEpochMs = System.currentTimeMillis()
                            _state.value = _state.value.copy(
                                status = CameraRecStatus.RECORDING,
                                videoFilePath = outFile.absolutePath,
                                elapsedMs = 0L,
                                errorMessage = null
                            )
                            onStarted()
                        } catch (e: Exception) {
                            val m = "Video start failed: ${e.message}"
                            _state.value = _state.value.copy(errorMessage = m)
                            onError(m)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        val m = "Camera recording configuration failed."
                        _state.value = _state.value.copy(errorMessage = m)
                        onError(m)
                    }
                },
                bgHandler
            )
            true
        } catch (e: Exception) {
            val m = "Recorder init error: ${e.message}"
            _state.value = _state.value.copy(errorMessage = m)
            onError(m)
            false
        }
    }

    fun pauseRecording() {
        if (_state.value.status != CameraRecStatus.RECORDING) return
        try {
            mediaRecorder?.pause()
            accumulatedRecordMs += (System.currentTimeMillis() - recordStartEpochMs).coerceAtLeast(0L)
            _state.value = _state.value.copy(status = CameraRecStatus.PAUSED, elapsedMs = accumulatedRecordMs)
        } catch (_: Exception) {}
    }

    fun resumeRecording() {
        if (_state.value.status != CameraRecStatus.PAUSED) return
        try {
            mediaRecorder?.resume()
            recordStartEpochMs = System.currentTimeMillis()
            _state.value = _state.value.copy(status = CameraRecStatus.RECORDING)
        } catch (_: Exception) {}
    }

    fun stopRecording(): String {
        val total = currentRecordedElapsedMs()
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {}
        closeSessionAndRecorderOnly()
        val path = activeVideoFile?.takeIf { it.exists() && it.length() > 0L }?.absolutePath ?: ""
        _state.value = _state.value.copy(
            status = if (path.isNotBlank()) CameraRecStatus.STOPPED else CameraRecStatus.IDLE,
            videoFilePath = path,
            elapsedMs = total
        )
        attachedTextureView?.let { tv ->
            if (tv.isAvailable && cameraDevice != null) startPreviewSession(tv)
        }
        return path
    }

    fun saveVideoToGallery(videoPath: String, displayTitle: String): String? {
        val src = File(videoPath)
        if (!src.exists()) return null
        val fileName = "${displayTitle.replace(Regex("[^A-Za-z0-9_\\-]"), "_")}_Cam_${System.currentTimeMillis()}.mp4"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cv = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/YT")
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(src).use { inp -> inp.copyTo(out, 32768) }
            }
            uri.toString()
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "YT").apply { mkdirs() }
            val dst = File(dir, fileName)
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        }
    }

    fun buildShareVideoIntent(videoPath: String): Intent? {
        val f = File(videoPath)
        if (!f.exists()) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun closeSessionAndRecorderOnly() {
        try { captureSession?.close() } catch (_: Exception) {}
        captureSession = null
        try { mediaRecorder?.reset() } catch (_: Exception) {}
        try { mediaRecorder?.release() } catch (_: Exception) {}
        mediaRecorder = null
    }

    fun closeCamera() {
        if (_state.value.status == CameraRecStatus.RECORDING || _state.value.status == CameraRecStatus.PAUSED) {
            try { mediaRecorder?.stop() } catch (_: Exception) {}
        }
        closeSessionAndRecorderOnly()
        try { previewSurface?.release() } catch (_: Exception) {}
        previewSurface = null
        try { cameraDevice?.close() } catch (_: Exception) {}
        cameraDevice = null
        _state.value = _state.value.copy(cameraReady = false)
    }

    fun release() {
        closeCamera()
        try { bgThread?.quitSafely() } catch (_: Exception) {}
        bgThread = null
        bgHandler = null
    }

    private fun ensureBgThread() {
        if (bgThread == null) {
            bgThread = HandlerThread("YtCameraBg").apply { start() }
            bgHandler = Handler(bgThread!!.looper)
        }
    }
}
