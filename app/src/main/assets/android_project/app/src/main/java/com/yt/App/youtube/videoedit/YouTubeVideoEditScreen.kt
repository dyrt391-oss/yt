package com.yt.App.youtube.videoedit

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.yt.App.data.YouTubeVideoProjectEntity
import com.yt.App.data.YtDao
import com.yt.App.ui.theme.YtTheme
import com.yt.App.youtube.record.StudioAudioEngine
import com.yt.App.youtube.record.StudioRecordingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Full Professional Video Editing Studio at YT / YouTube / Video Edit.
 * Modern CapCut-inspired dark studio preserving the entire YIBE TUBE 8-track & 4-section workflow:
 * - Continuous horizontal sections (SE1 00:00–00:40, SE2 00:40–08:00, SE3 08:00–08:40, SE4 08:40–25:00, + SE5+)
 * - Multi-touch preview transform (drag, pinch zoom, rotate) + selection frame + PiP mode
 * - CapCut-style Iconic Bottom Dock + expandable StudioSubToolDrawer (Edit, Color, Filters, Effects,
 *   Speed Curves, Animations, Smart BG Cutout, Motion Tracking, Keyframes, Audio Mixer & Ducking, Sections)
 * - CrashRecoveryStore auto-checkpoints + MediaAssetManagerDialog + SQLite Auto-Save + H.264/AAC MP4 Export
 */
