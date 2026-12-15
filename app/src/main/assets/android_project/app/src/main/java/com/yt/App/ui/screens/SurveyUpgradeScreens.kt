package com.yt.App.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yt.App.data.LeaseRow
import com.yt.App.data.PdfFormMetadataEntity
import com.yt.App.data.ServeyCanonicalData
import com.yt.App.data.YtDao
import com.yt.App.data.ZoningCategory
import com.yt.App.data.ZoningRow
import com.yt.App.pdf.PdfDocumentEditorDialog
import com.yt.App.pdf.PdfStudioDocument
import com.yt.App.pdf.PdfStudioEngine
import com.yt.App.pdf.PdfStudioTemplate
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import com.yt.App.util.AmharicNumberUtil
import com.yt.App.util.CalcCurrencyMode
import com.yt.App.util.CalcEvalResult
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.util.ScientificCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private val ScBg: Color @Composable get() = YtTheme.colors.background
private val ScCard: Color @Composable get() = YtTheme.colors.surface
private val ScGold: Color @Composable get() = YtTheme.colors.primary
private val ScCream: Color @Composable get() = YtTheme.colors.onSurface
private val ScIvory: Color @Composable get() = YtTheme.colors.onSurface
private val ScMuted: Color @Composable get() = YtTheme.colors.textMuted
private val ScDivider: Color @Composable get() = YtTheme.colors.border
private val ScSuccess: Color @Composable get() = YtTheme.colors.success
private val ScError: Color @Composable get() = YtTheme.colors.error
private val ScOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary

