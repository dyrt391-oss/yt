package com.yt.App.survey.one.drawplan

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.data.DrawPlanProjectEntity
import com.yt.App.data.YtDao
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val DpBg: Color @Composable get() = YtTheme.colors.background
private val DpCard: Color @Composable get() = YtTheme.colors.surface
private val DpGold: Color @Composable get() = YtTheme.colors.primary
private val DpCream: Color @Composable get() = YtTheme.colors.onSurface
private val DpIvory: Color @Composable get() = YtTheme.colors.onSurface
private val DpMuted: Color @Composable get() = YtTheme.colors.textMuted
private val DpDivider: Color @Composable get() = YtTheme.colors.border
private val DpSurfaceElev: Color @Composable get() = YtTheme.colors.surfaceElevated
private val DpOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary
private val DpSuccess: Color @Composable get() = YtTheme.colors.success
private val DpSuccessBg: Color @Composable get() = YtTheme.colors.successContainer

private enum class DrawPlanTab(val label: String) {
    DASHBOARD("Dashboard"),
    SITE_SKETCH("site/"),
    EDITOR_2D("2D Plan"),
    VIEWER_3D("3D View"),
    LAND_SURVEY("Land Survey"),
    AI_EXPORT("AI & Export")
}

@Composable
fun DrawPlanScreen(dao: YtDao) {
    val projects by dao.observeDrawPlanProjects().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var activeTab by remember { mutableStateOf(DrawPlanTab.DASHBOARD) }
    var activeProject by remember { mutableStateOf<DrawPlanProjectEntity?>(null) }
    var activeDoc by remember { mutableStateOf(DrawPlanGeometry.createVillaTemplate()) }

    var undoStack by remember { mutableStateOf<List<DrawPlanDocument>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<DrawPlanDocument>>(emptyList()) }
    var showNewModal by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // 2D Editor & Site Workspace Interactive State
    var activeTool by remember { mutableStateOf(DrawTool.WALL) }
    var whiteCanvas by remember { mutableStateOf(true) }
    var showGrid by remember { mutableStateOf(true) }
    var snapGrid by remember { mutableStateOf(true) }
    var autoStraight by remember { mutableStateOf(true) }
    var autoCorner by remember { mutableStateOf(true) }
    var autoSnap by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }

    var zoom by remember { mutableFloatStateOf(38f) } // px per meter
    var panOffset by remember { mutableStateOf(Offset(60f, 70f)) }
    var wallStartWorld by remember { mutableStateOf<DrawPoint?>(null) }
    var roomStartWorld by remember { mutableStateOf<DrawPoint?>(null) }
    var continuationAnchor by remember { mutableStateOf<DrawPoint?>(null) }
    var selectedWallId by remember { mutableStateOf<String?>(null) }
    var selectedOpeningId by remember { mutableStateOf<String?>(null) }
    var selectedFurnId by remember { mutableStateOf<String?>(null) }
    var pendingDoorHit by remember { mutableStateOf<WallOpeningHit?>(null) }
    var pendingDoorTargetIsSite by remember { mutableStateOf(false) }
    var activeFurnIdx by remember { mutableIntStateOf(0) }

    // 3D Orbit Camera
    var orbitYawDeg by remember { mutableFloatStateOf(38f) }
    var orbitPitchDeg by remember { mutableFloatStateOf(34f) }
    var orbitScale by remember { mutableFloatStateOf(1f) }

    // AI Assistant
    var aiPrompt by remember { mutableStateOf("3 bedroom villa layout") }

    val saveProjectNow: (DrawPlanDocument, Boolean) -> Unit = { nextDoc, pushUndo ->
        if (pushUndo) {
            undoStack = (undoStack.takeLast(19) + activeDoc)
            redoStack = emptyList()
        }
        activeDoc = nextDoc
        val current = activeProject
        if (current != null) {
            val updated = current.copy(
                updatedAt = System.currentTimeMillis(),
                documentJson = DrawPlanJsonCodec.encode(nextDoc)
            )
            activeProject = updated
            scope.launch { dao.upsertDrawPlanProject(updated) }
        }
    }

    val pngExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val curProj = activeProject
        if (uri != null && curProj != null) {
            var bmp: Bitmap? = null
            try {
                bmp = DrawPlanBlueprintBridge.renderProjectBlueprintBitmap(curProj, activeDoc)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                statusMessage = "Blueprint PNG exported offline"
            } catch (_: OutOfMemoryError) {
                statusMessage = "Low memory exporting PNG"
            } finally {
                if (bmp != null && !bmp.isRecycled) bmp.recycle()
            }
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val curProj = activeProject
        if (uri != null && curProj != null) {
            scope.launch {
                runCatching {
                    val pdfFile = DrawPlanBlueprintBridge.generateBlueprintPdfFile(context, curProj, activeDoc)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            pdfFile.inputStream().use { inp -> inp.copyTo(out) }
                        }
                    }
                    statusMessage = "Blueprint A4 PDF exported offline"
                }.onFailure {
                    statusMessage = "PDF export failed: ${it.message}"
                }
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && activeProject != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(DrawPlanJsonCodec.encode(activeDoc).toByteArray())
            }
            statusMessage = "Project JSON backup exported offline"
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            if (!text.isNullOrBlank()) {
                val parsed = DrawPlanJsonCodec.decode(text)
                scope.launch {
                    val entity = DrawPlanProjectEntity(
                        name = "Imported Plan",
                        category = "Residential House",
                        description = "Offline JSON backup",
                        locationText = "",
                        unit = "m",
                        floorCount = parsed.floorNames.size,
                        updatedAt = System.currentTimeMillis(),
                        documentJson = DrawPlanJsonCodec.encode(parsed)
                    )
                    val newId = dao.upsertDrawPlanProject(entity)
                    activeProject = entity.copy(id = newId)
                    activeDoc = parsed
                    activeTab = DrawPlanTab.EDITOR_2D
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DpBg)
    ) {
        // Top Tab Strip when inside a project (hidden in Full Screen drawing mode for max canvas)
        val topProject = activeProject
        if (!isFullscreen && activeTab != DrawPlanTab.DASHBOARD && topProject != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DpSurfaceElev)
                    .border(BorderStroke(0.5.dp, DpDivider))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = { activeTab = DrawPlanTab.DASHBOARD }) {
                    Icon(Icons.Default.Home, contentDescription = "Dashboard", tint = DpGold)
                }
                Text(
                    topProject.name,
                    color = DpCream,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
                listOf(
                    DrawPlanTab.SITE_SKETCH,
                    DrawPlanTab.EDITOR_2D,
                    DrawPlanTab.VIEWER_3D,
                    DrawPlanTab.LAND_SURVEY,
                    DrawPlanTab.AI_EXPORT
                ).forEach { tab ->
                    val selected = activeTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DpGold,
                            selectedLabelColor = DpOnPrimary,
                            containerColor = DpCard,
                            labelColor = DpIvory
                        )
                    )
                }
            }
        }

        statusMessage?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DpSuccessBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(msg, color = DpSuccess, fontSize = 12.sp)
                Text(
                    "OK",
                    color = DpCream,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { statusMessage = null }
                )
            }
        }

        when (activeTab) {
            DrawPlanTab.DASHBOARD -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(YtTheme.colors.cornerRadiusDp.dp)
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "survey / 1 / DRAWPLAN /",
                                    color = DpGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "DrawPlan Architectural & Land Survey",
                                    color = DpCream,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "100% Offline 2D CAD Editor, Interactive 3D Viewer, Land Survey & PNG/JSON Export.",
                                    color = DpMuted,
                                    fontSize = 12.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showNewModal = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DpGold,
                                            contentColor = DpOnPrimary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("New Project", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { jsonImportLauncher.launch(arrayOf("application/json")) },
                                        border = BorderStroke(1.dp, DpGold.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Import JSON", color = DpCream)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val dpConfig by rememberSectionDisplayConfig(
                            sectionKey = "servey_drawplan_projects",
                            defaultViewMode = GlobalViewMode.DETAILED_LIST,
                            defaultSortField = GlobalSortField.DATE,
                            defaultSortDirection = GlobalSortDirection.DESCENDING
                        )
                        var dpQuery by remember { mutableStateOf("") }
                        var dpMultiSelect by remember { mutableStateOf(false) }
                        var dpSelectedIds by remember { mutableStateOf(setOf<String>()) }

                        val dpItems = remember(projects, dpQuery) {
                            projects.filter { p ->
                                dpQuery.isBlank() || p.name.contains(dpQuery, ignoreCase = true) ||
                                    p.category.contains(dpQuery, ignoreCase = true) ||
                                    p.locationText.contains(dpQuery, ignoreCase = true)
                            }.map { proj ->
                                val doc = DrawPlanJsonCodec.decode(proj.documentJson)
                                val area = DrawPlanGeometry.totalBuildingAreaSqM(doc)
                                GlobalDisplayItem(
                                    data = proj to doc,
                                    id = "dp_${proj.id}",
                                    title = proj.name,
                                    subtitle = "${doc.rooms.size} rooms · ${DrawPlanGeometry.formatArea(area, proj.unit)}${if (proj.locationText.isNotBlank()) " · ${proj.locationText}" else ""}",
                                    typeLabel = proj.category.ifBlank { "DrawPlan" },
                                    sizeLabel = "${doc.rooms.size} rooms · ${proj.floorCount}F",
                                    sizeSortValue = area.toDouble().coerceAtLeast(doc.rooms.size.toDouble()),
                                    dateLabel = formatShortEpochDate(proj.updatedAt),
                                    dateSortEpochMs = proj.updatedAt,
                                    imagePath = null
                                )
                            }
                        }
                        val dpResult = remember(dpItems, dpConfig) { applyDisplayFilterAndSort(dpItems, dpConfig) }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "My Designs & Offline Projects (${dpResult.visibleItems.size})",
                                color = DpCream,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            OutlinedTextField(
                                value = dpQuery,
                                onValueChange = { dpQuery = it },
                                label = { Text("Search DrawPlan projects...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlobalSectionToolbar(
                                sectionKey = "servey_drawplan_projects",
                                sectionTitle = "DrawPlan Projects",
                                config = dpConfig,
                                visibleCount = dpResult.visibleItems.size,
                                hiddenCount = dpResult.hiddenCount,
                                multiSelectActive = dpMultiSelect,
                                selectedCount = dpSelectedIds.size,
                                onToggleMultiSelect = {
                                    dpMultiSelect = !dpMultiSelect
                                    if (!dpMultiSelect) dpSelectedIds = emptySet()
                                },
                                onSelectAll = { dpSelectedIds = dpResult.visibleItems.map { it.id }.toSet() },
                                onClearSelection = { dpSelectedIds = emptySet() },
                                onBulkHideOrUnhide = { hide ->
                                    GlobalDisplayStore.setItemsHidden(context, "servey_drawplan_projects", dpSelectedIds, hide)
                                    dpSelectedIds = emptySet()
                                    dpMultiSelect = false
                                },
                                onBulkDelete = {
                                    val targets = dpResult.visibleItems.filter { dpSelectedIds.contains(it.id) }.map { it.data.first }
                                    if (projects.size - targets.size >= 1) {
                                        scope.launch { targets.forEach { dao.deleteDrawPlanProject(it) } }
                                    } else {
                                        statusMessage = "Keep at least 1 DrawPlan project."
                                    }
                                    dpSelectedIds = emptySet()
                                    dpMultiSelect = false
                                }
                            )
                            GlobalCollectionContainer(
                                result = dpResult,
                                config = dpConfig,
                                scrollable = false,
                                multiSelectActive = dpMultiSelect,
                                selectedIds = dpSelectedIds,
                                onToggleSelect = { item ->
                                    dpSelectedIds = if (dpSelectedIds.contains(item.id)) dpSelectedIds - item.id else dpSelectedIds + item.id
                                },
                                onItemClick = { item ->
                                    val (proj, doc) = item.data
                                    activeProject = proj
                                    activeDoc = doc
                                    undoStack = emptyList()
                                    redoStack = emptyList()
                                    activeTab = DrawPlanTab.EDITOR_2D
                                },
                                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "servey_drawplan_projects", it.id) },
                                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "servey_drawplan_projects", true) },
                                onDelete = if (projects.size > 1) {
                                    { item -> scope.launch { dao.deleteDrawPlanProject(item.data.first) } }
                                } else null,
                                customRowActions = { item ->
                                    val (proj, doc) = item.data
                                    TextButton(
                                        onClick = {
                                            activeProject = proj
                                            activeDoc = doc
                                            undoStack = emptyList()
                                            redoStack = emptyList()
                                            activeTab = DrawPlanTab.SITE_SKETCH
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("site/", color = DpGold, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    TextButton(
                                        onClick = {
                                            activeProject = proj
                                            activeDoc = doc
                                            activeTab = DrawPlanTab.VIEWER_3D
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("3D", color = DpCream, fontSize = 11.sp) }
                                    TextButton(
                                        onClick = {
                                            activeProject = proj
                                            activeDoc = doc
                                            activeTab = DrawPlanTab.LAND_SURVEY
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) { Text("Survey", color = DpCream, fontSize = 11.sp) }
                                }
                            )
                        }
                    }
                }
            }

            DrawPlanTab.SITE_SKETCH -> {
                val measurer = rememberTextMeasurer()
                val unit = activeProject?.unit ?: "m"
                var siteTool by remember { mutableStateOf(DrawTool.HAND_LINE) }
                var rawStroke by remember { mutableStateOf<List<DrawPoint>>(emptyList()) }
                val livePoly = remember(rawStroke, autoStraight, autoCorner, autoSnap, snapGrid, activeDoc.walls) {
                    if (rawStroke.size >= 2) {
                        DrawPlanGeometry.convertHandStrokeToAutoCornerPolyline(
                            rawPoints = rawStroke,
                            orthoSnap = autoStraight,
                            gridM = 0.5f,
                            snapToGrid = snapGrid,
                            existingWalls = activeDoc.walls,
                            autoCorner = autoCorner,
                            autoSnap = autoSnap
                        )
                    } else emptyList()
                }
                val liveLenM = remember(livePoly) {
                    if (livePoly.size >= 2) {
                        hypot(
                            livePoly.last().x - livePoly[livePoly.lastIndex - 1].x,
                            livePoly.last().y - livePoly[livePoly.lastIndex - 1].y
                        )
                    } else 0f
                }

                Column(Modifier.fillMaxSize()) {
                    // Compact Site Tool & Smart Snap Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DpSurfaceElev)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            DrawTool.HAND_LINE,
                            DrawTool.WALL,
                            DrawTool.DOOR,
                            DrawTool.WINDOW,
                            DrawTool.SELECT,
                            DrawTool.MOVE,
                            DrawTool.ERASER,
                            DrawTool.PAN
                        ).forEach { tool ->
                            FilterChip(
                                selected = siteTool == tool,
                                onClick = {
                                    siteTool = tool
                                    if (tool != DrawTool.WALL) wallStartWorld = null
                                },
                                label = { Text(tool.label, fontSize = 11.sp) }
                            )
                        }
                        FilterChip(selected = showGrid, onClick = { showGrid = !showGrid }, label = { Text("Grid", fontSize = 11.sp) })
                        FilterChip(selected = autoStraight, onClick = { autoStraight = !autoStraight }, label = { Text("Auto-Straight", fontSize = 11.sp) })
                        FilterChip(selected = autoCorner, onClick = { autoCorner = !autoCorner }, label = { Text("Auto-Corner", fontSize = 11.sp) })
                        FilterChip(selected = autoSnap, onClick = { autoSnap = !autoSnap; snapGrid = !autoSnap }, label = { Text("Auto-Snap", fontSize = 11.sp) })
                        FilterChip(selected = whiteCanvas, onClick = { whiteCanvas = !whiteCanvas }, label = { Text(if (whiteCanvas) "White" else "Dark", fontSize = 11.sp) })
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    val prev = undoStack.last()
                                    undoStack = undoStack.dropLast(1)
                                    redoStack = redoStack + activeDoc
                                    saveProjectNow(prev, false)
                                }
                            },
                            enabled = undoStack.isNotEmpty()
                        ) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = DpCream) }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    val nxt = redoStack.last()
                                    redoStack = redoStack.dropLast(1)
                                    undoStack = undoStack + activeDoc
                                    saveProjectNow(nxt, false)
                                }
                            },
                            enabled = redoStack.isNotEmpty()
                        ) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = DpCream) }
                        IconButton(onClick = { zoom = max(14f, zoom - 6f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = DpIvory)
                        }
                        IconButton(onClick = { zoom = min(96f, zoom + 6f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = DpIvory)
                        }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Full Screen",
                                tint = DpGold
                            )
                        }
                    }

                    // Thin Smart Telemetry Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DpCard)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (liveLenM > 0f) "Live: ${DrawPlanGeometry.formatDualLength(liveLenM, unit)}"
                            else if (wallStartWorld != null) "Tap wall end point (auto-snaps corners & 90°)"
                            else "White CAD Canvas · Hand-draw or chain walls seamlessly",
                            color = DpGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Walls: ${activeDoc.walls.size} · Doors: ${activeDoc.openings.count { it.kind == "door" }}",
                            color = DpSuccess,
                            fontSize = 11.sp
                        )
                    }

                    // Expanded Unlimited Canvas
                    val siteAccentColor = DpGold
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(if (whiteCanvas) Color.White else Color(0xFF0E1217))
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(siteTool, autoStraight, autoCorner, autoSnap, snapGrid, zoom, panOffset, activeDoc, selectedWallId) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val raw = DrawPoint((start.x - panOffset.x) / zoom, (start.y - panOffset.y) / zoom)
                                            if (siteTool == DrawTool.HAND_LINE) {
                                                val snapped = DrawPlanGeometry.computeSmartSnapPoint(
                                                    raw, activeDoc.walls, continuationAnchor, 0.5f, snapGrid, autoStraight, autoCorner, autoSnap
                                                ).point
                                                rawStroke = listOf(snapped)
                                            } else if (siteTool == DrawTool.MOVE) {
                                                val wHit = activeDoc.walls.lastOrNull {
                                                    DrawPlanGeometry.pointToSegmentDist(raw.x, raw.y, it.x1, it.y1, it.x2, it.y2).first < 0.65f
                                                }
                                                selectedWallId = wHit?.id
                                            }
                                        },
                                        onDrag = { change, drag ->
                                            change.consume()
                                            if (siteTool == DrawTool.PAN) {
                                                panOffset += drag
                                            } else if (siteTool == DrawTool.HAND_LINE) {
                                                val pt = DrawPoint(
                                                    (change.position.x - panOffset.x) / zoom,
                                                    (change.position.y - panOffset.y) / zoom
                                                )
                                                rawStroke = rawStroke + pt
                                            } else if (siteTool == DrawTool.MOVE && selectedWallId != null) {
                                                val dxM = drag.x / zoom
                                                val dyM = drag.y / zoom
                                                val moved = activeDoc.walls.map { w ->
                                                    if (w.id == selectedWallId) {
                                                        w.copy(x1 = w.x1 + dxM, y1 = w.y1 + dyM, x2 = w.x2 + dxM, y2 = w.y2 + dyM)
                                                    } else w
                                                }
                                                saveProjectNow(activeDoc.copy(walls = moved), false)
                                            }
                                        },
                                        onDragEnd = {
                                            if (siteTool == DrawTool.HAND_LINE && rawStroke.size >= 2) {
                                                val poly = DrawPlanGeometry.convertHandStrokeToAutoCornerPolyline(
                                                    rawStroke, autoStraight, 0.5f, snapGrid, activeDoc.walls, autoCorner, autoSnap
                                                )
                                                val newWalls = mutableListOf<DrawWall>()
                                                for (i in 1 until poly.size) {
                                                    val p1 = poly[i - 1]
                                                    val p2 = poly[i]
                                                    if (hypot(p2.x - p1.x, p2.y - p1.y) >= 0.25f) {
                                                        newWalls += DrawWall(
                                                            "sw_${System.currentTimeMillis()}_$i",
                                                            p1.x, p1.y, p2.x, p2.y,
                                                            colorHex = "#000000"
                                                        )
                                                    }
                                                }
                                                if (newWalls.isNotEmpty()) {
                                                    continuationAnchor = poly.last()
                                                    saveProjectNow(activeDoc.copy(walls = activeDoc.walls + newWalls), true)
                                                }
                                            } else if (siteTool == DrawTool.MOVE && selectedWallId != null) {
                                                saveProjectNow(activeDoc, true)
                                            }
                                            rawStroke = emptyList()
                                        }
                                    )
                                }
                                .pointerInput(siteTool, autoStraight, autoCorner, autoSnap, snapGrid, zoom, panOffset, activeDoc, wallStartWorld) {
                                    detectTapGestures { pos ->
                                        val raw = DrawPoint((pos.x - panOffset.x) / zoom, (pos.y - panOffset.y) / zoom)
                                        when (siteTool) {
                                            DrawTool.WALL -> {
                                                val snapPt = DrawPlanGeometry.computeSmartSnapPoint(
                                                    raw, activeDoc.walls, wallStartWorld ?: continuationAnchor,
                                                    0.5f, snapGrid, autoStraight, autoCorner, autoSnap
                                                ).point
                                                val start = wallStartWorld
                                                if (start == null) {
                                                    wallStartWorld = snapPt
                                                } else if (hypot(snapPt.x - start.x, snapPt.y - start.y) >= 0.2f) {
                                                    val nw = DrawWall("sw_${System.currentTimeMillis()}", start.x, start.y, snapPt.x, snapPt.y, colorHex = "#000000")
                                                    saveProjectNow(activeDoc.copy(walls = activeDoc.walls + nw), true)
                                                    wallStartWorld = snapPt
                                                    continuationAnchor = snapPt
                                                }
                                            }
                                            DrawTool.DOOR -> {
                                                val hit = DrawPlanGeometry.detectWallHitForOpening(raw, activeDoc.walls, 0.95f)
                                                if (hit != null) {
                                                    pendingDoorTargetIsSite = true
                                                    pendingDoorHit = hit
                                                } else {
                                                    statusMessage = "Tap directly on a wall to insert door & split wall"
                                                }
                                            }
                                            DrawTool.WINDOW -> {
                                                val hit = DrawPlanGeometry.detectWallHitForOpening(raw, activeDoc.walls, 0.95f)
                                                if (hit != null) {
                                                    val res = DrawPlanGeometry.insertWindowAndSplitWall(
                                                        walls = activeDoc.walls,
                                                        targetWall = hit.wall,
                                                        clickT = hit.t,
                                                        windowType = "Standard Window",
                                                        widthM = 1.4f
                                                    )
                                                    saveProjectNow(activeDoc.copy(walls = res.walls, openings = activeDoc.openings + res.door), true)
                                                    continuationAnchor = res.jambRight
                                                    statusMessage = "Window inserted & wall split"
                                                } else {
                                                    val op = DrawOpening(
                                                        id = "win_${System.currentTimeMillis()}",
                                                        kind = "window",
                                                        label = "Standard Window",
                                                        x = raw.x,
                                                        y = raw.y,
                                                        widthM = 1.4f,
                                                        angleDeg = 0f,
                                                        wallId = null
                                                    )
                                                    saveProjectNow(activeDoc.copy(openings = activeDoc.openings + op), true)
                                                }
                                            }
                                            DrawTool.SELECT -> {
                                                val oHit = activeDoc.openings.lastOrNull { hypot(it.x - raw.x, it.y - raw.y) < 0.8f }
                                                if (oHit != null) {
                                                    selectedOpeningId = oHit.id; selectedWallId = null
                                                } else {
                                                    val wHit = activeDoc.walls.lastOrNull {
                                                        DrawPlanGeometry.pointToSegmentDist(raw.x, raw.y, it.x1, it.y1, it.x2, it.y2).first < 0.6f
                                                    }
                                                    selectedWallId = wHit?.id; selectedOpeningId = null
                                                }
                                            }
                                            DrawTool.ERASER -> {
                                                val oIdx = activeDoc.openings.indexOfLast { hypot(it.x - raw.x, it.y - raw.y) < 0.75f }
                                                if (oIdx >= 0) {
                                                    saveProjectNow(activeDoc.copy(openings = activeDoc.openings.filterIndexed { i, _ -> i != oIdx }), true)
                                                } else {
                                                    val wIdx = activeDoc.walls.indexOfLast {
                                                        DrawPlanGeometry.pointToSegmentDist(raw.x, raw.y, it.x1, it.y1, it.x2, it.y2).first < 0.6f
                                                    }
                                                    if (wIdx >= 0) {
                                                        saveProjectNow(activeDoc.copy(walls = activeDoc.walls.filterIndexed { i, _ -> i != wIdx }), true)
                                                    }
                                                }
                                            }
                                            else -> {}
                                        }
                                    }
                                }
                        ) {
                            draw2dFloorPlan(
                                scope = this,
                                doc = activeDoc,
                                zoom = zoom,
                                pan = panOffset,
                                unit = unit,
                                measurer = measurer,
                                wallStart = wallStartWorld,
                                roomStart = null,
                                whiteCanvas = whiteCanvas,
                                showGrid = showGrid,
                                selectedWallId = selectedWallId,
                                selectedOpeningId = selectedOpeningId,
                                selectedFurnId = null,
                                continuationAnchor = continuationAnchor,
                                renderFurniture = false,
                                accentColor = siteAccentColor
                            )
                            if (livePoly.size >= 2) {
                                for (i in 1 until livePoly.size) {
                                    val p1 = livePoly[i - 1]
                                    val p2 = livePoly[i]
                                    val s1 = Offset(panOffset.x + p1.x * zoom, panOffset.y + p1.y * zoom)
                                    val s2 = Offset(panOffset.x + p2.x * zoom, panOffset.y + p2.y * zoom)
                                    drawLine(Color(0xFF2563EB), s1, s2, strokeWidth = 8f, cap = StrokeCap.Round)
                                    val segM = hypot(p2.x - p1.x, p2.y - p1.y)
                                    val lbl = DrawPlanGeometry.formatDualLength(segM, unit)
                                    val lyt = measurer.measure(lbl, style = TextStyle(color = Color(0xFF1D4ED8), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                    drawText(lyt, topLeft = Offset((s1.x + s2.x) * 0.5f - lyt.size.width * 0.5f, (s1.y + s2.y) * 0.5f - 22f))
                                }
                            }
                        }
                    }
                }
            }

            DrawPlanTab.EDITOR_2D -> {
                val measurer = rememberTextMeasurer()
                val unit = activeProject?.unit ?: "m"
                Column(Modifier.fillMaxSize()) {
                    // Compact Top Tool Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DpSurfaceElev)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DrawTool.values().filter { it != DrawTool.HAND_LINE }.forEach { tool ->
                            val active = activeTool == tool
                            FilterChip(
                                selected = active,
                                onClick = {
                                    activeTool = tool
                                    if (tool != DrawTool.WALL) wallStartWorld = null
                                    roomStartWorld = null
                                },
                                label = { Text(tool.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DpGold,
                                    selectedLabelColor = DpOnPrimary,
                                    containerColor = DpCard,
                                    labelColor = DpIvory
                                )
                            )
                        }
                        FilterChip(selected = showGrid, onClick = { showGrid = !showGrid }, label = { Text("Grid", fontSize = 11.sp) })
                        FilterChip(selected = autoStraight, onClick = { autoStraight = !autoStraight }, label = { Text("Auto-Straight", fontSize = 11.sp) })
                        FilterChip(selected = autoCorner, onClick = { autoCorner = !autoCorner }, label = { Text("Auto-Corner", fontSize = 11.sp) })
                        FilterChip(selected = autoSnap, onClick = { autoSnap = !autoSnap; snapGrid = !autoSnap }, label = { Text("Auto-Snap", fontSize = 11.sp) })
                        FilterChip(selected = whiteCanvas, onClick = { whiteCanvas = !whiteCanvas }, label = { Text(if (whiteCanvas) "White" else "Dark", fontSize = 11.sp) })
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    val prev = undoStack.last()
                                    undoStack = undoStack.dropLast(1)
                                    redoStack = redoStack + activeDoc
                                    saveProjectNow(prev, false)
                                }
                            },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = DpCream)
                        }
                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    val nxt = redoStack.last()
                                    redoStack = redoStack.dropLast(1)
                                    undoStack = undoStack + activeDoc
                                    saveProjectNow(nxt, false)
                                }
                            },
                            enabled = redoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = DpCream)
                        }
                        IconButton(onClick = { zoom = max(14f, zoom - 6f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = DpIvory)
                        }
                        IconButton(onClick = { zoom = min(96f, zoom + 6f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = DpIvory)
                        }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Full Screen",
                                tint = DpGold
                            )
                        }
                    }

                    // Furniture quick selector strip when Furniture tool active
                    if (activeTool == DrawTool.FURNITURE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(YtTheme.colors.primaryContainer)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DrawPlanGeometry.FURNITURE_TEMPLATES.forEachIndexed { idx, item ->
                                FilterChip(
                                    selected = activeFurnIdx == idx,
                                    onClick = { activeFurnIdx = idx },
                                    label = { Text("${item.name} (${item.widthM}x${item.depthM}m)", fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // Expanded Interactive CAD Canvas (White Paper Default)
                    val editorAccentColor = DpGold
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(if (whiteCanvas) Color.White else Color(0xFF0E1217))
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(activeTool, snapGrid, zoom, panOffset, activeDoc, activeFurnIdx, selectedWallId, selectedOpeningId, selectedFurnId) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            if (activeTool == DrawTool.MOVE) {
                                                val rx = (start.x - panOffset.x) / zoom
                                                val ry = (start.y - panOffset.y) / zoom
                                                val fHit = activeDoc.furniture.lastOrNull { abs(it.x - rx) < 0.9f && abs(it.y - ry) < 0.9f }
                                                if (fHit != null) {
                                                    selectedFurnId = fHit.id; selectedWallId = null; selectedOpeningId = null
                                                } else {
                                                    val oHit = activeDoc.openings.lastOrNull { hypot(it.x - rx, it.y - ry) < 0.8f }
                                                    if (oHit != null) {
                                                        selectedOpeningId = oHit.id; selectedWallId = null; selectedFurnId = null
                                                    } else {
                                                        val wHit = activeDoc.walls.lastOrNull {
                                                            DrawPlanGeometry.pointToSegmentDist(rx, ry, it.x1, it.y1, it.x2, it.y2).first < 0.65f
                                                        }
                                                        selectedWallId = wHit?.id; selectedOpeningId = null; selectedFurnId = null
                                                    }
                                                }
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            if (activeTool == DrawTool.PAN || activeTool == DrawTool.SELECT) {
                                                panOffset += dragAmount
                                            } else if (activeTool == DrawTool.MOVE) {
                                                val dxM = dragAmount.x / zoom
                                                val dyM = dragAmount.y / zoom
                                                when {
                                                    selectedFurnId != null -> {
                                                        saveProjectNow(activeDoc.copy(furniture = activeDoc.furniture.map {
                                                            if (it.id == selectedFurnId) it.copy(x = it.x + dxM, y = it.y + dyM) else it
                                                        }), false)
                                                    }
                                                    selectedOpeningId != null -> {
                                                        saveProjectNow(activeDoc.copy(openings = activeDoc.openings.map {
                                                            if (it.id == selectedOpeningId) it.copy(x = it.x + dxM, y = it.y + dyM) else it
                                                        }), false)
                                                    }
                                                    selectedWallId != null -> {
                                                        saveProjectNow(activeDoc.copy(walls = activeDoc.walls.map {
                                                            if (it.id == selectedWallId) it.copy(x1 = it.x1 + dxM, y1 = it.y1 + dyM, x2 = it.x2 + dxM, y2 = it.y2 + dyM) else it
                                                        }), false)
                                                    }
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            if (activeTool == DrawTool.MOVE && (selectedWallId != null || selectedOpeningId != null || selectedFurnId != null)) {
                                                saveProjectNow(activeDoc, true)
                                            }
                                        }
                                    )
                                }
                                .pointerInput(activeTool, snapGrid, autoStraight, autoCorner, autoSnap, zoom, panOffset, activeDoc, activeFurnIdx, wallStartWorld, roomStartWorld) {
                                    detectTapGestures { offset ->
                                        val raw = DrawPoint((offset.x - panOffset.x) / zoom, (offset.y - panOffset.y) / zoom)
                                        val snapRes = DrawPlanGeometry.computeSmartSnapPoint(
                                            raw, activeDoc.walls, wallStartWorld ?: continuationAnchor,
                                            0.5f, snapGrid, autoStraight, autoCorner, autoSnap
                                        )
                                        val wx = snapRes.point.x
                                        val wy = snapRes.point.y

                                        when (activeTool) {
                                            DrawTool.WALL -> {
                                                val s = wallStartWorld
                                                if (s == null) {
                                                    wallStartWorld = DrawPoint(wx, wy)
                                                } else {
                                                    if (hypot(wx - s.x, wy - s.y) > 0.2f) {
                                                        val newWall = DrawWall("w_${System.currentTimeMillis()}", s.x, s.y, wx, wy, colorHex = "#000000")
                                                        saveProjectNow(activeDoc.copy(walls = activeDoc.walls + newWall), true)
                                                        wallStartWorld = DrawPoint(wx, wy)
                                                        continuationAnchor = DrawPoint(wx, wy)
                                                    }
                                                }
                                            }
                                            DrawTool.ROOM -> {
                                                val s = roomStartWorld
                                                if (s == null) {
                                                    roomStartWorld = DrawPoint(wx, wy)
                                                } else {
                                                    val rx = min(s.x, wx)
                                                    val ry = min(s.y, wy)
                                                    val rw = max(1f, abs(wx - s.x))
                                                    val rh = max(1f, abs(wy - s.y))
                                                    val roomIdx = activeDoc.rooms.size + 1
                                                    val newRoom = DrawRoom("r_${System.currentTimeMillis()}", "Room $roomIdx", "Living Room", rx, ry, rw, rh)
                                                    val perim = listOf(
                                                        DrawWall("rw_t_$roomIdx", rx, ry, rx + rw, ry, colorHex = "#000000"),
                                                        DrawWall("rw_r_$roomIdx", rx + rw, ry, rx + rw, ry + rh, colorHex = "#000000"),
                                                        DrawWall("rw_b_$roomIdx", rx + rw, ry + rh, rx, ry + rh, colorHex = "#000000"),
                                                        DrawWall("rw_l_$roomIdx", rx, ry + rh, rx, ry, colorHex = "#000000")
                                                    )
                                                    saveProjectNow(
                                                        activeDoc.copy(rooms = activeDoc.rooms + newRoom, walls = activeDoc.walls + perim),
                                                        true
                                                    )
                                                    roomStartWorld = null
                                                }
                                            }
                                            DrawTool.DOOR -> {
                                                val hit = DrawPlanGeometry.detectWallHitForOpening(raw, activeDoc.walls, 0.95f)
                                                if (hit != null) {
                                                    pendingDoorTargetIsSite = false
                                                    pendingDoorHit = hit
                                                } else {
                                                    val op = DrawOpening("d_${System.currentTimeMillis()}", "door", "Single Door", wx, wy, 0.9f)
                                                    saveProjectNow(activeDoc.copy(openings = activeDoc.openings + op), true)
                                                }
                                            }
                                            DrawTool.WINDOW -> {
                                                val hit = DrawPlanGeometry.detectWallHitForOpening(raw, activeDoc.walls, 0.95f)
                                                if (hit != null) {
                                                    val res = DrawPlanGeometry.insertWindowAndSplitWall(
                                                        walls = activeDoc.walls,
                                                        targetWall = hit.wall,
                                                        clickT = hit.t,
                                                        windowType = "Standard Window",
                                                        widthM = 1.4f
                                                    )
                                                    saveProjectNow(activeDoc.copy(walls = res.walls, openings = activeDoc.openings + res.door), true)
                                                } else {
                                                    val op = DrawOpening(
                                                        id = "win_${System.currentTimeMillis()}",
                                                        kind = "window",
                                                        label = "Standard Window",
                                                        x = wx,
                                                        y = wy,
                                                        widthM = 1.4f,
                                                        angleDeg = 0f,
                                                        wallId = null
                                                    )
                                                    saveProjectNow(activeDoc.copy(openings = activeDoc.openings + op), true)
                                                }
                                            }
                                            DrawTool.FURNITURE -> {
                                                val tpl = DrawPlanGeometry.FURNITURE_TEMPLATES[activeFurnIdx]
                                                val item = tpl.copy(id = "fn_${System.currentTimeMillis()}", x = wx, y = wy)
                                                saveProjectNow(activeDoc.copy(furniture = activeDoc.furniture + item), true)
                                            }
                                            DrawTool.PLOT -> {
                                                val nextPts = activeDoc.plot.boundary + DrawPoint(wx, wy)
                                                saveProjectNow(activeDoc.copy(plot = activeDoc.plot.copy(boundary = nextPts)), true)
                                            }
                                            DrawTool.SELECT -> {
                                                val fHit = activeDoc.furniture.lastOrNull { abs(it.x - raw.x) < 0.8f && abs(it.y - raw.y) < 0.8f }
                                                if (fHit != null) {
                                                    selectedFurnId = fHit.id; selectedWallId = null; selectedOpeningId = null
                                                } else {
                                                    val oHit = activeDoc.openings.lastOrNull { hypot(it.x - raw.x, it.y - raw.y) < 0.8f }
                                                    if (oHit != null) {
                                                        selectedOpeningId = oHit.id; selectedWallId = null; selectedFurnId = null
                                                    } else {
                                                        val wHit = activeDoc.walls.lastOrNull {
                                                            DrawPlanGeometry.pointToSegmentDist(raw.x, raw.y, it.x1, it.y1, it.x2, it.y2).first < 0.6f
                                                        }
                                                        selectedWallId = wHit?.id; selectedOpeningId = null; selectedFurnId = null
                                                    }
                                                }
                                            }
                                            DrawTool.ERASER -> {
                                                val fHit = activeDoc.furniture.indexOfLast { abs(it.x - raw.x) < 0.8f && abs(it.y - raw.y) < 0.8f }
                                                if (fHit >= 0) {
                                                    saveProjectNow(activeDoc.copy(furniture = activeDoc.furniture.filterIndexed { i, _ -> i != fHit }), true)
                                                } else {
                                                    val oHit = activeDoc.openings.indexOfLast { hypot(it.x - raw.x, it.y - raw.y) < 0.9f }
                                                    if (oHit >= 0) {
                                                        saveProjectNow(activeDoc.copy(openings = activeDoc.openings.filterIndexed { i, _ -> i != oHit }), true)
                                                    } else if (activeDoc.walls.isNotEmpty()) {
                                                        val wHit = activeDoc.walls.indexOfLast {
                                                            DrawPlanGeometry.pointToSegmentDist(raw.x, raw.y, it.x1, it.y1, it.x2, it.y2).first < 0.65f
                                                        }
                                                        if (wHit >= 0) {
                                                            saveProjectNow(activeDoc.copy(walls = activeDoc.walls.filterIndexed { i, _ -> i != wHit }), true)
                                                        }
                                                    }
                                                }
                                            }
                                            else -> {}
                                        }
                                    }
                                }
                        ) {
                            draw2dFloorPlan(
                                scope = this,
                                doc = activeDoc,
                                zoom = zoom,
                                pan = panOffset,
                                unit = unit,
                                measurer = measurer,
                                wallStart = wallStartWorld,
                                roomStart = roomStartWorld,
                                whiteCanvas = whiteCanvas,
                                showGrid = showGrid,
                                selectedWallId = selectedWallId,
                                selectedOpeningId = selectedOpeningId,
                                selectedFurnId = selectedFurnId,
                                continuationAnchor = continuationAnchor,
                                accentColor = editorAccentColor
                            )
                        }

                        // Compact Bottom Status Strip
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(DpCard.copy(alpha = 0.92f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val hint = when {
                                wallStartWorld != null -> "Tap next wall point (auto-90° & snap active)"
                                roomStartWorld != null -> "Tap opposite room corner"
                                activeTool == DrawTool.WALL -> "Tap wall start & chain corners"
                                activeTool == DrawTool.DOOR -> "Tap a wall to set Door Size & Split Wall"
                                activeTool == DrawTool.MOVE -> "Drag any wall, door, window, or furniture"
                                else -> "Tool: ${activeTool.label} · Auto-Snap ${if (autoSnap) "ON" else "OFF"}"
                            }
                            Text(hint, color = DpGold, fontSize = 11.sp)
                            Text(
                                "Area: ${DrawPlanGeometry.formatArea(DrawPlanGeometry.totalBuildingAreaSqM(activeDoc), unit)}",
                                color = DpCream,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            DrawPlanTab.VIEWER_3D -> {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DpSurfaceElev)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { orbitYawDeg = 38f; orbitPitchDeg = 34f; orbitScale = 1f },
                            colors = ButtonDefaults.buttonColors(containerColor = DpCard)
                        ) { Text("Perspective", color = DpIvory, fontSize = 11.sp) }
                        Button(
                            onClick = { orbitYawDeg = 0f; orbitPitchDeg = 85f; orbitScale = 1f },
                            colors = ButtonDefaults.buttonColors(containerColor = DpCard)
                        ) { Text("Top", color = DpIvory, fontSize = 11.sp) }
                        Button(
                            onClick = { orbitYawDeg = 0f; orbitPitchDeg = 12f; orbitScale = 1.05f },
                            colors = ButtonDefaults.buttonColors(containerColor = DpCard)
                        ) { Text("Front", color = DpIvory, fontSize = 11.sp) }
                        FilterChip(
                            selected = activeDoc.roofVisible3D,
                            onClick = { saveProjectNow(activeDoc.copy(roofVisible3D = !activeDoc.roofVisible3D), true) },
                            label = { Text("Roof", fontSize = 11.sp) }
                        )
                        IconButton(onClick = { orbitScale = max(0.5f, orbitScale - 0.15f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = DpIvory)
                        }
                        IconButton(onClick = { orbitScale = min(2.2f, orbitScale + 0.15f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = DpIvory)
                        }
                    }

                    val scene3dAccent = DpGold
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF101318))
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    orbitYawDeg += drag.x * 0.35f
                                    orbitPitchDeg = (orbitPitchDeg - drag.y * 0.25f).coerceIn(8f, 88f)
                                }
                            }
                    ) {
                        draw3dPerspectiveScene(this, activeDoc, orbitYawDeg, orbitPitchDeg, orbitScale, accentColor = scene3dAccent)
                    }
                }
            }

            DrawPlanTab.LAND_SURVEY -> {
                val unit = activeProject?.unit ?: "m"
                val plotArea = DrawPlanGeometry.polygonAreaSqM(activeDoc.plot.boundary)
                val plotPerim = DrawPlanGeometry.polygonPerimeterM(activeDoc.plot.boundary)
                val bldArea = DrawPlanGeometry.totalBuildingAreaSqM(activeDoc)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Land Plot & Survey Measurements", color = DpCream, fontWeight = FontWeight.Bold)
                                Text(
                                    "Status: ${activeDoc.plot.surveyStatus} (field-instrument survey verification separate from CAD drawing estimates)",
                                    color = DpGold,
                                    fontSize = 11.sp
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Plot Area: ${DrawPlanGeometry.formatArea(plotArea, unit)}", color = DpIvory, fontSize = 13.sp)
                                    Text("Perimeter: ${DrawPlanGeometry.formatLength(plotPerim, unit)}", color = DpIvory, fontSize = 13.sp)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Building Footprint: ${DrawPlanGeometry.formatArea(bldArea, unit)}", color = DpMuted, fontSize = 12.sp)
                                    val coverage = if (plotArea > 0f) (bldArea / plotArea) * 100f else 0f
                                    Text("Coverage: ${String.format("%.1f", coverage)}%", color = DpMuted, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpDivider),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Setbacks & Road Orientation", color = DpCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("North", "East", "South", "West").forEach { side ->
                                        FilterChip(
                                            selected = activeDoc.plot.roadSide == side,
                                            onClick = {
                                                saveProjectNow(activeDoc.copy(plot = activeDoc.plot.copy(roadSide = side)), true)
                                            },
                                            label = { Text(side, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = activeDoc.plot.surveyStatus == "Drawing Estimate",
                                        onClick = {
                                            saveProjectNow(activeDoc.copy(plot = activeDoc.plot.copy(surveyStatus = "Drawing Estimate")), true)
                                        },
                                        label = { Text("Drawing Estimate", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = activeDoc.plot.surveyStatus == "Verified Survey",
                                        onClick = {
                                            saveProjectNow(activeDoc.copy(plot = activeDoc.plot.copy(surveyStatus = "Verified Survey")), true)
                                        },
                                        label = { Text("Verified Survey", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text("Boundary Corner Points (${activeDoc.plot.boundary.size})", color = DpGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    items(activeDoc.plot.boundary.size) { idx ->
                        val p = activeDoc.plot.boundary[idx]
                        val next = activeDoc.plot.boundary[(idx + 1) % activeDoc.plot.boundary.size]
                        val edgeLen = hypot(next.x - p.x, next.y - p.y)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DpCard, RoundedCornerShape(10.dp))
                                .border(1.dp, DpDivider, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Corner P${idx + 1}: (${String.format("%.2f", p.x)}, ${String.format("%.2f", p.y)}) $unit", color = DpIvory, fontSize = 12.sp)
                            Text("Edge -> ${DrawPlanGeometry.formatLength(edgeLen, unit)}", color = DpGold, fontSize = 12.sp)
                        }
                    }
                }
            }

            DrawPlanTab.AI_EXPORT -> {
                val unit = activeProject?.unit ?: "m"
                val insights = remember(activeDoc, unit) { DrawPlanGeometry.analyzeOffline(activeDoc, unit) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Offline Blueprint & Project Export", color = DpCream, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val slug = (activeProject?.name ?: "drawplan").replace(" ", "_")
                                            pdfExportLauncher.launch("${slug}_blueprint.pdf")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DpGold, contentColor = DpOnPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Export A4 PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                    Button(
                                        onClick = {
                                            val slug = (activeProject?.name ?: "drawplan").replace(" ", "_")
                                            pngExportLauncher.launch("${slug}_blueprint.png")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DpSurfaceElev, contentColor = DpCream),
                                        border = BorderStroke(1.dp, DpGold.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Export PNG", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val curProj = activeProject ?: return@OutlinedButton
                                            scope.launch {
                                                val pdfFile = DrawPlanBlueprintBridge.generateBlueprintPdfFile(context, curProj, activeDoc)
                                                DrawPlanBlueprintBridge.sharePdfFile(context, pdfFile, "DrawPlan: ${curProj.name}")
                                            }
                                        },
                                        border = BorderStroke(1.dp, DpGold.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Share PDF", color = DpCream, fontSize = 11.sp) }
                                    OutlinedButton(
                                        onClick = {
                                            val curProj = activeProject ?: return@OutlinedButton
                                            scope.launch {
                                                val pdfFile = DrawPlanBlueprintBridge.generateBlueprintPdfFile(context, curProj, activeDoc)
                                                DrawPlanBlueprintBridge.printPdfFile(context, pdfFile, "DrawPlan_${curProj.name}")
                                            }
                                        },
                                        border = BorderStroke(1.dp, DpGold.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Print PDF", color = DpCream, fontSize = 11.sp) }
                                    OutlinedButton(
                                        onClick = {
                                            val curProj = activeProject ?: return@OutlinedButton
                                            scope.launch {
                                                val file = withContext(Dispatchers.IO) {
                                                    val dir = SafeMediaImportManager.mediaRootDir(context, "drawplan_exports")
                                                    val out = File(dir, "DrawPlan_${curProj.id}_${System.currentTimeMillis()}.png")
                                                    val bmp = DrawPlanBlueprintBridge.renderProjectBlueprintBitmap(curProj, activeDoc)
                                                    FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 95, fos) }
                                                    bmp.recycle()
                                                    out
                                                }
                                                DrawPlanBlueprintBridge.sharePngFile(context, file, "Blueprint: ${curProj.name}")
                                            }
                                        },
                                        border = BorderStroke(1.dp, DpGold.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Share PNG", color = DpCream, fontSize = 11.sp) }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val slug = (activeProject?.name ?: "drawplan").replace(" ", "_")
                                        jsonExportLauncher.launch("${slug}.drawplan.json")
                                    },
                                    border = BorderStroke(1.dp, DpDivider),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Backup Project JSON", color = DpMuted, fontSize = 11.sp) }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpDivider),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Offline Rule-Based Layout Generator", color = DpGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = aiPrompt,
                                    onValueChange = { aiPrompt = it },
                                    label = { Text("Prompt (e.g. 3 bedroom villa)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        val gen = DrawPlanGeometry.generateFromPrompt(aiPrompt)
                                        saveProjectNow(gen, true)
                                        activeTab = DrawPlanTab.EDITOR_2D
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DpGold, contentColor = DpOnPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Generate Floor Plan", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    item {
                        Text("Offline Plan Analysis", color = DpCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    items(insights) { msg ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DpCard),
                            border = BorderStroke(1.dp, DpDivider)
                        ) {
                            Text(msg, color = DpIvory, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewModal) {
        var name by remember { mutableStateOf("My Floor Plan") }
        var category by remember { mutableStateOf(DrawPlanGeometry.PROJECT_CATEGORIES[0]) }
        var unit by remember { mutableStateOf("m") }
        var locationText by remember { mutableStateOf("") }
        var useStarter by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showNewModal = false },
            containerColor = DpCard,
            title = { Text("New DrawPlan Project", color = DpCream, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = locationText,
                        onValueChange = { locationText = it },
                        label = { Text("Location (Optional Text)") },
                        singleLine = true
                    )
                    Text("Project Type", color = DpGold, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrawPlanGeometry.PROJECT_CATEGORIES.take(6).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Unit System", color = DpGold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrawPlanGeometry.UNITS.forEach { u ->
                            FilterChip(
                                selected = unit == u,
                                onClick = { unit = u },
                                label = { Text(u, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = useStarter, onCheckedChange = { useStarter = it })
                        Text("Start with Villa Floor Plan Template", color = DpIvory, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val doc = if (useStarter) DrawPlanGeometry.createVillaTemplate() else DrawPlanDocument()
                        val entity = DrawPlanProjectEntity(
                            name = name.ifBlank { "Untitled Plan" },
                            category = category,
                            description = "",
                            locationText = locationText,
                            unit = unit,
                            floorCount = 1,
                            updatedAt = System.currentTimeMillis(),
                            documentJson = DrawPlanJsonCodec.encode(doc)
                        )
                        scope.launch {
                            val newId = dao.upsertDrawPlanProject(entity)
                            activeProject = entity.copy(id = newId)
                            activeDoc = doc
                            undoStack = emptyList()
                            redoStack = emptyList()
                            showNewModal = false
                            activeTab = DrawPlanTab.EDITOR_2D
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DpGold, contentColor = DpOnPrimary)
                ) { Text("Create", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNewModal = false }) { Text("Cancel", color = DpMuted) }
            }
        )
    }
    pendingDoorHit?.let { doorHit ->
        var doorType by remember(doorHit) { mutableStateOf("Single Door") }
        var doorWidthText by remember(doorHit) { mutableStateOf("0.90") }
        var doorHeightText by remember(doorHit) { mutableStateOf("2.10") }
        var openDir by remember(doorHit) { mutableStateOf("left_in") }
        var continueSide by remember(doorHit) { mutableStateOf("right") }

        AlertDialog(
            onDismissRequest = { pendingDoorHit = null },
            containerColor = DpCard,
            title = { Text("Insert Door & Split Wall", color = DpCream, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Wall Length: ${DrawPlanGeometry.formatLength(DrawPlanGeometry.wallLengthM(doorHit.wall), activeProject?.unit ?: "m")}",
                        color = DpGold,
                        fontSize = 12.sp
                    )
                    Text("Door Type", color = DpIvory, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Single Door", "Double Door", "Sliding Door").forEach { tp ->
                            FilterChip(
                                selected = doorType == tp,
                                onClick = {
                                    doorType = tp
                                    if (tp == "Double Door") doorWidthText = "1.60"
                                    else if (tp == "Sliding Door") doorWidthText = "1.80"
                                    else doorWidthText = "0.90"
                                },
                                label = { Text(tp, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = doorWidthText,
                            onValueChange = { doorWidthText = it },
                            label = { Text("Width (m)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = doorHeightText,
                            onValueChange = { doorHeightText = it },
                            label = { Text("Height (m)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Opening Direction", color = DpIvory, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "left_in" to "Left In",
                            "right_in" to "Right In",
                            "left_out" to "Left Out",
                            "right_out" to "Right Out"
                        ).forEach { (k, lbl) ->
                            FilterChip(selected = openDir == k, onClick = { openDir = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                    Text("Continue Drawing Wall From:", color = DpGold, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("right" to "Right Jamb", "left" to "Left Jamb", "none" to "Stay").forEach { (k, lbl) ->
                            FilterChip(selected = continueSide == k, onClick = { continueSide = k }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val wM = doorWidthText.toFloatOrNull()?.coerceIn(0.45f, 4.0f) ?: 0.9f
                        val hM = doorHeightText.toFloatOrNull()?.coerceIn(1.6f, 3.5f) ?: 2.1f
                        val res = DrawPlanGeometry.insertDoorAndSplitWall(
                            walls = activeDoc.walls,
                            targetWall = doorHit.wall,
                            clickT = doorHit.t,
                            doorType = doorType,
                            widthM = wM,
                            heightM = hM,
                            openingDirection = openDir
                        )
                        saveProjectNow(activeDoc.copy(walls = res.walls, openings = activeDoc.openings + res.door), true)
                        pendingDoorHit = null
                        if (continueSide == "left" || continueSide == "right") {
                            val anchor = if (continueSide == "left") res.jambLeft else res.jambRight
                            continuationAnchor = anchor
                            wallStartWorld = anchor
                            if (!pendingDoorTargetIsSite) activeTool = DrawTool.WALL
                            statusMessage = "Door inserted & wall split. Continue wall from $continueSide jamb."
                        } else {
                            selectedOpeningId = res.door.id
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DpGold, contentColor = DpOnPrimary)
                ) { Text("Insert & Split Wall", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDoorHit = null }) { Text("Cancel", color = DpMuted) }
            }
        )
    }
}

private fun draw2dFloorPlan(
    scope: DrawScope,
    doc: DrawPlanDocument,
    zoom: Float,
    pan: Offset,
    unit: String,
    measurer: TextMeasurer,
    wallStart: DrawPoint?,
    roomStart: DrawPoint?,
    whiteCanvas: Boolean = true,
    showGrid: Boolean = true,
    selectedWallId: String? = null,
    selectedOpeningId: String? = null,
    selectedFurnId: String? = null,
    continuationAnchor: DrawPoint? = null,
    renderFurniture: Boolean = true,
    accentColor: Color = Color(0xFF14B8A6)
) {
    val w = scope.size.width
    val h = scope.size.height

    scope.drawRect(color = if (whiteCanvas) Color.White else Color(0xFF0E1217))

    // Architectural Grid (Light gray on White Canvas)
    val stepPx = zoom
    if (showGrid && stepPx > 10f) {
        val gridCol = if (whiteCanvas) Color(0xFFE2E8F0) else Color(0x18FFFFFF)
        var gx = ((pan.x % stepPx) + stepPx) % stepPx
        while (gx < w) {
            scope.drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            gx += stepPx
        }
        var gy = ((pan.y % stepPx) + stepPx) % stepPx
        while (gy < h) {
            scope.drawLine(gridCol, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            gy += stepPx
        }
    }

    // Plot Boundary
    if (doc.plot.boundary.size >= 3) {
        val plotPath = Path()
        doc.plot.boundary.forEachIndexed { idx, p ->
            val sx = pan.x + p.x * zoom
            val sy = pan.y + p.y * zoom
            if (idx == 0) plotPath.moveTo(sx, sy) else plotPath.lineTo(sx, sy)
        }
        plotPath.close()
        scope.drawPath(plotPath, color = Color(0xFF059669), style = Stroke(width = 2.2f))
    }

    // Rooms + Area Labels
    doc.rooms.forEach { room ->
        val rx = pan.x + room.x * zoom
        val ry = pan.y + room.y * zoom
        val rw = room.width * zoom
        val rh = room.height * zoom
        scope.drawRect(
            color = if (whiteCanvas) Color(0xB8F8FAFC) else Color(0x662B3844),
            topLeft = Offset(rx, ry),
            size = Size(rw, rh)
        )
        scope.drawRect(
            color = if (whiteCanvas) Color.Black else Color(0x55C8AA6E),
            topLeft = Offset(rx, ry),
            size = Size(rw, rh),
            style = Stroke(width = 1.2f)
        )
        val areaLabel = "${room.name}\n${DrawPlanGeometry.formatArea(room.width * room.height, unit)}"
        val layout = measurer.measure(
            areaLabel,
            style = TextStyle(
                color = if (whiteCanvas) Color.Black else Color(0xFFF2E8D5),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
        scope.drawText(
            layout,
            topLeft = Offset(rx + (rw - layout.size.width) * 0.5f, ry + (rh - layout.size.height) * 0.5f)
        )
    }

    // Furniture (suppressed in LINE-DRAWING-ONLY SITE sketch view)
    if (renderFurniture) {
        doc.furniture.forEach { f ->
        val fw = f.widthM * zoom
        val fd = f.depthM * zoom
        val fx = pan.x + f.x * zoom - fw * 0.5f
        val fy = pan.y + f.y * zoom - fd * 0.5f
        val isSel = selectedFurnId == f.id
        scope.drawRect(
            if (whiteCanvas) Color(0x33CBD5E1) else Color(0xCC3B3324),
            topLeft = Offset(fx, fy),
            size = Size(fw, fd)
        )
        scope.drawRect(
            if (isSel) Color(0xFF2563EB) else if (whiteCanvas) Color(0xFF334155) else accentColor,
            topLeft = Offset(fx, fy),
            size = Size(fw, fd),
            style = Stroke(width = if (isSel) 2.5f else 1.4f)
        )
        }
    }

    // Crisp Black Walls + Dimension Labels
    doc.walls.forEach { wall ->
        val x1 = pan.x + wall.x1 * zoom
        val y1 = pan.y + wall.y1 * zoom
        val x2 = pan.x + wall.x2 * zoom
        val y2 = pan.y + wall.y2 * zoom
        val isSel = selectedWallId == wall.id
        val wallCol = if (isSel) Color(0xFF2563EB) else if (whiteCanvas) Color.Black else Color(0xFFEDE6D8)
        scope.drawLine(
            color = wallCol,
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = max(4.5f, wall.thicknessM * zoom),
            cap = StrokeCap.Square
        )
        scope.drawCircle(wallCol, radius = 3.2f, center = Offset(x1, y1))
        scope.drawCircle(wallCol, radius = 3.2f, center = Offset(x2, y2))

        val len = DrawPlanGeometry.wallLengthM(wall)
        if (len >= 0.25f) {
            val lenText = DrawPlanGeometry.formatLength(len, unit)
            val layout = measurer.measure(
                lenText,
                style = TextStyle(
                    color = if (isSel) Color(0xFF2563EB) else if (whiteCanvas) Color.Black else accentColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            scope.drawText(
                layout,
                topLeft = Offset((x1 + x2) * 0.5f - layout.size.width * 0.5f, (y1 + y2) * 0.5f - 17f)
            )
        }
    }

    // Architectural CAD Door & Window Symbols
    doc.openings.forEach { op ->
        val ox = pan.x + op.x * zoom
        val oy = pan.y + op.y * zoom
        val wPx = op.widthM * zoom
        val isSel = selectedOpeningId == op.id
        val strokeCol = if (isSel) Color(0xFF2563EB) else if (whiteCanvas) Color.Black else if (op.kind == "door") Color(0xFFF59E0B) else Color(0xFF38BDF8)

        scope.withTransform({
            translate(left = ox, top = oy)
            rotate(degrees = op.angleDeg, pivot = Offset.Zero)
        }) {
            if (op.kind == "door") {
                drawRect(
                    color = if (whiteCanvas) Color.White else Color(0xFF0E1217),
                    topLeft = Offset(-wPx * 0.5f, -5f),
                    size = Size(wPx, 10f)
                )
                drawLine(strokeCol, Offset(-wPx * 0.5f, -5f), Offset(-wPx * 0.5f, 5f), strokeWidth = 2.5f)
                drawLine(strokeCol, Offset(wPx * 0.5f, -5f), Offset(wPx * 0.5f, 5f), strokeWidth = 2.5f)

                val isRightHinge = op.openingDirection.startsWith("right")
                val isOutward = op.openingDirection.endsWith("out")
                val ySign = if (isOutward) 1f else -1f

                if (op.label.contains("Sliding", ignoreCase = true)) {
                    drawRect(strokeCol, topLeft = Offset(-wPx * 0.5f, -3f), size = Size(wPx * 0.55f, 4f), style = Stroke(2f))
                    drawRect(strokeCol, topLeft = Offset(-wPx * 0.05f, 1f), size = Size(wPx * 0.55f, 4f), style = Stroke(2f))
                } else if (op.label.contains("Double", ignoreCase = true)) {
                    val hw = wPx * 0.5f
                    drawLine(strokeCol, Offset(-hw, 0f), Offset(-hw, ySign * hw), strokeWidth = 2.2f)
                    drawLine(strokeCol, Offset(hw, 0f), Offset(hw, ySign * hw), strokeWidth = 2.2f)
                    drawArc(
                        color = strokeCol,
                        startAngle = if (ySign < 0f) -90f else 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(-wPx, -hw),
                        size = Size(wPx, wPx),
                        style = Stroke(width = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    )
                    drawArc(
                        color = strokeCol,
                        startAngle = if (ySign < 0f) 180f else 90f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(0f, -hw),
                        size = Size(wPx, wPx),
                        style = Stroke(width = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    )
                } else {
                    val hingeX = if (isRightHinge) wPx * 0.5f else -wPx * 0.5f
                    drawLine(strokeCol, Offset(hingeX, 0f), Offset(hingeX, ySign * wPx), strokeWidth = 2.4f)
                    val startAng = when {
                        !isRightHinge && ySign < 0f -> -90f
                        !isRightHinge && ySign > 0f -> 0f
                        isRightHinge && ySign < 0f -> 180f
                        else -> 90f
                    }
                    drawArc(
                        color = strokeCol,
                        startAngle = startAng,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(hingeX - wPx, -wPx),
                        size = Size(wPx * 2f, wPx * 2f),
                        style = Stroke(width = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    )
                }
            } else {
                drawRect(
                    color = if (whiteCanvas) Color.White else Color(0xFF1E3A4C),
                    topLeft = Offset(-wPx * 0.5f, -4f),
                    size = Size(wPx, 8f)
                )
                drawRect(
                    color = strokeCol,
                    topLeft = Offset(-wPx * 0.5f, -4f),
                    size = Size(wPx, 8f),
                    style = Stroke(width = 2f)
                )
                drawLine(strokeCol, Offset(-wPx * 0.5f, 0f), Offset(wPx * 0.5f, 0f), strokeWidth = 1.4f)
            }
        }
    }

    // Continuation & Active Point Indicators
    continuationAnchor?.let {
        scope.drawCircle(
            color = Color(0xFF059669),
            radius = 9f,
            center = Offset(pan.x + it.x * zoom, pan.y + it.y * zoom),
            style = Stroke(width = 2.5f)
        )
    }
    wallStart?.let {
        scope.drawCircle(Color(0xFF2563EB), radius = 8f, center = Offset(pan.x + it.x * zoom, pan.y + it.y * zoom))
    }
    roomStart?.let {
        scope.drawCircle(Color(0xFF0284C7), radius = 8f, center = Offset(pan.x + it.x * zoom, pan.y + it.y * zoom))
    }
}

private fun draw3dPerspectiveScene(
    scope: DrawScope,
    doc: DrawPlanDocument,
    yawDeg: Float,
    pitchDeg: Float,
    scaleFactor: Float,
    accentColor: Color = Color(0xFF14B8A6),
    creamColor: Color = Color(0xFFF1F5F9)
) {
    val cx = scope.size.width * 0.5f
    val cy = scope.size.height * 0.55f
    val yaw = Math.toRadians(yawDeg.toDouble())
    val pitch = Math.toRadians(pitchDeg.toDouble())
    val pxScale = 24f * scaleFactor

    fun project(wx: Float, wy: Float, wz: Float): Offset {
        val x = wx - 8f
        val z = wy - 7f
        val y = wz
        val rx = x * cos(yaw) - z * sin(yaw)
        val rz = x * sin(yaw) + z * cos(yaw)
        val py = y * cos(pitch) - rz * sin(pitch)
        return Offset(cx + (rx * pxScale).toFloat(), cy - (py * pxScale).toFloat())
    }

    // Plot Ground Quad
    if (doc.plot.boundary.size >= 3) {
        val pPath = Path()
        doc.plot.boundary.forEachIndexed { i, pt ->
            val p2 = project(pt.x, pt.y, 0f)
            if (i == 0) pPath.moveTo(p2.x, p2.y) else pPath.lineTo(p2.x, p2.y)
        }
        pPath.close()
        scope.drawPath(pPath, color = Color(0xFF1F3626))
        scope.drawPath(pPath, color = Color(0xFF4ADE80), style = Stroke(2f))
    }

    // Room Floor Slabs
    doc.rooms.forEach { r ->
        val p1 = project(r.x, r.y, 0.04f)
        val p2 = project(r.x + r.width, r.y, 0.04f)
        val p3 = project(r.x + r.width, r.y + r.height, 0.04f)
        val p4 = project(r.x, r.y + r.height, 0.04f)
        val slab = Path().apply {
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
        }
        scope.drawPath(slab, color = Color(0xFF3A352D))
        scope.drawPath(slab, color = accentColor.copy(alpha = 0.55f), style = Stroke(1.5f))
    }

    // Extruded Walls
    doc.walls.forEach { w ->
        val b1 = project(w.x1, w.y1, 0f)
        val b2 = project(w.x2, w.y2, 0f)
        val t1 = project(w.x1, w.y1, w.heightM)
        val t2 = project(w.x2, w.y2, w.heightM)
        val quad = Path().apply {
            moveTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(t2.x, t2.y); lineTo(t1.x, t1.y); close()
        }
        scope.drawPath(quad, color = Color(0xCCDDD3C2))
        scope.drawPath(quad, color = Color(0xFF171717), style = Stroke(1.8f))
    }

    // 3D Doors & Windows (including doorway lintel header above door height)
    doc.openings.forEach { op ->
        val rad = Math.toRadians(op.angleDeg.toDouble())
        val dx = (cos(rad) * op.widthM * 0.5).toFloat()
        val dy = (sin(rad) * op.widthM * 0.5).toFloat()
        val baseZ = if (op.kind == "door") 0f else 0.9f
        val topZ = if (op.kind == "door") op.heightM else 2.1f
        val p1 = project(op.x - dx, op.y - dy, baseZ)
        val p2 = project(op.x + dx, op.y + dy, baseZ)
        val p3 = project(op.x + dx, op.y + dy, topZ)
        val p4 = project(op.x - dx, op.y - dy, topZ)
        val oQuad = Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close() }
        scope.drawPath(oQuad, color = if (op.kind == "door") Color(0xBB8B5A2B) else Color(0x9938BDF8))
        scope.drawPath(oQuad, color = creamColor, style = Stroke(1.4f))

        if (op.kind == "door" && op.heightM < 2.95f) {
            val l3 = project(op.x + dx, op.y + dy, 3.0f)
            val l4 = project(op.x - dx, op.y - dy, 3.0f)
            val lintel = Path().apply { moveTo(p4.x, p4.y); lineTo(p3.x, p3.y); lineTo(l3.x, l3.y); lineTo(l4.x, l4.y); close() }
            scope.drawPath(lintel, color = Color(0xCCDDD3C2))
            scope.drawPath(lintel, color = Color(0xFF171717), style = Stroke(1.4f))
        }
    }

    // Extruded Furniture Volumes
    doc.furniture.forEach { f ->
        val hw = f.widthM * 0.5f
        val hd = f.depthM * 0.5f
        val b1 = project(f.x - hw, f.y - hd, 0f)
        val b2 = project(f.x + hw, f.y - hd, 0f)
        val t1 = project(f.x - hw, f.y - hd, f.heightM)
        val t2 = project(f.x + hw, f.y - hd, f.heightM)
        val t3 = project(f.x + hw, f.y + hd, f.heightM)
        val t4 = project(f.x - hw, f.y + hd, f.heightM)
        val front = Path().apply { moveTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(t2.x, t2.y); lineTo(t1.x, t1.y); close() }
        val top = Path().apply { moveTo(t1.x, t1.y); lineTo(t2.x, t2.y); lineTo(t3.x, t3.y); lineTo(t4.x, t4.y); close() }
        scope.drawPath(front, color = Color(0xAA9A7B47))
        scope.drawPath(top, color = accentColor.copy(alpha = 0.85f))
    }

    // Optional Roof
    if (doc.roofVisible3D && doc.rooms.isNotEmpty()) {
        val minX = doc.rooms.minOf { it.x }
        val maxX = doc.rooms.maxOf { it.x + it.width }
        val minY = doc.rooms.minOf { it.y }
        val maxY = doc.rooms.maxOf { it.y + it.height }
        val c1 = project(minX, minY, 3.0f)
        val c2 = project(maxX, minY, 3.0f)
        val c3 = project(maxX, maxY, 3.0f)
        val c4 = project(minX, maxY, 3.0f)
        val apex = project((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, 4.6f)
        val roofSide1 = Path().apply { moveTo(c1.x, c1.y); lineTo(c2.x, c2.y); lineTo(apex.x, apex.y); close() }
        val roofSide2 = Path().apply { moveTo(c2.x, c2.y); lineTo(c3.x, c3.y); lineTo(apex.x, apex.y); close() }
        val roofSide3 = Path().apply { moveTo(c3.x, c3.y); lineTo(c4.x, c4.y); lineTo(apex.x, apex.y); close() }
        val roofSide4 = Path().apply { moveTo(c4.x, c4.y); lineTo(c1.x, c1.y); lineTo(apex.x, apex.y); close() }
        listOf(roofSide1, roofSide2, roofSide3, roofSide4).forEach {
            scope.drawPath(it, color = Color(0x998B4535))
            scope.drawPath(it, color = creamColor, style = Stroke(1.5f))
        }
    }
}

private fun renderBlueprintBitmap(proj: DrawPlanProjectEntity, doc: DrawPlanDocument): Bitmap =
    DrawPlanBlueprintBridge.renderProjectBlueprintBitmap(proj, doc)
