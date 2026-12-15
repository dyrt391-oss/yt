package com.yt.App.youtube.record

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.text.format.DateFormat
import android.view.TextureView
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.yt.App.data.YouTubeRecordProjectEntity
import com.yt.App.data.YtDao
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val StudioNavyBg: Color @Composable get() = YtTheme.colors.background
private val StudioCharcoal: Color @Composable get() = YtTheme.colors.surface
private val StudioCard: Color @Composable get() = YtTheme.colors.surfaceElevated
private val StudioGold: Color @Composable get() = YtTheme.colors.primary
private val StudioCream: Color @Composable get() = YtTheme.colors.onBackground
private val StudioWhite: Color @Composable get() = YtTheme.colors.onSurface
private val StudioMuted: Color @Composable get() = YtTheme.colors.textMuted
private val StudioBorder: Color @Composable get() = YtTheme.colors.border
private val StudioRed: Color @Composable get() = YtTheme.colors.error
private val StudioGreen: Color @Composable get() = YtTheme.colors.success
private val StudioBlue: Color @Composable get() = YtTheme.colors.info
private val StudioAmber: Color @Composable get() = YtTheme.colors.warning

private enum class RecordStudioTab(val title: String) {
    LIBRARY("Library"),
    PDF_EXTRACT("PDF & Text"),
    SCRIPT("Script & Pauses"),
    TELEPROMPTER("Teleprompter"),
    ENHANCE_EXPORT("Enhance & Export")
}

