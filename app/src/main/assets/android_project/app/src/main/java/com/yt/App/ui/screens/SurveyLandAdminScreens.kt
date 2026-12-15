package com.yt.App.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yt.App.data.ServeyCanonicalData
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtBadge
import com.yt.App.ui.theme.YtCard
import com.yt.App.ui.theme.YtSectionHeader
import com.yt.App.ui.theme.YtTheme
import com.yt.App.util.EthiopianCalendarUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private val LaBg: Color @Composable get() = YtTheme.colors.background
private val LaCard: Color @Composable get() = YtTheme.colors.surface
private val LaGold: Color @Composable get() = YtTheme.colors.primary
private val LaCream: Color @Composable get() = YtTheme.colors.primaryBright
private val LaText: Color @Composable get() = YtTheme.colors.onSurface
private val LaMuted: Color @Composable get() = YtTheme.colors.textMuted
private val LaBorder: Color @Composable get() = YtTheme.colors.border
private val LaSuccess: Color @Composable get() = YtTheme.colors.success
private val LaOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary

data class SurveyServiceRecord(
    val id: String,
    val serviceType: String, // holding_verification | house_map | old_to_lease | site_plan
    val applicantName: String,
    val parcelId: String,
    val areaSqM: String,
    val status: String, // In Progress | Verified | Completed
    val dateIso: String,
    val notes: String,
    val updatedAt: Long
)

private object SurveyRecordsStore {
    private const val PREF_RECORDS = "yt_survey_service_records"
    private const val PREF_NOTES = "yt_survey_case_notes"

