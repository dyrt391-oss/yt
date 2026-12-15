package com.yt.App.ui.screens

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yt.App.data.GymExerciseEntity
import com.yt.App.gym.ExerciseVideoTrimmer
import com.yt.App.gym.VideoProbeInfo
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToLong

private val MediaBg: Color @Composable get() = YtTheme.colors.surface
private val MediaSurface: Color @Composable get() = YtTheme.colors.surfaceElevated
private val MediaBorder: Color @Composable get() = YtTheme.colors.border
private val MediaGreen: Color @Composable get() = YtTheme.colors.primary
private val MediaGreenSoft: Color @Composable get() = YtTheme.colors.primaryBright
private val MediaGold: Color @Composable get() = YtTheme.colors.primary
private val MediaText: Color @Composable get() = YtTheme.colors.onSurface
private val MediaMuted: Color @Composable get() = YtTheme.colors.textMuted

private fun fmtSecMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val tenths = ((ms.coerceAtLeast(0L) % 1000L) / 100L).toInt()
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d.%d".format(m, s, tenths)
}

/**
 * Interactive 10-second Video Trimmer modal launched right after picking a video for a specific exercise.
 * Copies SAF Uri safely into app-private cache, extracts live frame previews as the start slider moves,
 * previews the selected window, and performs real MediaExtractor + MediaMuxer trimming to <= 10.0s.
 */