private fun sharePdfFile(context: Context, file: File, subject: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

@Composable
fun BuildingEstimateScreen(dao: YtDao) {
    com.yt.App.yt.survey.gimt.ui.EstimationScreen(dao = dao)
}

@Composable
fun PdfFormsScreen(dao: YtDao) {
    val docs by dao.observePdfForms().collectAsState(initial = emptyList())
    val estimations by dao.observeSurveyEstimations().collectAsState(initial = emptyList())
    val drawPlans by dao.observeDrawPlanProjects().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val holdingPrefs = remember { context.getSharedPreferences("yt_holding_progress", Context.MODE_PRIVATE) }
    val holdingDoneSet = remember {
        holdingPrefs.getStringSet("done_steps", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
    }

    var query by remember { mutableStateOf("") }
    var selectedWorkspace by remember { mutableStateOf("ALL") } // ALL | RECENT | DOCS | FORMS | TEMPLATES | FAVS | DRAFTS
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedFolder by remember { mutableStateOf("ALL") }
    var favoritesOnly by remember { mutableStateOf(false) }

    var editingDoc by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }
    var editName by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("ቅፅ") }
    var editTag by remember { mutableStateOf("") }
    var editNotes by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }

    var studioEditorDoc by remember { mutableStateOf<PdfStudioDocument?>(null) }
    var studioEditingEntity by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }

    var previewDoc by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }
    var previewPageIdx by remember { mutableIntStateOf(0) }
    var previewPageCount by remember { mutableIntStateOf(1) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var pdfToolStatus by remember { mutableStateOf<String?>(null) }
    var pdfToolBusy by remember { mutableStateOf(false) }
    var mergeSourceDoc by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }
    var stampTargetDoc by remember { mutableStateOf<PdfFormMetadataEntity?>(null) }
    var stampNoteInput by remember { mutableStateOf("") }

    LaunchedEffect(previewDoc, previewPageIdx) {
        val doc = previewDoc
        if (doc == null) {
            previewBitmap = null
            previewError = null
        } else {
            val result: Triple<Int, Bitmap?, String?> = withContext(Dispatchers.IO) {
                try {
                    val trimmed = doc.uriString.trim()
                    val pfd: ParcelFileDescriptor? = when {
                        trimmed.startsWith("content://") -> context.contentResolver.openFileDescriptor(Uri.parse(trimmed), "r")
                        trimmed.startsWith("file://") -> Uri.parse(trimmed).path?.let { File(it) }?.takeIf { it.exists() }
                            ?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
                        trimmed.startsWith("/") -> File(trimmed).takeIf { it.exists() }
                            ?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
                        else -> context.contentResolver.openFileDescriptor(Uri.parse(trimmed), "r")
                    }
                    pfd?.use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            val totalPages = renderer.pageCount.coerceAtLeast(1)
                            val safeIdx = previewPageIdx.coerceIn(0, totalPages - 1)
                            renderer.openPage(safeIdx).use { page ->
                                val targetW = 900
                                val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height.coerceAtLeast(1)).toInt()
                                    .coerceIn(360, 1500)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                Triple(totalPages, bmp, null)
                            }
                        }
                    } ?: Triple(1, null, "Unable to open PDF stream.")
                } catch (_: OutOfMemoryError) {
                    Triple(1, null, "Low memory rendering PDF page.")
                } catch (e: Exception) {
                    Triple(1, null, "PDF render error: ${e.message ?: "file unavailable"}")
                }
            }
            previewPageCount = result.first
            if (result.second != null) previewBitmap = result.second
            previewError = result.third
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewBitmap?.recycle()
            previewBitmap = null
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            var pageCount = 1
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd: ParcelFileDescriptor ->
                    PdfRenderer(pfd).use { renderer -> pageCount = renderer.pageCount }
                }
            } catch (_: Exception) {}
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Form_${System.currentTimeMillis()}.pdf"
            scope.launch {
                dao.upsertPdfForm(
                    PdfFormMetadataEntity(
                        name = name,
                        category = if (selectedCategory == "ALL") "ቅፅ" else selectedCategory,
                        tag = "Survey",
                        favorite = false,
                        uriString = uri.toString(),
                        pageCount = pageCount,
                        notes = "",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    studioEditorDoc?.let { activeStudioDoc ->
        PdfDocumentEditorDialog(
            initialDoc = activeStudioDoc,
            estimations = estimations,
            drawPlans = drawPlans,
            holdingCompletedCount = holdingDoneSet,
            onDismiss = {
                studioEditorDoc = null
                studioEditingEntity = null
            },
            onSaved = { savedStudioDoc, renderedPdfFile, pages ->
                scope.launch {
                    val existing = studioEditingEntity
                    val entity = (existing ?: PdfFormMetadataEntity(
                        name = savedStudioDoc.title.ifBlank { "Document.pdf" },
                        category = savedStudioDoc.category.ifBlank { "ቅፅ" },
                        tag = savedStudioDoc.tag.ifBlank { "EditablePDF" },
                        favorite = false,
                        uriString = renderedPdfFile.absolutePath,
                        pageCount = pages,
                        notes = savedStudioDoc.notes.ifBlank { "Editable Studio PDF (${savedStudioDoc.template.label})" },
                        updatedAt = System.currentTimeMillis()
                    )).copy(
                        name = savedStudioDoc.title.ifBlank { "Document.pdf" },
                        category = savedStudioDoc.category.ifBlank { "ቅፅ" },
                        tag = savedStudioDoc.tag.ifBlank { "EditablePDF" },
                        uriString = renderedPdfFile.absolutePath,
                        pageCount = pages,
                        notes = savedStudioDoc.notes.ifBlank { "Editable Studio PDF (${savedStudioDoc.template.label})" },
                        updatedAt = System.currentTimeMillis()
                    )
                    val id = dao.upsertPdfForm(entity)
                    studioEditingEntity = entity.copy(id = id)
                    studioEditorDoc = savedStudioDoc
                }
            }
        )
    }

    editingDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { editingDoc = null },
            title = { Text("Edit PDF Form Info", color = ScCream) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Title") })
                    OutlinedTextField(value = editCategory, onValueChange = { editCategory = it }, label = { Text("Category") })
                    OutlinedTextField(value = editTag, onValueChange = { editTag = it }, label = { Text("Tag") })
                    OutlinedTextField(value = editNotes, onValueChange = { editNotes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        dao.upsertPdfForm(
                            doc.copy(
                                name = editName.ifBlank { doc.name },
                                category = editCategory.ifBlank { "ቅፅ" },
                                tag = editTag.trim(),
                                notes = editNotes.trim(),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    editingDoc = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingDoc = null }) { Text("Cancel") } },
            containerColor = ScCard
        )
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove PDF Entry?", color = ScCream) },
            text = { Text("Remove \"${doc.name}\" from saved PDF Forms list?", color = ScMuted) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        if (doc.uriString.startsWith("/") && doc.uriString.contains("pdf_docs")) {
                            runCatching {
                                val f = File(doc.uriString)
                                PdfStudioEngine.companionJsonFile(context, f.nameWithoutExtension).delete()
                                f.delete()
                            }
                        }
                        dao.deletePdfForm(doc)
                    }
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
            containerColor = ScCard
        )
    }

    mergeSourceDoc?.let { baseDoc ->
        val candidates = docs.filter { it.id != baseDoc.id }
        AlertDialog(
            onDismissRequest = { mergeSourceDoc = null },
            title = { Text("Merge \"${baseDoc.name}\" With...", color = ScCream, fontSize = 15.sp) },
            text = {
                if (candidates.isEmpty()) {
                    Text("Import or create at least one other PDF to merge.", color = ScMuted, fontSize = 12.sp)
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { cand ->
                            OutlinedButton(
                                onClick = {
                                    pdfToolBusy = true
                                    mergeSourceDoc = null
                                    scope.launch {
                                        val res = PdfStudioEngine.mergeTwoPdfsToNewFile(
                                            context = context,
                                            firstUriString = baseDoc.uriString,
                                            secondUriString = cand.uriString,
                                            baseName = "${baseDoc.name}_${cand.name}"
                                        )
                                        if (res != null) {
                                            val (file, totalPages) = res
                                            dao.upsertPdfForm(
                                                PdfFormMetadataEntity(
                                                    name = "${baseDoc.name.substringBeforeLast('.')} + ${cand.name.substringBeforeLast('.')}.pdf",
                                                    category = baseDoc.category,
                                                    tag = "Merged",
                                                    favorite = baseDoc.favorite,
                                                    uriString = file.absolutePath,
                                                    pageCount = totalPages,
                                                    notes = "Merged ${baseDoc.name} & ${cand.name}",
                                                    updatedAt = System.currentTimeMillis()
                                                )
                                            )
                                            pdfToolStatus = "Merged into $totalPages-page PDF."
                                        } else {
                                            pdfToolStatus = "Failed to merge selected PDFs."
                                        }
                                        pdfToolBusy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${cand.name} (${cand.pageCount}p)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { mergeSourceDoc = null }) { Text("Close") } },
            containerColor = ScCard
        )
    }

    stampTargetDoc?.let { targetDoc ->
        AlertDialog(
            onDismissRequest = { stampTargetDoc = null },
            title = { Text("Add Note Stamp (Page ${previewPageIdx + 1})", color = ScCream, fontSize = 15.sp) },
            text = {
                OutlinedTextField(
                    value = stampNoteInput,
                    onValueChange = { stampNoteInput = it },
                    label = { Text("Amharic / English Note Stamp") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = stampNoteInput.isNotBlank() && !pdfToolBusy,
                    onClick = {
                        val txt = stampNoteInput.trim()
                        val pageIdx = previewPageIdx
                        stampTargetDoc = null
                        pdfToolBusy = true
                        scope.launch {
                            val res = PdfStudioEngine.stampAnnotationToNewFile(
                                context = context,
                                uriString = targetDoc.uriString,
                                targetPageIdx = pageIdx,
                                noteText = txt,
                                baseName = targetDoc.name.substringBeforeLast('.')
                            )
                            if (res != null) {
                                val (file, totalPages) = res
                                val newDoc = PdfFormMetadataEntity(
                                    name = "${targetDoc.name.substringBeforeLast('.')} (Annotated).pdf",
                                    category = targetDoc.category,
                                    tag = "Annotated",
                                    favorite = targetDoc.favorite,
                                    uriString = file.absolutePath,
                                    pageCount = totalPages,
                                    notes = txt,
                                    updatedAt = System.currentTimeMillis()
                                )
                                val newId = dao.upsertPdfForm(newDoc)
                                previewDoc = newDoc.copy(id = newId)
                                pdfToolStatus = "Saved annotated PDF copy."
                            } else {
                                pdfToolStatus = "Unable to annotate PDF."
                            }
                            stampNoteInput = ""
                            pdfToolBusy = false
                        }
                    }
                ) { Text("Stamp Copy") }
            },
            dismissButton = { TextButton(onClick = { stampTargetDoc = null }) { Text("Cancel") } },
            containerColor = ScCard
        )
    }

    previewDoc?.let { doc ->
        val editableStudio = remember(doc) { PdfStudioEngine.findEditableDocumentForUri(context, doc.uriString) }
        AlertDialog(
            onDismissRequest = { previewDoc = null },
            title = { Text("${doc.name} (${previewPageIdx + 1}/$previewPageCount)", color = ScCream, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val errMsg = previewError
                    val bmp = previewBitmap
                    if (errMsg != null) {
                        Text(errMsg, color = ScError, fontSize = 12.sp)
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 330.dp)
                        )
                    } else {
                        CircularProgressIndicator(color = ScGold)
                    }
                    if (pdfToolBusy) {
                        LinearProgressIndicator(color = ScGold, modifier = Modifier.fillMaxWidth())
                    }
                    pdfToolStatus?.let { msg ->
                        Text(msg, color = ScGold, fontSize = 11.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(
                            onClick = { if (previewPageIdx > 0) previewPageIdx-- },
                            enabled = previewPageIdx > 0
                        ) { Text("Prev", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { PdfStudioEngine.printPdfUriSafely(context, doc.uriString, doc.name) }
                        ) { Text("Print", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { PdfStudioEngine.sharePdfUriSafely(context, doc.uriString, doc.name) }
                        ) { Text("Share", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { if (previewPageIdx + 1 < previewPageCount) previewPageIdx++ },
                            enabled = previewPageIdx + 1 < previewPageCount
                        ) { Text("Next", fontSize = 11.sp) }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            enabled = !pdfToolBusy,
                            onClick = {
                                pdfToolBusy = true
                                scope.launch {
                                    val res = PdfStudioEngine.rotatePdfPageToNewFile(
                                        context = context,
                                        uriString = doc.uriString,
                                        targetPageIdx = previewPageIdx,
                                        rotateDeg = 90,
                                        baseName = doc.name.substringBeforeLast('.')
                                    )
                                    if (res != null) {
                                        val (file, total) = res
                                        val nextDoc = PdfFormMetadataEntity(
                                            name = "${doc.name.substringBeforeLast('.')} (Rotated).pdf",
                                            category = doc.category,
                                            tag = "Rotated",
                                            favorite = doc.favorite,
                                            uriString = file.absolutePath,
                                            pageCount = total,
                                            notes = doc.notes,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                        val nid = dao.upsertPdfForm(nextDoc)
                                        previewDoc = nextDoc.copy(id = nid)
                                        pdfToolStatus = "Rotated page ${previewPageIdx + 1} saved as new copy."
                                    } else {
                                        pdfToolStatus = "Rotate failed on this PDF."
                                    }
                                    pdfToolBusy = false
                                }
                            }
                        ) { Text("Rotate 90°", fontSize = 11.sp) }
                        FilledTonalButton(
                            enabled = !pdfToolBusy,
                            onClick = {
                                pdfToolBusy = true
                                scope.launch {
                                    val res = PdfStudioEngine.splitSinglePageToNewFile(
                                        context = context,
                                        uriString = doc.uriString,
                                        targetPageIdx = previewPageIdx,
                                        baseName = doc.name.substringBeforeLast('.')
                                    )
                                    if (res != null) {
                                        val (file, _) = res
                                        dao.upsertPdfForm(
                                            PdfFormMetadataEntity(
                                                name = "${doc.name.substringBeforeLast('.')} (Page ${previewPageIdx + 1}).pdf",
                                                category = doc.category,
                                                tag = "Split",
                                                favorite = false,
                                                uriString = file.absolutePath,
                                                pageCount = 1,
                                                notes = "Split page ${previewPageIdx + 1} from ${doc.name}",
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                        pdfToolStatus = "Extracted page ${previewPageIdx + 1} as separate PDF."
                                    } else {
                                        pdfToolStatus = "Split failed on this PDF."
                                    }
                                    pdfToolBusy = false
                                }
                            }
                        ) { Text("Split Page", fontSize = 11.sp) }
                        FilledTonalButton(
                            enabled = !pdfToolBusy,
                            onClick = { mergeSourceDoc = doc }
                        ) { Text("Merge PDF", fontSize = 11.sp) }
                        FilledTonalButton(
                            enabled = !pdfToolBusy,
                            onClick = {
                                stampNoteInput = ""
                                stampTargetDoc = doc
                            }
                        ) { Text("Stamp Note", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (editableStudio != null) {
                        Button(onClick = {
                            studioEditingEntity = doc
                            studioEditorDoc = editableStudio
                            previewDoc = null
                        }) { Text("Edit Content") }
                    }
                    TextButton(onClick = { previewDoc = null }) { Text("Close") }
                }
            },
            containerColor = ScCard
        )
    }

    val studioMetaMap = remember(docs) {
        docs.associate { d ->
            d.id to PdfStudioEngine.findEditableDocumentForUri(context, d.uriString)
        }
    }
    val availableFolders = remember(studioMetaMap) {
        studioMetaMap.values.mapNotNull { it?.folderName?.takeIf { f -> f.isNotBlank() } }.distinct().sorted()
    }

    val filtered = docs.filter { d ->
        val studio = studioMetaMap[d.id]
        val isForm = (studio?.formFieldsCountOrBlocks() ?: 0) > 0 || d.tag.contains("Official", true) || d.category == "ቅፅ"
        val isDraft = studio?.isDraft == true || d.tag.contains("Draft", true)
        val workspacePass = when (selectedWorkspace) {
            "FAVS" -> d.favorite
            "DRAFTS" -> isDraft
            "FORMS" -> isForm
            "DOCS" -> !isForm
            else -> true
        }
        val folderPass = selectedFolder == "ALL" || studio?.folderName.equals(selectedFolder, true)
        workspacePass &&
            folderPass &&
            (!favoritesOnly || d.favorite) &&
            (selectedCategory == "ALL" || d.category.equals(selectedCategory, ignoreCase = true) || d.tag.equals(selectedCategory, ignoreCase = true)) &&
            (query.isBlank() || d.name.contains(query, ignoreCase = true) || d.tag.contains(query, ignoreCase = true) || d.notes.contains(query, ignoreCase = true))
    }.let { list ->
        if (selectedWorkspace == "RECENT") list.sortedByDescending { it.updatedAt } else list
    }

    val pdfDisplayConfig by rememberSectionDisplayConfig("servey_pdf_forms", defaultViewMode = GlobalViewMode.DETAILED_LIST)
    var pdfMultiSelect by remember { mutableStateOf(false) }
    var pdfSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val pdfDisplayItems = remember(filtered) {
        filtered.map { doc ->
            val studio = studioMetaMap[doc.id]
            val folderTag = studio?.folderName?.takeIf { it.isNotBlank() }?.let { "📁 $it" }
            val draftTag = if (studio?.isDraft == true) "Draft" else null
            GlobalDisplayItem(
                data = doc,
                id = doc.id.toString(),
                title = doc.name,
                subtitle = listOfNotNull(
                    folderTag,
                    draftTag,
                    doc.tag.takeIf { it.isNotBlank() },
                    doc.notes.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                typeLabel = doc.category.ifBlank { "PDF" },
                sizeLabel = "${doc.pageCount} page(s)",
                sizeSortValue = doc.pageCount.toDouble(),
                dateLabel = formatShortEpochDate(doc.updatedAt),
                dateSortEpochMs = doc.updatedAt,
                isFavorite = doc.favorite,
                badgeText = when {
                    studio != null -> "Editable"
                    doc.favorite -> "Starred"
                    else -> null
                }
            )
        }
    }
    val pdfDisplayResult = remember(pdfDisplayItems, pdfDisplayConfig) {
        applyDisplayFilterAndSort(pdfDisplayItems, pdfDisplayConfig)
    }

    Column(Modifier.fillMaxSize().background(ScBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YT/ቅፅ (PDF Studio & Forms)", fontWeight = FontWeight.Bold, color = ScCream, fontSize = 18.sp)
                    Text("${docs.size} stored · Official Amharic A–I Forms, 2-Copy Landscape & Survey PDFs", color = ScMuted, fontSize = 11.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            studioEditingEntity = null
                            studioEditorDoc = PdfStudioDocument.createFromTemplate(PdfStudioTemplate.OFFICIAL_LETTER)
                        },
                        shape = RoundedCornerShape(YtTheme.colors.cornerRadiusDp.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ScGold, contentColor = ScOnPrimary)
                    ) {
                        Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        shape = RoundedCornerShape(YtTheme.colors.cornerRadiusDp.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = ScGold)
                        Spacer(Modifier.width(4.dp))
                        Text("Import", color = ScGold, fontSize = 12.sp)
                    }
                }
            }
        }
        // Workspace Tabs
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "ALL" to "All",
                "RECENT" to "Recent",
                "DOCS" to "My Docs",
                "FORMS" to "My Forms",
                "TEMPLATES" to "Templates",
                "FAVS" to "Favorites",
                "DRAFTS" to "Drafts"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedWorkspace == key,
                    onClick = { selectedWorkspace = key },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }
        // Quick Template & Locked Official Master Strip
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PdfStudioTemplate.values().forEach { tpl ->
                val isOfficial = tpl.isLockedMaster
                OutlinedButton(
                    onClick = {
                        studioEditingEntity = null
                        studioEditorDoc = PdfStudioDocument.createFromTemplate(tpl)
                    },
                    border = if (isOfficial) BorderStroke(1.dp, ScGold) else null,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (isOfficial) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = ScGold)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        if (isOfficial) "${tpl.label} (Copy)" else "+ ${tpl.label}",
                        fontSize = 11.sp,
                        color = if (isOfficial) ScGold else ScCream
                    )
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search forms by title, tag, folder, or notes...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "ቅፅ", "Survey", "Lease", "CAD").forEach { cat ->
                FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat, fontSize = 12.sp) })
            }
            if (availableFolders.isNotEmpty()) {
                FilterChip(selected = selectedFolder == "ALL", onClick = { selectedFolder = "ALL" }, label = { Text("All Folders", fontSize = 11.sp) })
                availableFolders.forEach { fn ->
                    FilterChip(selected = selectedFolder == fn, onClick = { selectedFolder = fn }, label = { Text("📁 $fn", fontSize = 11.sp) })
                }
            }
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("Favs", fontSize = 12.sp) }
            )
        }
        GlobalSectionToolbar(
            sectionKey = "servey_pdf_forms",
            sectionTitle = "ቅፅ (PDF Forms & Documents)",
            config = pdfDisplayConfig,
            visibleCount = pdfDisplayResult.visibleItems.size,
            hiddenCount = pdfDisplayResult.hiddenCount,
            multiSelectActive = pdfMultiSelect,
            selectedCount = pdfSelectedIds.size,
            onToggleMultiSelect = {
                pdfMultiSelect = !pdfMultiSelect
                if (!pdfMultiSelect) pdfSelectedIds = emptySet()
            },
            onSelectAll = { pdfSelectedIds = pdfDisplayResult.visibleItems.map { it.id }.toSet() },
            onClearSelection = { pdfSelectedIds = emptySet() },
            onBulkHideOrUnhide = { hide ->
                GlobalDisplayStore.setItemsHidden(context, "servey_pdf_forms", pdfSelectedIds, hide)
                pdfSelectedIds = emptySet()
            },
            onBulkDelete = {
                scope.launch {
                    docs.filter { pdfSelectedIds.contains(it.id.toString()) }.forEach { d ->
                        if (d.uriString.startsWith("/") && d.uriString.contains("pdf_docs")) {
                            runCatching {
                                val f = File(d.uriString)
                                PdfStudioEngine.companionJsonFile(context, f.nameWithoutExtension).delete()
                                f.delete()
                            }
                        }
                        dao.deletePdfForm(d)
                    }
                    pdfSelectedIds = emptySet()
                    pdfMultiSelect = false
                }
            }
        )
        GlobalCollectionContainer(
            result = pdfDisplayResult,
            config = pdfDisplayConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No PDF forms found",
            emptySubtitle = "Tap 'Create PDF' to author an Amharic/English PDF or 'Import' for existing PDFs.",
            multiSelectActive = pdfMultiSelect,
            selectedIds = pdfSelectedIds,
            onToggleSelect = { item ->
                pdfSelectedIds = if (pdfSelectedIds.contains(item.id)) pdfSelectedIds - item.id else pdfSelectedIds + item.id
            },
            onItemClick = { item ->
                previewPageIdx = 0
                previewDoc = item.data
            },
            onEdit = { item ->
                val doc = item.data
                val studio = PdfStudioEngine.findEditableDocumentForUri(context, doc.uriString)
                if (studio != null) {
                    studioEditingEntity = doc
                    studioEditorDoc = studio
                } else {
                    editingDoc = doc
                    editName = doc.name
                    editCategory = doc.category
                    editTag = doc.tag
                    editNotes = doc.notes
                }
            },
            onDelete = { item -> pendingDelete = item.data },
            onToggleHidden = { item ->
                GlobalDisplayStore.toggleItemHidden(context, "servey_pdf_forms", item.id)
            },
            onShowHiddenClick = {
                GlobalDisplayStore.setShowHiddenFiles(context, "servey_pdf_forms", true)
            },
            customRowActions = { item ->
                val doc = item.data
                IconButton(onClick = { scope.launch { dao.upsertPdfForm(doc.copy(favorite = !doc.favorite)) } }, modifier = Modifier.size(28.dp)) {
                    Icon(if (doc.favorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Fav", tint = ScGold, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { PdfStudioEngine.printPdfUriSafely(context, doc.uriString, doc.name) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = "Print", tint = ScCream, modifier = Modifier.size(15.dp))
                }
                IconButton(
                    onClick = { PdfStudioEngine.sharePdfUriSafely(context, doc.uriString, doc.name) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = ScCream, modifier = Modifier.size(16.dp))
                }
            }
        )
    }
}

private data class SavedCalcEntry(
    val id: String,
    val expression: String,
    val resultText: String,
    val amharicWords: String,
    val angleMode: String,
    val currencyMode: String,
    val createdAtMs: Long
)

private object CalcHistoryPrefsStore {
    private const val PREFS = "yt_scientific_calc_history"
    private const val KEY_ITEMS = "items_json"

    fun load(context: Context): List<SavedCalcEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                SavedCalcEntry(
                    id = o.optString("id", "calc_$idx"),
                    expression = o.optString("expression", ""),
                    resultText = o.optString("resultText", "0"),
                    amharicWords = o.optString("amharicWords", ""),
                    angleMode = o.optString("angleMode", "DEG"),
                    currencyMode = o.optString("currencyMode", "NONE"),
                    createdAtMs = o.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, entries: List<SavedCalcEntry>) {
        val arr = JSONArray()
        entries.take(80).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("expression", e.expression)
                    put("resultText", e.resultText)
                    put("amharicWords", e.amharicWords)
                    put("angleMode", e.angleMode)
                    put("currencyMode", e.currencyMode)
                    put("createdAtMs", e.createdAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }
}

private val CalcPurpleStageTop = Color(0xFF1B0429)
private val CalcPurpleStageMid = Color(0xFF5D0A72)
private val CalcPurpleStageGlow = Color(0xFF831199)
private val CalcPurpleStageBottom = Color(0xFF2B0536)
private val CalcAmberGlow = Color(0xFFFFB02E)
private val CalcKeypadBg = Color(0xFF1C1C1E)
private val CalcKeySurface = Color(0xFF232327)
private val CalcEmerald = Color(0xFF00C853)
private val CalcSilverGradient = listOf(
    Color(0xFF3A3D45),
    Color(0xFF7B808C),
    Color(0xFFD1D5DE),
    Color(0xFFF3F5F8),
    Color(0xFFD6DBE3)
)

@Composable
fun ScientificCalculatorScreen(preferredCurrency: String = "NONE") {
    val context = LocalContext.current
    var expression by remember { mutableStateOf("100560×10") }
    var useDeg by remember { mutableStateOf(true) }
    var showSciPad by remember { mutableStateOf(false) }
    var stableRawOutput by remember { mutableStateOf("1005600") }
    var stableCommasOutput by remember { mutableStateOf("1,005,600") }
    var lastNumeric by remember { mutableDoubleStateOf(1005600.0) }
    var lastAns by remember { mutableStateOf("1005600") }
    var memoryVal by remember { mutableDoubleStateOf(0.0) }
    var strictError by remember { mutableStateOf<String?>(null) }
    var copyBadge by remember { mutableStateOf<String?>(null) }
    var savedBadge by remember { mutableStateOf<String?>(null) }
    var lastSavedSig by remember { mutableStateOf("") }

    var currencyMode by remember {
        mutableStateOf(
            when (preferredCurrency.uppercase()) {
                "ETB" -> CalcCurrencyMode.NONE
                "USD" -> CalcCurrencyMode.USD
                "EUR" -> CalcCurrencyMode.EUR
                else -> CalcCurrencyMode.NONE
            }
        )
    }

    val history = remember { mutableStateListOf<SavedCalcEntry>().apply { addAll(CalcHistoryPrefsStore.load(context)) } }

    // Live auto-evaluation on every keystroke/angle change
    val liveEval = remember(expression, useDeg) {
        ScientificCalculator.evaluateLive(expression, useDeg)
    }

    LaunchedEffect(expression, liveEval) {
        if (expression.isBlank()) {
            stableRawOutput = "0"
            stableCommasOutput = "0"
            lastNumeric = 0.0
        } else if (liveEval.ok) {
            stableRawOutput = liveEval.formatted
            stableCommasOutput = liveEval.formattedWithCommas
            lastNumeric = liveEval.value
        }
    }

    val formattedExpr = remember(expression) {
        ScientificCalculator.formatExpressionForDisplay(expression)
    }

    val amharicWords = remember(stableRawOutput, currencyMode) {
        AmharicNumberUtil.toAmharicWords(stableRawOutput, currencyMode).ifBlank { "ዜሮ" }
    }

    fun persistEntry(exprDisp: String, resCommas: String, amWords: String, badge: String, force: Boolean) {
        val angleStr = if (useDeg) "DEG" else "RAD"
        val sig = "$exprDisp::$resCommas::$angleStr::${currencyMode.name}"
        if (!force && sig == lastSavedSig) return
        val top = history.firstOrNull()
        if (top != null &&
            top.expression == exprDisp &&
            top.resultText == resCommas &&
            top.angleMode == angleStr &&
            top.currencyMode == currencyMode.name
        ) {
            lastSavedSig = sig
            return
        }
        lastSavedSig = sig
        val entry = SavedCalcEntry(
            id = "calc_${System.currentTimeMillis()}_${history.size}",
            expression = exprDisp,
            resultText = resCommas,
            amharicWords = amWords,
            angleMode = angleStr,
            currencyMode = currencyMode.name,
            createdAtMs = System.currentTimeMillis()
        )
        history.add(0, entry)
        if (history.size > 80) {
            while (history.size > 80) history.removeAt(history.lastIndex)
        }
        CalcHistoryPrefsStore.save(context, history)
        savedBadge = badge
    }

    // Auto-save finished compound calculations after 1.1s pause
    val hasCompoundOp = remember(expression) {
        Regex("""[+\-*/×÷^%!()xX]|sin|cos|tan|log|ln|sqrt|inv|pi|π|√|e""").containsMatchIn(expression)
    }
    LaunchedEffect(expression, useDeg, currencyMode, liveEval) {
        if (expression.isBlank() || !liveEval.ok || liveEval.isPartial || !hasCompoundOp) return@LaunchedEffect
        delay(1100L)
        val exprDisp = ScientificCalculator.formatExpressionForDisplay(expression.trim())
        val amWords = AmharicNumberUtil.toAmharicWords(liveEval.formatted, currencyMode).ifBlank { "ዜሮ" }
        persistEntry(exprDisp, liveEval.formattedWithCommas, amWords, "Auto-saved", force = false)
    }

    LaunchedEffect(savedBadge) {
        if (savedBadge != null) {
            delay(1800L)
            savedBadge = null
        }
    }

    LaunchedEffect(copyBadge) {
        if (copyBadge != null) {
            delay(1500L)
            copyBadge = null
        }
    }

    fun evaluateStrictAndSave() {
        copyBadge = null
        val target = expression.trim()
        if (target.isEmpty()) {
            strictError = null
            return
        }
        when (val res = ScientificCalculator.evaluate(target, useDeg)) {
            is CalcEvalResult.Success -> {
                strictError = null
                lastNumeric = res.value
                lastAns = res.formatted
                stableRawOutput = res.formatted
                val commas = ScientificCalculator.formatWithCommas(res.formatted)
                stableCommasOutput = commas
                val amWords = AmharicNumberUtil.toAmharicWords(res.formatted, currencyMode).ifBlank { "ዜሮ" }
                persistEntry(ScientificCalculator.formatExpressionForDisplay(target), commas, amWords, "Saved", force = true)
            }
            is CalcEvalResult.Error -> {
                strictError = res.message
            }
        }
    }

    fun handleKeyAction(insert: String) {
        strictError = null
        copyBadge = null
        when (insert) {
            "CLEAR" -> {
                expression = ""
                stableRawOutput = "0"
                stableCommasOutput = "0"
                lastNumeric = 0.0
            }
            "BACKSPACE" -> {
                if (expression.isNotEmpty()) expression = expression.dropLast(1)
            }
            "EVAL" -> evaluateStrictAndSave()
            "ANS" -> expression += lastAns
            "NEGATE" -> {
                expression = when {
                    expression.isEmpty() -> "-"
                    expression.startsWith("-(") && expression.endsWith(")") -> expression.drop(2).dropLast(1)
                    else -> "-($expression)"
                }
            }
            else -> expression += insert
        }
    }

    val sciKeys = listOf(
        listOf("sin(" to "sin", "cos(" to "cos", "tan(" to "tan", "log(" to "log", "ln(" to "ln"),
        listOf("sin⁻¹(" to "sin⁻¹", "cos⁻¹(" to "cos⁻¹", "tan⁻¹(" to "tan⁻¹", "√(" to "√", "^2" to "x²"),
        listOf("^" to "xʸ", "(" to "(", ")" to ")", "π" to "π", "e" to "e"),
        listOf("!" to "!", "inv(" to "1/x", "NEGATE" to "+/-", "00" to "00", "ANS" to "Ans")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CalcKeypadBg)
            .verticalScroll(rememberScrollState())
    ) {
        // 1. TOP PURPLE GRADIENT EXPRESSION STAGE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(CalcPurpleStageTop, CalcPurpleStageMid, CalcPurpleStageGlow, CalcPurpleStageBottom)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Discreet Top Controls Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { useDeg = !useDeg },
                            color = CalcAmberGlow,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (useDeg) "DEG" else "RAD",
                                color = Color(0xFF1B0429),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            onClick = { showSciPad = !showSciPad },
                            color = if (showSciPad) CalcEmerald else Color.Black.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (showSciPad) "fx ▲" else "fx ▼",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        if (memoryVal != 0.0) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, CalcAmberGlow.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "M=${"%.4f".format(Locale.US, memoryVal).trimEnd('0').trimEnd('.')}",
                                    color = CalcAmberGlow,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CalcCurrencyMode.values().forEach { mode ->
                            val shortLabel = when (mode) {
                                CalcCurrencyMode.NONE -> "ቁጥር"
                                CalcCurrencyMode.ETB -> "ብር"
                                CalcCurrencyMode.USD -> "USD"
                                CalcCurrencyMode.EUR -> "EUR"
                            }
                            Surface(
                                onClick = { currencyMode = mode },
                                color = if (currencyMode == mode) CalcAmberGlow else Color.Transparent,
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                Text(
                                    text = shortLabel,
                                    color = if (currencyMode == mode) Color(0xFF1B0429) else Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Giant Glowing Amber Expression
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Text(
                        text = formattedExpr.ifBlank { "0" },
                        style = TextStyle(
                            color = CalcAmberGlow,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.End,
                            shadow = Shadow(
                                color = Color(0xEE140418),
                                offset = Offset(3f, 3f),
                                blurRadius = 8f
                            )
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    )
                }
            }
        }

        // 2. MIDDLE METALLIC SILVER RESULT STRIP (= & በፊደል= WITH UNDERLINES)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(CalcSilverGradient))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Numeric Result Row + Underline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "=",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 3f)
                            )
                        )
                        Text(
                            text = stableCommasOutput,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 4f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (liveEval.isPartial && expression.isNotBlank()) {
                            Surface(color = Color(0xFF111827), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = "AUTO",
                                    color = CalcAmberGlow,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(Color(0xFF111827))
                    )
                }

                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Calc Result", stableCommasOutput))
                            copyBadge = "Result copied"
                        },
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Numeric",
                            tint = Color.White,
                            modifier = Modifier.padding(7.dp).size(16.dp)
                        )
                    }
                    Surface(
                        onClick = { evaluateStrictAndSave() },
                        color = Color(0xFF047857),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = savedBadge ?: "Save",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Amharic Words Row: በፊደል= ... + Underline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "በፊደል= ",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(color = Color.Black, offset = Offset(1.5f, 1.5f), blurRadius = 3f)
                            )
                        )
                        Text(
                            text = amharicWords,
                            style = TextStyle(
                                color = CalcAmberGlow,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(color = Color(0xFF0A0A0A), offset = Offset(2f, 2f), blurRadius = 4f)
                            ),
                            lineHeight = 22.sp
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(Color(0xFF111827))
                    )
                }

                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Calc Amharic", amharicWords))
                        copyBadge = "Amharic copied"
                    },
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = "ቃል",
                        color = CalcAmberGlow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            if (strictError != null) {
                Text(strictError!!, color = Color(0xFF991B1B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            if (copyBadge != null) {
                Text(copyBadge!!, color = Color(0xFF065F46), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 3. COLLAPSIBLE SCIENTIFIC & MEMORY PAD
        AnimatedVisibility(visible = showSciPad) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF151517))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "MC" to { memoryVal = 0.0 },
                        "MR" to { expression += memoryVal.toString() },
                        "M+" to { memoryVal += lastNumeric },
                        "M−" to { memoryVal -= lastNumeric }
                    ).forEach { (lbl, act) ->
                        Surface(
                            onClick = act,
                            color = Color(0xFF242429),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = lbl,
                                    color = if (lbl.startsWith("M+")) CalcEmerald else CalcAmberGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                sciKeys.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (ins, label) ->
                            Surface(
                                onClick = { handleKeyAction(ins) },
                                color = Color(0xFF202024),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, color = Color(0xFFE5E7EB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. PRIMARY CHARCOAL & EMERALD KEYPAD (MATCHING SCREENSHOT GRID)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CalcKeypadBg)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: C, ÷, ×, ⌫
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("CLEAR" to "C", "÷" to "÷", "×" to "×").forEach { (act, lbl) ->
                    Surface(
                        onClick = { handleKeyAction(act) },
                        color = CalcKeySurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, color = CalcEmerald, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(
                    onClick = { handleKeyAction("BACKSPACE") },
                    color = CalcKeySurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Backspace,
                            contentDescription = "Backspace",
                            tint = CalcEmerald,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Row 2: 7, 8, 9, −
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("7", "8", "9").forEach { d ->
                    Surface(
                        onClick = { handleKeyAction(d) },
                        color = Color(0xFF212124),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(d, color = Color(0xFFF3F4F6), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Surface(
                    onClick = { handleKeyAction("-") },
                    color = CalcKeySurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", color = CalcEmerald, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Row 3: 4, 5, 6, +
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("4", "5", "6").forEach { d ->
                    Surface(
                        onClick = { handleKeyAction(d) },
                        color = Color(0xFF212124),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(d, color = Color(0xFFF3F4F6), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Surface(
                    onClick = { handleKeyAction("+") },
                    color = CalcKeySurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = CalcEmerald, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Rows 4 & 5: [1,2,3] + [%,0,.] on left 3 cols, Tall 2-row Emerald '=' on col 4
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier.weight(3f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("1", "2", "3").forEach { d ->
                            Surface(
                                onClick = { handleKeyAction(d) },
                                color = Color(0xFF212124),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(d, color = Color(0xFFF3F4F6), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("%", "0", ".").forEach { d ->
                            Surface(
                                onClick = { handleKeyAction(d) },
                                color = Color(0xFF212124),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(d, color = Color(0xFFF3F4F6), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
                Surface(
                    onClick = { handleKeyAction("EVAL") },
                    color = CalcEmerald,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier.weight(1f).height(130.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("=", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 5. PERSISTENT AUTO-SAVED HISTORY ARCHIVE
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141416))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Saved Calculations (${history.size})",
                        color = CalcAmberGlow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Auto-saves numeric results & በፊደል words",
                        color = ScMuted,
                        fontSize = 11.sp
                    )
                }
                if (history.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            history.clear()
                            CalcHistoryPrefsStore.save(context, emptyList())
                        }
                    ) {
                        Text("Clear All", color = ScError, fontSize = 12.sp)
                    }
                }
            }

            if (history.isEmpty()) {
                Text(
                    text = "No saved history yet — calculations auto-save automatically.",
                    color = ScMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                history.forEach { entry ->
                    Card(
                        onClick = {
                            expression = entry.expression.replace(",", "")
                            useDeg = entry.angleMode != "RAD"
                            currencyMode = runCatching { CalcCurrencyMode.valueOf(entry.currencyMode) }
                                .getOrDefault(CalcCurrencyMode.NONE)
                            strictError = null
                        },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E22)),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${entry.expression}  [${entry.angleMode}]",
                                    color = Color(0xFFD1D5DB),
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "= ${entry.resultText}",
                                    color = CalcEmerald,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (entry.amharicWords.isNotBlank()) {
                                    Text(
                                        text = "በፊደል= ${entry.amharicWords}",
                                        color = CalcAmberGlow,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    history.removeAll { it.id == entry.id }
                                    CalcHistoryPrefsStore.save(context, history)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = ScMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HoldingVerificationScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("yt_holding_progress", Context.MODE_PRIVATE) }
    var completedSet by remember {
        mutableStateOf(
            prefs.getStringSet("done_steps", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        )
    }
    var search by remember { mutableStateOf("") }
    var expandedIdx by remember { mutableStateOf<Int?>(null) }

    val stepHints = listOf(
        "Required: Application letter + fee receipt + intake stamp.",
        "Required: Kebele ID / Passport / National ID copy & verification.",
        "Required: Old title deed, tax clearance, inheritance or sale agreement.",
        "Confirm parcel registry match inside municipal land administration office.",
        "Legal desk check for court holds, bank collateral, or boundary disputes.",
        "Cadastral coordinate verification & site measurement overlay.",
        "Confirm transfer chain of ownership and tax stamps.",
        "Update digital registry status and parcel ledger.",
        "Draft official title/holding verification certificate.",
        "Supervisor quality audit on parcel ID, area m², and owner photo.",
        "Submit completed dossier to approving authority for signature.",
        "Issue stamped original verification certificate to applicant."
    )

    fun toggleStep(idx: Int) {
        val next = if (completedSet.contains(idx)) completedSet - idx else completedSet + idx
        completedSet = next
        prefs.edit().putStringSet("done_steps", next.map { it.toString() }.toSet()).apply()
    }

    Column(Modifier.fillMaxSize().background(ScBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("የይዞታ ማረጋገጫ አሰጣጥ (12 Steps)", fontWeight = FontWeight.Bold, color = ScCream, fontSize = 17.sp)
                Text("Progress: ${completedSet.size} / ${ServeyCanonicalData.holdingSteps.size} completed", color = ScGold, fontSize = 12.sp)
            }
            Row {
                IconButton(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val out = File(context.cacheDir, "Holding_Verification_12Steps.pdf")
                            val doc = PdfDocument()
                            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                            val pTitle = Paint().apply { textSize = 15f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                            val pBody = Paint().apply { textSize = 11f; color = android.graphics.Color.BLACK }
                            var y = 44f
                            page.canvas.drawText("የይዞታ ማረጋገጫ አሰጣጥ - 12 Steps Checklist", 40f, y, pTitle); y += 26f
                            ServeyCanonicalData.holdingSteps.forEachIndexed { idx, s ->
                                val mark = if (completedSet.contains(idx)) "[✓]" else "[ ]"
                                page.canvas.drawText("$mark $s", 40f, y, pBody)
                                y += 22f
                            }
                            doc.finishPage(page)
                            FileOutputStream(out).use { doc.writeTo(it) }
                            doc.close()
                            out
                        }
                        sharePdfFile(context, file, "Holding Verification Checklist PDF")
                    }
                }) { Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = ScGold) }
                if (completedSet.isNotEmpty()) {
                    IconButton(onClick = {
                        completedSet = emptySet()
                        prefs.edit().putStringSet("done_steps", emptySet()).apply()
                    }) { Icon(Icons.Default.RestartAlt, contentDescription = "Reset", tint = ScMuted) }
                }
            }
        }
        LinearProgressIndicator(
            progress = { completedSet.size / ServeyCanonicalData.holdingSteps.size.toFloat() },
            color = ScGold,
            modifier = Modifier.fillMaxWidth()
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = ScCard),
            border = BorderStroke(1.dp, ScGold.copy(alpha = 0.35f))
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("የሥራ ሁኔታ ምሳሌ፦", color = ScGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(ServeyCanonicalData.HOLDING_VERIFICATION_EXAMPLE, color = ScCream, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search 12 procedures...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val holdDisplayConfig by rememberSectionDisplayConfig(
            sectionKey = "servey_holding_steps",
            defaultViewMode = GlobalViewMode.LIST,
            defaultSortField = GlobalSortField.SIZE,
            defaultSortDirection = GlobalSortDirection.ASCENDING
        )
        val holdItems = remember(search, completedSet, expandedIdx) {
            ServeyCanonicalData.holdingSteps.indices
                .filter { idx ->
                    val wf = ServeyCanonicalData.HOLDING_WORKFLOW_STEPS.getOrNull(idx)
                    search.isBlank() ||
                        ServeyCanonicalData.holdingSteps[idx].contains(search, ignoreCase = true) ||
                        (wf?.items?.any { it.contains(search, ignoreCase = true) } == true)
                }
                .map { idx ->
                    val step = ServeyCanonicalData.holdingSteps[idx]
                    val wf = ServeyCanonicalData.HOLDING_WORKFLOW_STEPS.getOrNull(idx)
                    val done = completedSet.contains(idx)
                    val expanded = expandedIdx == idx
                    val bulletSummary = wf?.items?.joinToString("\n• ", prefix = "• ") ?: stepHints.getOrElse(idx) { "" }
                    GlobalDisplayItem(
                        data = idx,
                        id = "hold_$idx",
                        title = step,
                        subtitle = if (expanded) bulletSummary else "${wf?.items?.size ?: 0} items · ${if (done) "Completed" else "Tap to expand"}",
                        typeLabel = if (done) "Done" else "Pending",
                        sizeLabel = "Step ${idx + 1}",
                        sizeSortValue = (idx + 1).toDouble(),
                        dateLabel = if (done) "Completed" else "Pending",
                        dateSortEpochMs = (idx + 1).toLong(),
                        isChecked = done,
                        isHighlighted = done
                    )
                }
        }
        val holdResult = remember(holdItems, holdDisplayConfig) {
            applyDisplayFilterAndSort(holdItems, holdDisplayConfig)
        }
        GlobalSectionToolbar(
            sectionKey = "servey_holding_steps",
            sectionTitle = "የይዞታ ማረጋገጫ (12 Steps)",
            config = holdDisplayConfig,
            visibleCount = holdResult.visibleItems.size,
            hiddenCount = holdResult.hiddenCount,
            allowMultiSelect = false
        )
        GlobalCollectionContainer(
            result = holdResult,
            config = holdDisplayConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No matching verification steps",
            emptySubtitle = "Clear the search filter or reveal hidden steps.",
            onItemClick = { item -> expandedIdx = if (expandedIdx == item.data) null else item.data },
            onToggleHidden = { item ->
                GlobalDisplayStore.toggleItemHidden(context, "servey_holding_steps", item.id)
            },
            onShowHiddenClick = {
                GlobalDisplayStore.setShowHiddenFiles(context, "servey_holding_steps", true)
            },
            customRowActions = { item ->
                Checkbox(
                    checked = completedSet.contains(item.data),
                    onCheckedChange = { toggleStep(item.data) },
                    modifier = Modifier.size(28.dp)
                )
            }
        )
        ServeyNotesBox("holding_verification")
    }
}

private object SurveyCustomTablesStore {
    private const val PREFS = "yt_custom_survey_tables"

    fun loadLeaseRows(context: Context): List<LeaseRow> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lease_rows_json", null).orEmpty()
        if (raw.isBlank()) return ServeyCanonicalData.leaseTable
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                LeaseRow(
                    zone = o.optString("zone", ""),
                    zonePrice = o.optString("zonePrice", ""),
                    category1 = o.optString("category1", ""),
                    leaseYear = o.optString("leaseYear", ""),
                    category2 = o.optString("category2", "")
                )
            }
        }.getOrDefault(ServeyCanonicalData.leaseTable)
    }

    fun saveLeaseRows(context: Context, rows: List<LeaseRow>) {
        val arr = JSONArray()
        rows.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("zone", r.zone)
                    put("zonePrice", r.zonePrice)
                    put("category1", r.category1)
                    put("leaseYear", r.leaseYear)
                    put("category2", r.category2)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lease_rows_json", arr.toString()).apply()
    }

    fun resetLeaseRows(context: Context): List<LeaseRow> {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("lease_rows_json").apply()
        return ServeyCanonicalData.leaseTable
    }

    fun loadZoningCategories(context: Context): List<ZoningCategory> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("zoning_cats_json", null).orEmpty()
        if (raw.isBlank()) return ServeyCanonicalData.zoningCategories
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val rArr = o.optJSONArray("rows") ?: JSONArray()
                val rows = (0 until rArr.length()).mapNotNull { j ->
                    val ro = rArr.optJSONObject(j) ?: return@mapNotNull null
                    ZoningRow(
                        amharic = ro.optString("amharic", ""),
                        english = ro.optString("english", ""),
                        code = ro.optString("code", "")
                    )
                }
                ZoningCategory(
                    number = o.optInt("number", i + 1),
                    amharicTitle = o.optString("amharicTitle", ""),
                    englishTitle = o.optString("englishTitle", ""),
                    rows = rows
                )
            }
        }.getOrDefault(ServeyCanonicalData.zoningCategories)
    }

    fun saveZoningCategories(context: Context, cats: List<ZoningCategory>) {
        val arr = JSONArray()
        cats.forEach { c ->
            val rArr = JSONArray()
            c.rows.forEach { r ->
                rArr.put(
                    JSONObject().apply {
                        put("amharic", r.amharic)
                        put("english", r.english)
                        put("code", r.code)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("number", c.number)
                    put("amharicTitle", c.amharicTitle)
                    put("englishTitle", c.englishTitle)
                    put("rows", rArr)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("zoning_cats_json", arr.toString()).apply()
    }

    fun resetZoningCategories(context: Context): List<ZoningCategory> {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("zoning_cats_json").apply()
        return ServeyCanonicalData.zoningCategories
    }
}

@Composable
fun LeaseZoneTableScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var leaseRows by remember { mutableStateOf(SurveyCustomTablesStore.loadLeaseRows(context)) }
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var sortByYearDesc by remember { mutableStateOf(false) }

    var editingRowIndex by remember { mutableStateOf<Int?>(null) } // -1 = new row
    var fZone by remember { mutableStateOf("") }
    var fPrice by remember { mutableStateOf("") }
    var fCat1 by remember { mutableStateOf("") }
    var fYear by remember { mutableStateOf("") }
    var fCat2 by remember { mutableStateOf("") }

    fun openEditor(idx: Int?) {
        editingRowIndex = idx
        if (idx == null || idx < 0 || idx !in leaseRows.indices) {
            fZone = ""; fPrice = ""; fCat1 = ""; fYear = ""; fCat2 = ""
        } else {
            val r = leaseRows[idx]
            fZone = r.zone; fPrice = r.zonePrice; fCat1 = r.category1; fYear = r.leaseYear; fCat2 = r.category2
        }
    }

    editingRowIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingRowIndex = null },
            title = { Text(if (idx < 0) "አዲስ ረድፍ ጨምር (Add Lease Row)" else "ረድፍ አስተካክል (Edit Lease Row)", color = ScCream, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fZone, onValueChange = { fZone = it }, label = { Text("ቀጠና (Zone)") }, singleLine = true)
                    OutlinedTextField(value = fPrice, onValueChange = { fPrice = it }, label = { Text("የቀጠና ዋጋ (blank allowed)") }, singleLine = true)
                    OutlinedTextField(value = fCat1, onValueChange = { fCat1 = it }, label = { Text("ምደባ 1 (e.g. መኖሪያ / ንግድ)") }, singleLine = true)
                    OutlinedTextField(value = fYear, onValueChange = { fYear = it }, label = { Text("የሊዝ ዓመት (Years)") }, singleLine = true)
                    OutlinedTextField(value = fCat2, onValueChange = { fCat2 = it }, label = { Text("ምደባ 2 (blank allowed)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val nextRow = LeaseRow(fZone.trim(), fPrice.trim(), fCat1.trim(), fYear.trim(), fCat2.trim())
                    val updated = if (idx < 0) leaseRows + nextRow else leaseRows.mapIndexed { i, old -> if (i == idx) nextRow else old }
                    leaseRows = updated
                    SurveyCustomTablesStore.saveLeaseRows(context, updated)
                    editingRowIndex = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingRowIndex = null }) { Text("Cancel") } },
            containerColor = ScCard
        )
    }

    val indexedFiltered = remember(leaseRows, query, categoryFilter, sortByYearDesc) {
        val base = leaseRows.mapIndexed { i, r -> i to r }.filter { (_, r) ->
            (categoryFilter == "ALL" || r.category1.contains(categoryFilter, ignoreCase = true) || r.category2.contains(categoryFilter, ignoreCase = true)) &&
                (query.isBlank() || r.zone.contains(query, ignoreCase = true) || r.category1.contains(query, ignoreCase = true) || r.leaseYear.contains(query, ignoreCase = true) || r.zonePrice.contains(query, ignoreCase = true))
        }
        if (sortByYearDesc) base.sortedByDescending { it.second.leaseYear.toIntOrNull() ?: 0 } else base
    }

    Column(Modifier.fillMaxSize().background(ScBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ቀጠና የሊዝ አመት (CRUD + CSV)", fontWeight = FontWeight.Bold, color = ScCream, fontSize = 18.sp)
                Text("Preserves blank default cells · Edit, Add, Export CSV/PDF", color = ScMuted, fontSize = 11.sp)
            }
            Row {
                IconButton(onClick = { openEditor(-1) }) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Add Row", tint = ScGold)
                }
                IconButton(onClick = {
                    val csv = buildString {
                        appendLine("ቀጠና,የቀጠና ዋጋ,ምደባ 1,የሊዝ ዓመት,ምደባ 2")
                        indexedFiltered.forEach { (_, r) ->
                            appendLine("\"${r.zone}\",\"${r.zonePrice}\",\"${r.category1}\",\"${r.leaseYear}\",\"${r.category2}\"")
                        }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "zone-lease-years.csv")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export Lease CSV"))
                }) { Icon(Icons.Default.TableView, contentDescription = "Export CSV", tint = ScGold) }
                IconButton(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val out = File(context.cacheDir, "Lease_Zone_Table.pdf")
                            val doc = PdfDocument()
                            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                            val pTitle = Paint().apply { textSize = 15f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                            val pBody = Paint().apply { textSize = 11f; color = android.graphics.Color.BLACK }
                            var y = 44f
                            page.canvas.drawText("ቀጠና የሊዝ አመት (Lease Zone & Year Table)", 40f, y, pTitle); y += 26f
                            page.canvas.drawText("ቀጠና | ዋጋ | ምደባ 1 | የሊዝ ዓመት | ምደባ 2", 40f, y, pTitle); y += 20f
                            indexedFiltered.forEach { (_, r) ->
                                page.canvas.drawText("${r.zone} | ${r.zonePrice} | ${r.category1} | ${r.leaseYear} | ${r.category2}", 40f, y, pBody)
                                y += 18f
                            }
                            doc.finishPage(page)
                            FileOutputStream(out).use { doc.writeTo(it) }
                            doc.close()
                            out
                        }
                        sharePdfFile(context, file, "Lease Zone Table PDF")
                    }
                }) { Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = ScGold) }
                IconButton(onClick = { leaseRows = SurveyCustomTablesStore.resetLeaseRows(context) }) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset Defaults", tint = ScMuted)
                }
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search zone, category, or lease year...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "መኖሪያ", "ንግድ").forEach { f ->
                FilterChip(selected = categoryFilter == f, onClick = { categoryFilter = f }, label = { Text(f) })
            }
            FilterChip(
                selected = sortByYearDesc,
                onClick = { sortByYearDesc = !sortByYearDesc },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Sort Years") }
            )
        }
        val leaseDisplayConfig by rememberSectionDisplayConfig(
            sectionKey = "servey_lease_zones",
            defaultViewMode = GlobalViewMode.DETAILED_LIST,
            defaultSortField = GlobalSortField.NAME,
            defaultSortDirection = GlobalSortDirection.ASCENDING
        )
        val leaseItems = remember(indexedFiltered) {
            indexedFiltered.map { (origIdx, r) ->
                val cat = r.category1.ifBlank { r.category2.ifBlank { "" } }
                val yr = r.leaseYear.toDoubleOrNull() ?: 0.0
                GlobalDisplayItem(
                    data = origIdx to r,
                    id = "lease_${r.zone}_${r.category1}_$origIdx",
                    title = "${r.zone.ifBlank { "—" }} · ${if (r.leaseYear.isNotBlank()) "${r.leaseYear} ዓመት" else "—"}",
                    subtitle = "ምደባ 1: ${r.category1.ifBlank { "—" }} · ዋጋ: ${r.zonePrice.ifBlank { "—" }} · ምደባ 2: ${r.category2.ifBlank { "—" }}",
                    typeLabel = cat.ifBlank { "—" },
                    sizeLabel = if (r.leaseYear.isNotBlank()) "${r.leaseYear} yrs" else "—",
                    sizeSortValue = yr,
                    dateLabel = r.zonePrice.ifBlank { "—" },
                    dateSortEpochMs = yr.toLong()
                )
            }
        }
        val leaseResult = remember(leaseItems, leaseDisplayConfig) {
            applyDisplayFilterAndSort(leaseItems, leaseDisplayConfig)
        }
        GlobalSectionToolbar(
            sectionKey = "servey_lease_zones",
            sectionTitle = "ቀጠና የሊዝ አመት",
            config = leaseDisplayConfig,
            visibleCount = leaseResult.visibleItems.size,
            hiddenCount = leaseResult.hiddenCount,
            allowMultiSelect = false
        )
        GlobalCollectionContainer(
            result = leaseResult,
            config = leaseDisplayConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No matching lease zones",
            emptySubtitle = "Tap '+' to add a row or reset defaults.",
            onItemClick = { item -> openEditor(item.data.first) },
            onEdit = { item -> openEditor(item.data.first) },
            onDelete = { item ->
                val idx = item.data.first
                val updated = leaseRows.filterIndexed { i, _ -> i != idx }
                leaseRows = updated
                SurveyCustomTablesStore.saveLeaseRows(context, updated)
            },
            onToggleHidden = { item ->
                GlobalDisplayStore.toggleItemHidden(context, "servey_lease_zones", item.id)
            },
            onShowHiddenClick = {
                GlobalDisplayStore.setShowHiddenFiles(context, "servey_lease_zones", true)
            }
        )
    }
}

@Composable
fun ZoningClassificationScreen() {
    val context = LocalContext.current
    var categories by remember { mutableStateOf(SurveyCustomTablesStore.loadZoningCategories(context)) }
    var query by remember { mutableStateOf("") }
    var selectedCatNo by remember { mutableIntStateOf(0) } // 0 = All
    var copiedBadge by remember { mutableStateOf<String?>(null) }

    var showAddRowDialog by remember { mutableStateOf(false) }
    var newAmharic by remember { mutableStateOf("") }
    var newEnglish by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var targetCatNo by remember { mutableIntStateOf(1) }

    if (showAddRowDialog) {
        AlertDialog(
            onDismissRequest = { showAddRowDialog = false },
            title = { Text("ንዑስ ኮድ ጨምር (Add Zoning Sub-item)", color = ScCream, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = targetCatNo == cat.number,
                                onClick = { targetCatNo = cat.number },
                                label = { Text("${cat.number}. ${cat.amharicTitle}", fontSize = 10.sp) }
                            )
                        }
                    }
                    OutlinedTextField(value = newAmharic, onValueChange = { newAmharic = it }, label = { Text("አማርኛ ስም") }, singleLine = true)
                    OutlinedTextField(value = newEnglish, onValueChange = { newEnglish = it }, label = { Text("English Name") }, singleLine = true)
                    OutlinedTextField(value = newCode, onValueChange = { newCode = it }, label = { Text("Code (e.g. R3, S?)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = newAmharic.isNotBlank() || newEnglish.isNotBlank() || newCode.isNotBlank(),
                    onClick = {
                        val added = ZoningRow(newAmharic.trim(), newEnglish.trim(), newCode.trim())
                        val updated = categories.map { c ->
                            if (c.number == targetCatNo) c.copy(rows = c.rows + added) else c
                        }
                        categories = updated
                        SurveyCustomTablesStore.saveZoningCategories(context, updated)
                        newAmharic = ""; newEnglish = ""; newCode = ""
                        showAddRowDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddRowDialog = false }) { Text("Cancel") } },
            containerColor = ScCard
        )
    }

    Column(Modifier.fillMaxSize().background(ScBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("የቀጠና ምደባ (10 Categories · Copy & Edit)", fontWeight = FontWeight.Bold, color = ScCream, fontSize = 17.sp)
                Text("Tap code to copy · Add custom sub-codes or reset", color = ScMuted, fontSize = 11.sp)
            }
            Row {
                IconButton(onClick = {
                    targetCatNo = if (selectedCatNo > 0) selectedCatNo else 1
                    showAddRowDialog = true
                }) { Icon(Icons.Default.AddCircleOutline, contentDescription = "Add Zoning Row", tint = ScGold) }
                IconButton(onClick = { categories = SurveyCustomTablesStore.resetZoningCategories(context) }) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset Defaults", tint = ScMuted)
                }
            }
        }
        copiedBadge?.let { Text("Copied code: $it", color = ScSuccess, fontSize = 12.sp) }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search Amharic name, English name, or code (R1, S2, CO21)...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = selectedCatNo == 0, onClick = { selectedCatNo = 0 }, label = { Text("ALL (10)") })
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCatNo == cat.number,
                    onClick = { selectedCatNo = cat.number },
                    label = { Text("${cat.number}. ${cat.amharicTitle}", fontSize = 11.sp) }
                )
            }
        }
        val zoningDisplayConfig by rememberSectionDisplayConfig(
            sectionKey = "servey_zoning_categories",
            defaultViewMode = GlobalViewMode.DETAILED_LIST,
            defaultSortField = GlobalSortField.TYPE,
            defaultSortDirection = GlobalSortDirection.ASCENDING
        )
        val zoningItems = remember(categories, query, selectedCatNo) {
            val cats = categories.filter { cat ->
                (selectedCatNo == 0 || cat.number == selectedCatNo) &&
                    (query.isBlank() ||
                        cat.amharicTitle.contains(query, ignoreCase = true) ||
                        cat.englishTitle.contains(query, ignoreCase = true) ||
                        cat.rows.any { r ->
                            r.amharic.contains(query, ignoreCase = true) ||
                                r.english.contains(query, ignoreCase = true) ||
                                r.code.contains(query, ignoreCase = true)
                        })
            }
            cats.flatMap { cat ->
                cat.rows.mapIndexed { rIdx, row -> rIdx to row }.filter { (_, r) ->
                    query.isBlank() ||
                        cat.amharicTitle.contains(query, ignoreCase = true) ||
                        r.amharic.contains(query, ignoreCase = true) ||
                        r.english.contains(query, ignoreCase = true) ||
                        r.code.contains(query, ignoreCase = true)
                }.map { (rIdx, row) ->
                    GlobalDisplayItem(
                        data = Triple(cat.number, rIdx, row),
                        id = "zone_${cat.number}_${row.code}_$rIdx",
                        title = "${row.amharic} (${row.code})",
                        subtitle = "${cat.number}. ${cat.amharicTitle} · ${row.english}",
                        typeLabel = row.code,
                        sizeLabel = "Cat ${cat.number}",
                        sizeSortValue = cat.number.toDouble(),
                        dateLabel = cat.englishTitle,
                        dateSortEpochMs = cat.number.toLong()
                    )
                }
            }
        }
        val zoningResult = remember(zoningItems, zoningDisplayConfig) {
            applyDisplayFilterAndSort(zoningItems, zoningDisplayConfig)
        }
        GlobalSectionToolbar(
            sectionKey = "servey_zoning_categories",
            sectionTitle = "የቀጠና ምደባ (Zoning Codes)",
            config = zoningDisplayConfig,
            visibleCount = zoningResult.visibleItems.size,
            hiddenCount = zoningResult.hiddenCount,
            allowMultiSelect = false
        )
        GlobalCollectionContainer(
            result = zoningResult,
            config = zoningDisplayConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No zoning classifications found",
            emptySubtitle = "Try a different Amharic/English keyword or tap '+' to add.",
            onItemClick = { item ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Zoning Code", item.data.third.code))
                copiedBadge = item.data.third.code
            },
            onDelete = { item ->
                val (catNo, rowIdx, _) = item.data
                val updated = categories.map { c ->
                    if (c.number == catNo) c.copy(rows = c.rows.filterIndexed { i, _ -> i != rowIdx }) else c
                }
                categories = updated
                SurveyCustomTablesStore.saveZoningCategories(context, updated)
            },
            onToggleHidden = { item ->
                GlobalDisplayStore.toggleItemHidden(context, "servey_zoning_categories", item.id)
            },
            onShowHiddenClick = {
                GlobalDisplayStore.setShowHiddenFiles(context, "servey_zoning_categories", true)
            },
            customRowActions = { item ->
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Zoning Code", item.data.third.code))
                        copiedBadge = item.data.third.code
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Code", tint = ScGold, modifier = Modifier.size(15.dp))
                }
            }
        )
    }
}