    fun loadRecords(context: Context): List<SurveyServiceRecord> {
        val raw = context.getSharedPreferences(PREF_RECORDS, Context.MODE_PRIVATE)
            .getString("records_json", null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SurveyServiceRecord(
                    id = o.optString("id", "srv_$i"),
                    serviceType = o.optString("serviceType", "holding_verification"),
                    applicantName = o.optString("applicantName", ""),
                    parcelId = o.optString("parcelId", ""),
                    areaSqM = o.optString("areaSqM", ""),
                    status = o.optString("status", "In Progress"),
                    dateIso = o.optString("dateIso", EthiopianCalendarUtil.todayIso()),
                    notes = o.optString("notes", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRecords(context: Context, list: List<SurveyServiceRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("serviceType", r.serviceType)
                    put("applicantName", r.applicantName)
                    put("parcelId", r.parcelId)
                    put("areaSqM", r.areaSqM)
                    put("status", r.status)
                    put("dateIso", r.dateIso)
                    put("notes", r.notes)
                    put("updatedAt", r.updatedAt)
                }
            )
        }
        context.getSharedPreferences(PREF_RECORDS, Context.MODE_PRIVATE)
            .edit().putString("records_json", arr.toString()).apply()
    }

    fun loadNote(context: Context, sectionKey: String): String =
        context.getSharedPreferences(PREF_NOTES, Context.MODE_PRIVATE)
            .getString("note_$sectionKey", "").orEmpty()

    fun saveNote(context: Context, sectionKey: String, value: String) {
        context.getSharedPreferences(PREF_NOTES, Context.MODE_PRIVATE)
            .edit().putString("note_$sectionKey", value).apply()
    }
}

private fun shareCachedPdf(context: Context, file: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

@Composable
fun ServeyNotesBox(sectionKey: String) {
    val context = LocalContext.current
    var notes by remember(sectionKey) { mutableStateOf(SurveyRecordsStore.loadNote(context, sectionKey)) }
    YtCard {
        Text(
            "የጉዳይ / የፋይል ማስታወሻ (Survey Case Notes)",
            color = LaCream,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        OutlinedTextField(
            value = notes,
            onValueChange = {
                notes = it
                SurveyRecordsStore.saveNote(context, sectionKey, it)
            },
            placeholder = { Text("የአመልካቹ ስም፣ Parcel / UPIN ቁጥር፣ ስፋት (m²) እና ቀጣይ እርምጃ ይጻፉ...") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun LandAdminServiceScreen(
    onOpenSection: (String) -> Unit
) {
    val context = LocalContext.current
    var records by remember { mutableStateOf(SurveyRecordsStore.loadRecords(context)) }
    var editingId by remember { mutableStateOf("") }
    var serviceType by remember { mutableStateOf("holding_verification") }
    var applicantName by remember { mutableStateOf("") }
    var parcelId by remember { mutableStateOf("") }
    var areaSqM by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("In Progress") }
    var dateIso by remember { mutableStateOf(EthiopianCalendarUtil.todayIso()) }
    var notes by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var deletingRec by remember { mutableStateOf<SurveyServiceRecord?>(null) }

    val holdingDone = remember {
        context.getSharedPreferences("yt_holding_progress", Context.MODE_PRIVATE)
            .getStringSet("done_steps", emptySet())?.size ?: 0
    }
    val houseMapDone = remember {
        context.getSharedPreferences("yt_house_map_progress", Context.MODE_PRIVATE)
            .getStringSet("done_steps", emptySet())?.size ?: 0
    }
    val sitePlanDone = remember {
        context.getSharedPreferences("yt_site_plan_progress", Context.MODE_PRIVATE)
            .getStringSet("done_steps", emptySet())?.size ?: 0
    }

    fun serviceTypeLabel(code: String): String = when (code) {
        "holding_verification" -> "የይዞታ ማረጋገጫ"
        "house_map" -> "የቤት ካርታ"
        "old_to_lease" -> "ነባር ወደ ሊዝ"
        "site_plan" -> "ሳይት ፕላን"
        else -> code
    }

    deletingRec?.let { rec ->
        AlertDialog(
            onDismissRequest = { deletingRec = null },
            title = { Text("Delete Service Record?", color = LaCream) },
            text = { Text("${rec.applicantName.ifBlank { "ባለጉዳይ" }} · Parcel ${rec.parcelId.ifBlank { "-" }}", color = LaMuted) },
            confirmButton = {
                Button(onClick = {
                    records = records.filterNot { it.id == rec.id }
                    SurveyRecordsStore.saveRecords(context, records)
                    deletingRec = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingRec = null }) { Text("Cancel") } },
            containerColor = LaCard
        )
    }

    val filtered = remember(records, search) {
        if (search.isBlank()) records
        else records.filter {
            it.applicantName.contains(search, ignoreCase = true) ||
                it.parcelId.contains(search, ignoreCase = true) ||
                it.notes.contains(search, ignoreCase = true) ||
                serviceTypeLabel(it.serviceType).contains(search, ignoreCase = true)
        }
    }

    val displayConfig by rememberSectionDisplayConfig(
        sectionKey = "servey_land_admin_records",
        defaultViewMode = GlobalViewMode.LIST
    )
    var multiSelectActive by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val displayItems = remember(filtered) {
        filtered.map { rec ->
            val ethDate = EthiopianCalendarUtil.isoToEthiopian(rec.dateIso)
            GlobalDisplayItem(
                data = rec,
                id = rec.id,
                title = "${rec.applicantName.ifBlank { "ባለጉዳይ" }} · Parcel: ${rec.parcelId.ifBlank { "-" }}",
                subtitle = listOfNotNull(
                    serviceTypeLabel(rec.serviceType),
                    rec.notes.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                typeLabel = serviceTypeLabel(rec.serviceType),
                sizeLabel = if (rec.areaSqM.isNotBlank()) "${rec.areaSqM} m²" else rec.status,
                sizeSortValue = rec.areaSqM.toDoubleOrNull() ?: 0.0,
                dateLabel = "${ethDate.monthNameAmharic} ${ethDate.day}, ${ethDate.year} (${rec.dateIso})",
                dateSortEpochMs = rec.updatedAt,
                badgeText = rec.status,
                isChecked = rec.status == "Completed"
            )
        }
    }
    val displayResult = remember(displayItems, displayConfig) {
        applyDisplayFilterAndSort(displayItems, displayConfig)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(LaBg).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            YtSectionHeader(
                title = "የከተማ መሬት አስተዳደር አገልግሎት/",
                subtitle = "የይዞታ ማረጋገጫ፣ ካርታ፣ ነባር ወደ ሊዝ፣ ሳይት ፕላን እና የፋይል መዝገብ",
                trailing = {
                    IconButton(onClick = {
                        val csv = buildString {
                            appendLine("Service Type,Applicant,Parcel ID,Area m2,Status,Date ISO,Ethiopian Date,Notes")
                            filtered.forEach { r ->
                                val eth = EthiopianCalendarUtil.isoToEthiopian(r.dateIso).formattedNumeric
                                appendLine("\"${serviceTypeLabel(r.serviceType)}\",\"${r.applicantName}\",\"${r.parcelId}\",\"${r.areaSqM}\",\"${r.status}\",\"${r.dateIso}\",\"$eth\",\"${r.notes.replace("\"", "'")}\"")
                            }
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Urban Land Admin Service Records")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Service Records"))
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share CSV", tint = LaGold)
                    }
                }
            )
        }

        // 4 Quick Land Admin Service Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val cards = listOf(
                    Triple("holding_verification", "የይዞታ ማረጋገጫ አሰጣጥ", "12 ደረጃዎች + ማስታወሻ · $holdingDone/12"),
                    Triple("house_map", "የቤት ካርታ አሰጣጥ", "የካርታ ፍሰትና የህትመት ደንብ · $houseMapDone/12"),
                    Triple("old_to_lease", "ነባር ይዞታ ወደ ሊዝ", "የመብትና ስም ዝውውር መርሆዎች · 5 ክፍሎች"),
                    Triple("site_plan", "የይዞታ ሳይት ፕላን አሰጣጥ", "ምርመራ፣ ዝግጅትና ቁጥጥር · $sitePlanDone/7")
                )
                cards.chunked(2).forEach { rowCards ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowCards.forEach { (key, title, desc) ->
                            YtCard(
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenSection(key) }
                            ) {
                                Text(title, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(desc, color = LaMuted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Editable Service Records Entry Form
        item {
            YtCard(highlighted = editingId.isNotBlank()) {
                Text(
                    if (editingId.isBlank()) "የአገልግሎት ፋይል መዝገብ (Editable Service Records)" else "Editing Service Record",
                    color = LaCream,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text("አገልግሎት አይነት (Service Type)", color = LaGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("holding_verification", "house_map", "old_to_lease", "site_plan").forEach { st ->
                        FilterChip(
                            selected = serviceType == st,
                            onClick = { serviceType = st },
                            label = { Text(serviceTypeLabel(st), fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = applicantName,
                        onValueChange = { applicantName = it },
                        label = { Text("የአመልካች / ባለጉዳይ ስም") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = parcelId,
                        onValueChange = { parcelId = it },
                        label = { Text("Parcel / UPIN") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = areaSqM,
                        onValueChange = { areaSqM = it },
                        label = { Text("ስፋት (m²)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it },
                        label = { Text("ቀን (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                val ethPreview = remember(dateIso) { EthiopianCalendarUtil.isoToEthiopian(dateIso) }
                Text(
                    "Ethiopian Date: ${ethPreview.monthNameAmharic} ${ethPreview.day}, ${ethPreview.year} (${ethPreview.formattedNumeric})",
                    color = LaGold,
                    fontSize = 11.sp
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("In Progress", "Verified", "Completed").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("የፋይል ማስታወሻ (Notes)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (applicantName.isBlank() && parcelId.isBlank()) return@Button
                            val rec = SurveyServiceRecord(
                                id = editingId.ifBlank { "srv_${System.currentTimeMillis()}" },
                                serviceType = serviceType,
                                applicantName = applicantName.trim(),
                                parcelId = parcelId.trim(),
                                areaSqM = areaSqM.trim(),
                                status = status,
                                dateIso = dateIso.ifBlank { EthiopianCalendarUtil.todayIso() }.trim(),
                                notes = notes.trim(),
                                updatedAt = System.currentTimeMillis()
                            )
                            val updated = if (editingId.isBlank()) {
                                listOf(rec) + records
                            } else {
                                records.map { if (it.id == editingId) rec else it }
                            }
                            records = updated
                            SurveyRecordsStore.saveRecords(context, updated)
                            editingId = ""; applicantName = ""; parcelId = ""; areaSqM = ""; notes = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LaCream, contentColor = LaOnPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (editingId.isBlank()) "ፋይል መዝግብ" else "Update Record", fontWeight = FontWeight.Bold)
                    }
                    if (editingId.isNotBlank()) {
                        OutlinedButton(onClick = {
                            editingId = ""; applicantName = ""; parcelId = ""; areaSqM = ""; notes = ""
                        }) { Text("Cancel") }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search service records (${records.size})...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            GlobalSectionToolbar(
                sectionKey = "servey_land_admin_records",
                sectionTitle = "የአገልግሎት ፋይል መዝገብ",
                config = displayConfig,
                visibleCount = displayResult.visibleItems.size,
                hiddenCount = displayResult.hiddenCount,
                multiSelectActive = multiSelectActive,
                selectedCount = selectedIds.size,
                onToggleMultiSelect = {
                    multiSelectActive = !multiSelectActive
                    if (!multiSelectActive) selectedIds = emptySet()
                },
                onSelectAll = { selectedIds = displayResult.visibleItems.map { it.id }.toSet() },
                onClearSelection = { selectedIds = emptySet() },
                onBulkHideOrUnhide = { hide ->
                    GlobalDisplayStore.setItemsHidden(context, "servey_land_admin_records", selectedIds, hide)
                    selectedIds = emptySet()
                },
                onBulkDelete = {
                    val remaining = records.filterNot { selectedIds.contains(it.id) }
                    records = remaining
                    SurveyRecordsStore.saveRecords(context, remaining)
                    selectedIds = emptySet()
                    multiSelectActive = false
                }
            )
        }

        item {
            GlobalCollectionContainer(
                result = displayResult,
                config = displayConfig,
                scrollable = false,
                emptyTitle = "ምንም የአገልግሎት መዝገብ የለም",
                emptySubtitle = "ከላይ ያለውን ቅፅ ሞልተው «ፋይል መዝግብ» የሚለውን ይጫኑ።",
                multiSelectActive = multiSelectActive,
                selectedIds = selectedIds,
                onToggleSelect = { item ->
                    selectedIds = if (selectedIds.contains(item.id)) selectedIds - item.id else selectedIds + item.id
                },
                onItemClick = { item ->
                    val rec = item.data
                    editingId = rec.id
                    serviceType = rec.serviceType
                    applicantName = rec.applicantName
                    parcelId = rec.parcelId
                    areaSqM = rec.areaSqM
                    status = rec.status
                    dateIso = rec.dateIso
                    notes = rec.notes
                },
                onEdit = { item ->
                    val rec = item.data
                    editingId = rec.id
                    serviceType = rec.serviceType
                    applicantName = rec.applicantName
                    parcelId = rec.parcelId
                    areaSqM = rec.areaSqM
                    status = rec.status
                    dateIso = rec.dateIso
                    notes = rec.notes
                },
                onDelete = { item -> deletingRec = item.data },
                onToggleHidden = { item ->
                    GlobalDisplayStore.toggleItemHidden(context, "servey_land_admin_records", item.id)
                },
                onShowHiddenClick = {
                    GlobalDisplayStore.setShowHiddenFiles(context, "servey_land_admin_records", true)
                }
            )
        }
    }
}

@Composable
fun HouseMapScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("yt_house_map_progress", Context.MODE_PRIVATE) }
    var completedSet by remember {
        mutableStateOf(
            prefs.getStringSet("done_steps", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        )
    }

    fun toggleStep(num: Int) {
        val next = if (completedSet.contains(num)) completedSet - num else completedSet + num
        completedSet = next
        prefs.edit().putStringSet("done_steps", next.map { it.toString() }.toSet()).apply()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(LaBg).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("የቤት ካርታ አሰጣጥ", color = LaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("1. ከማመልከቻ እስከ ካርታ ማተሚያ ሱቅ ድረስ (${completedSet.size}/${ServeyCanonicalData.HOUSE_MAP_STEPS.size})", color = LaGold, fontSize = 12.sp)
            }
            Row {
                IconButton(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val out = File(context.cacheDir, "House_Map_Workflow.pdf")
                            val doc = PdfDocument()
                            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                            val pT = Paint().apply { textSize = 14f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                            val pB = Paint().apply { textSize = 10f; color = android.graphics.Color.BLACK }
                            var y = 40f
                            page.canvas.drawText("የቤት ካርታ አሰጣጥ — 12 Steps & Print Shop Rule", 36f, y, pT); y += 22f
                            ServeyCanonicalData.HOUSE_MAP_STEPS.forEach { s ->
                                val mark = if (completedSet.contains(s.number)) "[✓]" else "[ ]"
                                page.canvas.drawText("$mark ${s.number}. ${s.title}", 36f, y, pB); y += 18f
                            }
                            y += 10f
                            page.canvas.drawText("ማስታወሻ: ${ServeyCanonicalData.HOUSE_MAP_NOTE.take(88)}", 36f, y, pB)
                            doc.finishPage(page)
                            FileOutputStream(out).use { doc.writeTo(it) }
                            doc.close()
                            out
                        }
                        shareCachedPdf(context, file, "House Map Workflow PDF")
                    }
                }) { Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = LaGold) }
                if (completedSet.isNotEmpty()) {
                    IconButton(onClick = {
                        completedSet = emptySet()
                        prefs.edit().putStringSet("done_steps", emptySet()).apply()
                    }) { Icon(Icons.Default.RestartAlt, contentDescription = "Reset", tint = LaMuted) }
                }
            }
        }

        LinearProgressIndicator(
            progress = { completedSet.size / ServeyCanonicalData.HOUSE_MAP_STEPS.size.toFloat() },
            color = LaGold,
            modifier = Modifier.fillMaxWidth()
        )

        YtCard(highlighted = true) {
            Text("የሥራ ሁኔታ ምሳሌ፦", color = LaCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(ServeyCanonicalData.HOUSE_MAP_EXAMPLE, color = LaText, fontSize = 12.sp, lineHeight = 18.sp)
        }

        ServeyCanonicalData.HOUSE_MAP_STEPS.forEach { step ->
            val checked = completedSet.contains(step.number)
            YtCard(onClick = { toggleStep(step.number) }) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = checked, onCheckedChange = { toggleStep(step.number) })
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${step.number}. ${step.title}",
                            color = if (checked) LaMuted else LaText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                        step.items.forEach { bullet ->
                            Text("• $bullet", color = LaMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        YtCard {
            Text("ማስታወሻ፦", color = LaCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(ServeyCanonicalData.HOUSE_MAP_NOTE, color = LaText, fontSize = 12.sp, lineHeight = 18.sp)
        }

        YtSectionHeader(
            title = "1. በካርታው ላይ የሚጨመሩ ጽሑፎች (1–15)",
            subtitle = "Mandatory Cadastral & Map Print Specifications"
        )
        ServeyCanonicalData.HOUSE_MAP_TEXT_ITEMS.forEach { entry ->
            YtCard {
                Text("${entry.number}. ${entry.title}", color = LaCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                entry.items.forEach { line ->
                    Text("• $line", color = LaMuted, fontSize = 12.sp)
                }
            }
        }

        YtCard(highlighted = true) {
            Text("የማተሚያ ቤት መመሪያ", color = LaCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(ServeyCanonicalData.PRINT_SHOP_RULE, color = LaText, fontSize = 12.sp, lineHeight = 18.sp)
        }

        ServeyNotesBox("house_map")
    }
}

@Composable
fun OldToLeaseScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.fillMaxSize().background(LaBg).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ነባር ይዞታ ወደ ሊዝ የመዞር አግባብ", color = LaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("የአጠቃቀም መብትና የስም ዝውውር መርሆዎች", color = LaGold, fontSize = 12.sp)
            }
            IconButton(onClick = {
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        val out = File(context.cacheDir, "Old_To_Lease_Principles.pdf")
                        val doc = PdfDocument()
                        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                        val pT = Paint().apply { textSize = 14f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                        val pB = Paint().apply { textSize = 10f; color = android.graphics.Color.BLACK }
                        var y = 40f
                        page.canvas.drawText("ነባር ይዞታ ወደ ሊዝ የመዞር አግባብ", 36f, y, pT); y += 22f
                        ServeyCanonicalData.OLD_TO_LEASE_SECTIONS.forEach { sec ->
                            page.canvas.drawText(sec.title.take(78), 36f, y, pT); y += 16f
                            sec.paragraphs.forEach { p -> page.canvas.drawText(p.take(86), 44f, y, pB); y += 14f }
                            sec.bullets.forEach { b -> page.canvas.drawText("• ${b.take(82)}", 48f, y, pB); y += 14f }
                            y += 6f
                        }
                        doc.finishPage(page)
                        FileOutputStream(out).use { doc.writeTo(it) }
                        doc.close()
                        out
                    }
                    shareCachedPdf(context, file, "Old Holding to Lease Guide PDF")
                }
            }) { Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = LaGold) }
        }

        ServeyCanonicalData.OLD_TO_LEASE_SECTIONS.forEach { sec ->
            YtCard {
                Text(sec.title, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                sec.paragraphs.forEach { p ->
                    Text(p, color = LaText, fontSize = 12.sp, lineHeight = 18.sp)
                }
                sec.bullets.forEach { b ->
                    Text("• $b", color = LaMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }

        YtCard(highlighted = true) {
            Text(ServeyCanonicalData.OLD_TO_LEASE_PRINCIPLE, color = LaCream, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 19.sp)
        }

        ServeyNotesBox("old_to_lease")
    }
}

@Composable
fun SitePlanScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("yt_site_plan_progress", Context.MODE_PRIVATE) }
    var verifyDone by remember {
        mutableStateOf(
            prefs.getStringSet("done_steps", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        )
    }

    fun toggleVerify(stepNum: Int) {
        val next = if (verifyDone.contains(stepNum)) verifyDone - stepNum else verifyDone + stepNum
        verifyDone = next
        prefs.edit().putStringSet("done_steps", next.map { it.toString() }.toSet()).apply()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(LaBg).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("የከተማ ቦታ የይዞታ ሳይት አሰጣጥ", color = LaText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("ምርመራ፣ ዝግጅትና ቁጥጥር (${verifyDone.size}/${ServeyCanonicalData.SITE_PLAN_1_4_ITEMS.size} verified)", color = LaGold, fontSize = 12.sp)
            }
            Row {
                IconButton(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val out = File(context.cacheDir, "Urban_Site_Plan_Checklist.pdf")
                            val doc = PdfDocument()
                            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                            val pT = Paint().apply { textSize = 14f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                            val pB = Paint().apply { textSize = 10f; color = android.graphics.Color.BLACK }
                            var y = 40f
                            page.canvas.drawText("የከተማ ቦታ የይዞታ ሳይት አሰጣጥ — Verification Checklist", 36f, y, pT); y += 22f
                            ServeyCanonicalData.SITE_PLAN_1_4_ITEMS.forEachIndexed { i, line ->
                                val mark = if (verifyDone.contains(i + 1)) "[✓]" else "[ ]"
                                page.canvas.drawText("$mark $line", 36f, y, pB); y += 18f
                            }
                            doc.finishPage(page)
                            FileOutputStream(out).use { doc.writeTo(it) }
                            doc.close()
                            out
                        }
                        shareCachedPdf(context, file, "Site Plan Checklist PDF")
                    }
                }) { Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = LaGold) }
                if (verifyDone.isNotEmpty()) {
                    IconButton(onClick = {
                        verifyDone = emptySet()
                        prefs.edit().putStringSet("done_steps", emptySet()).apply()
                    }) { Icon(Icons.Default.RestartAlt, contentDescription = "Reset", tint = LaMuted) }
                }
            }
        }

        YtCard {
            Text(ServeyCanonicalData.SITE_PLAN_INTRO_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(ServeyCanonicalData.SITE_PLAN_INTRO_TEXT, color = LaText, fontSize = 12.sp, lineHeight = 18.sp)
        }

        YtCard {
            Text(ServeyCanonicalData.SITE_PLAN_1_1_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            ServeyCanonicalData.SITE_PLAN_1_1.forEach { item ->
                Text("• $item", color = LaMuted, fontSize = 12.sp)
            }
        }

        YtCard {
            Text(ServeyCanonicalData.SITE_PLAN_1_2_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(ServeyCanonicalData.SITE_PLAN_1_2_INTRO, color = LaText, fontSize = 12.sp)
            ServeyCanonicalData.SITE_PLAN_1_2_ITEMS.forEach { item ->
                Text("• $item", color = LaMuted, fontSize = 12.sp)
            }
        }

        YtCard {
            Text(ServeyCanonicalData.SITE_PLAN_1_3_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(ServeyCanonicalData.SITE_PLAN_1_3_INTRO, color = LaText, fontSize = 12.sp)
            ServeyCanonicalData.SITE_PLAN_1_3_ITEMS.forEach { item ->
                Text("• $item", color = LaMuted, fontSize = 12.sp)
            }
        }

        YtCard(highlighted = true) {
            Text(ServeyCanonicalData.SITE_PLAN_1_4_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(ServeyCanonicalData.SITE_PLAN_1_4_INTRO, color = LaText, fontSize = 12.sp)
            LinearProgressIndicator(
                progress = { verifyDone.size / ServeyCanonicalData.SITE_PLAN_1_4_ITEMS.size.toFloat() },
                color = LaGold,
                modifier = Modifier.fillMaxWidth()
            )
            ServeyCanonicalData.SITE_PLAN_1_4_ITEMS.forEachIndexed { idx, label ->
                val stepNum = idx + 1
                val checked = verifyDone.contains(stepNum)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { toggleVerify(stepNum) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = checked, onCheckedChange = { toggleVerify(stepNum) })
                    Text(
                        label,
                        color = if (checked) LaMuted else LaText,
                        fontSize = 13.sp,
                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                    )
                }
            }
        }

        YtCard {
            Text(ServeyCanonicalData.SITE_PLAN_1_5_TITLE, color = LaCream, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            ServeyCanonicalData.SITE_PLAN_1_5_ITEMS.forEach { item ->
                Text("• $item", color = LaMuted, fontSize = 12.sp)
            }
        }

        ServeyNotesBox("site_plan")
    }
}
