package com.yt.App.yt.survey.gimt.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.data.YtDao
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.calculation.EstimationMode
import com.yt.App.yt.survey.gimt.data.EstimationRecord
import com.yt.App.yt.survey.gimt.data.EstimationRepository
import com.yt.App.yt.survey.gimt.pdf.EstimationPdfGenerator
import com.yt.App.yt.survey.gimt.pdf.PdfExport
import com.yt.App.yt.survey.gimt.pdf.PdfPrint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal

private fun hasMeaningfulInput(rec: EstimationRecord): Boolean =
    rec.ownerName.isNotBlank() ||
        rec.address.isNotBlank() ||
        rec.houseType.isNotBlank() ||
        rec.landAreaSqM.isNotBlank() ||
        rec.builtAreaSqM.isNotBlank() ||
        rec.valuatorName.isNotBlank() ||
        (rec.mode == EstimationMode.MANUAL && rec.manualTotalInput.isNotBlank()) ||
        rec.sectionA.any { it.originalAmount.isNotBlank() } ||
        rec.sectionB.any { it.originalAmount.isNotBlank() }

@Composable
fun EstimationScreen(dao: YtDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(dao) { EstimationRepository(dao) }
    val savedRecords by repo.observeAll().collectAsState(initial = emptyList())

    var record by remember { mutableStateOf(EstimationRecord.createBlank()) }
    var initializedFromDb by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showExtraMeta by remember { mutableStateOf(false) }
    var grandTotalFocused by remember { mutableStateOf(false) }
    var busyPdf by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var lastAutoSavedPayload by remember { mutableStateOf("") }

    LaunchedEffect(savedRecords) {
        if (!initializedFromDb && savedRecords.isNotEmpty()) {
            val loaded = savedRecords.first()
            record = loaded
            lastAutoSavedPayload = "${loaded.ownerName}|${loaded.houseType}|${loaded.landAreaSqM}|${loaded.builtAreaSqM}|${loaded.toPayloadJson()}"
            initializedFromDb = true
        }
    }

    // Automatic debounced save into Room YtDao whenever user enters values
    LaunchedEffect(record) {
        if (!hasMeaningfulInput(record)) return@LaunchedEffect
        val digest = "${record.ownerName}|${record.houseType}|${record.landAreaSqM}|${record.builtAreaSqM}|${record.address}|${record.valuatorName}|${record.documentNumber}|${record.estimateDate}|${record.toPayloadJson()}"
        if (digest == lastAutoSavedPayload) return@LaunchedEffect
        delay(700)
        val savedId = repo.save(record)
        lastAutoSavedPayload = digest
        if (record.id == 0L && savedId > 0L) {
            record = record.copy(id = savedId)
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2800)
            statusMessage = null
        }
    }

    val computed = remember(record) {
        EstimationCalculator.computeEstimation(
            sectionA = record.sectionA,
            sectionB = record.sectionB,
            mode = record.mode,
            manualTotalInput = record.manualTotalInput,
            percentageText = record.percentageText
        )
    }

    val exportSafLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            busyPdf = true
            scope.launch {
                val ok = PdfExport.exportToUri(context, uri, record, computed)
                statusMessage = if (ok) {
                    "A4 PDF ተቀምጧል: ${EstimationPdfGenerator.suggestedExportFileName(record)}"
                } else {
                    "PDF Export failed"
                }
                busyPdf = false
            }
        }
    }

    fun switchMode(targetMode: EstimationMode) {
        if (targetMode == record.mode) return
        record = if (targetMode == EstimationMode.MANUAL) {
            val autoCalc = EstimationCalculator.computeEstimation(
                sectionA = record.sectionA,
                sectionB = record.sectionB,
                mode = EstimationMode.AUTO,
                manualTotalInput = record.manualTotalInput,
                percentageText = record.percentageText
            )
            val defaultManual = record.manualTotalInput.ifBlank {
                if (autoCalc.totalSum > BigDecimal.ZERO) autoCalc.totalSum.toPlainString() else ""
            }
            record.copy(
                mode = EstimationMode.MANUAL,
                manualTotalInput = defaultManual,
                updatedAt = System.currentTimeMillis()
            )
        } else {
            record.copy(
                mode = EstimationMode.AUTO,
                sectionA = record.sectionA.map { it.copy(displayAmount = it.originalAmount) },
                sectionB = record.sectionB.map { it.copy(displayAmount = it.originalAmount) },
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    fun onManualTotalChange(sanitized: String) {
        record = record.copy(
            mode = EstimationMode.MANUAL,
            manualTotalInput = sanitized,
            updatedAt = System.currentTimeMillis()
        )
    }

    val grandTotalDisplay = when {
        grandTotalFocused -> if (record.mode == EstimationMode.MANUAL) {
            record.manualTotalInput
        } else if (computed.totalSum > BigDecimal.ZERO) {
            computed.totalSum.toPlainString()
        } else {
            ""
        }
        computed.totalSum > BigDecimal.ZERO -> computed.totalSumFormatted
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .speckledDarkBackground()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Action Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    record = EstimationRecord.createBlank()
                    statusMessage = "አዲስ ባዶ ቅፅ ተከፍቷል"
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(14.dp), tint = GimtPalette.OrangeGlow)
                Spacer(Modifier.width(3.dp))
                Text("አዲስ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }

            Button(
                onClick = {
                    scope.launch {
                        val savedId = repo.save(record)
                        record = record.copy(id = savedId, updatedAt = System.currentTimeMillis())
                        statusMessage = "ተቀምጧል (Saved)"
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GimtPalette.OrangeGlow,
                    contentColor = Color.Black
                ),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Save", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            }

            OutlinedButton(
                onClick = { showHistory = !showHistory },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (showHistory) GimtPalette.OrangeGlow else Color.White.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp), tint = GimtPalette.OrangeGlow)
                Spacer(Modifier.width(3.dp))
                Text("${savedRecords.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }

            OutlinedButton(
                onClick = { showExtraMeta = !showExtraMeta },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (showExtraMeta) GimtPalette.OrangeGlow else Color.White.copy(alpha = 0.35f))
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp), tint = GimtPalette.OrangeGlow)
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EstimationMode.values().forEach { m ->
                    val selected = record.mode == m
                    Text(
                        text = m.name,
                        color = if (selected) Color.Black else GimtPalette.TextMuted,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .background(
                                if (selected) GimtPalette.OrangeGlow else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { switchMode(m) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = statusMessage != null) {
            statusMessage?.let { msg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF064E3B), RoundedCornerShape(10.dp))
                        .border(1.dp, GimtPalette.CalcLightGreen, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GimtPalette.CalcLightGreen, modifier = Modifier.size(15.dp))
                    Text(msg, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        AnimatedVisibility(visible = showHistory) {
            EstimationHistory(
                records = savedRecords,
                activeId = record.id,
                onOpen = { picked ->
                    record = picked
                    showHistory = false
                    statusMessage = "የተመረጠው ግምት ተከፍቷል"
                },
                onDuplicate = { src ->
                    scope.launch {
                        val copy = src.copy(
                            id = 0L,
                            ownerName = if (src.ownerName.isBlank()) "ቅጂ" else "${src.ownerName} (ቅጂ)",
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                        val newId = repo.save(copy)
                        record = copy.copy(id = newId)
                        statusMessage = "መዝገቡ ተገልብጧል"
                    }
                },
                onDelete = { del ->
                    scope.launch {
                        repo.delete(del)
                        if (record.id == del.id) {
                            record = EstimationRecord.createBlank()
                        }
                        statusMessage = "መዝገቡ ተሰርዟል"
                    }
                }
            )
        }

        // UNIFIED SINGLE SHEET MATCHING REFERENCE SCREENSHOT
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            color = GimtPalette.SheetDark,
            border = BorderStroke(1.5.dp, GimtPalette.OrangeGlow.copy(alpha = 0.72f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Metallic Top Banner: ግምት
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    GimtPalette.MetallicTop,
                                    GimtPalette.MetallicMid,
                                    GimtPalette.MetallicBot
                                )
                            )
                        )
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ግምት",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EstimationForm(
                        record = record,
                        showExtra = showExtraMeta,
                        onChange = { record = it }
                    )

                    WorkCategoryA(
                        items = record.sectionA,
                        displayAmounts = computed.displayAmountsA,
                        subtotalFormatted = computed.sectionATotalFormatted,
                        mode = record.mode,
                        onTitleChange = { idx, title ->
                            record = record.copy(
                                sectionA = record.sectionA.mapIndexed { i, it -> if (i == idx) it.copy(title = title) else it }
                            )
                        },
                        onAmountChange = { idx, amount ->
                            record = record.copy(
                                mode = EstimationMode.AUTO,
                                sectionA = record.sectionA.mapIndexed { i, it ->
                                    if (i == idx) it.copy(originalAmount = amount, displayAmount = amount) else it
                                }
                            )
                        }
                    )

                    WorkCategoryB(
                        items = record.sectionB,
                        displayAmounts = computed.displayAmountsB,
                        subtotalFormatted = computed.sectionBTotalFormatted,
                        mode = record.mode,
                        onTitleChange = { idx, title ->
                            record = record.copy(
                                sectionB = record.sectionB.mapIndexed { i, it -> if (i == idx) it.copy(title = title) else it }
                            )
                        },
                        onAmountChange = { idx, amount ->
                            record = record.copy(
                                mode = EstimationMode.AUTO,
                                sectionB = record.sectionB.mapIndexed { i, it ->
                                    if (i == idx) it.copy(originalAmount = amount, displayAmount = amount) else it
                                }
                            )
                        }
                    )

                    // Directly Editable Grand Total Row: ጠቅላላ ድምር (ሀ/ለ)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .gimtOrangeUnderline(0.88f)
                                .padding(bottom = 2.dp)
                        ) {
                            Text(
                                text = "ጠቅላላ ድምር (ሀ/ለ)",
                                style = gimtOrangeGlowStyle(fontSize = 12.sp)
                            )
                        }
                        GimtStackedWhiteBoxInput(
                            value = grandTotalDisplay,
                            onValueChange = {
                                onManualTotalChange(EstimationCalculator.sanitizeNumericInput(it, 2))
                            },
                            onFocusChange = { grandTotalFocused = it },
                            textColor = Color(0xFFFDBA74),
                            modifier = Modifier.width(128.dp)
                        )
                    }

                    // Bottom Sheet Formula Line
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Total sum x land value",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic
                        )
                        Text(
                            text = "${computed.percentageFormatted}%",
                            color = GimtPalette.OrangeGlow,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(40.dp)
                        )
                        Text(
                            text = "=",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${computed.finalResultFormatted} ብር",
                            color = GimtPalette.CalcLightGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Bottom White Pill + Choose Land Value + Green Card + Blue Capsule
        CalculationPanel(
            computed = computed,
            mode = record.mode,
            manualTotalInput = record.manualTotalInput,
            percentageText = record.percentageText,
            onManualTotalInputChange = { onManualTotalChange(it) },
            onSelectPercentage = { pct -> record = record.copy(percentageText = pct.toString()) },
            onPercentageInputChange = { valStr -> record = record.copy(percentageText = valStr) },
            onPrintPdf = { PdfPrint.printEstimation(context, record, computed) },
            onExportPdf = {
                exportSafLauncher.launch(EstimationPdfGenerator.suggestedExportFileName(record))
            },
            onSaveToPdfForms = {
                busyPdf = true
                scope.launch {
                    PdfExport.saveIntoPdfFormsLibrary(context, dao, record, computed)
                    statusMessage = "A4 PDF ወደ ቅፅ (Yt/Survey/pdf) ተልኳል"
                    busyPdf = false
                }
            },
            busyPdf = busyPdf
        )
    }
}