@Composable
fun YouTubeVideoEditScreen(dao: YtDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedProjects by dao.observeYouTubeVideoProjects().collectAsState(initial = emptyList())
    val savedTemplates by dao.observeYouTubeTextTemplates().collectAsState(initial = emptyList())

    val compositor = remember { VideoCompositor(context) }
    val exportEngine = remember { VideoExportEngine(context, compositor) }
    val voiceEngine = remember { StudioAudioEngine(context) }
    val voiceState by voiceEngine.state.collectAsState()

    val engine = remember { TimelineEngine() }
    var stateVersion by remember { mutableIntStateOf(0) }
    var playheadVersion by remember { mutableIntStateOf(0) }
    var currentProjectEntity by remember { mutableStateOf<YouTubeVideoProjectEntity?>(null) }

    // Synchronized reactive view of engine.state
    val timelineState = remember(stateVersion, playheadVersion) { engine.state }
    val selectedClip = timelineState.clips.firstOrNull { timelineState.selectedClipIds.contains(it.id) }
    val sortedSections = remember(timelineState.sections) { timelineState.sections.sortedBy { it.startMs } }
    val currentPlayheadSection = remember(sortedSections, timelineState.playheadMs) {
        timelineState.sectionAt(timelineState.playheadMs)
    }
    val selectedSection = remember(sortedSections, timelineState.selectedSectionId, currentPlayheadSection) {
        timelineState.sectionById(timelineState.selectedSectionId) ?: currentPlayheadSection ?: sortedSections.firstOrNull()
    }
    val selectedSectionIndex = remember(sortedSections, selectedSection) {
        sortedSections.indexOfFirst { it.id == selectedSection?.id }.coerceAtLeast(0)
    }

    // Preview & playback state
    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fullscreenPreview by remember { mutableStateOf(false) }
    var pipFloatingMode by remember { mutableStateOf(false) }
    var pxPerSec by remember { mutableFloatStateOf(12f) }

    // Modern Studio Bottom Dock + Panels + Dialogs
    var activeStudioTool by remember { mutableStateOf(StudioToolTab.NONE) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var templateInitialKind by remember { mutableStateOf<TemplateKind?>(null) }
    var showSfxDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showProjectDialog by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var showStickerDialog by remember { mutableStateOf(false) }
    var showTextAddDialog by remember { mutableStateOf(false) }
    var showMediaManager by remember { mutableStateOf(false) }
    var showVoiceoverBar by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var overlayPickerForSection by remember { mutableStateOf<TimelineSection?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var recoveryCandidate by remember { mutableStateOf<Pair<TimelineState, Long>?>(null) }
    var checkedRecoveryOnce by remember { mutableStateOf(false) }

    // Export state
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportStatus by remember { mutableStateOf("") }
    var lastExportFile by remember { mutableStateOf<File?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    // Dynamic pickers callbacks
    var pendingPickerAction by remember { mutableStateOf<((Uri) -> Unit)?>(null) }
    val genericDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            pendingPickerAction?.invoke(uri)
        }
        pendingPickerAction = null
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(TimelineSerializer.encode(engine.state).toByteArray())
                }
                withContext(Dispatchers.Main) {
                    statusBanner = "Project JSON exported."
                }
            }
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val txt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                if (txt.isNotBlank()) {
                    val decoded = TimelineSerializer.decode(txt)
                    withContext(Dispatchers.Main) {
                        engine.replaceState(decoded)
                        currentProjectEntity = null
                        stateVersion++
                        statusBanner = "Imported project '${decoded.projectName}'."
                    }
                }
            }
        }
    }

    val srtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            val srtContent = SrtExporter.export(engine.state.clips)
            scope.launch(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(srtContent.toByteArray())
                }
                withContext(Dispatchers.Main) {
                    statusBanner = if (srtContent.isNotBlank()) "Exported .SRT subtitles." else "No text/subtitle clips to export."
                }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            showVoiceoverBar = true
        } else {
            statusBanner = "Microphone permission required for voiceover."
        }
    }

    fun bump() {
        stateVersion++
    }

    // Check crash recovery snapshot on first launch
    LaunchedEffect(Unit) {
        if (!checkedRecoveryOnce) {
            checkedRecoveryOnce = true
            val loaded = withContext(Dispatchers.IO) { CrashRecoveryStore.loadCheckpoint(context) }
            if (loaded != null) {
                recoveryCandidate = loaded
            }
        }
    }

    // Load most recent saved project once on initial launch if available
    LaunchedEffect(savedProjects.size) {
        if (currentProjectEntity == null && savedProjects.isNotEmpty() && engine.state.clips.isEmpty()) {
            val latest = savedProjects.first()
            currentProjectEntity = latest
            engine.replaceState(TimelineSerializer.decode(latest.timelineJson))
            bump()
            // Suppress recovery banner if SQLite DB is already newer than crash recovery snapshot
            val cand = recoveryCandidate
            if (cand != null && latest.updatedAt >= cand.second) {
                recoveryCandidate = null
            }
        }
    }

    // Debounced Auto-Save to SQLite + CrashRecoveryStore Checkpoint
    LaunchedEffect(stateVersion) {
        if (stateVersion == 0) return@LaunchedEffect
        val snap = engine.state
        withContext(Dispatchers.IO) {
            CrashRecoveryStore.saveCheckpoint(context, snap)
        }
        delay(1500L)
        val now = System.currentTimeMillis()
        val ent = YouTubeVideoProjectEntity(
            id = currentProjectEntity?.id ?: 0L,
            title = snap.projectName,
            durationMs = snap.totalDurationMs,
            fps = snap.fps,
            width = 1280,
            height = 720,
            autoRipple = snap.autoRipple,
            timelineJson = TimelineSerializer.encode(snap),
            editHistoryJson = "[]",
            lastExportPath = lastExportFile?.absolutePath ?: (currentProjectEntity?.lastExportPath ?: ""),
            createdAt = currentProjectEntity?.createdAt ?: now,
            updatedAt = now
        )
        val savedId = dao.upsertYouTubeVideoProject(ent)
        currentProjectEntity = ent.copy(id = savedId)
    }

    // Real-Time Composited Preview Frame Renderer
    LaunchedEffect(stateVersion, playheadVersion, timelineState.playheadMs, timelineState.aspectRatio) {
        val ratio = timelineState.aspectRatio
        val prevW = 560
        val prevH = ((prevW * ratio.hRatio) / ratio.wRatio).coerceIn(240, 720)
        val bmp = withContext(Dispatchers.IO) {
            try {
                val out = Bitmap.createBitmap(prevW, prevH, Bitmap.Config.ARGB_8888)
                compositor.renderFrame(Canvas(out), prevW, prevH, timelineState, timelineState.playheadMs, forExport = false)
                out
            } catch (_: OutOfMemoryError) {
                compositor.clearCaches()
                null
            }
        }
        if (bmp != null) {
            previewBitmap = bmp
        }
    }

    // Synchronized Playback Loop + Mixed Audio Preview Players
    val activeAudioPlayers = remember { HashMap<String, MediaPlayer>() }
    DisposableEffect(Unit) {
        onDispose {
            activeAudioPlayers.values.forEach {
                try { it.stop() } catch (_: Exception) {}
                try { it.release() } catch (_: Exception) {}
            }
            activeAudioPlayers.clear()
            compositor.clearCaches()
            voiceEngine.release()
            previewBitmap?.recycle()
        }
    }

    LaunchedEffect(isPlaying, playbackSpeed) {
        if (!isPlaying) {
            activeAudioPlayers.values.forEach {
                try { if (it.isPlaying) it.pause() } catch (_: Exception) {}
            }
            return@LaunchedEffect
        }
        val tickMs = 50L
        while (isPlaying) {
            val st = engine.state
            val totalDur = st.totalDurationMs.coerceAtLeast(1000L)
            val cur = st.playheadMs
            val mixer = st.audioMix

            val shouldBeActive = st.clips.filter {
                !it.muted && !st.isTrackMuted(it.trackType) &&
                    it.mediaUri.isNotBlank() &&
                    (it.trackType == TrackType.VIDEO ||
                        it.trackType == TrackType.BG_MUSIC ||
                        it.trackType == TrackType.SFX ||
                        (it.trackType == TrackType.OVERLAY && !it.isAnimatedMedia)) &&
                    cur in it.startMs..it.endMs
            }
            val voiceOrMainActiveNow = shouldBeActive.any {
                it.trackType == TrackType.VIDEO || it.trackType == TrackType.SFX
            }
            val activeIds = shouldBeActive.map { it.id }.toSet()
            activeAudioPlayers.keys.toList().forEach { id ->
                if (!activeIds.contains(id)) {
                    activeAudioPlayers.remove(id)?.let { mp ->
                        try { if (mp.isPlaying) mp.pause() } catch (_: Exception) {}
                        try { mp.release() } catch (_: Exception) {}
                    }
                }
            }
            shouldBeActive.forEach { clip ->
                val mp = activeAudioPlayers[clip.id]
                val duckFactor = if (mixer.duckMusicOnVoice && voiceOrMainActiveNow && clip.trackType == TrackType.BG_MUSIC) {
                    (1f - mixer.duckAmount.coerceIn(0f, 0.9f))
                } else 1f
                val effVol = (clip.volume * mixer.masterVolume * mixer.gainForTrack(clip.trackType) * duckFactor)
                    .coerceIn(0f, 1f)
                val relMs = (cur - clip.startMs).coerceAtLeast(0L)
                val desiredSrcMs = TimelineEngine.integrateCurveSourceMs(clip, relMs).toInt()
                if (mp == null) {
                    try {
                        val newMp = MediaPlayer().apply {
                            val f = File(clip.mediaUri)
                            if (f.exists()) setDataSource(f.absolutePath) else setDataSource(context, Uri.parse(clip.mediaUri))
                            prepare()
                            seekTo(desiredSrcMs.coerceAtLeast(0))
                            setVolume(effVol, effVol)
                            start()
                        }
                        activeAudioPlayers[clip.id] = newMp
                    } catch (_: Exception) {}
                } else {
                    try {
                        mp.setVolume(effVol, effVol)
                        if (!mp.isPlaying) {
                            mp.seekTo(desiredSrcMs.coerceAtLeast(0))
                            mp.start()
                        }
                    } catch (_: Exception) {}
                }
            }

            delay(tickMs)
            val nextPos = cur + (tickMs * playbackSpeed).toLong()
            if (nextPos >= totalDur) {
                engine.setPlayhead(0L)
                isPlaying = false
                playheadVersion++
            } else {
                engine.setPlayhead(nextPos)
                playheadVersion++
            }
        }
    }

    // Helper functions to import media cleanly
    fun launchMediaImport(trackType: TrackType) {
        val mime = when (trackType) {
            TrackType.VIDEO -> arrayOf("video/*")
            TrackType.BG_MUSIC, TrackType.SFX -> arrayOf("audio/*")
            TrackType.STICKER, TrackType.OVERLAY -> arrayOf("image/*", "video/*")
            else -> arrayOf("*/*")
        }
        pendingPickerAction = { uri ->
            scope.launch(Dispatchers.IO) {
                val uriStr = uri.toString()
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "${trackType.label} Clip"
                val probe = compositor.probeMedia(uriStr)
                val wf = if (trackType == TrackType.BG_MUSIC || trackType == TrackType.SFX) {
                    compositor.extractAudioWaveformPeaksFromUri(uriStr, 36)
                } else emptyList()
                withContext(Dispatchers.Main) {
                    if (trackType == TrackType.VIDEO || trackType == TrackType.BG_MUSIC) {
                        engine.appendVideoOrMusicClip(trackType, name, uriStr, probe.durationMs, waveformPeaks = wf)
                    } else {
                        val dur = if (trackType == TrackType.STICKER || trackType == TrackType.OVERLAY) {
                            max(5000L, probe.durationMs.coerceAtMost(15_000L))
                        } else probe.durationMs
                        engine.addClip(
                            TimelineClip(
                                trackType = trackType,
                                name = name,
                                startMs = engine.state.playheadMs,
                                durationMs = dur,
                                mediaUri = uriStr,
                                mediaDurationMs = max(dur, probe.durationMs),
                                sourceEndMs = max(dur, probe.durationMs),
                                waveformPeaks = wf
                            )
                        )
                    }
                    bump()
                }
            }
        }
        genericDocPicker.launch(mime)
    }

    fun launchSrtImport() {
        pendingPickerAction = { uri ->
            scope.launch(Dispatchers.IO) {
                val srt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                withContext(Dispatchers.Main) {
                    val count = engine.importSrtSubtitles(srt)
                    bump()
                    statusBanner = if (count > 0) "Imported $count SRT subtitles." else "No valid SRT entries found."
                }
            }
        }
        genericDocPicker.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
    }

    fun launchSectionMainVideoImport(sectionId: String) {
        pendingPickerAction = { uri ->
            scope.launch(Dispatchers.IO) {
                val uriStr = uri.toString()
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Main Video"
                val probe = compositor.probeMedia(uriStr)
                val wf = compositor.extractAudioWaveformPeaksFromUri(uriStr, 36)
                withContext(Dispatchers.Main) {
                    val added = engine.importMainVideoIntoSection(sectionId, name, uriStr, probe.durationMs, wf)
                    bump()
                    if (added != null) {
                        statusBanner = "Imported main video into ${selectedSection?.code ?: "section"}."
                    }
                }
            }
        }
        genericDocPicker.launch(arrayOf("video/*"))
    }

    fun launchSectionOverlayImport(
        sectionId: String,
        mimeFilter: Array<String>,
        forcedMimePrefix: String,
        isAnimatedGif: Boolean
    ) {
        pendingPickerAction = { uri ->
            scope.launch(Dispatchers.IO) {
                val uriStr = uri.toString()
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Overlay"
                val detectedMime = context.contentResolver.getType(uri) ?: forcedMimePrefix
                val isGif = isAnimatedGif || detectedMime.contains("gif", ignoreCase = true) || uriStr.endsWith(".gif", ignoreCase = true)
                val isVid = !isGif && (detectedMime.startsWith("video/") || forcedMimePrefix.startsWith("video/"))
                val durMs = if (isVid) compositor.probeMedia(uriStr).durationMs else 8000L
                withContext(Dispatchers.Main) {
                    engine.insertOverlayIntoSection(
                        sectionId = sectionId,
                        name = name,
                        mediaUri = uriStr,
                        mediaDurationMs = durMs,
                        isAnimatedMedia = isGif,
                        mimeType = if (isGif) "image/gif" else detectedMime,
                        trackType = TrackType.OVERLAY
                    )
                    bump()
                    statusBanner = "Inserted ${if (isGif) "GIF/Animation" else if (isVid) "Video" else "Image/Logo"} overlay."
                }
            }
        }
        genericDocPicker.launch(mimeFilter)
    }

    fun launchReplaceClipMedia(clipId: String) {
        pendingPickerAction = { uri ->
            scope.launch(Dispatchers.IO) {
                val probe = compositor.probeMedia(uri.toString())
                withContext(Dispatchers.Main) {
                    engine.updateClip(clipId, "Replaced media") {
                        it.copy(mediaUri = uri.toString(), mediaDurationMs = probe.durationMs)
                    }
                    bump()
                }
            }
        }
        genericDocPicker.launch(arrayOf("*/*"))
    }

    // Dialogs
    overlayPickerForSection?.let { targetSec ->
        SectionOverlayPickerDialog(
            section = targetSec,
            onDismiss = { overlayPickerForSection = null },
            onImportMainVideo = { launchSectionMainVideoImport(targetSec.id) },
            onPickVideoOverlay = {
                launchSectionOverlayImport(targetSec.id, arrayOf("video/*"), "video/mp4", isAnimatedGif = false)
            },
            onPickImageOverlay = {
                launchSectionOverlayImport(targetSec.id, arrayOf("image/*"), "image/png", isAnimatedGif = false)
            },
            onPickGifOverlay = {
                launchSectionOverlayImport(targetSec.id, arrayOf("image/gif", "image/*"), "image/gif", isAnimatedGif = true)
            },
            onPickLogoOverlay = {
                launchSectionOverlayImport(targetSec.id, arrayOf("image/*"), "image/png", isAnimatedGif = false)
            },
            onAddTextOverlay = { txt ->
                engine.insertOverlayIntoSection(
                    sectionId = targetSec.id,
                    name = txt.take(16),
                    mediaUri = "",
                    mediaDurationMs = min(8000L, targetSec.durationMs),
                    isAnimatedMedia = false,
                    mimeType = "text/plain",
                    trackType = TrackType.OVERLAY,
                    textStyle = TextClipStyle(text = txt)
                )
                bump()
            }
        )
    }

    if (showMediaManager) {
        MediaAssetManagerDialog(
            state = timelineState,
            onDismiss = { showMediaManager = false },
            onRelinkAsset = { oldUri ->
                pendingPickerAction = { newUri ->
                    scope.launch(Dispatchers.IO) {
                        val probe = compositor.probeMedia(newUri.toString())
                        withContext(Dispatchers.Main) {
                            val count = engine.relinkMediaUri(oldUri, newUri.toString(), probe.durationMs)
                            bump()
                            statusBanner = "Relinked $count clip(s) to new storage URI."
                        }
                    }
                }
                genericDocPicker.launch(arrayOf("*/*"))
            },
            onJumpToAsset = { uri ->
                val target = timelineState.clips.firstOrNull { it.mediaUri == uri }
                if (target != null) {
                    engine.selectClip(target.id, false)
                    engine.setPlayhead(target.startMs)
                    playheadVersion++
                }
            }
        )
    }

    if (showTemplateDialog) {
        TemplateAddDialog(
            savedTemplates = savedTemplates,
            initialKind = templateInitialKind,
            defaultInsertMs = timelineState.playheadMs,
            onDismiss = { showTemplateDialog = false; templateInitialKind = null },
            onPickBackgroundVideo = { cb ->
                pendingPickerAction = { cb(it.toString()) }
                genericDocPicker.launch(arrayOf("video/*"))
            },
            onPickEnglishFont = { cb ->
                pendingPickerAction = { cb(it.toString()) }
                genericDocPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*"))
            },
            onPickAmharicFont = { cb ->
                pendingPickerAction = { cb(it.toString()) }
                genericDocPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*"))
            },
            onSavePreset = { tpl ->
                scope.launch {
                    dao.upsertYouTubeTextTemplate(tpl)
                    statusBanner = "Saved reusable template '${tpl.presetSlot}: ${tpl.name}'."
                }
            },
            onAddTemplateToTimeline = { name, insMs, durMs, cfg ->
                engine.addTemplateClip(name, insMs, durMs, cfg)
                bump()
                showTemplateDialog = false
                templateInitialKind = null
            }
        )
    }

    if (showSfxDialog) {
        SfxInsertDialog(
            defaultInsertMs = timelineState.playheadMs,
            onDismiss = { showSfxDialog = false },
            onPickAudioFile = { cb ->
                pendingPickerAction = { uri ->
                    scope.launch(Dispatchers.IO) {
                        val probe = compositor.probeMedia(uri.toString())
                        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "SFX"
                        withContext(Dispatchers.Main) {
                            cb(uri.toString(), name, probe.durationMs)
                        }
                    }
                }
                genericDocPicker.launch(arrayOf("audio/*"))
            },
            onAddSfx = { name, uri, insMs, durMs ->
                scope.launch(Dispatchers.IO) {
                    val wf = if (uri.isNotBlank()) compositor.extractAudioWaveformPeaksFromUri(uri, 24) else emptyList()
                    withContext(Dispatchers.Main) {
                        engine.addSfxClip(name, uri, insMs, durMs, wf)
                        bump()
                        showSfxDialog = false
                    }
                }
            }
        )
    }

    if (showTextAddDialog) {
        var txt by remember { mutableStateOf("አዲስ ጽሑፍ · New Title") }
        var durSec by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { showTextAddDialog = false },
            containerColor = VePanel,
            title = { Text("YIBE TUBE · Add Text / Caption", color = VeWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = txt, onValueChange = { txt = it }, label = { Text("Text (Amharic / English)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = durSec, onValueChange = { durSec = it }, label = { Text("Duration (seconds)") }, singleLine = true)
                    OutlinedButton(onClick = { showTextAddDialog = false; launchSrtImport() }) {
                        Text("Import .SRT Subtitles File", color = VeGold)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val d = ((durSec.toLongOrNull() ?: 5L) * 1000L).coerceAtLeast(500L)
                    engine.addClip(
                        TimelineClip(
                            trackType = TrackType.TEXT,
                            name = txt.take(18),
                            startMs = timelineState.playheadMs,
                            durationMs = d,
                            mediaDurationMs = d,
                            sourceEndMs = d,
                            textStyle = TextClipStyle(text = txt)
                        )
                    )
                    bump()
                    showTextAddDialog = false
                }) { Text("Add Text") }
            },
            dismissButton = { OutlinedButton(onClick = { showTextAddDialog = false }) { Text("Cancel", color = VeWhite) } }
        )
    }

    if (showStickerDialog) {
        AlertDialog(
            onDismissRequest = { showStickerDialog = false },
            containerColor = VePanel,
            title = { Text("YIBE TUBE · Stickers, Shapes & Overlays", color = VeWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showStickerDialog = false; launchMediaImport(TrackType.STICKER) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Import PNG / Transparent Image Sticker") }
                    Button(
                        onClick = { showStickerDialog = false; launchMediaImport(TrackType.OVERLAY) },
                        colors = ButtonDefaults.buttonColors(containerColor = VePurple),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Import Video / Logo / GIF Overlay") }
                    Text("Emoji & Shapes:", color = VeGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("🔥" to "Fire", "⭐" to "Star", "🎬" to "Clapper", "🇪🇹" to "Flag", "SHAPE_CIRCLE" to "Circle", "SHAPE_ARROW" to "Arrow", "SHAPE_SUBSCRIBE" to "Subscribe").forEach { (glyph, lbl) ->
                            FilledTonalButton(onClick = {
                                engine.addClip(
                                    TimelineClip(
                                        trackType = TrackType.STICKER,
                                        name = lbl,
                                        startMs = timelineState.playheadMs,
                                        durationMs = 4000L,
                                        stickerGlyph = glyph
                                    )
                                )
                                bump()
                                showStickerDialog = false
                            }) { Text(lbl, fontSize = 11.sp) }
                        }
                    }
                }
            },
            confirmButton = { OutlinedButton(onClick = { showStickerDialog = false }) { Text("Close", color = VeWhite) } }
        )
    }

    if (showExportDialog) {
        VideoExportDialog(
            exporting = exporting,
            progress = exportProgress,
            statusText = exportStatus,
            exportedFilePath = lastExportFile?.absolutePath ?: "",
            aspectRatio = timelineState.aspectRatio,
            activeContentDurationMs = timelineState.activeContentDurationMs,
            fullTimelineDurationMs = timelineState.totalDurationMs,
            onDismiss = { showExportDialog = false },
            onStartExport = { opts ->
                exporting = true
                exportProgress = 0f
                exportStatus = "Preparing export..."
                val dir = File(context.filesDir, "yt_video_exports").apply { mkdirs() }
                val outFile = File(dir, "YT_Edit_${System.currentTimeMillis()}.mp4")
                exportJob = scope.launch {
                    val ok = exportEngine.exportMp4(engine.state, opts, outFile) { p, msg ->
                        exportProgress = p
                        exportStatus = msg
                    }
                    exporting = false
                    if (ok) {
                        lastExportFile = outFile
                        CrashRecoveryStore.clearCheckpoint(context)
                        statusBanner = "MP4 exported cleanly!"
                    }
                }
            },
            onExportAudioWav = { activeOnly ->
                exporting = true
                exportProgress = 0.25f
                exportStatus = "Mixing multi-track audio WAV..."
                val dir = File(context.filesDir, "yt_video_exports").apply { mkdirs() }
                val outWav = File(dir, "YT_Audio_${System.currentTimeMillis()}.wav")
                exportJob = scope.launch {
                    val ok = exportEngine.exportMixedAudioWav(engine.state, outWav, activeOnly)
                    exporting = false
                    exportProgress = if (ok) 1f else 0f
                    exportStatus = if (ok) "Audio WAV exported: ${outWav.name}" else "No active audio clips to mix."
                    if (ok) {
                        statusBanner = "Exported timeline audio WAV (${outWav.name})!"
                    }
                }
            },
            onCancelExport = {
                exportJob?.cancel()
                exporting = false
                exportStatus = "Export cancelled."
            },
            onSaveToGallery = {
                lastExportFile?.let { f ->
                    scope.launch(Dispatchers.IO) {
                        val saved = exportEngine.saveMp4ToGallery(f, timelineState.projectName)
                        withContext(Dispatchers.Main) {
                            statusBanner = if (saved != null) "Saved MP4 to Movies/YT gallery!" else "Save failed."
                        }
                    }
                }
            },
            onShareVideo = {
                lastExportFile?.let { f ->
                    exportEngine.buildShareVideoIntent(f)?.let { intent ->
                        context.startActivity(Intent.createChooser(intent, "Share Edited Video"))
                    }
                }
            }
        )
    }

    if (showProjectDialog) {
        VideoProjectManagerDialog(
            projects = savedProjects,
            currentProjectId = currentProjectEntity?.id,
            onDismiss = { showProjectDialog = false },
            onNewProject = {
                engine.replaceState(TimelineState(projectName = "Project ${savedProjects.size + 1}"))
                currentProjectEntity = null
                bump()
                showProjectDialog = false
            },
            onOpenProject = { proj ->
                engine.replaceState(TimelineSerializer.decode(proj.timelineJson))
                currentProjectEntity = proj
                bump()
                showProjectDialog = false
            },
            onRenameProject = { proj, newTitle ->
                scope.launch {
                    val decoded = TimelineSerializer.decode(proj.timelineJson).copy(projectName = newTitle)
                    dao.upsertYouTubeVideoProject(
                        proj.copy(
                            title = newTitle,
                            timelineJson = TimelineSerializer.encode(decoded),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    if (currentProjectEntity?.id == proj.id) {
                        engine.setProjectName(newTitle)
                        bump()
                    }
                    statusBanner = "Renamed project to '$newTitle'."
                }
            },
            onDuplicateProject = { proj ->
                scope.launch {
                    dao.upsertYouTubeVideoProject(
                        proj.copy(id = 0L, title = "${proj.title} Copy", updatedAt = System.currentTimeMillis())
                    )
                }
            },
            onDeleteProject = { proj ->
                scope.launch {
                    dao.deleteYouTubeVideoProject(proj)
                    if (currentProjectEntity?.id == proj.id) currentProjectEntity = null
                }
            },
            onExportJson = { jsonExportLauncher.launch("${timelineState.projectName}.ytproj.json") },
            onImportJson = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = VePanel,
            title = { Text("Rename Video Project", color = VeWhite) },
            text = {
                OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, label = { Text("Project Name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    engine.setProjectName(renameDraft)
                    bump()
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { OutlinedButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = VeWhite) } }
        )
    }

    if (showPropertiesSheet) {
        AlertDialog(
            onDismissRequest = { showPropertiesSheet = false },
            containerColor = VePanel,
            title = { Text("YIBE TUBE · Full Inspector", color = VeWhite, fontWeight = FontWeight.Bold) },
            text = {
                Box(Modifier.heightIn(max = 440.dp)) {
                    ClipPropertiesPanel(
                        clip = selectedClip,
                        activeSection = selectedSection,
                        activeSectionIndex = selectedSectionIndex,
                        totalSections = sortedSections.size,
                        playheadMs = timelineState.playheadMs,
                        aspectRatio = timelineState.aspectRatio,
                        onSetAspectRatio = { engine.setAspectRatio(it); bump() },
                        onMoveClip = { id, ms -> engine.moveClip(id, ms); bump() },
                        onTrimClip = { id, s, e -> engine.trimClip(id, s, e); bump() },
                        onResizeTemplate = { id, d -> engine.resizeTemplateDuration(id, d); bump() },
                        onSplitAtPlayhead = { id -> engine.splitClipAt(id, timelineState.playheadMs); bump() },
                        onDuplicate = { id -> engine.duplicateClip(id); bump() },
                        onReplaceMedia = { id -> launchReplaceClipMedia(id) },
                        onDelete = { id -> engine.deleteClip(id); bump(); showPropertiesSheet = false },
                        onFreezeFrame = { id -> engine.insertFreezeFrame(id, timelineState.playheadMs); bump() },
                        onExtractFramePng = {
                            scope.launch(Dispatchers.IO) {
                                val res = compositor.extractFramePngToGallery(engine.state, timelineState.playheadMs)
                                withContext(Dispatchers.Main) {
                                    statusBanner = if (res != null) "Frame PNG saved to Pictures/YT!" else "Frame extraction failed."
                                }
                            }
                        },
                        onExtractAudioFromVideo = { id ->
                            val c = timelineState.clips.firstOrNull { it.id == id }
                            if (c != null && c.mediaUri.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    val dir = File(context.filesDir, "yt_extracted_audio").apply { mkdirs() }
                                    val outWav = File(dir, "ext_${System.currentTimeMillis()}.wav")
                                    val ok = exportEngine.extractAudioFromVideoToWav(c.mediaUri, outWav)
                                    if (ok) {
                                        val peaks = com.yt.App.youtube.record.VoiceEnhancerProcessor.extractWaveformPeaks(outWav, 36)
                                        withContext(Dispatchers.Main) {
                                            engine.appendVideoOrMusicClip(TrackType.BG_MUSIC, "${c.name} Audio", outWav.absolutePath, c.durationMs, startAtMs = c.startMs, waveformPeaks = peaks)
                                            bump()
                                            statusBanner = "Extracted audio to BG MUSIC track."
                                        }
                                    }
                                }
                            }
                        },
                        onUpdateClip = { id, log, upd -> engine.updateClip(id, log, upd); bump() },
                        onMoveLayerOrder = { id, dz -> engine.moveClipLayerOrder(id, dz); bump() },
                        onAddKeyframe = { id, prop, t, v -> engine.addOrUpdateKeyframe(id, prop, t, v); bump() },
                        onRemoveKeyframe = { id, kfId -> engine.removeKeyframe(id, kfId); bump() },
                        onResizeSection = { secId, dur -> engine.resizeSectionDuration(secId, dur); bump() },
                        onMoveSection = { secId, start -> engine.moveSection(secId, start); bump() },
                        onReorderSection = { secId, idx -> engine.reorderSection(secId, idx); bump() },
                        onUpdateSection = { secId, log, upd -> engine.updateSection(secId, log, upd); bump() },
                        onImportSectionMainVideo = { secId -> launchSectionMainVideoImport(secId) },
                        onOpenSectionOverlayPicker = { sec -> showPropertiesSheet = false; overlayPickerForSection = sec }
                    )
                }
            },
            confirmButton = { OutlinedButton(onClick = { showPropertiesSheet = false }) { Text("Done", color = VeWhite) } }
        )
    }

    // Main Responsive CapCut-Style YIBE TUBE Studio Workspace
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VeBg)
    ) {
        val isWideTablet = maxWidth >= 840.dp

        Column(Modifier.fillMaxSize()) {
            // Top Studio Action Bar with YIBE TUBE branding
            Surface(color = VePanel, border = BorderStroke(1.dp, VeBorder)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Preserved YIBE TUBE Brand Mark
                    Surface(
                        color = VeGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, VeGold),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = VeGold, modifier = Modifier.size(14.dp))
                            Text("YIBE TUBE", color = VeGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Text(
                        timelineState.projectName,
                        color = VeWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable {
                                renameDraft = timelineState.projectName
                                showRenameDialog = true
                            }
                            .padding(horizontal = 4.dp)
                    )
                    FilledTonalButton(onClick = { showProjectDialog = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Projects", fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { showMediaManager = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = VeBlue, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Media", fontSize = 11.sp, color = VeWhite)
                    }
                    IconButton(enabled = engine.canUndo, onClick = { engine.undo(); bump() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (engine.canUndo) VeWhite else VeMuted)
                    }
                    IconButton(enabled = engine.canRedo, onClick = { engine.redo(); bump() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (engine.canRedo) VeWhite else VeMuted)
                    }
                    FilterChip(
                        selected = timelineState.autoRipple,
                        onClick = { engine.setAutoRipple(!timelineState.autoRipple); bump() },
                        label = {
                            Text(
                                if (timelineState.autoRipple) "Auto Ripple ON" else "Auto Ripple OFF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = timelineState.snapToEdges,
                        onClick = { engine.setSnapToEdges(!timelineState.snapToEdges); bump() },
                        label = { Text("Snap", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = timelineState.showEditorGuides,
                        onClick = { engine.setShowEditorGuides(!timelineState.showEditorGuides); bump() },
                        label = { Text(if (timelineState.showEditorGuides) "+Guides ON" else "+Guides OFF", fontSize = 10.sp) }
                    )
                    Button(
                        onClick = { showExportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = VeGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // Crash Recovery Prompt Banner (when unsaved autosave snapshot exists)
            recoveryCandidate?.let { (recoveredState, _) ->
                Surface(color = YtTheme.colors.warningContainer, border = BorderStroke(1.dp, VeAmber)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = VeAmber, modifier = Modifier.size(16.dp))
                        Text(
                            "Unsaved session '${recoveredState.projectName}' (${recoveredState.clips.size} clips) available.",
                            color = VeWhite,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            engine.replaceState(recoveredState)
                            recoveryCandidate = null
                            bump()
                            statusBanner = "Recovered studio session!"
                        }) { Text("Recover", color = VeGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        IconButton(onClick = {
                            recoveryCandidate = null
                            CrashRecoveryStore.clearCheckpoint(context)
                        }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = VeMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            statusBanner?.let { msg ->
                Surface(color = VeCard, border = BorderStroke(1.dp, VeGold.copy(alpha = 0.45f))) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = VeGold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = VeMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Middle Workspace: Left Tool Rail (tablet) + Preview Player + Right Properties (tablet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (fullscreenPreview) 1f else 0.40f)
            ) {
                if (isWideTablet && !fullscreenPreview) {
                    Surface(color = VePanel, border = BorderStroke(1.dp, VeBorder), modifier = Modifier.width(120.dp).fillMaxHeight()) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LeftToolButtonsColumn(
                                onTemplateAdd = { templateInitialKind = null; showTemplateDialog = true },
                                onMediaVideo = { launchMediaImport(TrackType.VIDEO) },
                                onAudioMusic = { launchMediaImport(TrackType.BG_MUSIC) },
                                onAddSfx = { showSfxDialog = true },
                                onAddText = { showTextAddDialog = true },
                                onAddSticker = { showStickerDialog = true },
                                onAddEffect = {
                                    engine.addClip(TimelineClip(trackType = TrackType.EFFECT, name = "Glitch FX", startMs = timelineState.playheadMs, durationMs = 3000L, effect = EffectType.GLITCH))
                                    bump()
                                }
                            )
                        }
                    }
                }

                // Center Preview Player
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF06080D))
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val ar = timelineState.aspectRatio
                        val arRatio = ar.wRatio.toFloat() / ar.hRatio.toFloat()
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(arRatio, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black)
                        ) {
                            val vpW = constraints.maxWidth.coerceAtLeast(1)
                            val vpH = constraints.maxHeight.coerceAtLeast(1)
                            previewBitmap?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Timeline Preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(selectedClip?.id, vpW, vpH) {
                                            val sc = selectedClip
                                            if (sc != null && (sc.trackType == TrackType.OVERLAY || sc.trackType == TrackType.STICKER || sc.trackType == TrackType.TEXT || sc.trackType == TrackType.VIDEO)) {
                                                detectTransformGestures { _, pan, zoom, rotation ->
                                                    val dxNorm = pan.x / vpW.toFloat()
                                                    val dyNorm = pan.y / vpH.toFloat()
                                                    engine.updateClip(sc.id, null) { c ->
                                                        c.copy(
                                                            posX = (c.posX + dxNorm).coerceIn(0.05f, 0.95f),
                                                            posY = (c.posY + dyNorm).coerceIn(0.05f, 0.95f),
                                                            scale = (c.scale * zoom).coerceIn(0.20f, 3.0f),
                                                            rotationDeg = if (c.trackType == TrackType.VIDEO) c.rotationDeg else ((c.rotationDeg + rotation) % 360f)
                                                        )
                                                    }
                                                    bump()
                                                }
                                            }
                                        }
                                )
                            }

                            // Crisp Editor Selection Transform Bounding Box + Corner Handles on Preview
                            val selInWindow = selectedClip?.takeIf {
                                !fullscreenPreview &&
                                    timelineState.showEditorGuides &&
                                    timelineState.playheadMs in it.startMs..it.endMs &&
                                    (it.trackType == TrackType.OVERLAY || it.trackType == TrackType.STICKER || it.trackType == TrackType.TEXT)
                            }
                            if (selInWindow != null) {
                                val selBoxStrokeColor = VeGold
                                Canvas(Modifier.fillMaxSize()) {
                                    val cx = selInWindow.posX * size.width
                                    val cy = selInWindow.posY * size.height
                                    val boxW = (size.width * 0.40f * selInWindow.scale).coerceIn(48f, size.width * 0.95f)
                                    val boxH = (size.height * 0.26f * selInWindow.scale).coerceIn(32f, size.height * 0.95f)
                                    rotate(selInWindow.rotationDeg, pivot = Offset(cx, cy)) {
                                        drawRoundRect(
                                            color = selBoxStrokeColor,
                                            topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                                            size = Size(boxW, boxH),
                                            cornerRadius = CornerRadius(6f, 6f),
                                            style = Stroke(width = 2.5f)
                                        )
                                        val corners = listOf(
                                            Offset(cx - boxW / 2f, cy - boxH / 2f),
                                            Offset(cx + boxW / 2f, cy - boxH / 2f),
                                            Offset(cx - boxW / 2f, cy + boxH / 2f),
                                            Offset(cx + boxW / 2f, cy + boxH / 2f)
                                        )
                                        corners.forEach { pt ->
                                            drawCircle(Color.White, radius = 6f, center = pt)
                                            drawCircle(selBoxStrokeColor, radius = 4f, center = pt)
                                        }
                                    }
                                }
                            }

                            // EDITOR-ONLY Orange (+) Overlay Insertion Box for SE1 / SE3 / SE5 (Never rendered in Export MP4)
                            val activePlusSec = currentPlayheadSection
                            if (timelineState.showEditorGuides &&
                                !fullscreenPreview &&
                                activePlusSec != null &&
                                activePlusSec.kind == SectionKind.PLUS_INSERTION &&
                                activePlusSec.showPlusGuideInEditor
                            ) {
                                val hasOverlayInSecNow = timelineState.clips.any {
                                    (it.trackType == TrackType.OVERLAY || it.trackType == TrackType.STICKER) &&
                                        timelineState.playheadMs in it.startMs..it.endMs
                                }
                                if (!hasOverlayInSecNow) {
                                    val regW = (activePlusSec.overlayRegionRight - activePlusSec.overlayRegionLeft).coerceIn(0.25f, 1f)
                                    val regH = (activePlusSec.overlayRegionBottom - activePlusSec.overlayRegionTop).coerceIn(0.25f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(regW)
                                            .fillMaxHeight(regH)
                                            .align(Alignment.Center)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xD9F97316))
                                            .clickable { overlayPickerForSection = activePlusSec },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = "Insert Overlay",
                                                tint = Color.White,
                                                modifier = Modifier.size(56.dp)
                                            )
                                            Text(
                                                "${activePlusSec.code} · Tap + to Insert Video / Image / GIF / Logo",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = VeOrange,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clickable { overlayPickerForSection = activePlusSec }
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Add Overlay", tint = Color.White, modifier = Modifier.size(16.dp))
                                            Text("${activePlusSec.code} +", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }

                            // Section badge in top-left of preview when guides active
                            if (timelineState.showEditorGuides && currentPlayheadSection != null) {
                                Surface(
                                    color = Color(0x990A0D14),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                ) {
                                    Text(
                                        "${currentPlayheadSection.code} · ${currentPlayheadSection.kind.label}",
                                        color = if (currentPlayheadSection.kind == SectionKind.PLUS_INSERTION) VeOrange else VeBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Preview Overlay Top-Right Actions (PiP + Fullscreen)
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val enteredOsPip = tryEnterSystemPip(context, timelineState.aspectRatio)
                                    if (!enteredOsPip) {
                                        pipFloatingMode = !pipFloatingMode
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.PictureInPictureAlt,
                                    contentDescription = "Picture-in-Picture",
                                    tint = if (pipFloatingMode) VeGold else VeWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { fullscreenPreview = !fullscreenPreview },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (fullscreenPreview) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = "Fullscreen Preview",
                                    tint = VeWhite
                                )
                            }
                        }
                    }

                    // Compact Transport + Quick Edit Controls
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${TimelineTimeUtil.formatMinSecFrame(timelineState.playheadMs, timelineState.fps)} / ${TimelineTimeUtil.formatMinSecFrame(timelineState.totalDurationMs, timelineState.fps)}",
                            color = VeGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val frameStepMs = (1000L / timelineState.fps.coerceIn(1, 60)).coerceAtLeast(16L)
                            IconButton(
                                onClick = { engine.setPlayhead((timelineState.playheadMs - frameStepMs).coerceAtLeast(0L)); bump() },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.SkipPrevious, contentDescription = "Prev Frame", tint = VeWhite, modifier = Modifier.size(17.dp)) }

                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = VeGreen
                                )
                            }

                            IconButton(
                                onClick = { isPlaying = false; engine.setPlayhead(0L); bump() },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.Stop, contentDescription = "Stop", tint = VeRed, modifier = Modifier.size(17.dp)) }

                            IconButton(
                                onClick = { engine.setPlayhead(timelineState.playheadMs + frameStepMs); bump() },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.SkipNext, contentDescription = "Next Frame", tint = VeWhite, modifier = Modifier.size(17.dp)) }

                            TextButton(
                                onClick = {
                                    playbackSpeed = when (playbackSpeed) {
                                        0.5f -> 1.0f
                                        1.0f -> 1.5f
                                        1.5f -> 2.0f
                                        else -> 0.5f
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.height(28.dp)
                            ) { Text("${playbackSpeed}x", color = VeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold) }

                            // Quick Split & Delete on Transport Bar
                            IconButton(
                                enabled = selectedClip != null,
                                onClick = { selectedClip?.let { engine.splitClipAt(it.id, timelineState.playheadMs); bump() } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.ContentCut,
                                    contentDescription = "Split Selected Clip",
                                    tint = if (selectedClip != null) VeOrange else VeMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                enabled = selectedClip != null,
                                onClick = { selectedClip?.let { engine.deleteClip(it.id); bump() } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Selected Clip",
                                    tint = if (selectedClip != null) VeRed else VeMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (!isWideTablet) {
                            OutlinedButton(
                                onClick = { showPropertiesSheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Props", color = VeOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (isWideTablet && !fullscreenPreview) {
                    Surface(color = VePanel, border = BorderStroke(1.dp, VeBorder), modifier = Modifier.width(270.dp).fillMaxHeight()) {
                        ClipPropertiesPanel(
                            clip = selectedClip,
                            activeSection = selectedSection,
                            activeSectionIndex = selectedSectionIndex,
                            totalSections = sortedSections.size,
                            playheadMs = timelineState.playheadMs,
                            aspectRatio = timelineState.aspectRatio,
                            onSetAspectRatio = { engine.setAspectRatio(it); bump() },
                            onMoveClip = { id, ms -> engine.moveClip(id, ms); bump() },
                            onTrimClip = { id, s, e -> engine.trimClip(id, s, e); bump() },
                            onResizeTemplate = { id, d -> engine.resizeTemplateDuration(id, d); bump() },
                            onSplitAtPlayhead = { id -> engine.splitClipAt(id, timelineState.playheadMs); bump() },
                            onDuplicate = { id -> engine.duplicateClip(id); bump() },
                            onReplaceMedia = { id -> launchReplaceClipMedia(id) },
                            onDelete = { id -> engine.deleteClip(id); bump() },
                            onFreezeFrame = { id -> engine.insertFreezeFrame(id, timelineState.playheadMs); bump() },
                            onExtractFramePng = {
                                scope.launch(Dispatchers.IO) {
                                    val res = compositor.extractFramePngToGallery(engine.state, timelineState.playheadMs)
                                    withContext(Dispatchers.Main) {
                                        statusBanner = if (res != null) "Frame PNG saved!" else "Frame save failed."
                                    }
                                }
                            },
                            onExtractAudioFromVideo = { id ->
                                val c = timelineState.clips.firstOrNull { it.id == id }
                                if (c != null && c.mediaUri.isNotBlank()) {
                                    scope.launch(Dispatchers.IO) {
                                        val dir = File(context.filesDir, "yt_extracted_audio").apply { mkdirs() }
                                        val outWav = File(dir, "ext_${System.currentTimeMillis()}.wav")
                                        val ok = exportEngine.extractAudioFromVideoToWav(c.mediaUri, outWav)
                                        if (ok) {
                                            withContext(Dispatchers.Main) {
                                                engine.appendVideoOrMusicClip(TrackType.BG_MUSIC, "${c.name} Audio", outWav.absolutePath, c.durationMs, startAtMs = c.startMs)
                                                bump()
                                            }
                                        }
                                    }
                                }
                            },
                            onUpdateClip = { id, log, upd -> engine.updateClip(id, log, upd); bump() },
                            onMoveLayerOrder = { id, dz -> engine.moveClipLayerOrder(id, dz); bump() },
                            onAddKeyframe = { id, prop, t, v -> engine.addOrUpdateKeyframe(id, prop, t, v); bump() },
                            onRemoveKeyframe = { id, kfId -> engine.removeKeyframe(id, kfId); bump() },
                            onResizeSection = { secId, dur -> engine.resizeSectionDuration(secId, dur); bump() },
                            onMoveSection = { secId, start -> engine.moveSection(secId, start); bump() },
                            onReorderSection = { secId, idx -> engine.reorderSection(secId, idx); bump() },
                            onUpdateSection = { secId, log, upd -> engine.updateSection(secId, log, upd); bump() },
                            onImportSectionMainVideo = { secId -> launchSectionMainVideoImport(secId) },
                            onOpenSectionOverlayPicker = { sec -> overlayPickerForSection = sec }
                        )
                    }
                }
            }

            if (!fullscreenPreview) {
                // Inline Voiceover Bar when active
                if (showVoiceoverBar) {
                    Surface(color = VeCard, border = BorderStroke(1.dp, VeRed)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Voiceover: ${voiceState.status.name} (${voiceState.durationMs / 1000}s)", color = VeWhite, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Button(
                                onClick = {
                                    if (voiceState.status == StudioRecordingStatus.RECORDING) {
                                        val path = voiceEngine.stopRecording()
                                        if (path.isNotBlank()) {
                                            engine.appendVideoOrMusicClip(TrackType.BG_MUSIC, "Voiceover", path, voiceEngine.state.value.durationMs.coerceAtLeast(1000L), startAtMs = timelineState.playheadMs)
                                            bump()
                                        }
                                        showVoiceoverBar = false
                                    } else {
                                        voiceEngine.startRecording(System.currentTimeMillis())
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (voiceState.status == StudioRecordingStatus.RECORDING) VeAmber else VeRed)
                            ) {
                                Text(if (voiceState.status == StudioRecordingStatus.RECORDING) "Stop & Insert" else "Record Mic", fontSize = 11.sp)
                            }
                            IconButton(onClick = { showVoiceoverBar = false }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = VeMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // 8-Track Custom Interactive Timeline + Synchronized Horizontal Sections (SE1..SE4..SE5+)
                Box(modifier = Modifier.weight(0.60f).fillMaxWidth()) {
                    CustomEightTrackTimelineView(
                        state = timelineState,
                        pxPerSec = pxPerSec,
                        onZoomChange = { pxPerSec = it },
                        onSeekPlayhead = { engine.setPlayhead(it); playheadVersion++ },
                        onSelectClip = { id, multi -> engine.selectClip(id, multi); playheadVersion++ },
                        onMoveClip = { id, startMs -> engine.moveClip(id, startMs); bump() },
                        onTrimClip = { id, newStart, newEnd -> engine.trimClip(id, newStart, newEnd); bump() },
                        onToggleTrackVisible = { engine.toggleTrackVisibility(it); bump() },
                        onToggleTrackLock = { engine.toggleTrackLock(it); bump() },
                        onToggleTrackMute = { engine.toggleTrackMute(it); bump() },
                        onSelectSection = { secId, seekStart ->
                            engine.clearSelection()
                            engine.selectSection(secId, seekStart)
                            playheadVersion++
                        },
                        onMoveSection = { secId, newStartMs -> engine.moveSection(secId, newStartMs); bump() },
                        onResizeSection = { secId, newDurMs -> engine.resizeSectionDuration(secId, newDurMs); bump() },
                        onAddSection = {
                            engine.addSection(kind = SectionKind.PLUS_INSERTION, durationMs = 40_000L)
                            bump()
                            statusBanner = "Added new horizontal section."
                        },
                        onOpenSectionOverlay = { sec -> overlayPickerForSection = sec }
                    )
                }

                // Expandable CapCut-Style Pro Sub-Tool Drawer
                StudioSubToolDrawer(
                    activeTool = activeStudioTool,
                    state = timelineState,
                    selectedClip = selectedClip,
                    activeSection = selectedSection,
                    activeSectionIndex = selectedSectionIndex,
                    totalSections = sortedSections.size,
                    playheadMs = timelineState.playheadMs,
                    onClose = { activeStudioTool = StudioToolTab.NONE },
                    onSplitAtPlayhead = { id -> engine.splitClipAt(id, timelineState.playheadMs); bump() },
                    onDuplicate = { id -> engine.duplicateClip(id); bump() },
                    onDelete = { id -> engine.deleteClip(id); bump() },
                    onReplaceMedia = { id -> launchReplaceClipMedia(id) },
                    onFreezeFrame = { id -> engine.insertFreezeFrame(id, timelineState.playheadMs); bump() },
                    onExtractAudioFromVideo = { id ->
                        val c = timelineState.clips.firstOrNull { it.id == id }
                        if (c != null && c.mediaUri.isNotBlank()) {
                            scope.launch(Dispatchers.IO) {
                                val dir = File(context.filesDir, "yt_extracted_audio").apply { mkdirs() }
                                val outWav = File(dir, "ext_${System.currentTimeMillis()}.wav")
                                val ok = exportEngine.extractAudioFromVideoToWav(c.mediaUri, outWav)
                                if (ok) {
                                    val peaks = com.yt.App.youtube.record.VoiceEnhancerProcessor.extractWaveformPeaks(outWav, 36)
                                    withContext(Dispatchers.Main) {
                                        engine.appendVideoOrMusicClip(TrackType.BG_MUSIC, "${c.name} Audio", outWav.absolutePath, c.durationMs, startAtMs = c.startMs, waveformPeaks = peaks)
                                        bump()
                                        statusBanner = "Extracted audio to BG MUSIC track."
                                    }
                                }
                            }
                        }
                    },
                    onUpdateClip = { id, log, upd -> engine.updateClip(id, log, upd); bump() },
                    onApplySpeedCurve = { id, preset -> engine.applySpeedCurve(id, preset); bump() },
                    onRunMotionTrack = { clip ->
                        statusBanner = "Tracking motion for ${clip.name}..."
                        scope.launch(Dispatchers.IO) {
                            val pts = compositor.autoTrackRegion(clip)
                            withContext(Dispatchers.Main) {
                                engine.setMotionTrackPath(clip.id, true, pts)
                                bump()
                                statusBanner = "Motion tracked ${pts.size} anchor points!"
                            }
                        }
                    },
                    onBindMotionFollow = { followerId, targetId -> engine.bindMotionFollow(followerId, targetId); bump() },
                    onUpdateAudioMix = { log, upd -> engine.updateAudioMix(log, upd); bump() },
                    onMoveLayerOrder = { id, dz -> engine.moveClipLayerOrder(id, dz); bump() },
                    onAddKeyframe = { id, prop, t, v, es -> engine.addOrUpdateKeyframe(id, prop, t, v, es); bump() },
                    onRemoveKeyframe = { id, kfId -> engine.removeKeyframe(id, kfId); bump() },
                    onOpenTemplateAdd = { templateInitialKind = null; showTemplateDialog = true },
                    onOpenTextAdd = { showTextAddDialog = true },
                    onImportSrt = { launchSrtImport() },
                    onExportSrt = { srtExportLauncher.launch("${timelineState.projectName}.srt") },
                    onOpenStickerAdd = { showStickerDialog = true },
                    onOpenSectionOverlayPicker = { sec -> overlayPickerForSection = sec },
                    onImportSectionMainVideo = { secId -> launchSectionMainVideoImport(secId) },
                    onResizeSection = { secId, dur -> engine.resizeSectionDuration(secId, dur); bump() },
                    onReorderSection = { secId, idx -> engine.reorderSection(secId, idx); bump() },
                    onUpdateSection = { secId, log, upd -> engine.updateSection(secId, log, upd); bump() },
                    onRenameSection = { secId, title -> engine.renameSection(secId, title); bump() },
                    onDeleteSection = { secId -> engine.deleteSection(secId); bump() },
                    onMoveClipToSection = { clipId, targetSecId -> engine.moveClipToSection(clipId, targetSecId); bump() },
                    onAddNewSection = {
                        engine.addSection(kind = SectionKind.PLUS_INSERTION, durationMs = 40_000L)
                        bump()
                    },
                    onStartVoiceover = {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) showVoiceoverBar = !showVoiceoverBar else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onOpenSfxDialog = { showSfxDialog = true },
                    onImportBgMusic = { launchMediaImport(TrackType.BG_MUSIC) },
                    onSetAspectRatio = { engine.setAspectRatio(it); bump() }
                )

                // CapCut-Inspired Iconic Studio Bottom Tool Dock (preserves all 13 studio functions + pro tools)
                Surface(color = VePanel, border = BorderStroke(1.dp, VeBorder)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioDockTabButton("Edit", Icons.Default.ContentCut, VeBlue, activeStudioTool == StudioToolTab.EDIT) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.EDIT) StudioToolTab.NONE else StudioToolTab.EDIT
                        }
                        StudioDockTabButton("Template", Icons.Default.Dashboard, VePurple, showTemplateDialog) {
                            templateInitialKind = null
                            showTemplateDialog = true
                        }
                        StudioDockTabButton("Sections", Icons.Default.ViewCarousel, VeOrange, activeStudioTool == StudioToolTab.SECTIONS) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.SECTIONS) StudioToolTab.NONE else StudioToolTab.SECTIONS
                        }
                        StudioDockTabButton("Overlay", Icons.Default.Layers, Color(0xFF14B8A6), activeStudioTool == StudioToolTab.OVERLAY) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.OVERLAY) StudioToolTab.NONE else StudioToolTab.OVERLAY
                        }
                        StudioDockTabButton("Audio", Icons.Default.MusicNote, VeGreen, activeStudioTool == StudioToolTab.AUDIO) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.AUDIO) StudioToolTab.NONE else StudioToolTab.AUDIO
                        }
                        StudioDockTabButton("Text", Icons.Default.Title, VeGold, activeStudioTool == StudioToolTab.TEXT) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.TEXT) StudioToolTab.NONE else StudioToolTab.TEXT
                        }
                        StudioDockTabButton("Stickers", Icons.Default.EmojiEmotions, Color(0xFFEC4899), showStickerDialog) {
                            showStickerDialog = true
                        }
                        StudioDockTabButton("Color", Icons.Default.Tune, VeGold, activeStudioTool == StudioToolTab.COLOR) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.COLOR) StudioToolTab.NONE else StudioToolTab.COLOR
                        }
                        StudioDockTabButton("Filters", Icons.Default.AutoAwesome, VePurple, activeStudioTool == StudioToolTab.FILTERS) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.FILTERS) StudioToolTab.NONE else StudioToolTab.FILTERS
                        }
                        StudioDockTabButton("Effects", Icons.Default.AutoFixHigh, VeOrange, activeStudioTool == StudioToolTab.EFFECTS) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.EFFECTS) StudioToolTab.NONE else StudioToolTab.EFFECTS
                        }
                        StudioDockTabButton("Speed", Icons.Default.Speed, VeBlue, activeStudioTool == StudioToolTab.SPEED) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.SPEED) StudioToolTab.NONE else StudioToolTab.SPEED
                        }
                        StudioDockTabButton("Animate", Icons.Default.Animation, VeGreen, activeStudioTool == StudioToolTab.ANIMATE) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.ANIMATE) StudioToolTab.NONE else StudioToolTab.ANIMATE
                        }
                        StudioDockTabButton("Cutout", Icons.Default.Crop, Color(0xFF14B8A6), activeStudioTool == StudioToolTab.BG_MATTE) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.BG_MATTE) StudioToolTab.NONE else StudioToolTab.BG_MATTE
                        }
                        StudioDockTabButton("Track", Icons.Default.CenterFocusStrong, VeBlue, activeStudioTool == StudioToolTab.MOTION_TRACK) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.MOTION_TRACK) StudioToolTab.NONE else StudioToolTab.MOTION_TRACK
                        }
                        StudioDockTabButton("Keyframes", Icons.Default.Timeline, VeGold, activeStudioTool == StudioToolTab.KEYFRAMES) {
                            activeStudioTool = if (activeStudioTool == StudioToolTab.KEYFRAMES) StudioToolTab.NONE else StudioToolTab.KEYFRAMES
                        }
                        StudioDockTabButton("+Video", Icons.Default.VideoLibrary, VeBlue, false) {
                            launchMediaImport(TrackType.VIDEO)
                        }
                    }
                }
            }
        }

        // Optional PiP Floating Mini-Preview Window when OS PiP is unavailable or toggled
        if (pipFloatingMode && previewBitmap != null) {
            Surface(
                color = Color.Black,
                border = BorderStroke(1.5.dp, VeGold),
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 74.dp)
                    .width(154.dp)
                    .height(92.dp)
            ) {
                Box(Modifier.fillMaxSize()) {
                    previewBitmap?.let { bmp ->
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "PiP Mini", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                    IconButton(
                        onClick = { pipFloatingMode = false },
                        modifier = Modifier.align(Alignment.TopEnd).size(22.dp).background(Color(0xAA000000), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close PiP", tint = VeWhite, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

private fun tryEnterSystemPip(context: Context, aspectRatio: AspectRatioOption): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
    var ctx: Context? = context
    var activity: Activity? = null
    while (ctx is ContextWrapper) {
        if (ctx is Activity) {
            activity = ctx
            break
        }
        ctx = ctx.baseContext
    }
    if (activity == null) return false
    return try {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(aspectRatio.wRatio, aspectRatio.hRatio))
            .build()
        activity.enterPictureInPictureMode(params)
    } catch (_: Exception) {
        false
    }
}

@Composable
private fun StudioDockTabButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else VeCard,
        border = BorderStroke(1.dp, if (selected) accent else VeBorder),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .widthIn(min = 56.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) VeWhite else accent, modifier = Modifier.size(16.dp))
            Text(
                label,
                color = if (selected) VeWhite else VeMuted,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

private val VeAmber: Color @Composable get() = YtTheme.colors.warning

@Composable
private fun CustomEightTrackTimelineView(
    state: TimelineState,
    pxPerSec: Float,
    onZoomChange: (Float) -> Unit,
    onSeekPlayhead: (Long) -> Unit,
    onSelectClip: (String, Boolean) -> Unit,
    onMoveClip: (String, Long) -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onToggleTrackVisible: (TrackType) -> Unit,
    onToggleTrackLock: (TrackType) -> Unit,
    onToggleTrackMute: (TrackType) -> Unit,
    onSelectSection: (String, Boolean) -> Unit,
    onMoveSection: (String, Long) -> Unit,
    onResizeSection: (String, Long) -> Unit,
    onAddSection: () -> Unit,
    onOpenSectionOverlay: (TimelineSection) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val totalTimelineSec = max(180f, (state.totalDurationMs / 1000f) + 60f)
    val contentWidthDp = (totalTimelineSec * pxPerSec).dp
    val headerWidth = 104.dp
    val sections = remember(state.sections) { state.sections.sortedBy { it.startMs } }
    val latestPxPerSec by rememberUpdatedState(pxPerSec)

    Column(
        Modifier
            .fillMaxSize()
            .background(VeBg)
            // Two-finger pinch-to-zoom without hijacking 1-finger scrolling!
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) break
                        if (pressed >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                onZoomChange((latestPxPerSec * zoomChange).coerceIn(1.5f, 140f))
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
    ) {
        // Section Jump Bar + Zoom Controls
        Row(
            Modifier
                .fillMaxWidth()
                .background(VePanel)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sections.forEach { sec ->
                    val isSel = state.selectedSectionId == sec.id
                    val accent = if (sec.kind == SectionKind.PLUS_INSERTION) VeOrange else VeBlue
                    Surface(
                        color = if (isSel) accent.copy(alpha = 0.28f) else VeCard,
                        border = BorderStroke(1.dp, if (isSel) VeWhite else accent),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable {
                            onSelectSection(sec.id, true)
                            val targetPx = with(density) { ((sec.startMs / 1000f) * pxPerSec).dp.toPx() }.toInt()
                            scope.launch { horizontalScroll.animateScrollTo(targetPx) }
                        }
                    ) {
                        Text(
                            "${sec.code} ${TimelineTimeUtil.formatMinSec(sec.startMs)}",
                            color = if (isSel) VeWhite else accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onAddSection,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                    modifier = Modifier.height(24.dp)
                ) { Text("+ SE${sections.size + 1}", color = VeGold, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onZoomChange((pxPerSec * 0.65f).coerceAtLeast(1.5f)) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) { Text("-", color = VeWhite, fontSize = 12.sp) }
                Text("${pxPerSec.toInt()}px/s", color = VeGold, fontSize = 10.sp)
                OutlinedButton(
                    onClick = { onZoomChange((pxPerSec * 1.4f).coerceAtMost(140f)) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) { Text("+", color = VeWhite, fontSize = 12.sp) }
            }
        }

        // Synchronized Continuous Horizontal Sections Lane (SE1 | SE2 | SE3 | SE4 | SE5+)
        Row(Modifier.fillMaxWidth().height(34.dp).background(YtTheme.colors.surfaceSubtle)) {
            Box(Modifier.width(headerWidth).fillMaxHeight().background(VePanel), contentAlignment = Alignment.Center) {
                Text("SECTIONS", color = VeOrange, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll)
            ) {
                Box(Modifier.width(contentWidthDp).fillMaxHeight()) {
                    val pxPerSecRaw = with(density) { pxPerSec.dp.toPx() }
                    sections.forEach { sec ->
                        val isSel = state.selectedSectionId == sec.id
                        val accent = if (sec.kind == SectionKind.PLUS_INSERTION) VeOrange else VeBlue
                        val xDp = ((sec.startMs / 1000f) * pxPerSec).dp
                        val wDp = (((sec.durationMs / 1000f) * pxPerSec).coerceAtLeast(36f)).dp
                        var dragMovePx by remember(sec.id, sec.startMs) { mutableFloatStateOf(0f) }
                        var dragResizePx by remember(sec.id, sec.durationMs) { mutableFloatStateOf(0f) }

                        Surface(
                            color = accent.copy(alpha = if (isSel) 0.36f else 0.20f),
                            border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) VeWhite else accent),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .offset(x = xDp, y = 2.dp)
                                .width(wDp)
                                .height(30.dp)
                                .pointerInput(sec.id) {
                                    detectTapGestures(
                                        onTap = { onSelectSection(sec.id, false) },
                                        onDoubleTap = { onOpenSectionOverlay(sec) }
                                    )
                                }
                                .pointerInput(sec.id, pxPerSecRaw) {
                                    detectDragGestures(
                                        onDragStart = { dragMovePx = 0f; onSelectSection(sec.id, false) },
                                        onDragEnd = {
                                            val deltaMs = ((dragMovePx / pxPerSecRaw) * 1000f).toLong()
                                            onMoveSection(sec.id, (sec.startMs + deltaMs).coerceAtLeast(0L))
                                            dragMovePx = 0f
                                        },
                                        onDragCancel = { dragMovePx = 0f }
                                    ) { change, drag ->
                                        change.consume()
                                        dragMovePx += drag.x
                                    }
                                }
                        ) {
                            Row(
                                Modifier.fillMaxSize().padding(start = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${sec.code} (${TimelineTimeUtil.formatMinSec(sec.startMs)}–${TimelineTimeUtil.formatMinSec(sec.endMs)})",
                                    color = VeWhite,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(12.dp)
                                        .fillMaxHeight()
                                        .background(accent.copy(alpha = 0.75f))
                                        .pointerInput(sec.id, pxPerSecRaw) {
                                            detectDragGestures(
                                                onDragStart = { dragResizePx = 0f },
                                                onDragEnd = {
                                                    val deltaMs = ((dragResizePx / pxPerSecRaw) * 1000f).toLong()
                                                    onResizeSection(sec.id, (sec.durationMs + deltaMs).coerceAtLeast(1000L))
                                                    dragResizePx = 0f
                                                },
                                                onDragCancel = { dragResizePx = 0f }
                                            ) { change, drag ->
                                                change.consume()
                                                dragResizePx += drag.x
                                            }
                                        }
                                )
                            }
                        }
                    }
                    val playXDp = ((state.playheadMs / 1000f) * pxPerSec).dp
                    Box(Modifier.offset(x = playXDp).width(2.dp).fillMaxHeight().background(VeRed))
                }
            }
        }

        // Time Ruler
        Row(Modifier.fillMaxWidth().height(24.dp).background(YtTheme.colors.surfaceElevated)) {
            Box(Modifier.width(headerWidth).fillMaxHeight().background(VePanel), contentAlignment = Alignment.Center) {
                Text(TimelineTimeUtil.formatMinSecFrame(state.playheadMs, state.fps), color = VeGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScroll)
            ) {
                val pxPerSecRaw = with(density) { pxPerSec.dp.toPx() }
                val rulerTickColor = VeMuted
                val rulerPlayheadColor = VeRed
                Canvas(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .pointerInput(pxPerSecRaw) {
                            detectTapGestures { offset ->
                                val ms = ((offset.x / pxPerSecRaw) * 1000f).toLong().coerceAtLeast(0L)
                                onSeekPlayhead(ms)
                            }
                        }
                ) {
                    val stepSec = when {
                        pxPerSec >= 35f -> 5
                        pxPerSec >= 10f -> 15
                        else -> 30
                    }
                    var s = 0
                    while (s <= totalTimelineSec.toInt()) {
                        val x = s * pxPerSecRaw
                        drawLine(rulerTickColor, Offset(x, size.height * 0.45f), Offset(x, size.height), strokeWidth = 1.5f)
                        s += stepSec
                    }
                    val playX = (state.playheadMs / 1000f) * pxPerSecRaw
                    drawLine(rulerPlayheadColor, Offset(playX, 0f), Offset(playX, size.height), strokeWidth = 3f)
                }
            }
        }

        // Exact 8 Tracks (TEMPLATE -> VIDEO -> BG_MUSIC -> SFX -> TEXT -> STICKER -> OVERLAY -> EFFECT)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
        ) {
            state.tracks.sortedBy { it.trackType.order }.forEach { trackCfg ->
                val tt = trackCfg.trackType
                val trackColor = when (tt) {
                    TrackType.TEMPLATE -> VePurple
                    TrackType.VIDEO -> VeBlue
                    TrackType.BG_MUSIC -> VeGreen
                    TrackType.SFX -> VeOrange
                    TrackType.TEXT -> VeGold
                    TrackType.STICKER -> Color(0xFFEC4899)
                    TrackType.OVERLAY -> Color(0xFF14B8A6)
                    TrackType.EFFECT -> Color(0xFF8B5CF6)
                }
                val trackClips = state.clips.filter { it.trackType == tt }.sortedBy { it.startMs }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(VeBg)
                ) {
                    // Left Track Header with Visibility, Lock, Mute
                    Surface(
                        color = VePanel,
                        border = BorderStroke(0.5.dp, VeBorder),
                        modifier = Modifier.width(headerWidth).fillMaxHeight()
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${tt.order + 1}. ${tt.label}",
                                color = trackColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(
                                    if (trackCfg.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Vis",
                                    tint = if (trackCfg.visible) VeWhite else VeMuted,
                                    modifier = Modifier.size(15.dp).clickable { onToggleTrackVisible(tt) }
                                )
                                Icon(
                                    if (trackCfg.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Lock",
                                    tint = if (trackCfg.locked) VeAmber else VeMuted,
                                    modifier = Modifier.size(15.dp).clickable { onToggleTrackLock(tt) }
                                )
                                Icon(
                                    if (trackCfg.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (trackCfg.muted) VeRed else VeMuted,
                                    modifier = Modifier.size(15.dp).clickable { onToggleTrackMute(tt) }
                                )
                            }
                        }
                    }

                    // Track Lane + Draggable & Trimmable Clips
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScroll)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(contentWidthDp)
                                .fillMaxHeight()
                                .background(YtTheme.colors.surfaceSubtle)
                        ) {
                            val pxPerSecRaw = with(density) { pxPerSec.dp.toPx() }

                            trackClips.forEach { clip ->
                                val selected = state.selectedClipIds.contains(clip.id)
                                val xDp = ((clip.startMs / 1000f) * pxPerSec).dp
                                val wDp = (((clip.durationMs / 1000f) * pxPerSec).coerceAtLeast(34f)).dp
                                var dragAccumPx by remember(clip.id, clip.startMs) { mutableFloatStateOf(0f) }
                                var trimLeftPx by remember(clip.id, clip.startMs) { mutableFloatStateOf(0f) }
                                var trimRightPx by remember(clip.id, clip.endMs) { mutableFloatStateOf(0f) }

                                Surface(
                                    color = trackColor.copy(alpha = if (selected) 0.42f else 0.24f),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) VeWhite else trackColor),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .offset(x = xDp, y = 4.dp)
                                        .width(wDp)
                                        .height(40.dp)
                                        .pointerInput(clip.id, trackCfg.locked, pxPerSecRaw) {
                                            detectTapGestures { onSelectClip(clip.id, false) }
                                        }
                                        .pointerInput(clip.id, trackCfg.locked, pxPerSecRaw) {
                                            if (!trackCfg.locked) {
                                                detectDragGestures(
                                                    onDragStart = { dragAccumPx = 0f; onSelectClip(clip.id, false) },
                                                    onDragEnd = {
                                                        val deltaMs = ((dragAccumPx / pxPerSecRaw) * 1000f).toLong()
                                                        onMoveClip(clip.id, (clip.startMs + deltaMs).coerceAtLeast(0L))
                                                        dragAccumPx = 0f
                                                    },
                                                    onDragCancel = { dragAccumPx = 0f }
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    dragAccumPx += dragAmount.x
                                                }
                                            }
                                        }
                                ) {
                                    Box(Modifier.fillMaxSize()) {
                                        if (clip.waveformPeaks.isNotEmpty()) {
                                            Canvas(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp)) {
                                                val barW = (size.width / clip.waveformPeaks.size).coerceAtLeast(1.5f)
                                                clip.waveformPeaks.forEachIndexed { idx, amp ->
                                                    val h = amp * size.height * 0.7f
                                                    drawRect(
                                                        color = trackColor.copy(alpha = 0.55f),
                                                        topLeft = Offset(idx * barW, size.height - h),
                                                        size = Size((barW * 0.65f).coerceAtLeast(1f), h)
                                                    )
                                                }
                                            }
                                        }

                                        // Left & Right Trim Handles when clip is selected and track unlocked
                                        if (selected && !trackCfg.locked) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .width(10.dp)
                                                    .fillMaxHeight()
                                                    .background(VeWhite.copy(alpha = 0.85f))
                                                    .pointerInput(clip.id, pxPerSecRaw) {
                                                        detectDragGestures(
                                                            onDragStart = { trimLeftPx = 0f },
                                                            onDragEnd = {
                                                                val deltaMs = ((trimLeftPx / pxPerSecRaw) * 1000f).toLong()
                                                                val nextStart = (clip.startMs + deltaMs).coerceIn(0L, clip.endMs - 300L)
                                                                onTrimClip(clip.id, nextStart, clip.endMs)
                                                                trimLeftPx = 0f
                                                            },
                                                            onDragCancel = { trimLeftPx = 0f }
                                                        ) { change, drag ->
                                                            change.consume()
                                                            trimLeftPx += drag.x
                                                        }
                                                    }
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(10.dp)
                                                    .fillMaxHeight()
                                                    .background(VeWhite.copy(alpha = 0.85f))
                                                    .pointerInput(clip.id, pxPerSecRaw) {
                                                        detectDragGestures(
                                                            onDragStart = { trimRightPx = 0f },
                                                            onDragEnd = {
                                                                val deltaMs = ((trimRightPx / pxPerSecRaw) * 1000f).toLong()
                                                                val nextEnd = max(clip.startMs + 300L, clip.endMs + deltaMs)
                                                                onTrimClip(clip.id, clip.startMs, nextEnd)
                                                                trimRightPx = 0f
                                                            },
                                                            onDragCancel = { trimRightPx = 0f }
                                                        ) { change, drag ->
                                                            change.consume()
                                                            trimRightPx += drag.x
                                                        }
                                                    }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .padding(horizontal = if (selected) 13.dp else 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                "${clip.name} (${TimelineTimeUtil.formatMinSec(clip.durationMs)})",
                                                color = VeWhite,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (clip.keyframes.isNotEmpty()) {
                                                Text("◆${clip.keyframes.size}", color = VeGold, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                            if (clip.speedCurvePreset != SpeedCurvePreset.UNIFORM || clip.speed != 1.0f) {
                                                Text("⚡", color = VeBlue, fontSize = 8.sp)
                                            }
                                            if (clip.motionTrackEnabled) {
                                                Text("◎", color = VeGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // Playhead vertical line
                            val playXDp = ((state.playheadMs / 1000f) * pxPerSec).dp
                            Box(
                                modifier = Modifier
                                    .offset(x = playXDp)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(VeRed)
                            )
                        }
                    }
                }
                HorizontalDivider(color = VeBorder.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun LeftToolButtonsColumn(
    onTemplateAdd: () -> Unit,
    onMediaVideo: () -> Unit,
    onAudioMusic: () -> Unit,
    onAddSfx: () -> Unit,
    onAddText: () -> Unit,
    onAddSticker: () -> Unit,
    onAddEffect: () -> Unit
) {
    val btns = listOf(
        Triple("Template", VePurple, onTemplateAdd),
        Triple("Media", VeBlue, onMediaVideo),
        Triple("BG Music", VeGreen, onAudioMusic),
        Triple("SFX", VeOrange, onAddSfx),
        Triple("Text", VeGold, onAddText),
        Triple("Stickers", Color(0xFFEC4899), onAddSticker),
        Triple("Effects", Color(0xFF8B5CF6), onAddEffect)
    )
    btns.forEach { (label, accent, action) ->
        Surface(
            color = VeCard,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().clickable { action() }
        ) {
            Text(
                label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }
}