@Composable
fun GymVideoTrimDialog(
    exercise: GymExerciseEntity,
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onSavedClip: (file: File, mimeType: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loadingMessage by remember { mutableStateOf<String?>("Importing & inspecting selected video...") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var stagedFile by remember { mutableStateOf<File?>(null) }
    var probeInfo by remember { mutableStateOf<VideoProbeInfo?>(null) }
    var startMs by remember { mutableStateOf(0L) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    var isTrimming by remember { mutableStateOf(false) }
    var trimProgress by remember { mutableStateOf(0f) }
    val cancelFlag = remember { AtomicBoolean(false) }

    fun cleanupStaged() {
        stagedFile?.let { runCatching { it.delete() } }
        stagedFile = null
    }

    LaunchedEffect(sourceUri, exercise.id) {
        errorMessage = null
        loadingMessage = "Copying video safely into workspace..."
        val imported = SafeMediaImportManager.importVideoSafely(
            context = context,
            uri = sourceUri,
            subDir = "gym_tmp",
            prefix = "src_${exercise.id}"
        )
        imported.onSuccess { file ->
            stagedFile = file
            val probe = ExerciseVideoTrimmer.probeVideo(file)
            if (!probe.hasVideoTrack || probe.durationMs <= 0L) {
                errorMessage = "Selected video has no playable frames or valid duration."
                loadingMessage = null
            } else {
                probeInfo = probe
                startMs = 0L
                loadingMessage = null
            }
        }.onFailure { err ->
            errorMessage = err.message ?: "Failed to import selected video."
            loadingMessage = null
        }
    }

    // Update thumbnail frame whenever startMs changes while not actively playing live preview
    LaunchedEffect(stagedFile, startMs, isPreviewPlaying) {
        val f = stagedFile ?: return@LaunchedEffect
        if (!isPreviewPlaying) {
            delay(80L)
            previewBitmap = ExerciseVideoTrimmer.extractFrameAtMs(f, startMs, maxWidthPx = 720)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelFlag.set(true)
            cleanupStaged()
        }
    }

    val totalDurationMs = probeInfo?.durationMs ?: 0L
    val (windowStartMs, windowEndMs) = ExerciseVideoTrimmer.computeTrimWindowMs(
        totalDurationMs = totalDurationMs,
        requestedStartMs = startMs,
        maxClipMs = ExerciseVideoTrimmer.MAX_CLIP_DURATION_MS
    )
    val maxStartMs = (totalDurationMs - ExerciseVideoTrimmer.MAX_CLIP_DURATION_MS).coerceAtLeast(0L)

    Dialog(
        onDismissRequest = {
            if (!isTrimming) {
                cleanupStaged()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MediaBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, MediaGold.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("TRIM EXERCISE VIDEO (MAX 10s)", color = MediaGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            exercise.name,
                            color = MediaText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isTrimming) {
                        IconButton(onClick = {
                            cleanupStaged()
                            onDismiss()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MediaMuted)
                        }
                    }
                }

                if (loadingMessage != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = MediaGreen, modifier = Modifier.size(28.dp))
                        Text(loadingMessage.orEmpty(), color = MediaText, fontSize = 13.sp)
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = YtTheme.colors.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, YtTheme.colors.error)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(errorMessage.orEmpty(), color = YtTheme.colors.error, fontSize = 13.sp)
                            OutlinedButton(onClick = {
                                cleanupStaged()
                                onDismiss()
                            }) {
                                Text("Close", color = MediaText)
                            }
                        }
                    }
                }

                val readyFile = stagedFile
                val readyProbe = probeInfo
                if (loadingMessage == null && errorMessage == null && readyFile != null && readyProbe != null) {
                    // Video Preview Frame / Live Window Player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isPreviewPlaying) {
                            WindowedPreviewVideoView(
                                file = readyFile,
                                windowStartMs = windowStartMs,
                                windowEndMs = windowEndMs,
                                onStopReached = { isPreviewPlaying = false }
                            )
                        } else {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Trim start frame",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("Generating preview frame...", color = MediaMuted, fontSize = 12.sp)
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                "${fmtSecMs(windowStartMs)} – ${fmtSecMs(windowEndMs)} (${fmtSecMs(windowEndMs - windowStartMs)})",
                                color = MediaGreenSoft,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Source: ${fmtSecMs(readyProbe.durationMs)} · ${readyProbe.width}×${readyProbe.height}",
                            color = MediaMuted,
                            fontSize = 12.sp
                        )
                        OutlinedButton(
                            enabled = !isTrimming,
                            onClick = { isPreviewPlaying = !isPreviewPlaying }
                        ) {
                            Icon(
                                if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = MediaGreenSoft,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPreviewPlaying) "Stop Preview" else "Preview 10s", color = MediaGreenSoft, fontSize = 12.sp)
                        }
                    }

                    if (totalDurationMs > ExerciseVideoTrimmer.MAX_CLIP_DURATION_MS) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Select 10-Second Start Point (${fmtSecMs(windowStartMs)} → ${fmtSecMs(windowEndMs)})",
                                color = MediaGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Slider(
                                value = windowStartMs.toFloat(),
                                onValueChange = { raw ->
                                    isPreviewPlaying = false
                                    startMs = raw.roundToLong().coerceIn(0L, maxStartMs)
                                },
                                enabled = !isTrimming,
                                valueRange = 0f..maxStartMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MediaGreenSoft,
                                    activeTrackColor = MediaGreen
                                )
                            )
                        }
                    } else {
                        Text(
                            "Video is already ≤ 10 seconds (${fmtSecMs(totalDurationMs)}) and fits within the exercise limit.",
                            color = MediaGreenSoft,
                            fontSize = 12.sp
                        )
                    }

                    if (isTrimming) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { trimProgress.coerceIn(0f, 1f) },
                                color = MediaGreen,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "Trimming & saving 10s MP4 clip (${(trimProgress * 100).toInt()}%)...",
                                color = MediaText,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isTrimming) {
                                    cancelFlag.set(true)
                                } else {
                                    cleanupStaged()
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isTrimming) "Cancel Trim" else "Cancel", color = MediaMuted)
                        }
                        Button(
                            enabled = !isTrimming,
                            onClick = {
                                isPreviewPlaying = false
                                isTrimming = true
                                cancelFlag.set(false)
                                trimProgress = 0f
                                scope.launch {
                                    val result = ExerciseVideoTrimmer.trimVideoTo10Seconds(
                                        context = context,
                                        sourceFile = readyFile,
                                        requestedStartMs = windowStartMs,
                                        exerciseId = exercise.id,
                                        isCancelled = { cancelFlag.get() },
                                        onProgress = { p -> trimProgress = p }
                                    )
                                    isTrimming = false
                                    result.onSuccess { outFile ->
                                        cleanupStaged()
                                        onSavedClip(outFile, "video/mp4")
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Failed to trim video."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MediaGreen,
                                contentColor = YtTheme.colors.onPrimary
                            ),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("TRIM 10s & SAVE", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowedPreviewVideoView(
    file: File,
    windowStartMs: Long,
    windowEndMs: Long,
    onStopReached: () -> Unit
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(videoViewRef, windowStartMs, windowEndMs) {
        val vv = videoViewRef ?: return@LaunchedEffect
        while (true) {
            delay(180L)
            val pos = runCatching { vv.currentPosition.toLong() }.getOrDefault(0L)
            if (pos >= windowEndMs) {
                runCatching {
                    vv.seekTo(windowStartMs.toInt())
                    vv.start()
                }
            }
        }
    }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                videoViewRef = this
                setVideoPath(file.absolutePath)
                setOnPreparedListener { mp ->
                    mp.isLooping = true
                    seekTo(windowStartMs.toInt())
                    start()
                }
                setOnErrorListener { _, _, _ ->
                    onStopReached()
                    true
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Reliable per-exercise video/image player strictly keyed to [exerciseId] and [mediaUri].
 * Releases Android VideoView/MediaPlayer cleanly on dispose to remain safe on 3GB RAM devices.
 */
@Composable
fun ExerciseVideoPlayerBox(
    exerciseId: Long,
    mediaUri: String?,
    mediaType: String?,
    autoPlay: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val rawUri = mediaUri?.trim().orEmpty()
    if (rawUri.isEmpty()) return

    val context = LocalContext.current
    val isImage = mediaType?.lowercase()?.startsWith("image") == true ||
        rawUri.lowercase().endsWith(".jpg") ||
        rawUri.lowercase().endsWith(".jpeg") ||
        rawUri.lowercase().endsWith(".png") ||
        rawUri.lowercase().endsWith(".webp")

    key(exerciseId, rawUri) {
        if (isImage) {
            var bmp by remember { mutableStateOf<Bitmap?>(null) }
            var showFullImage by remember { mutableStateOf(false) }
            LaunchedEffect(rawUri) {
                bmp = SafeMediaImportManager.decodeBitmapSafely(context, rawUri, maxDimPx = if (compact) 480 else 960).getOrNull()
            }
            val loaded = bmp
            if (loaded != null) {
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .height(if (compact) 130.dp else 210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .clickable { showFullImage = true },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = "Exercise form image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (showFullImage) {
                GlobalFullScreenImageDialog(
                    title = "Exercise Form Image",
                    filePath = rawUri,
                    onDismiss = { showFullImage = false }
                )
            }
        } else {
            var isPlaying by remember { mutableStateOf(autoPlay) }
            var isMuted by remember { mutableStateOf(true) }
            var hasError by remember { mutableStateOf(false) }
            var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
            var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
            var showFullscreen by remember { mutableStateOf(false) }

            val fileMissing = remember(rawUri) {
                rawUri.startsWith("/") && !File(rawUri).exists()
            }

            if (fileMissing || hasError) {
                Surface(
                    color = YtTheme.colors.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, YtTheme.colors.error.copy(alpha = 0.5f)),
                    modifier = modifier.fillMaxWidth()
                ) {
                    Text(
                        "Exercise video clip unavailable on device storage — tap Replace Video to re-import.",
                        color = YtTheme.colors.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                LaunchedEffect(isMuted, mediaPlayerRef) {
                    val vol = if (isMuted) 0f else 1f
                    runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                }

                LaunchedEffect(isPlaying, videoViewRef) {
                    val vv = videoViewRef ?: return@LaunchedEffect
                    runCatching {
                        if (isPlaying && !vv.isPlaying) vv.start()
                        else if (!isPlaying && vv.isPlaying) vv.pause()
                    }
                }

                DisposableEffect(exerciseId, rawUri) {
                    onDispose {
                        runCatching { videoViewRef?.stopPlayback() }
                        mediaPlayerRef = null
                        videoViewRef = null
                    }
                }

                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MediaGold.copy(alpha = 0.45f)),
                    modifier = modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (compact) 130.dp else 205.dp)
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        videoViewRef = this
                                        val resolvedUri = SafeMediaImportManager.toReadableUri(rawUri)
                                        setVideoURI(resolvedUri)
                                        setOnPreparedListener { mp ->
                                            mediaPlayerRef = mp
                                            mp.isLooping = true
                                            val vol = if (isMuted) 0f else 1f
                                            mp.setVolume(vol, vol)
                                            if (isPlaying) {
                                                start()
                                            } else {
                                                seekTo(1)
                                            }
                                        }
                                        setOnErrorListener { _, _, _ ->
                                            hasError = true
                                            true
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    "10s Form Clip",
                                    color = MediaGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MediaSurface)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = MediaGreenSoft
                                )
                            }
                            IconButton(
                                onClick = {
                                    runCatching {
                                        videoViewRef?.seekTo(0)
                                        videoViewRef?.start()
                                        isPlaying = true
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = "Replay", tint = MediaText)
                            }
                            IconButton(
                                onClick = { isMuted = !isMuted },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = if (isMuted) MediaMuted else MediaGold
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    isPlaying = false
                                    showFullscreen = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Expand", color = MediaGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (showFullscreen) {
                    Dialog(
                        onDismissRequest = { showFullscreen = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Exercise Video Preview (10s Loop)", color = MediaGold, fontWeight = FontWeight.Bold)
                                    Button(onClick = { showFullscreen = false }) { Text("Close") }
                                }
                                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                    ExerciseVideoPlayerBox(
                                        exerciseId = exerciseId + 900_000L,
                                        mediaUri = rawUri,
                                        mediaType = mediaType,
                                        autoPlay = true,
                                        compact = false,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Edit / Add Exercise dialog supporting sets, reps, weight, timed countdown, rest timer,
 * instructions, AND per-exercise 10s Video import / replace / remove.
 */
@Composable
fun GymExerciseEditorDialog(
    initialExercise: GymExerciseEntity,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (GymExerciseEntity) -> Unit,
    onRequestPickVideo: (GymExerciseEntity) -> Unit,
    onRemoveVideo: (GymExerciseEntity) -> Unit
) {
    var name by remember(initialExercise.id) { mutableStateOf(initialExercise.name) }
    var setsText by remember(initialExercise.id) { mutableStateOf(initialExercise.setsCount.coerceAtLeast(1).toString()) }
    var repsText by remember(initialExercise.id) { mutableStateOf(initialExercise.repsTarget) }
    var weightText by remember(initialExercise.id) { mutableStateOf(initialExercise.weightTarget) }
    var isTimed by remember(initialExercise.id) { mutableStateOf(initialExercise.isTimed) }
    var countdownText by remember(initialExercise.id) { mutableStateOf(initialExercise.countdownTarget.coerceAtLeast(0).toString()) }
    var restText by remember(initialExercise.id) { mutableStateOf(initialExercise.restSeconds.coerceAtLeast(5).toString()) }
    var instructionsText by remember(initialExercise.id) { mutableStateOf(initialExercise.instructions) }
    var nameError by remember { mutableStateOf<String?>(null) }

    fun buildEdited(): GymExerciseEntity {
        return initialExercise.copy(
            name = name.trim().ifBlank { initialExercise.name },
            setsCount = (setsText.toIntOrNull() ?: initialExercise.setsCount).coerceIn(1, 20),
            repsTarget = repsText.trim(),
            weightTarget = weightText.trim(),
            isTimed = isTimed,
            countdownTarget = if (isTimed) (countdownText.toIntOrNull() ?: 45).coerceIn(5, 3600) else (countdownText.toIntOrNull() ?: 0).coerceAtLeast(0),
            restSeconds = (restText.toIntOrNull() ?: initialExercise.restSeconds).coerceIn(5, 600),
            instructions = instructionsText.trim()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isNew) "Add Exercise" else "Edit Exercise #${initialExercise.number}",
                color = MediaText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text("Exercise Name") },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit) },
                        label = { Text("Sets") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it },
                        label = { Text("Reps Target") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = restText,
                        onValueChange = { restText = it.filter(Char::isDigit) },
                        label = { Text("Rest (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Timed Countdown Exercise", color = MediaText, fontSize = 13.sp)
                    Switch(checked = isTimed, onCheckedChange = { isTimed = it })
                }
                if (isTimed) {
                    OutlinedTextField(
                        value = countdownText,
                        onValueChange = { countdownText = it.filter(Char::isDigit) },
                        label = { Text("Duration (Seconds)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = instructionsText,
                    onValueChange = { instructionsText = it },
                    label = { Text("Form Instructions / Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MediaBorder)
                Text("Exercise Reference Video (Max 10s)", color = MediaGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                if (!initialExercise.mediaUri.isNullOrBlank()) {
                    ExerciseVideoPlayerBox(
                        exerciseId = initialExercise.id,
                        mediaUri = initialExercise.mediaUri,
                        mediaType = initialExercise.mediaType,
                        autoPlay = false,
                        compact = true
                    )
                }

                if (isNew) {
                    Text(
                        "Save this exercise first, then import & trim its 10-second reference video.",
                        color = MediaMuted,
                        fontSize = 11.sp
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRequestPickVideo(buildEdited()) },
                            colors = ButtonDefaults.buttonColors(containerColor = MediaGreen, contentColor = YtTheme.colors.onPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (initialExercise.mediaUri.isNullOrBlank()) "Import 10s Video" else "Replace Video", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (!initialExercise.mediaUri.isNullOrBlank()) {
                            OutlinedButton(onClick = { onRemoveVideo(buildEdited()) }) {
                                Text("Remove", color = YtTheme.colors.error, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = "Exercise name is required."
                        return@Button
                    }
                    onSave(buildEdited())
                },
                colors = ButtonDefaults.buttonColors(containerColor = MediaGreen, contentColor = YtTheme.colors.onPrimary)
            ) {
                Text("Save Exercise", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