@Composable
fun YouTubeRecordScreen(dao: YtDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val projects by dao.observeYouTubeRecordProjects().collectAsState(initial = emptyList())

    val audioEngine = remember { StudioAudioEngine(context) }
    val audioState by audioEngine.state.collectAsState()

    val cameraRecorder = remember { CameraVideoRecorder(context) }
    val cameraState by cameraRecorder.state.collectAsState()

    var activeTab by remember { mutableStateOf(RecordStudioTab.LIBRARY) }
    var currentProject by remember { mutableStateOf<YouTubeRecordProjectEntity?>(null) }

    var projectTitle by remember { mutableStateOf("Untitled Amharic Narration") }
    var pdfUriString by remember { mutableStateOf("") }
    var pdfName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageRatios by remember { mutableStateOf<List<Float>>(emptyList()) }
    var hasScannedPages by remember { mutableStateOf(false) }
    var extractedText by remember { mutableStateOf("") }

    var originalSegments by remember { mutableStateOf<List<ScriptSegment>>(emptyList()) }
    var recapSegments by remember { mutableStateOf<List<ScriptSegment>>(emptyList()) }
    var activeScriptMode by remember { mutableStateOf(ScriptMode.RECAP) }

    // Teleprompter state (Segment Auto-Pause + Smooth Continuous Upward Auto-Scroll + 3-Line Stage)
    var currentSegmentIndex by remember { mutableIntStateOf(0) }
    var currentLineIndex by remember { mutableIntStateOf(0) }
    var teleprompterRunning by remember { mutableStateOf(false) }
    var segmentProgress by remember { mutableFloatStateOf(0f) }
    var pauseRemainingSec by remember { mutableFloatStateOf(0f) }
    var inAutoPause by remember { mutableStateOf(false) }
    var autoPauseEnabled by remember { mutableStateOf(true) }
    var scrollSpeed by remember { mutableFloatStateOf(1.0f) }
    var fontSizeSp by remember { mutableIntStateOf(28) }
    var textAlignment by remember { mutableStateOf("CENTER") }
    var darkPrompterBg by remember { mutableStateOf(true) }
    var fullScreenPrompter by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showTypographySheet by remember { mutableStateOf(false) }
    var libraryFilter by remember { mutableStateOf("ALL") } // ALL | RECENT | SCRIPTS | RECORDED
    var libraryQuery by remember { mutableStateOf("") }

    // Continuous smooth scroll state
    val continuousScrollState = rememberScrollState()
    var continuousRunning by remember { mutableStateOf(false) }

    // Persistent Reader, PDF View, Typography & Camera Settings
    var readerPrefs by remember { mutableStateOf(RecordReaderSettings()) }

    // Camera live timer & video preview dialog
    var camLiveElapsedMs by remember { mutableLongStateOf(0L) }
    var showVideoPreviewDialog by remember { mutableStateOf(false) }

    // Enhancement & processing state
    var enhancementSettings by remember { mutableStateOf(VoiceEnhancementSettings()) }
    var enhancementBusy by remember { mutableStateOf(false) }
    var enhancementProgress by remember { mutableFloatStateOf(0f) }
    var pdfBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var editHistory by remember { mutableStateOf<List<String>>(emptyList()) }

    // Modals, Countdown, Reading Mode & Font Library state
    var deleteCandidateProject by remember { mutableStateOf<YouTubeRecordProjectEntity?>(null) }
    var confirmDeleteAudio by remember { mutableStateOf(false) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var scannedHighContrast by remember { mutableStateOf(false) }
    var compareSideBySide by remember { mutableStateOf(false) }
    var editingSegment by remember { mutableStateOf<ScriptSegment?>(null) }
    var pageJumpInput by remember { mutableStateOf("1") }
    var previewStyledReader by remember { mutableStateOf(false) }
    var originalPdfAutoScroll by remember { mutableStateOf(false) }
    var slidingThreeLineFlow by remember { mutableStateOf(true) }
    var countdownRemaining by remember { mutableIntStateOf(0) }
    var savedCustomFonts by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(Unit) {
        savedCustomFonts = withContext(Dispatchers.IO) {
            File(context.filesDir, "yt_fonts")
                .takeIf { it.exists() }
                ?.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
                ?.sortedByDescending { it.lastModified() }
                ?: emptyList()
        }
    }

    val pdfListState = rememberLazyListState()

    val activeSegments: List<ScriptSegment> =
        if (activeScriptMode == ScriptMode.RECAP) recapSegments else originalSegments

    val lineItems = remember(extractedText, activeSegments, activeScriptMode) {
        val hasExplicitMarkers = Regex("""(?:line\s*\d{1,4}\s*[-:—–.)])""", RegexOption.IGNORE_CASE).containsMatchIn(extractedText)
        val rawSrc = if (activeScriptMode == ScriptMode.ORIGINAL || hasExplicitMarkers) {
            extractedText.ifBlank { activeSegments.joinToString("\n") { it.text } }
        } else {
            activeSegments.joinToString("\n") { it.text }.ifBlank { extractedText }
        }
        AmharicScriptOrganizer.parseLineNumberedScript(rawSrc)
    }

    val resolvedFontFamily = remember(readerPrefs.fontPreset, readerPrefs.customFontPath) {
        when (readerPrefs.fontPreset) {
            ReaderFontPreset.SERIF -> FontFamily.Serif
            ReaderFontPreset.SANS -> FontFamily.SansSerif
            ReaderFontPreset.MONO -> FontFamily.Monospace
            ReaderFontPreset.CUSTOM_TTF -> {
                val f = readerPrefs.customFontPath.takeIf { it.isNotBlank() }?.let { File(it) }
                if (f != null && f.exists()) {
                    try {
                        FontFamily(Typeface.createFromFile(f))
                    } catch (_: Exception) {
                        FontFamily.Default
                    }
                } else FontFamily.Default
            }
            ReaderFontPreset.DEFAULT -> FontFamily.Default
        }
    }

    fun pushHistory(entry: String) {
        val stamp = DateFormat.format("HH:mm:ss", Date()).toString()
        editHistory = (listOf("$stamp · $entry") + editHistory).take(25)
    }

    fun persistCurrentProject(silent: Boolean = false) {
        scope.launch {
            val existing = currentProject
            val now = System.currentTimeMillis()
            val syncedPrefs = readerPrefs.copy(
                lastContinuousScrollPx = continuousScrollState.value,
                lastPdfPage = readerPrefs.lastPdfPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            )
            readerPrefs = syncedPrefs
            val histArr = JSONArray().apply { editHistory.forEach { put(it) } }.toString()
            val mergedJson = RecordReaderSettings.mergeToEnhancementJson(enhancementSettings, syncedPrefs)
            val entity = YouTubeRecordProjectEntity(
                id = existing?.id ?: 0L,
                title = projectTitle.ifBlank { "Untitled Narration" },
                pdfUri = pdfUriString,
                pdfName = pdfName,
                pageCount = pageCount,
                extractedText = extractedText,
                originalScriptJson = AmharicScriptOrganizer.segmentsToJson(originalSegments),
                recapScriptJson = AmharicScriptOrganizer.segmentsToJson(recapSegments),
                activeScriptMode = activeScriptMode.name,
                audioRawPath = audioState.rawFilePath.ifBlank { existing?.audioRawPath ?: "" },
                audioEnhancedPath = audioState.enhancedFilePath.ifBlank { existing?.audioEnhancedPath ?: "" },
                durationMs = max(audioState.durationMs, existing?.durationMs ?: 0L),
                lastSegmentIndex = if (readerPrefs.teleprompterMode == TeleprompterScrollMode.THREE_LINE_STAGE) {
                    currentLineIndex.coerceIn(0, (lineItems.size - 1).coerceAtLeast(0))
                } else {
                    currentSegmentIndex.coerceIn(0, (activeSegments.size - 1).coerceAtLeast(0))
                },
                autoPauseEnabled = autoPauseEnabled,
                scrollSpeed = scrollSpeed,
                fontSizeSp = fontSizeSp,
                textAlignment = textAlignment,
                darkTheme = darkPrompterBg,
                enhancementSettingsJson = mergedJson,
                editHistoryJson = histArr,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            val savedId = dao.upsertYouTubeRecordProject(entity)
            currentProject = entity.copy(id = savedId)
            if (!silent) statusMessage = "Project & reading position saved."
        }
    }

    // Load PDF page ratios whenever PDF URI changes
    LaunchedEffect(pdfUriString) {
        if (pdfUriString.isNotBlank()) {
            val (cnt, ratios) = AmharicPdfExtractor.getPdfPageCountAndRatios(context, Uri.parse(pdfUriString))
            if (cnt > 0) {
                pageCount = max(pageCount, cnt)
                pageRatios = ratios
            }
        } else {
            pageRatios = emptyList()
        }
    }

    // Track last visible PDF page for reading position persistence
    LaunchedEffect(pdfListState) {
        snapshotFlow { pdfListState.firstVisibleItemIndex }.collect { idx ->
            if (readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF && idx != readerPrefs.lastPdfPage) {
                readerPrefs = readerPrefs.copy(lastPdfPage = idx)
            }
        }
    }

    // Permission launchers
    var pendingRecordAfterPermission by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingRecordAfterPermission) {
            pendingRecordAfterPermission = false
            val pid = currentProject?.id ?: System.currentTimeMillis()
            audioEngine.startRecording(pid) {
                teleprompterRunning = false
                continuousRunning = false
            }
            if (readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS) {
                continuousRunning = true
            } else if (activeSegments.isNotEmpty()) {
                teleprompterRunning = true
            }
        } else if (!granted) {
            pendingRecordAfterPermission = false
            statusMessage = "Microphone permission is required to record voice."
        }
    }

    var pendingCameraAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val cameraAndMicPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val camOk = grants[Manifest.permission.CAMERA] == true
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true
        if (camOk && micOk) {
            pendingCameraAction?.invoke()
        } else {
            statusMessage = "Camera & Microphone permissions are required for video recording."
        }
        pendingCameraAction = null
    }

    fun hasCameraAndMicPerms(): Boolean {
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        return cam && mic
    }

    // Custom font (.ttf / .otf) picker with saved local font library
    val customFontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val fontDir = File(context.filesDir, "yt_fonts").apply { mkdirs() }
                    val rawName = (uri.lastPathSegment?.substringAfterLast('/') ?: "custom_font.ttf")
                        .replace(Regex("[^A-Za-z0-9._\\-]"), "_")
                    val stampedName = if (rawName.endsWith(".ttf", true) || rawName.endsWith(".otf", true)) {
                        "${System.currentTimeMillis() % 10000}_$rawName"
                    } else {
                        "font_${System.currentTimeMillis()}.ttf"
                    }
                    val outFile = File(fontDir, stampedName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                    val allFonts = fontDir.listFiles()
                        ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
                        ?.sortedByDescending { it.lastModified() }
                        ?: emptyList()
                    withContext(Dispatchers.Main) {
                        savedCustomFonts = allFonts
                        readerPrefs = readerPrefs.copy(
                            fontPreset = ReaderFontPreset.CUSTOM_TTF,
                            customFontPath = outFile.absolutePath
                        )
                        persistCurrentProject(silent = true)
                        statusMessage = "Loaded custom font: $rawName"
                    }
                } catch (_: Exception) {
                    withContext(Dispatchers.Main) { statusMessage = "Could not load selected font file." }
                }
            }
        }
    }

    fun loadProjectIntoStudio(p: YouTubeRecordProjectEntity) {
        currentProject = p
        projectTitle = p.title
        pdfUriString = p.pdfUri
        pdfName = p.pdfName
        pageCount = p.pageCount
        extractedText = p.extractedText
        originalSegments = AmharicScriptOrganizer.jsonToSegments(p.originalScriptJson)
        recapSegments = AmharicScriptOrganizer.jsonToSegments(p.recapScriptJson)
        activeScriptMode = if (p.activeScriptMode == ScriptMode.ORIGINAL.name) ScriptMode.ORIGINAL else ScriptMode.RECAP
        val targetSegs = if (activeScriptMode == ScriptMode.RECAP) recapSegments else originalSegments
        currentSegmentIndex = p.lastSegmentIndex.coerceIn(0, (targetSegs.size - 1).coerceAtLeast(0))
        currentLineIndex = p.lastSegmentIndex.coerceAtLeast(0)
        autoPauseEnabled = p.autoPauseEnabled
        scrollSpeed = p.scrollSpeed.coerceIn(0.4f, 2.5f)
        fontSizeSp = p.fontSizeSp.coerceIn(16, 56)
        textAlignment = p.textAlignment
        darkPrompterBg = p.darkTheme
        enhancementSettings = VoiceEnhancementSettings.fromJson(p.enhancementSettingsJson)
        val loadedPrefs = RecordReaderSettings.fromEnhancementJson(p.enhancementSettingsJson)
        readerPrefs = loadedPrefs
        editHistory = try {
            val arr = JSONArray(p.editHistoryJson)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
        audioEngine.loadExistingProjectAudio(p.audioRawPath, p.audioEnhancedPath, p.durationMs)
        teleprompterRunning = false
        continuousRunning = false
        inAutoPause = false
        segmentProgress = 0f
        activeTab = RecordStudioTab.TELEPROMPTER
        scope.launch {
            delay(80L)
            if (loadedPrefs.lastContinuousScrollPx > 0) {
                continuousScrollState.scrollTo(loadedPrefs.lastContinuousScrollPx)
            }
            if (loadedPrefs.lastPdfPage > 0) {
                pdfListState.scrollToItem(loadedPrefs.lastPdfPage)
            }
        }
    }

    // Cleanup on leave
    DisposableEffect(Unit) {
        onDispose {
            if (audioEngine.state.value.status == StudioRecordingStatus.RECORDING) {
                audioEngine.stopRecording()
            }
            audioEngine.release()
            cameraRecorder.release()
            AmharicPdfExtractor.clearPageCache()
        }
    }

    // Camera live timer ticker
    LaunchedEffect(cameraState.status) {
        if (cameraState.status == CameraRecStatus.RECORDING) {
            while (cameraState.status == CameraRecStatus.RECORDING) {
                camLiveElapsedMs = cameraRecorder.currentRecordedElapsedMs()
                delay(150L)
            }
        } else {
            camLiveElapsedMs = cameraState.elapsedMs
        }
    }

    // PDF Picker
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            pdfBusy = true
            scope.launch {
                AmharicPdfExtractor.clearPageCache()
                val res = AmharicPdfExtractor.extractFromUri(context, uri)
                val (_, ratios) = AmharicPdfExtractor.getPdfPageCountAndRatios(context, uri)
                pdfUriString = uri.toString()
                pdfName = uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
                if (projectTitle.startsWith("Untitled") || projectTitle.startsWith("New Script")) {
                    projectTitle = pdfName.removeSuffix(".pdf")
                }
                pageCount = res.pageCount
                pageRatios = ratios
                hasScannedPages = res.hasScannedPages
                extractedText = res.combinedText
                pushHistory("Imported PDF: $pdfName ($pageCount pages)")
                val organized = AmharicScriptOrganizer.organize(extractedText)
                originalSegments = organized.originalSegments
                recapSegments = organized.recapSegments
                currentSegmentIndex = 0
                segmentProgress = 0f
                inAutoPause = false
                readerPrefs = readerPrefs.copy(
                    lastPdfPage = 0,
                    lastContinuousScrollPx = 0,
                    pdfViewMode = if (res.combinedText.isBlank() || res.hasScannedPages) PdfViewMode.ORIGINAL_PDF else PdfViewMode.READING
                )
                continuousScrollState.scrollTo(0)
                pdfBusy = false
                persistCurrentProject(silent = true)
                activeTab = RecordStudioTab.PDF_EXTRACT
                statusMessage = "Loaded ${res.pageCount} PDF page(s) · ${recapSegments.size} segments ready."
            }
        }
    }

    // WAV / M4A SAF Export launchers
    val wavExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = audioEngine.exportWavToUri(uri, useEnhanced = audioState.playingEnhanced)
                statusMessage = if (ok) "Exported WAV audio successfully." else "WAV export failed."
            }
        }
    }

    val m4aExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/mp4")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = audioEngine.exportM4aToUri(uri, useEnhanced = audioState.playingEnhanced)
                statusMessage = if (ok) "Exported AAC/M4A audio successfully." else "M4A export failed."
            }
        }
    }

    // Mode 1: Smooth Frame-Accurate Continuous Upward Auto-Scroll Loop
    val liveContinuousSpeed by rememberUpdatedState(readerPrefs.continuousSpeedPxPerSec)
    LaunchedEffect(continuousRunning, readerPrefs.teleprompterMode) {
        if (!continuousRunning || readerPrefs.teleprompterMode != TeleprompterScrollMode.CONTINUOUS) return@LaunchedEffect
        var lastNanos = 0L
        var subPx = 0f
        while (continuousRunning && readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.08f)
                    subPx += liveContinuousSpeed * dtSec
                    val wholePx = subPx.toInt()
                    if (wholePx >= 1) {
                        val consumed = continuousScrollState.dispatchRawDelta(wholePx.toFloat())
                        subPx -= wholePx
                        if (consumed == 0f && continuousScrollState.maxValue > 0 && continuousScrollState.value >= continuousScrollState.maxValue) {
                            continuousRunning = false
                        }
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    // Mode 2: Preserved Synchronized Segment + Auto-Pause Clock Loop
    LaunchedEffect(teleprompterRunning, currentSegmentIndex, activeSegments.size, scrollSpeed, autoPauseEnabled, readerPrefs.teleprompterMode) {
        if (!teleprompterRunning || readerPrefs.teleprompterMode != TeleprompterScrollMode.SEGMENT_PAUSE || activeSegments.isEmpty()) {
            return@LaunchedEffect
        }
        val idx = currentSegmentIndex.coerceIn(0, activeSegments.lastIndex)
        val seg = activeSegments[idx]
        val stepTickMs = 50L
        val effectiveSpeechMs = (seg.estimatedSpeechMs / scrollSpeed.coerceIn(0.4f, 2.5f)).toLong().coerceAtLeast(900L)

        if (!inAutoPause) {
            var elapsedMs = (segmentProgress * effectiveSpeechMs).toLong()
            while (teleprompterRunning && !inAutoPause && elapsedMs < effectiveSpeechMs) {
                delay(stepTickMs)
                elapsedMs += stepTickMs
                segmentProgress = (elapsedMs.toFloat() / effectiveSpeechMs.toFloat()).coerceIn(0f, 1f)
            }
            if (!teleprompterRunning) return@LaunchedEffect

            val pauseSec = if (autoPauseEnabled) seg.pauseSeconds else 0f
            if (pauseSec > 0.05f) {
                inAutoPause = true
                pauseRemainingSec = pauseSec
                while (teleprompterRunning && pauseRemainingSec > 0f) {
                    delay(stepTickMs)
                    pauseRemainingSec = (pauseRemainingSec - (stepTickMs / 1000f)).coerceAtLeast(0f)
                }
                inAutoPause = false
            }
            if (teleprompterRunning) {
                if (idx < activeSegments.lastIndex) {
                    currentSegmentIndex = idx + 1
                    segmentProgress = 0f
                } else {
                    teleprompterRunning = false
                    segmentProgress = 1f
                }
            }
        }
    }

    // Mode 3: 3-Line Stage Auto-Advance Loop
    LaunchedEffect(teleprompterRunning, currentLineIndex, lineItems.size, scrollSpeed, autoPauseEnabled, readerPrefs.teleprompterMode) {
        if (!teleprompterRunning || readerPrefs.teleprompterMode != TeleprompterScrollMode.THREE_LINE_STAGE || lineItems.isEmpty()) {
            return@LaunchedEffect
        }
        val idx = currentLineIndex.coerceIn(0, lineItems.lastIndex)
        val line = lineItems[idx]
        val stepTickMs = 50L
        val effectiveSpeechMs = (line.estimatedSpeechMs / scrollSpeed.coerceIn(0.4f, 2.5f)).toLong().coerceAtLeast(900L)

        if (!inAutoPause) {
            var elapsedMs = (segmentProgress * effectiveSpeechMs).toLong()
            while (teleprompterRunning && !inAutoPause && elapsedMs < effectiveSpeechMs) {
                delay(stepTickMs)
                elapsedMs += stepTickMs
                segmentProgress = (elapsedMs.toFloat() / effectiveSpeechMs.toFloat()).coerceIn(0f, 1f)
            }
            if (!teleprompterRunning) return@LaunchedEffect

            val isEndOfTriplet = (idx + 1) % 3 == 0
            val pauseSec = if (autoPauseEnabled) (if (isEndOfTriplet) 1.3f else 0.4f) else 0f
            if (pauseSec > 0.05f && idx < lineItems.lastIndex) {
                inAutoPause = true
                pauseRemainingSec = pauseSec
                while (teleprompterRunning && pauseRemainingSec > 0f) {
                    delay(stepTickMs)
                    pauseRemainingSec = (pauseRemainingSec - (stepTickMs / 1000f)).coerceAtLeast(0f)
                }
                inAutoPause = false
            }
            if (teleprompterRunning) {
                if (idx < lineItems.lastIndex) {
                    currentLineIndex = idx + 1
                    segmentProgress = 0f
                } else {
                    teleprompterRunning = false
                    segmentProgress = 1f
                }
            }
        }
    }

    // Smooth Pre-fetch of next PDF page ahead of scroll so page continuation never flickers
    val approxPdfPageIdx = remember(continuousScrollState.value, continuousScrollState.maxValue, pageCount) {
        if (pageCount <= 1 || continuousScrollState.maxValue <= 0) 0
        else {
            val frac = continuousScrollState.value.toFloat() / continuousScrollState.maxValue.toFloat()
            (frac * pageCount).toInt().coerceIn(0, pageCount - 1)
        }
    }
    LaunchedEffect(pdfUriString, approxPdfPageIdx, readerPrefs.lastPdfPage, scannedHighContrast) {
        if (pdfUriString.isNotBlank() && pageCount > 1) {
            val uri = Uri.parse(pdfUriString)
            val targetNext = (max(approxPdfPageIdx, readerPrefs.lastPdfPage) + 1).coerceAtMost(pageCount - 1)
            AmharicPdfExtractor.prefetchPageForPreview(
                context = context,
                uri = uri,
                pageIndex = targetNext,
                highContrastBinarize = scannedHighContrast,
                maxWidthPx = (1080f * readerPrefs.pdfZoom).toInt().coerceIn(540, 1800)
            )
        }
    }

    // Automatic PDF Page Continuation loop for Original PDF View
    LaunchedEffect(originalPdfAutoScroll, pageCount, pdfUriString, readerPrefs.pageContinueDelaySec) {
        if (!originalPdfAutoScroll || pdfUriString.isBlank() || pageCount <= 1) return@LaunchedEffect
        while (originalPdfAutoScroll && readerPrefs.lastPdfPage < pageCount - 1) {
            val waitMs = (readerPrefs.pageContinueDelaySec * 4500f).toLong().coerceIn(1500L, 15000L)
            delay(waitMs)
            if (!originalPdfAutoScroll) break
            val nextPage = (readerPrefs.lastPdfPage + 1).coerceAtMost(pageCount - 1)
            readerPrefs = readerPrefs.copy(lastPdfPage = nextPage)
            pdfListState.animateScrollToItem(nextPage)
        }
        originalPdfAutoScroll = false
    }

    fun startTeleprompterScrolling() {
        when (readerPrefs.teleprompterMode) {
            TeleprompterScrollMode.CONTINUOUS -> continuousRunning = true
            TeleprompterScrollMode.THREE_LINE_STAGE -> if (lineItems.isNotEmpty()) teleprompterRunning = true
            TeleprompterScrollMode.SEGMENT_PAUSE -> if (activeSegments.isNotEmpty()) teleprompterRunning = true
        }
    }

    fun pauseTeleprompterScrolling() {
        teleprompterRunning = false
        continuousRunning = false
        readerPrefs = readerPrefs.copy(lastContinuousScrollPx = continuousScrollState.value)
    }

    fun stopTeleprompterScrolling(resetToStart: Boolean = true) {
        teleprompterRunning = false
        continuousRunning = false
        inAutoPause = false
        segmentProgress = 0f
        if (resetToStart) {
            when (readerPrefs.teleprompterMode) {
                TeleprompterScrollMode.CONTINUOUS -> {
                    val startTarget = (continuousScrollState.maxValue * readerPrefs.startOffsetFrac).toInt()
                    scope.launch { continuousScrollState.scrollTo(startTarget) }
                    readerPrefs = readerPrefs.copy(lastContinuousScrollPx = startTarget)
                }
                TeleprompterScrollMode.THREE_LINE_STAGE -> currentLineIndex = 0
                TeleprompterScrollMode.SEGMENT_PAUSE -> currentSegmentIndex = 0
            }
        }
    }

    fun beginActualCapture() {
        val pid = currentProject?.id ?: System.currentTimeMillis()
        if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO) {
            activeTab = RecordStudioTab.TELEPROMPTER
            cameraRecorder.startRecording(
                projectId = pid,
                onStarted = {
                    scope.launch(Dispatchers.Main) {
                        startTeleprompterScrolling()
                        pushHistory("Started Camera MP4 + Teleprompter recording")
                    }
                },
                onError = { msg -> scope.launch(Dispatchers.Main) { statusMessage = msg } }
            )
            return
        }

        activeTab = RecordStudioTab.TELEPROMPTER
        audioEngine.startRecording(pid) {
            teleprompterRunning = false
            continuousRunning = false
        }
        startTeleprompterScrolling()
        pushHistory("Started studio voice recording")
    }

    // Unified Studio Transport Controls (Audio Mode OR Camera Video Mode, with optional Countdown)
    fun handleRecordPress() {
        if (countdownRemaining > 0) return
        if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO) {
            if (!hasCameraAndMicPerms()) {
                pendingCameraAction = {
                    if (readerPrefs.countdownSec > 0) {
                        scope.launch {
                            for (sec in readerPrefs.countdownSec downTo 1) {
                                countdownRemaining = sec
                                delay(1000L)
                            }
                            countdownRemaining = 0
                            beginActualCapture()
                        }
                    } else {
                        beginActualCapture()
                    }
                }
                cameraAndMicPermLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                return
            }
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                pendingRecordAfterPermission = true
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                return
            }
        }

        if (readerPrefs.countdownSec > 0) {
            activeTab = RecordStudioTab.TELEPROMPTER
            scope.launch {
                for (sec in readerPrefs.countdownSec downTo 1) {
                    countdownRemaining = sec
                    delay(1000L)
                }
                countdownRemaining = 0
                beginActualCapture()
            }
        } else {
            beginActualCapture()
        }
    }

    fun handlePausePress() {
        pauseTeleprompterScrolling()
        if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO) {
            if (cameraState.status == CameraRecStatus.RECORDING) {
                cameraRecorder.pauseRecording()
                persistCurrentProject(silent = true)
            }
        } else {
            when (audioState.status) {
                StudioRecordingStatus.RECORDING -> {
                    audioEngine.pauseRecording()
                    persistCurrentProject(silent = true)
                }
                StudioRecordingStatus.PLAYING -> audioEngine.pausePlayback()
                else -> {}
            }
        }
    }

    fun handleResumePress() {
        if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO) {
            if (cameraState.status == CameraRecStatus.PAUSED) {
                cameraRecorder.resumeRecording()
                startTeleprompterScrolling()
            } else {
                startTeleprompterScrolling()
            }
        } else {
            when (audioState.status) {
                StudioRecordingStatus.PAUSED -> {
                    audioEngine.resumeRecording()
                    startTeleprompterScrolling()
                }
                StudioRecordingStatus.PLAYBACK_PAUSED -> audioEngine.resumePlayback()
                else -> startTeleprompterScrolling()
            }
        }
    }

    fun handleStopPress() {
        pauseTeleprompterScrolling()
        inAutoPause = false
        if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO &&
            (cameraState.status == CameraRecStatus.RECORDING || cameraState.status == CameraRecStatus.PAUSED)
        ) {
            val savedPath = cameraRecorder.stopRecording()
            if (savedPath.isNotBlank()) {
                readerPrefs = readerPrefs.copy(lastVideoPath = savedPath)
                pushHistory("Recorded Camera MP4 (${formatDurationMs(cameraState.elapsedMs)})")
                persistCurrentProject(silent = false)
                statusMessage = "Camera video MP4 recorded! Tap PLAYBACK to review or Save to Gallery."
            }
            return
        }

        if (audioState.status == StudioRecordingStatus.RECORDING || audioState.status == StudioRecordingStatus.PAUSED) {
            audioEngine.stopRecording()
            pushHistory("Completed voice recording (${formatDurationMs(audioEngine.state.value.durationMs)})")
            persistCurrentProject(silent = false)
        } else {
            audioEngine.stopPlayback()
        }
    }

    // Dialogs
    if (showVideoPreviewDialog && readerPrefs.lastVideoPath.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showVideoPreviewDialog = false },
            containerColor = StudioCard,
            title = { Text("Recorded Camera Video (MP4)", color = StudioCream, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoPath(readerPrefs.lastVideoPath)
                                val mc = MediaController(ctx)
                                mc.setAnchorView(this)
                                setMediaController(mc)
                                start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val res = cameraRecorder.saveVideoToGallery(readerPrefs.lastVideoPath, projectTitle)
                                statusMessage = if (res != null) "Saved MP4 to Movies/YT!" else "Could not save MP4."
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Gallery", fontSize = 11.sp) }
                        Button(
                            onClick = {
                                cameraRecorder.buildShareVideoIntent(readerPrefs.lastVideoPath)?.let { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Share Recorded Video"))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                            modifier = Modifier.weight(1f)
                        ) { Text("Share MP4", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { showVideoPreviewDialog = false }) { Text("Close", color = StudioCream) }
            }
        )
    }

    if (showTypographySheet) {
        AlertDialog(
            onDismissRequest = { showTypographySheet = false; persistCurrentProject(silent = true) },
            containerColor = StudioCard,
            title = { Text("YIBE TUBE · Typography & Teleprompter", color = StudioGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Background Theme:", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReaderThemePreset.values().forEach { th ->
                            FilterChip(
                                selected = readerPrefs.themePreset == th,
                                onClick = {
                                    readerPrefs = readerPrefs.copy(themePreset = th)
                                    darkPrompterBg = th != ReaderThemePreset.PAPER_LIGHT
                                },
                                label = { Text(th.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Font Family (Amharic Unicode / English):", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReaderFontPreset.values().forEach { fp ->
                            FilterChip(
                                selected = readerPrefs.fontPreset == fp,
                                onClick = {
                                    if (fp == ReaderFontPreset.CUSTOM_TTF && readerPrefs.customFontPath.isBlank()) {
                                        customFontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*"))
                                    } else {
                                        readerPrefs = readerPrefs.copy(fontPreset = fp)
                                    }
                                },
                                label = { Text(fp.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    if (savedCustomFonts.isNotEmpty()) {
                        Text("Saved Custom Font Library (${savedCustomFonts.size}):", color = StudioGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            savedCustomFonts.forEach { ff ->
                                val cleanLabel = ff.name.substringAfter("_", ff.name).take(18)
                                FilterChip(
                                    selected = readerPrefs.fontPreset == ReaderFontPreset.CUSTOM_TTF && readerPrefs.customFontPath == ff.absolutePath,
                                    onClick = {
                                        readerPrefs = readerPrefs.copy(
                                            fontPreset = ReaderFontPreset.CUSTOM_TTF,
                                            customFontPath = ff.absolutePath
                                        )
                                    },
                                    label = { Text(cleanLabel, fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            customFontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*"))
                        }
                    ) {
                        Text(
                            if (savedCustomFonts.isEmpty()) "Import Custom Font (.TTF / .OTF)" else "+ Add Another .TTF / .OTF Font",
                            fontSize = 11.sp,
                            color = StudioGold
                        )
                    }

                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = readerPrefs.fontBold,
                            onClick = { readerPrefs = readerPrefs.copy(fontBold = !readerPrefs.fontBold) },
                            label = { Text("B", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = readerPrefs.fontItalic,
                            onClick = { readerPrefs = readerPrefs.copy(fontItalic = !readerPrefs.fontItalic) },
                            label = { Text("I", fontStyle = FontStyle.Italic, fontSize = 11.sp) }
                        )
                        listOf("START" to "Left", "CENTER" to "Center", "END" to "Right", "JUSTIFY" to "Justify").forEach { (k, lbl) ->
                            FilterChip(
                                selected = textAlignment == k,
                                onClick = { textAlignment = k },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Font Size: ${fontSizeSp}sp · Letter Spacing: ${"%.1f".format(Locale.US, readerPrefs.letterSpacingSp)}sp", color = StudioCream, fontSize = 11.sp)
                    Slider(value = fontSizeSp.toFloat(), onValueChange = { fontSizeSp = it.roundToInt() }, valueRange = 16f..56f)
                    Slider(value = readerPrefs.letterSpacingSp, onValueChange = { readerPrefs = readerPrefs.copy(letterSpacingSp = it) }, valueRange = -1f..6f)

                    Text("Line Spacing: ${"%.2f".format(Locale.US, readerPrefs.lineSpacingMult)}x · Paragraph: ${readerPrefs.paragraphSpacingDp}dp", color = StudioCream, fontSize = 11.sp)
                    Slider(value = readerPrefs.lineSpacingMult, onValueChange = { readerPrefs = readerPrefs.copy(lineSpacingMult = it) }, valueRange = 1.1f..2.2f)
                    Slider(
                        value = readerPrefs.paragraphSpacingDp.toFloat(),
                        onValueChange = { readerPrefs = readerPrefs.copy(paragraphSpacingDp = it.roundToInt()) },
                        valueRange = 4f..36f
                    )

                    Text("Reading Width & Margins: ${(readerPrefs.readingWidthFrac * 100).toInt()}%", color = StudioCream, fontSize = 11.sp)
                    Slider(
                        value = readerPrefs.readingWidthFrac,
                        onValueChange = { readerPrefs = readerPrefs.copy(readingWidthFrac = it) },
                        valueRange = 0.65f..1.0f
                    )

                    HorizontalDivider(color = StudioBorder)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = readerPrefs.mirrorTeleprompter,
                            onClick = { readerPrefs = readerPrefs.copy(mirrorTeleprompter = !readerPrefs.mirrorTeleprompter) },
                            label = { Text(if (readerPrefs.mirrorTeleprompter) "Mirror Rig ON" else "Mirror OFF", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = readerPrefs.autoPageContinue,
                            onClick = { readerPrefs = readerPrefs.copy(autoPageContinue = !readerPrefs.autoPageContinue) },
                            label = { Text(if (readerPrefs.autoPageContinue) "Auto Page Continue" else "Manual Page", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = readerPrefs.countdownSec > 0,
                            onClick = {
                                val nextCd = if (readerPrefs.countdownSec == 0) 3 else 0
                                readerPrefs = readerPrefs.copy(countdownSec = nextCd)
                            },
                            label = { Text(if (readerPrefs.countdownSec > 0) "Countdown 3s" else "Countdown OFF", fontSize = 10.sp) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showTypographySheet = false; persistCurrentProject(silent = true) }) { Text("Done") }
            }
        )
    }

    deleteCandidateProject?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidateProject = null },
            containerColor = StudioCard,
            title = { Text("Delete Recording Project?", color = StudioCream, fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${target.title}' and its local audio files permanently?", color = StudioMuted) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed),
                    onClick = {
                        scope.launch {
                            target.audioRawPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                            target.audioEnhancedPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                            dao.deleteYouTubeRecordProject(target)
                            if (currentProject?.id == target.id) currentProject = null
                            deleteCandidateProject = null
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteCandidateProject = null }) { Text("Cancel", color = StudioCream) }
            }
        )
    }

    if (confirmDeleteAudio) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAudio = false },
            containerColor = StudioCard,
            title = { Text("Delete Recorded Audio?", color = StudioCream, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete the current voice recording? Your script will be kept.", color = StudioMuted) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed),
                    onClick = {
                        audioEngine.stopAll()
                        audioState.rawFilePath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                        audioState.enhancedFilePath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                        audioEngine.loadExistingProjectAudio("", "", 0L)
                        currentProject = currentProject?.copy(audioRawPath = "", audioEnhancedPath = "", durationMs = 0L)
                        confirmDeleteAudio = false
                        persistCurrentProject(silent = true)
                    }
                ) { Text("Delete Audio") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmDeleteAudio = false }) { Text("Cancel", color = StudioCream) }
            }
        )
    }

    if (renameDialogOpen) {
        AlertDialog(
            onDismissRequest = { renameDialogOpen = false },
            containerColor = StudioCard,
            title = { Text("Rename Recording / Project", color = StudioCream) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Project Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameDraft.isNotBlank()) {
                        projectTitle = renameDraft.trim()
                        pushHistory("Renamed project to $projectTitle")
                        persistCurrentProject(silent = false)
                    }
                    renameDialogOpen = false
                }) { Text("Save") }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameDialogOpen = false }) { Text("Cancel", color = StudioCream) }
            }
        )
    }

    if (showJumpDialog) {
        val isThreeLineJump = readerPrefs.teleprompterMode == TeleprompterScrollMode.THREE_LINE_STAGE
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = StudioCard,
            title = {
                Text(
                    if (isThreeLineJump) "Jump to Line (${lineItems.size})" else "Jump to Narration Segment (${activeSegments.size})",
                    color = StudioCream
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isThreeLineJump) {
                        itemsIndexed(lineItems) { idx, ln ->
                            Surface(
                                color = if (idx == currentLineIndex) Color(0xFFF97316).copy(alpha = 0.22f) else StudioCharcoal,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (idx == currentLineIndex) Color(0xFFF97316) else StudioBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentLineIndex = idx
                                        segmentProgress = 0f
                                        inAutoPause = false
                                        showJumpDialog = false
                                    }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(ln.label, color = Color(0xFFF97316), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(ln.text, color = StudioWhite, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else {
                        itemsIndexed(activeSegments) { idx, seg ->
                            Surface(
                                color = if (idx == currentSegmentIndex) StudioGold.copy(alpha = 0.22f) else StudioCharcoal,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (idx == currentSegmentIndex) StudioGold else StudioBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentSegmentIndex = idx
                                        segmentProgress = 0f
                                        inAutoPause = false
                                        showJumpDialog = false
                                    }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(
                                        "#${idx + 1} · ${seg.role.amharicLabel} · ⏸ ${seg.pauseSeconds}s",
                                        color = StudioGold,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(seg.text, color = StudioWhite, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = { showJumpDialog = false }) { Text("Close", color = StudioCream) }
            }
        )
    }

    editingSegment?.let { seg ->
        var editDraft by remember(seg.id) { mutableStateOf(seg.text) }
        var editPause by remember(seg.id) { mutableFloatStateOf(seg.pauseSeconds) }
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            containerColor = StudioCard,
            title = { Text("Edit Segment #${seg.index + 1}", color = StudioCream) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        label = { Text("Amharic Narration Text") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Pause Duration: ${"%.1f".format(Locale.US, editPause)}s", color = StudioGold, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1f, 2f, 3f, 4f, 5f).forEach { sec ->
                            FilterChip(
                                selected = editPause == sec,
                                onClick = { editPause = sec },
                                label = { Text("${sec.toInt()}s") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updatedSeg = seg.copy(
                        text = editDraft.trim(),
                        pauseSeconds = editPause,
                        manualPauseOverride = editPause != seg.autoPauseSeconds,
                        wordCount = AmharicScriptOrganizer.countWords(editDraft),
                        estimatedSpeechMs = AmharicScriptOrganizer.estimateSpeechDurationMs(editDraft)
                    )
                    if (activeScriptMode == ScriptMode.RECAP) {
                        recapSegments = recapSegments.map { if (it.id == seg.id) updatedSeg else it }
                    } else {
                        originalSegments = originalSegments.map { if (it.id == seg.id) updatedSeg else it }
                    }
                    pushHistory("Edited segment #${seg.index + 1}")
                    persistCurrentProject(silent = true)
                    editingSegment = null
                }) { Text("Apply") }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingSegment = null }) { Text("Cancel", color = StudioCream) }
            }
        )
    }

    // Main Scaffold Layout with Fixed Bottom Studio Recording Toolbar
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioNavyBg)
    ) {
        if (!fullScreenPrompter) {
            // Top Studio Header & Tab Strip
            Surface(color = StudioCharcoal, border = BorderStroke(1.dp, StudioBorder)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = StudioGold.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, StudioGold),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        "YIBE TUBE",
                                        color = StudioGold,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    projectTitle,
                                    color = StudioCream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                if (pdfName.isNotBlank()) "$pdfName · ${pageCount.coerceAtLeast(1)}p · ${activeSegments.size} seg" else "YT / YouTube / Record Studio",
                                color = StudioMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = {
                                renameDraft = projectTitle
                                renameDialogOpen = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Rename", tint = StudioGold)
                            }
                            IconButton(onClick = { pdfPicker.launch(arrayOf("application/pdf", "text/plain")) }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "Import PDF", tint = StudioCream)
                            }
                            IconButton(onClick = { persistCurrentProject(silent = false) }) {
                                Icon(Icons.Default.Save, contentDescription = "Save", tint = StudioGreen)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecordStudioTab.values().forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                color = if (selected) StudioGold else StudioCard,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) StudioGold else StudioBorder),
                                modifier = Modifier.clickable { activeTab = tab }
                            ) {
                                Text(
                                    tab.title,
                                    color = if (selected) YtTheme.colors.onPrimary else StudioWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            Surface(color = StudioCard, border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.5f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(msg, color = StudioCream, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = StudioMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Main Workspace Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                RecordStudioTab.LIBRARY -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { pdfPicker.launch(arrayOf("application/pdf", "text/plain")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioGold, contentColor = YtTheme.colors.onPrimary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import PDF", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        currentProject = null
                                        projectTitle = "New Script ${projects.size + 1}"
                                        pdfUriString = ""
                                        pdfName = ""
                                        pageCount = 0
                                        extractedText = ""
                                        originalSegments = emptyList()
                                        recapSegments = emptyList()
                                        currentSegmentIndex = 0
                                        audioEngine.loadExistingProjectAudio("", "", 0L)
                                        activeTab = RecordStudioTab.PDF_EXTRACT
                                    },
                                    border = BorderStroke(1.dp, StudioGold),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Blank Script", color = StudioGold, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "ALL" to "All (${projects.size})",
                                        "RECENT" to "Recent (7d)",
                                        "SCRIPTS" to "Scripts Only",
                                        "RECORDED" to "Recorded"
                                    ).forEach { (key, lbl) ->
                                        FilterChip(
                                            selected = libraryFilter == key,
                                            onClick = { libraryFilter = key },
                                            label = { Text(lbl, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = libraryQuery,
                                    onValueChange = { libraryQuery = it },
                                    label = { Text("Search script documents...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (projects.isEmpty()) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = StudioCard), border = BorderStroke(1.dp, StudioBorder)) {
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("No Recording Projects Yet", color = StudioCream, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(
                                            "Import any multi-page Amharic/English PDF or paste script text to launch Original PDF View, Styled Reading Mode, smooth continuous upward teleprompter, 3-Line Stage, and Camera Video or Studio Voice Recording.",
                                            color = StudioMuted,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                val projConfig by rememberSectionDisplayConfig(sectionKey = "youtube_record_projects")
                                val nowMs = remember { System.currentTimeMillis() }
                                val projItems = remember(projects, currentProject?.id, libraryFilter, libraryQuery) {
                                    projects.filter { proj ->
                                        val okCat = when (libraryFilter) {
                                            "RECORDED" -> proj.durationMs > 0L
                                            "SCRIPTS" -> proj.durationMs == 0L
                                            "RECENT" -> (nowMs - proj.updatedAt) <= 7L * 86_400_000L
                                            else -> true
                                        }
                                        val q = libraryQuery.trim()
                                        val okQ = q.isBlank() || proj.title.contains(q, ignoreCase = true) ||
                                            proj.pdfName.contains(q, ignoreCase = true) ||
                                            proj.extractedText.contains(q, ignoreCase = true)
                                        okCat && okQ
                                    }.map { proj ->
                                        val isCurrent = currentProject?.id == proj.id
                                        val dateStr = DateFormat.format("MMM dd, HH:mm", Date(proj.updatedAt)).toString()
                                        GlobalDisplayItem(
                                            data = proj,
                                            id = "recproj_${proj.id}",
                                            title = proj.title,
                                            subtitle = "${proj.pdfName.ifBlank { "Manual Script" }} · ${proj.pageCount}p · Pos #${proj.lastSegmentIndex + 1} · $dateStr",
                                            typeLabel = if (proj.durationMs > 0L) "Recorded" else "Script",
                                            sizeLabel = formatDurationMs(proj.durationMs),
                                            sizeSortValue = proj.durationMs.toDouble(),
                                            dateLabel = dateStr,
                                            dateSortEpochMs = proj.updatedAt,
                                            isHighlighted = isCurrent
                                        )
                                    }
                                }
                                val projResult = remember(projItems, projConfig) {
                                    applyDisplayFilterAndSort(projItems, projConfig)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlobalSectionToolbar(
                                        sectionKey = "youtube_record_projects",
                                        sectionTitle = "Record · Saved Projects",
                                        config = projConfig,
                                        visibleCount = projResult.visibleItems.size,
                                        hiddenCount = projResult.hiddenCount,
                                        allowMultiSelect = false
                                    )
                                    GlobalCollectionContainer(
                                        result = projResult,
                                        config = projConfig,
                                        scrollable = false,
                                        emptyTitle = "No Projects Visible",
                                        onItemClick = { loadProjectIntoStudio(it.data) },
                                        onDelete = { deleteCandidateProject = it.data },
                                        onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "youtube_record_projects", it.id) },
                                        onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "youtube_record_projects", true) },
                                        customRowActions = { d ->
                                            val proj = d.data
                                            Button(
                                                onClick = { loadProjectIntoStudio(proj) },
                                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(if (proj.durationMs > 0L) "Resume" else "Open", fontSize = 10.sp)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        if (editHistory.isNotEmpty()) {
                            item {
                                Text("Recent Project History", color = StudioGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                editHistory.take(8).forEach { h ->
                                    Text("• $h", color = StudioMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                RecordStudioTab.PDF_EXTRACT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Action Bar: Import + Organize + Open Teleprompter
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { pdfPicker.launch(arrayOf("application/pdf", "text/plain")) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioGold, contentColor = YtTheme.colors.onPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (pdfBusy) "Loading..." else "Import PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val organized = AmharicScriptOrganizer.organize(extractedText)
                                    originalSegments = organized.originalSegments
                                    recapSegments = organized.recapSegments
                                    currentSegmentIndex = 0
                                    segmentProgress = 0f
                                    pushHistory("Generated Original (${originalSegments.size}) & Recap (${recapSegments.size}) scripts")
                                    persistCurrentProject(silent = true)
                                    activeTab = RecordStudioTab.SCRIPT
                                },
                                enabled = extractedText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Organize", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { activeTab = RecordStudioTab.TELEPROMPTER },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Prompter ▶", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Dual PDF Viewing Mode Switch + Controls
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PdfViewMode.values().forEach { vm ->
                                FilterChip(
                                    selected = readerPrefs.pdfViewMode == vm,
                                    onClick = {
                                        readerPrefs = readerPrefs.copy(pdfViewMode = vm)
                                        persistCurrentProject(silent = true)
                                    },
                                    label = { Text(vm.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                            OutlinedButton(
                                onClick = { showTypographySheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("Aa Style", color = StudioGold, fontSize = 11.sp) }
                            if (readerPrefs.pdfViewMode == PdfViewMode.READING) {
                                FilterChip(
                                    selected = previewStyledReader,
                                    onClick = { previewStyledReader = !previewStyledReader },
                                    label = { Text(if (previewStyledReader) "Reader Book" else "Edit Script", fontSize = 11.sp) }
                                )
                            }
                            if (readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF && pdfUriString.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { readerPrefs = readerPrefs.copy(pdfZoom = (readerPrefs.pdfZoom - 0.25f).coerceAtLeast(1.0f)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("Zoom -", color = StudioWhite, fontSize = 11.sp) }
                                Text("${"%.2f".format(Locale.US, readerPrefs.pdfZoom)}x", color = StudioGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = { readerPrefs = readerPrefs.copy(pdfZoom = (readerPrefs.pdfZoom + 0.25f).coerceAtMost(3.0f)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("Zoom +", color = StudioWhite, fontSize = 11.sp) }
                                FilterChip(
                                    selected = scannedHighContrast,
                                    onClick = { scannedHighContrast = !scannedHighContrast },
                                    label = { Text("Contrast", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = originalPdfAutoScroll,
                                    onClick = { originalPdfAutoScroll = !originalPdfAutoScroll },
                                    label = { Text(if (originalPdfAutoScroll) "Auto Next ON" else "Auto Next", fontSize = 10.sp) }
                                )
                            }
                        }

                        if (readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF && pdfUriString.isNotBlank()) {
                            // Page Navigation Strip
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OutlinedButton(
                                    enabled = readerPrefs.lastPdfPage > 0,
                                    onClick = {
                                        val prev = (readerPrefs.lastPdfPage - 1).coerceAtLeast(0)
                                        readerPrefs = readerPrefs.copy(lastPdfPage = prev)
                                        scope.launch { pdfListState.animateScrollToItem(prev) }
                                    }
                                ) { Text("Prev", fontSize = 11.sp) }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Page ${readerPrefs.lastPdfPage + 1} / ${pageCount.coerceAtLeast(1)}", color = StudioGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = pageJumpInput,
                                        onValueChange = { pageJumpInput = it.filter { ch -> ch.isDigit() } },
                                        singleLine = true,
                                        modifier = Modifier.width(62.dp)
                                    )
                                    TextButton(onClick = {
                                        val target = ((pageJumpInput.toIntOrNull() ?: 1) - 1).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                        readerPrefs = readerPrefs.copy(lastPdfPage = target)
                                        scope.launch { pdfListState.animateScrollToItem(target) }
                                    }) { Text("Go", color = StudioBlue, fontSize = 11.sp) }
                                }
                                OutlinedButton(
                                    enabled = readerPrefs.lastPdfPage + 1 < pageCount.coerceAtLeast(1),
                                    onClick = {
                                        val nxt = (readerPrefs.lastPdfPage + 1).coerceAtMost((pageCount - 1).coerceAtLeast(0))
                                        readerPrefs = readerPrefs.copy(lastPdfPage = nxt)
                                        scope.launch { pdfListState.animateScrollToItem(nxt) }
                                    }
                                ) { Text("Next", fontSize = 11.sp) }
                            }

                            // Crisp Continuous Zoomable Multi-Page PDF Renderer
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(YtTheme.colors.surfaceSubtle)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                val safePages = pageCount.coerceAtLeast(1)
                                LazyColumn(
                                    state = pdfListState,
                                    modifier = Modifier
                                        .widthIn(min = 340.dp)
                                        .width((360f * readerPrefs.pdfZoom).dp)
                                        .fillMaxHeight()
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(safePages, key = { it }) { pageIdx ->
                                        PdfPageCard(
                                            pdfUriString = pdfUriString,
                                            pageIndex = pageIdx,
                                            aspectRatio = pageRatios.getOrNull(pageIdx) ?: 1.414f,
                                            highContrast = scannedHighContrast,
                                            targetWidthPx = (1080f * readerPrefs.pdfZoom).toInt().coerceIn(540, 1800)
                                        )
                                    }
                                }
                            }
                        } else if (previewStyledReader) {
                            // Full Custom Styled Book/Reading Mode Preview with Fonts, Theme, Spacing & Margins
                            val themePreset = readerPrefs.themePreset
                            val readerAlign = when (textAlignment) {
                                "START" -> TextAlign.Start
                                "END" -> TextAlign.End
                                "JUSTIFY" -> TextAlign.Justify
                                else -> TextAlign.Center
                            }
                            val paragraphs = remember(extractedText) {
                                extractedText.replace("\r\n", "\n")
                                    .split(Regex("""\n\s*\n+"""))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(themePreset.bgColorArgb))
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(readerPrefs.readingWidthFrac),
                                    verticalArrangement = Arrangement.spacedBy(readerPrefs.paragraphSpacingDp.dp)
                                ) {
                                    if (paragraphs.isEmpty()) {
                                        Text(
                                            "Import a PDF or switch to Edit Script to paste reading text.",
                                            color = Color(themePreset.textColorArgb).copy(alpha = 0.7f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        paragraphs.forEach { para ->
                                            Text(
                                                text = para,
                                                color = Color(themePreset.textColorArgb),
                                                fontFamily = resolvedFontFamily,
                                                fontSize = fontSizeSp.sp,
                                                lineHeight = (fontSizeSp * readerPrefs.lineSpacingMult).sp,
                                                letterSpacing = readerPrefs.letterSpacingSp.sp,
                                                fontWeight = if (readerPrefs.fontBold) FontWeight.SemiBold else FontWeight.Normal,
                                                fontStyle = if (readerPrefs.fontItalic) FontStyle.Italic else FontStyle.Normal,
                                                textAlign = readerAlign,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Reading / Editing Text View (preserving layout editing + quick preview typography)
                            OutlinedTextField(
                                value = extractedText,
                                onValueChange = { extractedText = it },
                                label = { Text("Extracted Amharic / English Text (Edit or Paste Script)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                textStyle = LocalTextStyle.current.copy(
                                    fontFamily = resolvedFontFamily,
                                    fontSize = (fontSizeSp.coerceIn(14, 24)).sp,
                                    lineHeight = (fontSizeSp.coerceIn(14, 24) * readerPrefs.lineSpacingMult).sp,
                                    letterSpacing = readerPrefs.letterSpacingSp.sp
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = StudioWhite,
                                    unfocusedTextColor = StudioWhite,
                                    focusedBorderColor = StudioGold,
                                    unfocusedBorderColor = StudioBorder
                                )
                            )
                        }
                    }
                }

                RecordStudioTab.SCRIPT -> {
                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = activeScriptMode == ScriptMode.ORIGINAL,
                                    onClick = { activeScriptMode = ScriptMode.ORIGINAL },
                                    label = { Text("Original (${originalSegments.size})") }
                                )
                                FilterChip(
                                    selected = activeScriptMode == ScriptMode.RECAP,
                                    onClick = { activeScriptMode = ScriptMode.RECAP },
                                    label = { Text("YT Recap (${recapSegments.size})") }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(
                                    selected = compareSideBySide,
                                    onClick = { compareSideBySide = !compareSideBySide },
                                    label = { Text("Compare") }
                                )
                                FilterChip(
                                    selected = autoPauseEnabled,
                                    onClick = { autoPauseEnabled = !autoPauseEnabled },
                                    label = { Text(if (autoPauseEnabled) "Auto-Pause ON" else "Pause OFF") }
                                )
                            }
                        }

                        val segKey = "youtube_record_segments_${activeScriptMode.name.lowercase()}"
                        val segConfig by rememberSectionDisplayConfig(
                            sectionKey = segKey,
                            defaultViewMode = GlobalViewMode.DETAILED_LIST,
                            defaultSortField = GlobalSortField.DATE,
                            defaultSortDirection = GlobalSortDirection.ASCENDING
                        )
                        val segDisplayItems = remember(activeSegments, activeScriptMode, currentSegmentIndex) {
                            activeSegments.mapIndexed { idx, seg ->
                                GlobalDisplayItem(
                                    data = Pair(idx, seg),
                                    id = "seg_${seg.id}",
                                    title = "#${idx + 1} · ${seg.role.amharicLabel} (${seg.role.englishLabel})",
                                    subtitle = seg.text,
                                    typeLabel = seg.role.englishLabel,
                                    sizeLabel = "⏸ ${"%.1f".format(Locale.US, seg.pauseSeconds)}s",
                                    sizeSortValue = seg.text.length.toDouble(),
                                    dateLabel = "Seg #${idx + 1}",
                                    dateSortEpochMs = idx.toLong(),
                                    isHighlighted = idx == currentSegmentIndex
                                )
                            }
                        }
                        val segResult = remember(segDisplayItems, segConfig) {
                            applyDisplayFilterAndSort(segDisplayItems, segConfig)
                        }

                        if (activeSegments.isEmpty()) {
                            Card(colors = CardDefaults.cardColors(containerColor = StudioCard), border = BorderStroke(1.dp, StudioBorder)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("No Script Segments Yet", color = StudioCream, fontWeight = FontWeight.Bold)
                                    Text("Go to PDF & Text, import or paste Amharic text, then tap Organize.", color = StudioMuted, fontSize = 12.sp)
                                }
                            }
                        } else {
                            GlobalSectionToolbar(
                                sectionKey = segKey,
                                sectionTitle = "Record · ${activeScriptMode.name} Segments",
                                config = segConfig,
                                visibleCount = segResult.visibleItems.size,
                                hiddenCount = segResult.hiddenCount,
                                allowMultiSelect = false
                            )
                            if (segConfig.viewMode == GlobalViewMode.DETAILED_LIST) {
                                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(segResult.visibleItems, key = { it.id }) { dItem ->
                                        val (idx, seg) = dItem.data
                                        val otherSeg = (if (activeScriptMode == ScriptMode.RECAP) originalSegments else recapSegments).getOrNull(idx)
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = StudioCard),
                                            border = BorderStroke(1.dp, if (idx == currentSegmentIndex) StudioGold else StudioBorder)
                                        ) {
                                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "#${idx + 1} · ${seg.role.amharicLabel} (${seg.role.englishLabel})",
                                                        color = StudioGold,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        IconButton(
                                                            onClick = {
                                                                val nextPause = (seg.pauseSeconds - 0.5f).coerceAtLeast(0f)
                                                                val upd = seg.copy(pauseSeconds = nextPause, manualPauseOverride = true)
                                                                if (activeScriptMode == ScriptMode.RECAP) {
                                                                    recapSegments = recapSegments.map { if (it.id == seg.id) upd else it }
                                                                } else {
                                                                    originalSegments = originalSegments.map { if (it.id == seg.id) upd else it }
                                                                }
                                                            },
                                                            modifier = Modifier.size(26.dp)
                                                        ) { Text("-", color = StudioCream, fontWeight = FontWeight.Bold) }
                                                        Surface(color = StudioCharcoal, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, StudioBorder)) {
                                                            Text(
                                                                "⏸ ${"%.1f".format(Locale.US, seg.pauseSeconds)}s",
                                                                color = if (seg.manualPauseOverride) StudioAmber else StudioGreen,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                val nextPause = (seg.pauseSeconds + 0.5f).coerceAtMost(10f)
                                                                val upd = seg.copy(pauseSeconds = nextPause, manualPauseOverride = true)
                                                                if (activeScriptMode == ScriptMode.RECAP) {
                                                                    recapSegments = recapSegments.map { if (it.id == seg.id) upd else it }
                                                                } else {
                                                                    originalSegments = originalSegments.map { if (it.id == seg.id) upd else it }
                                                                }
                                                            },
                                                            modifier = Modifier.size(26.dp)
                                                        ) { Text("+", color = StudioCream, fontWeight = FontWeight.Bold) }
                                                        IconButton(onClick = { GlobalDisplayStore.toggleItemHidden(context, segKey, dItem.id) }, modifier = Modifier.size(26.dp)) {
                                                            Icon(
                                                                if (dItem.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                                contentDescription = "Hide",
                                                                tint = ViewTealBright,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        IconButton(onClick = { editingSegment = seg }, modifier = Modifier.size(26.dp)) {
                                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = StudioBlue, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }

                                                Text(seg.text, color = StudioWhite, fontSize = 15.sp, lineHeight = 22.sp)

                                                if (compareSideBySide && otherSeg != null) {
                                                    HorizontalDivider(color = StudioBorder)
                                                    Text(
                                                        "${if (activeScriptMode == ScriptMode.RECAP) "Original" else "Recap"}: ${otherSeg.text}",
                                                        color = StudioMuted,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                GlobalCollectionContainer(
                                    result = segResult,
                                    config = segConfig,
                                    scrollable = true,
                                    modifier = Modifier.weight(1f),
                                    emptyTitle = "No Script Segments Visible",
                                    onEdit = { editingSegment = it.data.second },
                                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, segKey, it.id) },
                                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, segKey, true) },
                                    customRowActions = { dItem ->
                                        val seg = dItem.data.second
                                        IconButton(onClick = {
                                            val nextPause = (seg.pauseSeconds - 0.5f).coerceAtLeast(0f)
                                            val upd = seg.copy(pauseSeconds = nextPause, manualPauseOverride = true)
                                            if (activeScriptMode == ScriptMode.RECAP) {
                                                recapSegments = recapSegments.map { if (it.id == seg.id) upd else it }
                                            } else {
                                                originalSegments = originalSegments.map { if (it.id == seg.id) upd else it }
                                            }
                                        }, modifier = Modifier.size(24.dp)) { Text("-", color = StudioCream, fontWeight = FontWeight.Bold) }
                                        Text("${"%.1f".format(Locale.US, seg.pauseSeconds)}s", color = StudioGreen, fontSize = 10.sp)
                                        IconButton(onClick = {
                                            val nextPause = (seg.pauseSeconds + 0.5f).coerceAtMost(10f)
                                            val upd = seg.copy(pauseSeconds = nextPause, manualPauseOverride = true)
                                            if (activeScriptMode == ScriptMode.RECAP) {
                                                recapSegments = recapSegments.map { if (it.id == seg.id) upd else it }
                                            } else {
                                                originalSegments = originalSegments.map { if (it.id == seg.id) upd else it }
                                            }
                                        }, modifier = Modifier.size(24.dp)) { Text("+", color = StudioCream, fontWeight = FontWeight.Bold) }
                                    }
                                )
                            }
                        }
                    }
                }

                RecordStudioTab.TELEPROMPTER -> {
                    val themePreset = readerPrefs.themePreset
                    val bgColor by animateColorAsState(
                        targetValue = Color(themePreset.bgColorArgb),
                        label = "PrompterBg"
                    )
                    val primaryTextColor = Color(themePreset.textColorArgb)
                    val accentColor = Color(themePreset.accentArgb)
                    val textAlign = when (textAlignment) {
                        "START" -> TextAlign.Start
                        "END" -> TextAlign.End
                        "JUSTIFY" -> TextAlign.Justify
                        else -> TextAlign.Center
                    }

                    val isCameraActive = readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bgColor)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Top Compact Controls Strip (Scrollable, accessible even during recording)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { fullScreenPrompter = !fullScreenPrompter },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (fullScreenPrompter) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = "Fullscreen"
                                )
                            }

                            // Capture Mode Toggle: Audio WAV vs Camera MP4
                            FilterChip(
                                selected = !isCameraActive,
                                onClick = {
                                    if (cameraState.status != CameraRecStatus.RECORDING && cameraState.status != CameraRecStatus.PAUSED) {
                                        readerPrefs = readerPrefs.copy(captureMode = RecordCaptureMode.AUDIO_ONLY)
                                    }
                                },
                                label = { Text("Mic WAV", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = isCameraActive,
                                onClick = {
                                    if (!hasCameraAndMicPerms()) {
                                        pendingCameraAction = {
                                            readerPrefs = readerPrefs.copy(captureMode = RecordCaptureMode.CAMERA_VIDEO)
                                        }
                                        cameraAndMicPermLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                                    } else {
                                        readerPrefs = readerPrefs.copy(captureMode = RecordCaptureMode.CAMERA_VIDEO)
                                    }
                                },
                                label = { Text("Camera MP4", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            )

                            if (isCameraActive) {
                                CameraLayoutMode.values().forEach { lm ->
                                    FilterChip(
                                        selected = readerPrefs.cameraLayoutMode == lm,
                                        onClick = { readerPrefs = readerPrefs.copy(cameraLayoutMode = lm) },
                                        label = { Text(lm.label, fontSize = 10.sp) }
                                    )
                                }
                                OutlinedButton(
                                    onClick = { cameraRecorder.switchLens() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text(if (cameraState.useFrontCamera) "Front" else "Back", fontSize = 10.sp, color = accentColor) }
                            }

                            // Prompter Mode: 3-Line Stage vs Continuous Scroll vs Segment Auto-Pause
                            FilterChip(
                                selected = readerPrefs.teleprompterMode == TeleprompterScrollMode.THREE_LINE_STAGE,
                                onClick = {
                                    continuousRunning = false
                                    teleprompterRunning = false
                                    readerPrefs = readerPrefs.copy(teleprompterMode = TeleprompterScrollMode.THREE_LINE_STAGE)
                                },
                                label = { Text("3-Line Stage", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS,
                                onClick = {
                                    teleprompterRunning = false
                                    readerPrefs = readerPrefs.copy(teleprompterMode = TeleprompterScrollMode.CONTINUOUS)
                                },
                                label = { Text("Continuous", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = readerPrefs.teleprompterMode == TeleprompterScrollMode.SEGMENT_PAUSE,
                                onClick = {
                                    continuousRunning = false
                                    readerPrefs = readerPrefs.copy(teleprompterMode = TeleprompterScrollMode.SEGMENT_PAUSE)
                                },
                                label = { Text("Segments", fontSize = 10.sp) }
                            )

                            if (pdfUriString.isNotBlank() && readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS) {
                                FilterChip(
                                    selected = readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF,
                                    onClick = {
                                        val next = if (readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF) PdfViewMode.READING else PdfViewMode.ORIGINAL_PDF
                                        readerPrefs = readerPrefs.copy(pdfViewMode = next)
                                    },
                                    label = { Text(if (readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF) "PDF (${approxPdfPageIdx + 1}/$pageCount)" else "Text View", fontSize = 10.sp) }
                                )
                            }

                            FilterChip(
                                selected = readerPrefs.mirrorTeleprompter,
                                onClick = { readerPrefs = readerPrefs.copy(mirrorTeleprompter = !readerPrefs.mirrorTeleprompter) },
                                label = { Text("Mirror", fontSize = 10.sp) }
                            )

                            OutlinedButton(
                                onClick = { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(16) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("A-", fontSize = 10.sp, color = primaryTextColor) }
                            OutlinedButton(
                                onClick = { fontSizeSp = (fontSizeSp + 2).coerceAtMost(56) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("A+", fontSize = 10.sp, color = primaryTextColor) }

                            OutlinedButton(
                                onClick = { showTypographySheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("Aa Style", fontSize = 10.sp, color = accentColor) }
                        }

                        // Camera + Teleprompter Main Stage (Respects PiP / Split / Translucent Overlay cleanly)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgColor)
                        ) {
                            val cameraSurfaceComposable: @Composable (Modifier) -> Unit = { mod ->
                                Box(mod.background(Color.Black)) {
                                    AndroidView(
                                        factory = { ctx ->
                                            TextureView(ctx).also { tv -> cameraRecorder.attachTextureView(tv) }
                                        },
                                        update = { tv -> cameraRecorder.attachTextureView(tv) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (!cameraState.cameraReady) {
                                        Text(
                                            cameraState.errorMessage ?: "Initializing Camera...",
                                            color = StudioMuted,
                                            fontSize = 11.sp,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                            }

                            val teleprompterSurfaceComposable: @Composable (Modifier) -> Unit = { mod ->
                                if (readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS) {
                                    val displayScriptText = remember(extractedText, activeSegments) {
                                        extractedText.ifBlank {
                                            activeSegments.joinToString("\n\n") { it.text }
                                        }
                                    }
                                    val isPdfStrip = readerPrefs.pdfViewMode == PdfViewMode.ORIGINAL_PDF && pdfUriString.isNotBlank()

                                    Box(
                                        modifier = mod
                                            .graphicsLayer {
                                                scaleX = if (readerPrefs.mirrorTeleprompter) -1f else 1f
                                            }
                                            .background(
                                                if (isCameraActive && readerPrefs.cameraLayoutMode == CameraLayoutMode.TRANSLUCENT_OVERLAY) {
                                                    bgColor.copy(alpha = 0.62f)
                                                } else bgColor
                                            )
                                    ) {
                                        if (!isPdfStrip && displayScriptText.isBlank()) {
                                            Column(
                                                Modifier.align(Alignment.Center).padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("No Script Loaded", color = primaryTextColor, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    "Import a PDF or write text in 'PDF & Text' to start smooth upward auto-scroll.",
                                                    color = primaryTextColor.copy(alpha = 0.72f),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else if (isPdfStrip) {
                                            // Continuous smooth upward-scrolling multi-page PDF strip with page auto-continuation
                                            val safePages = pageCount.coerceAtLeast(1)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(continuousScrollState)
                                                    .padding(horizontal = 8.dp, vertical = 24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Spacer(Modifier.height(48.dp))
                                                for (pIdx in 0 until safePages) {
                                                    Box(Modifier.fillMaxWidth(readerPrefs.readingWidthFrac)) {
                                                        PdfPageCard(
                                                            pdfUriString = pdfUriString,
                                                            pageIndex = pIdx,
                                                            aspectRatio = pageRatios.getOrNull(pIdx) ?: 1.414f,
                                                            highContrast = scannedHighContrast,
                                                            targetWidthPx = (1080f * readerPrefs.pdfZoom).toInt().coerceIn(540, 1800)
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(140.dp))
                                            }
                                        } else {
                                            // Continuous smooth upward-scrolling typography-styled script
                                            val paragraphs = remember(displayScriptText) {
                                                displayScriptText.replace("\r\n", "\n")
                                                    .split(Regex("""\n\s*\n+"""))
                                                    .map { it.trim() }
                                                    .filter { it.isNotEmpty() }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(continuousScrollState)
                                                    .padding(horizontal = 16.dp, vertical = 32.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Spacer(Modifier.height(60.dp))
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(readerPrefs.readingWidthFrac),
                                                    verticalArrangement = Arrangement.spacedBy(readerPrefs.paragraphSpacingDp.dp)
                                                ) {
                                                    paragraphs.forEach { para ->
                                                        Text(
                                                            text = para,
                                                            color = primaryTextColor,
                                                            fontFamily = resolvedFontFamily,
                                                            fontSize = fontSizeSp.sp,
                                                            lineHeight = (fontSizeSp * readerPrefs.lineSpacingMult).sp,
                                                            letterSpacing = readerPrefs.letterSpacingSp.sp,
                                                            fontWeight = if (readerPrefs.fontBold) FontWeight.SemiBold else FontWeight.Normal,
                                                            fontStyle = if (readerPrefs.fontItalic) FontStyle.Italic else FontStyle.Normal,
                                                            textAlign = textAlign,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(180.dp))
                                            }
                                        }

                                        // Subtle Eye-Line Reading Guide at upper third
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = 56.dp)
                                                .fillMaxWidth(0.92f)
                                                .height(1.dp)
                                                .background(accentColor.copy(alpha = 0.28f))
                                        )
                                    }
                                } else if (readerPrefs.teleprompterMode == TeleprompterScrollMode.THREE_LINE_STAGE) {
                                    // Pure Black 3-Line Teleprompter Stage with Glowing Orange Dividers
                                    val stageBg = if (themePreset == ReaderThemePreset.PAPER_LIGHT) bgColor else Color.Black
                                    val stageText = if (themePreset == ReaderThemePreset.PAPER_LIGHT) primaryTextColor else Color.White
                                    val orangeGlow = Color(0xFFF97316)

                                    Box(
                                        modifier = mod
                                            .graphicsLayer {
                                                scaleX = if (readerPrefs.mirrorTeleprompter) -1f else 1f
                                            }
                                            .background(
                                                if (isCameraActive && readerPrefs.cameraLayoutMode == CameraLayoutMode.TRANSLUCENT_OVERLAY) {
                                                    stageBg.copy(alpha = 0.65f)
                                                } else stageBg
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        if (lineItems.isEmpty()) {
                                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("No Script Lines Loaded", color = stageText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                                Spacer(Modifier.height(6.dp))
                                                Text("Import a PDF or write lines in 'PDF & Text'.", color = stageText.copy(alpha = 0.72f), textAlign = TextAlign.Center)
                                            }
                                        } else {
                                            val safeLineIdx = currentLineIndex.coerceIn(0, lineItems.lastIndex)
                                            val displayRange = if (slidingThreeLineFlow) {
                                                AmharicScriptOrganizer.slidingThreeLineRange(safeLineIdx, lineItems.size)
                                            } else {
                                                AmharicScriptOrganizer.tripletRangeFor(safeLineIdx, lineItems.size)
                                            }
                                            val totalGroups = ((lineItems.size - 1) / 3) + 1
                                            val currentGroup = (safeLineIdx / 3) + 1

                                            Column(
                                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        if (slidingThreeLineFlow) {
                                                            "3-Line Auto-Slide · Line ${safeLineIdx + 1}/${lineItems.size}"
                                                        } else {
                                                            "3-Line Page · Group $currentGroup/$totalGroups · Line ${safeLineIdx + 1}/${lineItems.size}"
                                                        },
                                                        color = orangeGlow,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        OutlinedButton(
                                                            onClick = { slidingThreeLineFlow = !slidingThreeLineFlow },
                                                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) {
                                                            Text(
                                                                if (slidingThreeLineFlow) "Auto-Slide" else "3-Page",
                                                                color = orangeGlow,
                                                                fontSize = 10.sp
                                                            )
                                                        }
                                                        OutlinedButton(
                                                            onClick = {
                                                                currentLineIndex = if (slidingThreeLineFlow) {
                                                                    (safeLineIdx - 1).coerceAtLeast(0)
                                                                } else {
                                                                    ((safeLineIdx / 3) * 3 - 3).coerceAtLeast(0)
                                                                }
                                                                segmentProgress = 0f
                                                                inAutoPause = false
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) { Text("◀", color = orangeGlow, fontSize = 10.sp) }
                                                        OutlinedButton(
                                                            onClick = {
                                                                currentLineIndex = if (slidingThreeLineFlow) {
                                                                    (safeLineIdx + 1).coerceAtMost(lineItems.lastIndex)
                                                                } else {
                                                                    ((safeLineIdx / 3) * 3 + 3).coerceAtMost(lineItems.lastIndex)
                                                                }
                                                                segmentProgress = 0f
                                                                inAutoPause = false
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            modifier = Modifier.height(26.dp)
                                                        ) { Text("▶", color = orangeGlow, fontSize = 10.sp) }
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    displayRange.forEachIndexed { localIdx, globalIdx ->
                                                        val item = lineItems[globalIdx]
                                                        val isFocused = globalIdx == safeLineIdx
                                                        val isCompleted = globalIdx < safeLineIdx
                                                        val animScale by animateFloatAsState(
                                                            targetValue = when {
                                                                isFocused -> 1.04f
                                                                isCompleted -> 0.91f
                                                                else -> 0.95f
                                                            },
                                                            animationSpec = tween(280),
                                                            label = "ThreeLineFocusScale"
                                                        )
                                                        val targetFontSizeSp = when {
                                                            isFocused -> (fontSizeSp * 1.18f).coerceAtMost(62f)
                                                            isCompleted -> (fontSizeSp * 0.68f).coerceAtLeast(14f)
                                                            else -> (fontSizeSp * 0.78f).coerceAtLeast(15f)
                                                        }
                                                        val animFontSize by animateFloatAsState(
                                                            targetValue = targetFontSizeSp,
                                                            animationSpec = tween(280),
                                                            label = "ThreeLineFontSize"
                                                        )
                                                        val targetAlpha = when {
                                                            isFocused -> 1f
                                                            isCompleted -> 0.45f
                                                            else -> 0.74f
                                                        }
                                                        val animAlpha by animateFloatAsState(
                                                            targetValue = targetAlpha,
                                                            animationSpec = tween(280),
                                                            label = "ThreeLineAlpha"
                                                        )
                                                        val effLineSec = (item.estimatedSpeechMs / scrollSpeed.coerceIn(0.4f, 2.5f) / 1000f).coerceAtLeast(1.2f)
                                                        val remSec = if (isFocused) (effLineSec * (1f - segmentProgress)).coerceAtLeast(0f) else effLineSec

                                                        if (localIdx > 0) {
                                                            HorizontalDivider(
                                                                thickness = 2.dp,
                                                                color = orangeGlow.copy(alpha = 0.85f),
                                                                modifier = Modifier.padding(vertical = 3.dp)
                                                            )
                                                        }

                                                        Surface(
                                                            color = if (isFocused) orangeGlow.copy(alpha = 0.16f) else Color.Transparent,
                                                            shape = RoundedCornerShape(14.dp),
                                                            border = if (isFocused) BorderStroke(1.8.dp, orangeGlow) else null,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .graphicsLayer {
                                                                    scaleX = animScale
                                                                    scaleY = animScale
                                                                    alpha = animAlpha
                                                                }
                                                                .clickable {
                                                                    currentLineIndex = globalIdx
                                                                    segmentProgress = 0f
                                                                    inAutoPause = false
                                                                }
                                                        ) {
                                                            Column(
                                                                Modifier.padding(
                                                                    horizontal = 12.dp,
                                                                    vertical = if (isFocused) 12.dp else 7.dp
                                                                ),
                                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Row(
                                                                    Modifier.fillMaxWidth(),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Surface(
                                                                        color = if (isFocused) orangeGlow else stageText.copy(alpha = 0.16f),
                                                                        shape = RoundedCornerShape(6.dp)
                                                                    ) {
                                                                        Text(
                                                                            when {
                                                                                isFocused -> "${item.label} · READING"
                                                                                isCompleted -> "${item.label} · DONE"
                                                                                else -> "${item.label} · NEXT"
                                                                            },
                                                                            color = if (isFocused) Color.Black else stageText,
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                    if (isFocused) {
                                                                        Text(
                                                                            if (inAutoPause) "⏸ ${"%.1f".format(Locale.US, pauseRemainingSec)}s"
                                                                            else "⏱ ${"%.1f".format(Locale.US, remSec)}s",
                                                                            color = StudioAmber,
                                                                            fontSize = 11.sp,
                                                                            fontWeight = FontWeight.Bold
                                                                        )
                                                                    } else {
                                                                        Text(
                                                                            "${"%.1f".format(Locale.US, effLineSec)}s",
                                                                            color = stageText.copy(alpha = 0.6f),
                                                                            fontSize = 10.sp
                                                                        )
                                                                    }
                                                                }
                                                                Text(
                                                                    text = item.text,
                                                                    color = stageText,
                                                                    fontFamily = resolvedFontFamily,
                                                                    fontSize = animFontSize.sp,
                                                                    lineHeight = (animFontSize * readerPrefs.lineSpacingMult).sp,
                                                                    letterSpacing = readerPrefs.letterSpacingSp.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    textAlign = textAlign,
                                                                    modifier = Modifier.fillMaxWidth()
                                                                )
                                                                if (isFocused) {
                                                                    LinearProgressIndicator(
                                                                        progress = { segmentProgress },
                                                                        color = orangeGlow,
                                                                        trackColor = stageText.copy(alpha = 0.18f),
                                                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.height(4.dp))
                                            }
                                        }
                                    }
                                } else {
                                    // Preserved Segment-by-Segment + Breath Auto-Pause Teleprompter
                                    Box(
                                        modifier = mod
                                            .graphicsLayer {
                                                scaleX = if (readerPrefs.mirrorTeleprompter) -1f else 1f
                                            }
                                            .background(
                                                if (isCameraActive && readerPrefs.cameraLayoutMode == CameraLayoutMode.TRANSLUCENT_OVERLAY) {
                                                    bgColor.copy(alpha = 0.62f)
                                                } else bgColor
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        if (activeSegments.isEmpty()) {
                                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("No Narration Script Loaded", color = primaryTextColor, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                                Spacer(Modifier.height(6.dp))
                                                Text("Import a PDF in 'PDF & Text' and tap Organize for segment pauses.", color = primaryTextColor.copy(alpha = 0.72f), textAlign = TextAlign.Center)
                                            }
                                        } else {
                                            val safeIdx = currentSegmentIndex.coerceIn(0, activeSegments.lastIndex)
                                            val prevSeg = activeSegments.getOrNull(safeIdx - 1)
                                            val currSeg = activeSegments[safeIdx]
                                            val nextSeg = activeSegments.getOrNull(safeIdx + 1)

                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.SpaceBetween,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = prevSeg?.text ?: "",
                                                    color = primaryTextColor.copy(alpha = 0.45f),
                                                    fontFamily = resolvedFontFamily,
                                                    fontSize = (fontSizeSp * 0.56f).sp,
                                                    textAlign = textAlign,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.fillMaxWidth()
                                                )

                                                AnimatedContent(
                                                    targetState = currSeg,
                                                    transitionSpec = {
                                                        (slideInVertically(tween(340)) { it / 2 } + fadeIn(tween(260)))
                                                            .togetherWith(slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(200)))
                                                    },
                                                    label = "TeleprompterSegment",
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { seg ->
                                                    Surface(
                                                        color = bgColor.copy(alpha = 0.85f),
                                                        shape = RoundedCornerShape(16.dp),
                                                        border = BorderStroke(2.dp, if (inAutoPause) StudioAmber else accentColor),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Row(
                                                                Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    "Segment ${seg.index + 1}/${activeSegments.size} · ${seg.role.amharicLabel}",
                                                                    color = accentColor,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                                Text(
                                                                    if (inAutoPause) "⏸ PAUSE ${"%.1f".format(Locale.US, pauseRemainingSec)}s"
                                                                    else if (autoPauseEnabled) "Auto-Pause ${"%.1f".format(Locale.US, seg.pauseSeconds)}s"
                                                                    else "Auto-Pause OFF",
                                                                    color = if (inAutoPause) StudioAmber else StudioGreen,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                            Text(
                                                                text = seg.text,
                                                                color = primaryTextColor,
                                                                fontFamily = resolvedFontFamily,
                                                                fontSize = fontSizeSp.sp,
                                                                lineHeight = (fontSizeSp * readerPrefs.lineSpacingMult).sp,
                                                                letterSpacing = readerPrefs.letterSpacingSp.sp,
                                                                fontWeight = if (readerPrefs.fontBold) FontWeight.SemiBold else FontWeight.Normal,
                                                                fontStyle = if (readerPrefs.fontItalic) FontStyle.Italic else FontStyle.Normal,
                                                                textAlign = textAlign,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                            LinearProgressIndicator(
                                                                progress = { segmentProgress },
                                                                color = if (inAutoPause) StudioAmber else accentColor,
                                                                trackColor = primaryTextColor.copy(alpha = 0.18f),
                                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                                            )
                                                        }
                                                    }
                                                }

                                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    if (nextSeg != null) {
                                                        Text(
                                                            "NEXT (⏸ ${"%.1f".format(Locale.US, nextSeg.pauseSeconds)}s):",
                                                            color = accentColor.copy(alpha = 0.7f),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = nextSeg.text,
                                                            color = primaryTextColor.copy(alpha = 0.72f),
                                                            fontFamily = resolvedFontFamily,
                                                            fontSize = (fontSizeSp * 0.64f).sp,
                                                            textAlign = textAlign,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.fillMaxWidth().clickable {
                                                                currentSegmentIndex = safeIdx + 1
                                                                segmentProgress = 0f
                                                                inAutoPause = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isCameraActive) {
                                teleprompterSurfaceComposable(Modifier.fillMaxSize())
                            } else {
                                when (readerPrefs.cameraLayoutMode) {
                                    CameraLayoutMode.SPLIT -> {
                                        Column(Modifier.fillMaxSize()) {
                                            cameraSurfaceComposable(
                                                Modifier.fillMaxWidth().weight(0.35f).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                                            )
                                            teleprompterSurfaceComposable(Modifier.fillMaxWidth().weight(0.65f))
                                        }
                                    }
                                    CameraLayoutMode.TRANSLUCENT_OVERLAY -> {
                                        Box(Modifier.fillMaxSize()) {
                                            cameraSurfaceComposable(Modifier.fillMaxSize())
                                            teleprompterSurfaceComposable(Modifier.fillMaxSize())
                                        }
                                    }
                                    CameraLayoutMode.PIP -> {
                                        Box(Modifier.fillMaxSize()) {
                                            teleprompterSurfaceComposable(Modifier.fillMaxSize())
                                            cameraSurfaceComposable(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .size(width = 112.dp, height = 148.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }

                            // 3-2-1 Recording Pre-Roll Countdown Overlay
                            if (countdownRemaining > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = StudioCard,
                                        shape = CircleShape,
                                        border = BorderStroke(3.dp, StudioGold),
                                        modifier = Modifier.size(110.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "$countdownRemaining",
                                                color = StudioGold,
                                                fontSize = 44.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Live Speed + Start Offset + Explicit Start / Pause / Resume / Stop Teleprompter Controls
                        if (readerPrefs.teleprompterMode == TeleprompterScrollMode.CONTINUOUS) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(StudioCharcoal.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "Speed ${readerPrefs.continuousSpeedPxPerSec.toInt()} px/s",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            readerPrefs = readerPrefs.copy(
                                                continuousSpeedPxPerSec = (readerPrefs.continuousSpeedPxPerSec - 8f).coerceAtLeast(12f)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) { Text("-", color = StudioWhite, fontSize = 12.sp) }
                                    Slider(
                                        value = readerPrefs.continuousSpeedPxPerSec,
                                        onValueChange = { readerPrefs = readerPrefs.copy(continuousSpeedPxPerSec = it) },
                                        valueRange = 12f..220f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            readerPrefs = readerPrefs.copy(
                                                continuousSpeedPxPerSec = (readerPrefs.continuousSpeedPxPerSec + 8f).coerceAtMost(220f)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) { Text("+", color = StudioWhite, fontSize = 12.sp) }
                                }

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (continuousRunning) pauseTeleprompterScrolling() else startTeleprompterScrolling()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (continuousRunning) StudioAmber else StudioBlue,
                                            contentColor = if (continuousRunning) Color.Black else Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1.2f)
                                    ) {
                                        Text(
                                            if (continuousRunning) "Pause" else if (continuousScrollState.value > 0) "Resume" else "Start",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(
                                        onClick = { stopTeleprompterScrolling(resetToStart = true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.secondary, contentColor = YtTheme.colors.onSecondary),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(0.85f)
                                    ) {
                                        Text("Stop", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val nextFrac = when {
                                                readerPrefs.startOffsetFrac < 0.2f -> 0.25f
                                                readerPrefs.startOffsetFrac < 0.45f -> 0.50f
                                                readerPrefs.startOffsetFrac < 0.7f -> 0.75f
                                                else -> 0f
                                            }
                                            readerPrefs = readerPrefs.copy(startOffsetFrac = nextFrac)
                                            val target = (continuousScrollState.maxValue * nextFrac).toInt()
                                            scope.launch { continuousScrollState.scrollTo(target) }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(0.95f)
                                    ) { Text("At ${(readerPrefs.startOffsetFrac * 100).toInt()}%", fontSize = 10.sp, color = StudioWhite) }
                                }
                            }
                        } else {
                            // Segment or 3-Line Stage Transport Controls (Start/Pause/Resume/Stop + Prev/Next)
                            val isThreeLine = readerPrefs.teleprompterMode == TeleprompterScrollMode.THREE_LINE_STAGE
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (isThreeLine) {
                                            if (currentLineIndex > 0) {
                                                currentLineIndex--
                                                segmentProgress = 0f
                                                inAutoPause = false
                                            }
                                        } else if (currentSegmentIndex > 0) {
                                            currentSegmentIndex--
                                            segmentProgress = 0f
                                            inAutoPause = false
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(0.8f)
                                ) { Text("Prev", fontSize = 11.sp) }

                                Button(
                                    onClick = { teleprompterRunning = !teleprompterRunning },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (teleprompterRunning) StudioAmber else StudioBlue,
                                        contentColor = if (teleprompterRunning) Color.Black else Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1.1f)
                                ) {
                                    Text(
                                        if (teleprompterRunning) "Pause"
                                        else if (segmentProgress > 0f || (if (isThreeLine) currentLineIndex else currentSegmentIndex) > 0) "Resume"
                                        else "Start",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = { stopTeleprompterScrolling(resetToStart = true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.secondary, contentColor = YtTheme.colors.onSecondary),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(0.75f)
                                ) { Text("Stop", fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                                OutlinedButton(
                                    onClick = {
                                        if (isThreeLine) {
                                            if (currentLineIndex < lineItems.lastIndex) {
                                                currentLineIndex++
                                                segmentProgress = 0f
                                                inAutoPause = false
                                            }
                                        } else if (currentSegmentIndex < activeSegments.lastIndex) {
                                            currentSegmentIndex++
                                            segmentProgress = 0f
                                            inAutoPause = false
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(0.8f)
                                ) { Text("Next", fontSize = 11.sp) }

                                OutlinedButton(
                                    onClick = { showJumpDialog = true },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        if (isThreeLine) "L${currentLineIndex + 1}/${lineItems.size.coerceAtLeast(1)}"
                                        else "#${currentSegmentIndex + 1}/${activeSegments.size.coerceAtLeast(1)}",
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                RecordStudioTab.ENHANCE_EXPORT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (readerPrefs.lastVideoPath.isNotBlank() && File(readerPrefs.lastVideoPath).exists()) {
                            Card(colors = CardDefaults.cardColors(containerColor = StudioCard), border = BorderStroke(1.dp, StudioBlue)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Camera Video Recording (MP4)", color = StudioBlue, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("Clean camera MP4 saved locally (teleprompter overlays excluded).", color = StudioMuted, fontSize = 11.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { showVideoPreviewDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Play Video", fontSize = 11.sp) }
                                        Button(
                                            onClick = {
                                                val res = cameraRecorder.saveVideoToGallery(readerPrefs.lastVideoPath, projectTitle)
                                                statusMessage = if (res != null) "Saved MP4 to Movies/YT!" else "Gallery save failed."
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Save Gallery", fontSize = 11.sp) }
                                        OutlinedButton(
                                            onClick = {
                                                cameraRecorder.buildShareVideoIntent(readerPrefs.lastVideoPath)?.let { intent ->
                                                    context.startActivity(Intent.createChooser(intent, "Share Recorded Video"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Share MP4", fontSize = 11.sp, color = StudioGold) }
                                    }
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = StudioCard), border = BorderStroke(1.dp, StudioBorder)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Studio Voice Enhancement (On-Device DSP)", color = StudioGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "Reduces background hiss, gates silence, balances vocal clarity, and normalizes volume efficiently on low-memory devices.",
                                    color = StudioMuted,
                                    fontSize = 11.sp
                                )

                                ToggleSettingRow("Noise Reduction", enhancementSettings.noiseReductionEnabled) {
                                    enhancementSettings = enhancementSettings.copy(noiseReductionEnabled = it)
                                }
                                SliderSettingRow("Reduction Strength", enhancementSettings.noiseReductionStrength, 0f..1f) {
                                    enhancementSettings = enhancementSettings.copy(noiseReductionStrength = it)
                                }
                                ToggleSettingRow("Noise Gate", enhancementSettings.noiseGateEnabled) {
                                    enhancementSettings = enhancementSettings.copy(noiseGateEnabled = it)
                                }
                                SliderSettingRow("Gate Threshold (${enhancementSettings.noiseGateThresholdDb.toInt()} dB)", enhancementSettings.noiseGateThresholdDb, -60f..-22f) {
                                    enhancementSettings = enhancementSettings.copy(noiseGateThresholdDb = it)
                                }
                                ToggleSettingRow("Equalizer (HPF + Vocal Presence + Air)", enhancementSettings.equalizerEnabled) {
                                    enhancementSettings = enhancementSettings.copy(equalizerEnabled = it)
                                }
                                SliderSettingRow("Mid Clarity (${"%.1f".format(Locale.US, enhancementSettings.midPresenceDb)} dB)", enhancementSettings.midPresenceDb, -3f..8f) {
                                    enhancementSettings = enhancementSettings.copy(midPresenceDb = it)
                                }
                                ToggleSettingRow("Dynamic Compressor", enhancementSettings.compressorEnabled) {
                                    enhancementSettings = enhancementSettings.copy(compressorEnabled = it)
                                }
                                ToggleSettingRow("Volume Normalization", enhancementSettings.normalizationEnabled) {
                                    enhancementSettings = enhancementSettings.copy(normalizationEnabled = it)
                                }
                                ToggleSettingRow("Voice Clarity Enhancement", enhancementSettings.clarityEnabled) {
                                    enhancementSettings = enhancementSettings.copy(clarityEnabled = it)
                                }

                                Button(
                                    onClick = {
                                        enhancementBusy = true
                                        scope.launch {
                                            val outPath = audioEngine.applyVoiceEnhancement(enhancementSettings) { p ->
                                                enhancementProgress = p
                                            }
                                            enhancementBusy = false
                                            if (outPath != null) {
                                                pushHistory("Applied Studio Voice Enhancement")
                                                persistCurrentProject(silent = true)
                                                statusMessage = "Studio Voice Enhancement complete!"
                                            } else {
                                                statusMessage = "Record voice first before applying enhancement."
                                            }
                                        }
                                    },
                                    enabled = !enhancementBusy && audioState.rawFilePath.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioGold, contentColor = YtTheme.colors.onPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (enhancementBusy) "Processing ${(enhancementProgress * 100).toInt()}%..." else "Process Studio Enhancement", fontWeight = FontWeight.Bold)
                                }

                                // Original vs Enhanced A/B Preview
                                if (audioState.rawFilePath.isNotBlank()) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !audioState.playingEnhanced,
                                            onClick = { audioEngine.switchPlaybackSource(false) },
                                            label = { Text("Original Audio") },
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilterChip(
                                            selected = audioState.playingEnhanced,
                                            enabled = audioState.enhancedFilePath.isNotBlank(),
                                            onClick = { audioEngine.switchPlaybackSource(true) },
                                            label = { Text("Studio Enhanced") },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = StudioCard), border = BorderStroke(1.dp, StudioBorder)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Export & Share Audio", color = StudioCream, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                val hasAudio = audioState.rawFilePath.isNotBlank()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = hasAudio,
                                        onClick = {
                                            val safeName = projectTitle.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                                            wavExportLauncher.launch("${safeName}.wav")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlue),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Export WAV", fontWeight = FontWeight.Bold) }

                                    Button(
                                        enabled = hasAudio,
                                        onClick = {
                                            val safeName = projectTitle.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                                            m4aExportLauncher.launch("${safeName}.m4a")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Export M4A", fontWeight = FontWeight.Bold) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        enabled = hasAudio,
                                        onClick = {
                                            scope.launch {
                                                val intent = audioEngine.shareRecording(useEnhanced = audioState.playingEnhanced, asM4a = true)
                                                if (intent != null) {
                                                    context.startActivity(Intent.createChooser(intent, "Share Narration Audio"))
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, tint = StudioGold)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share M4A", color = StudioGold)
                                    }
                                    OutlinedButton(
                                        enabled = hasAudio,
                                        onClick = { confirmDeleteAudio = true },
                                        border = BorderStroke(1.dp, StudioRed),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = StudioRed)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete Audio", color = StudioRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Recording Studio Toolbar + Live Waveform + Camera/Mic Status
        FixedStudioBottomToolbar(
            audioState = audioState,
            captureMode = readerPrefs.captureMode,
            cameraState = cameraState,
            camElapsedMs = camLiveElapsedMs,
            hasVideoRecording = readerPrefs.lastVideoPath.isNotBlank() && File(readerPrefs.lastVideoPath).exists(),
            onRecord = ::handleRecordPress,
            onPause = ::handlePausePress,
            onResume = ::handleResumePress,
            onStop = ::handleStopPress,
            onPlayback = {
                if (readerPrefs.captureMode == RecordCaptureMode.CAMERA_VIDEO && readerPrefs.lastVideoPath.isNotBlank()) {
                    showVideoPreviewDialog = true
                } else {
                    audioEngine.startOrTogglePlayback(useEnhanced = audioState.playingEnhanced)
                }
            }
        )
    }
}

@Composable
private fun PdfPageCard(
    pdfUriString: String,
    pageIndex: Int,
    aspectRatio: Float,
    highContrast: Boolean,
    targetWidthPx: Int
) {
    val context = LocalContext.current
    var pageBmp by remember(pdfUriString, pageIndex, highContrast, targetWidthPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pdfUriString, pageIndex, highContrast, targetWidthPx) {
        pageBmp = AmharicPdfExtractor.renderPageForPreviewCached(
            context = context,
            uri = Uri.parse(pdfUriString),
            pageIndex = pageIndex,
            highContrastBinarize = highContrast,
            maxWidthPx = targetWidthPx
        )
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StudioBorder),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f / aspectRatio.coerceIn(0.4f, 2.5f))
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val bmp = pageBmp
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Rendering page ${pageIndex + 1}...", color = Color.DarkGray, fontSize = 12.sp)
            }
            Surface(
                color = Color(0x990B111E),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
            ) {
                Text(
                    "Pg ${pageIndex + 1}",
                    color = StudioWhite,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun FixedStudioBottomToolbar(
    audioState: StudioAudioState,
    captureMode: RecordCaptureMode,
    cameraState: CameraRecorderState,
    camElapsedMs: Long,
    hasVideoRecording: Boolean,
    onRecord: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onPlayback: () -> Unit
) {
    val isCam = captureMode == RecordCaptureMode.CAMERA_VIDEO
    val isRec = if (isCam) cameraState.status == CameraRecStatus.RECORDING else audioState.status == StudioRecordingStatus.RECORDING
    val isPaused = if (isCam) {
        cameraState.status == CameraRecStatus.PAUSED
    } else {
        audioState.status == StudioRecordingStatus.PAUSED || audioState.status == StudioRecordingStatus.PLAYBACK_PAUSED
    }
    val isPlaying = !isCam && audioState.status == StudioRecordingStatus.PLAYING

    val infiniteTransition = rememberInfiniteTransition(label = "RecPulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse),
        label = "RecDotAlpha"
    )

    Surface(
        color = StudioCharcoal,
        border = BorderStroke(1.dp, StudioBorder),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Status + Timer + Live Audio Waveform
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isRec -> StudioRed.copy(alpha = dotAlpha)
                                isPaused -> StudioAmber
                                isPlaying -> StudioGreen
                                else -> StudioMuted
                            }
                        )
                )
                Text(
                    text = if (isCam) {
                        when (cameraState.status) {
                            CameraRecStatus.RECORDING -> "CAM REC"
                            CameraRecStatus.PAUSED -> "CAM PAUSE"
                            CameraRecStatus.STOPPED -> "CAM MP4"
                            CameraRecStatus.IDLE -> "CAM READY"
                        }
                    } else {
                        when (audioState.status) {
                            StudioRecordingStatus.RECORDING -> "REC"
                            StudioRecordingStatus.PAUSED -> "PAUSED"
                            StudioRecordingStatus.PLAYING -> if (audioState.playingEnhanced) "PLAY ENH" else "PLAY RAW"
                            StudioRecordingStatus.PLAYBACK_PAUSED -> "PLAY PAUSE"
                            StudioRecordingStatus.STOPPED -> "SAVED"
                            StudioRecordingStatus.IDLE -> "READY"
                        }
                    },
                    color = if (isRec) StudioRed else if (isCam) StudioBlue else StudioGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Text(
                    text = if (isCam) {
                        formatDurationMs(camElapsedMs)
                    } else if (isPlaying || audioState.status == StudioRecordingStatus.PLAYBACK_PAUSED) {
                        "${formatDurationMs(audioState.playbackPositionMs)} / ${formatDurationMs(audioState.durationMs)}"
                    } else {
                        formatDurationMs(audioState.durationMs)
                    },
                    color = StudioWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                val recWaveColor = StudioRed
                val idleWaveColor = StudioGold
                val borderWaveColor = StudioBorder
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                ) {
                    val bars = audioState.liveWaveform
                    if (bars.isEmpty() || isCam) {
                        drawLine(
                            color = if (isCam && isRec) recWaveColor else borderWaveColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = if (isCam && isRec) 4f else 2f
                        )
                    } else {
                        val barW = (size.width / bars.size.coerceAtLeast(1)).coerceAtLeast(2f)
                        bars.forEachIndexed { idx, amp ->
                            val h = (amp.coerceIn(0.06f, 1f) * size.height)
                            val x = idx * barW
                            val y = (size.height - h) / 2f
                            drawRoundRect(
                                color = if (isRec) recWaveColor else idleWaveColor,
                                topLeft = Offset(x, y),
                                size = Size((barW * 0.68f).coerceAtLeast(1.5f), h),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                }
            }

            // Required 5 Fixed Recording Controls: RECORD, PAUSE, RESUME, STOP, PLAYBACK
            val canPlayback = if (isCam) (!isRec && !isPaused && hasVideoRecording) else (!isRec && !isPaused && audioState.rawFilePath.isNotBlank())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onRecord,
                    enabled = !isRec && !isPaused,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioRed, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isCam) "CAM REC" else "RECORD", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Button(
                    onClick = onPause,
                    enabled = isRec || isPlaying,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioAmber, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PAUSE", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Button(
                    onClick = onResume,
                    enabled = isPaused,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlue, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("RESUME", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Button(
                    onClick = onStop,
                    enabled = isRec || isPaused || isPlaying,
                    colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.secondary, contentColor = YtTheme.colors.onSecondary),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("STOP", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Button(
                    onClick = onPlayback,
                    enabled = canPlayback,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Text(
                        if (isPlaying) "PAUSE" else if (isCam) "WATCH MP4" else "PLAYBACK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = StudioWhite, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderSettingRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = StudioMuted, fontSize = 11.sp)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
