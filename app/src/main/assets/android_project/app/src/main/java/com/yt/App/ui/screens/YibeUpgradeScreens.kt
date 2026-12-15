package com.yt.App.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.YtApplication
import com.yt.App.alarm.SavingsAlarmScheduler
import com.yt.App.data.*
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import com.yt.App.util.EthiopianCalendarUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

private val YBg: Color @Composable get() = YtTheme.colors.background
private val YCard: Color @Composable get() = YtTheme.colors.surface
private val YGold: Color @Composable get() = YtTheme.colors.primary
private val YCream: Color @Composable get() = YtTheme.colors.onSurface
private val YIvory: Color @Composable get() = YtTheme.colors.onSurface
private val YMuted: Color @Composable get() = YtTheme.colors.textMuted
private val YDivider: Color @Composable get() = YtTheme.colors.border
private val YSuccess: Color @Composable get() = YtTheme.colors.success
private val YOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary

@Composable
fun SavingsScreen(dao: YtDao) {
    val months by dao.observeSavingsMonths().collectAsState(initial = emptyList())
    val records by dao.observeSavingsRecords().collectAsState(initial = emptyList())
    val alarms by dao.observeSavingsAlarms().collectAsState(initial = emptyList())
    val confirmations by dao.observeSavingsConfirmations().collectAsState(initial = emptyList())
    val plans by dao.observeSavingsPlans().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var txAmount by remember { mutableStateOf("") }
    var txDesc by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf("deposit") }
    var txFilter by remember { mutableStateOf("ALL") }
    var promptAlarm by remember { mutableStateOf<SavingsAlarmEntity?>(null) }
    var promptPlan by remember { mutableStateOf<SavingsPlanEntity?>(null) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<SavingsPlanEntity?>(null) }
    var planTitle by remember { mutableStateOf("ወርሃዊ ቁጠባ እቅድ") }
    var planMonths by remember { mutableStateOf("12") }
    var planStartMonth by remember { mutableStateOf("1") }
    var planDay by remember { mutableStateOf("28") }
    var planAmount by remember { mutableStateOf("3000") }
    var planTime by remember { mutableStateOf("09:00") }

    var editingMonth by remember { mutableStateOf<SavingsMonthEntity?>(null) }
    var monthSavingsInput by remember { mutableStateOf("") }
    var monthIncomeInput by remember { mutableStateOf("") }
    var monthExpenseInput by remember { mutableStateOf("") }
    var deletingRecord by remember { mutableStateOf<SavingsRecordEntity?>(null) }

    val totalMonthlyGoal = months.sumOf { it.monthlySavings }
    val netTxSaved = records.sumOf { if (it.type == "deposit" || it.type == "income") it.amount else -it.amount }

    fun openPlanEditor(existing: SavingsPlanEntity?) {
        editingPlan = existing
        if (existing == null) {
            planTitle = "ወርሃዊ ቁጠባ እቅድ"
            planMonths = "12"
            planStartMonth = "1"
            planDay = "28"
            planAmount = "3000"
            planTime = "09:00"
        } else {
            planTitle = existing.title
            planMonths = existing.durationMonths.toString()
            planStartMonth = existing.startMonth.toString()
            planDay = existing.savingsDay.toString()
            planAmount = existing.monthlyAmount.toLong().toString()
            planTime = existing.notificationTimeHHMM
        }
        showPlanDialog = true
    }

    editingMonth?.let { m ->
        AlertDialog(
            onDismissRequest = { editingMonth = null },
            title = { Text("Edit ${m.monthNumber}. ${m.ethiopianLabel} (${m.gregorianLabel})", color = YCream) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = monthSavingsInput, onValueChange = { monthSavingsInput = it }, label = { Text("Monthly Target (ብር)") }, singleLine = true)
                    OutlinedTextField(value = monthIncomeInput, onValueChange = { monthIncomeInput = it }, label = { Text("Income (ብር)") }, singleLine = true)
                    OutlinedTextField(value = monthExpenseInput, onValueChange = { monthExpenseInput = it }, label = { Text("Expenses (ብር)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val sav = monthSavingsInput.toDoubleOrNull() ?: m.monthlySavings
                    val inc = monthIncomeInput.toDoubleOrNull() ?: m.income
                    val exp = monthExpenseInput.toDoubleOrNull() ?: m.expenses
                    scope.launch {
                        dao.upsertSavingsMonth(
                            m.copy(
                                monthlySavings = sav,
                                annualSavings = sav * 12.0,
                                income = inc,
                                expenses = exp
                            )
                        )
                    }
                    editingMonth = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMonth = null }) { Text("Cancel") } },
            containerColor = YCard
        )
    }

    deletingRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { deletingRecord = null },
            title = { Text("Delete Transaction?", color = YCream) },
            text = { Text("${rec.description} (${rec.amount.toLong()} ብር on ${rec.dateIso})", color = YMuted) },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.deleteSavingsRecord(rec) }
                    deletingRecord = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingRecord = null }) { Text("Cancel") } },
            containerColor = YCard
        )
    }

    promptAlarm?.let { al ->
        AlertDialog(
            onDismissRequest = { promptAlarm = null },
            title = { Text("በዚህ ቀን ቁጠባ አድርገሃል?", color = YCream) },
            text = { Text("${al.title} · ${al.amount.toLong()} ብር", color = YMuted) },
            confirmButton = {
                Button(onClick = {
                    val today = EthiopianCalendarUtil.todayIso()
                    val parts = today.split("-")
                    scope.launch {
                        dao.insertSavingsConfirmation(
                            SavingsConfirmationEntity(
                                scheduleId = al.id,
                                year = parts[0].toIntOrNull() ?: 2026,
                                month = parts[1].toIntOrNull() ?: 1,
                                confirmedDateIso = today,
                                didSave = true,
                                amount = al.amount
                            )
                        )
                        dao.insertSavingsRecord(
                            SavingsRecordEntity(
                                amount = al.amount,
                                type = "deposit",
                                dateIso = today,
                                description = "ቁጠባ Confirmed: ${al.title}",
                                notes = "Confirmed via alarm",
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    }
                    promptAlarm = null
                }) { Text("አዎ (Yes)") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val today = EthiopianCalendarUtil.todayIso()
                    val parts = today.split("-")
                    scope.launch {
                        dao.insertSavingsConfirmation(
                            SavingsConfirmationEntity(
                                scheduleId = al.id,
                                year = parts[0].toIntOrNull() ?: 2026,
                                month = parts[1].toIntOrNull() ?: 1,
                                confirmedDateIso = today,
                                didSave = false,
                                amount = 0.0
                            )
                        )
                    }
                    promptAlarm = null
                }) { Text("አልተፈጸመም (No)", color = YMuted) }
            }
        )
    }

    if (showPlanDialog) {
        AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            containerColor = YCard,
            title = { Text(if (editingPlan == null) "አዲስ ወርሃዊ ቁጠባ እቅድ" else "Edit Savings Plan", color = YCream) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = planTitle, onValueChange = { planTitle = it }, label = { Text("Plan Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Quick Duration", fontSize = 11.sp, color = YMuted)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "1 ወር", 2 to "2 ወር", 3 to "3 ወር", 12 to "12 ወር").forEach { (mVal, lbl) ->
                            FilterChip(selected = planMonths == mVal.toString(), onClick = { planMonths = mVal.toString() }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = planMonths, onValueChange = { planMonths = it }, label = { Text("Months") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = planStartMonth, onValueChange = { planStartMonth = it }, label = { Text("Start Mo (1-12)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = planDay, onValueChange = { planDay = it }, label = { Text("Day (1-31)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = planTime, onValueChange = { planTime = it }, label = { Text("Time (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = planAmount, onValueChange = { planAmount = it }, label = { Text("Monthly Amount (ብር)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        "Days 29–31 clamp automatically to the last day of short months & Feb. Tracking & notifications only (no real bank transfers).",
                        fontSize = 11.sp,
                        color = YMuted
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanTitle = planTitle.trim().ifBlank { "ወርሃዊ ቁጠባ እቅድ" }
                    val dur = (planMonths.toIntOrNull() ?: 12).coerceIn(1, 120)
                    val sMo = (planStartMonth.toIntOrNull() ?: 1).coerceIn(1, 12)
                    val sDay = (planDay.toIntOrNull() ?: 28).coerceIn(1, 31)
                    val amt = (planAmount.toDoubleOrNull() ?: 1000.0).coerceAtLeast(1.0)
                    val cur = editingPlan
                    val plan = SavingsPlanEntity(
                        id = cur?.id ?: 0L,
                        title = cleanTitle,
                        durationMonths = dur,
                        startYear = cur?.startYear ?: 2026,
                        startMonth = sMo,
                        savingsDay = sDay,
                        monthlyAmount = amt,
                        notificationTimeHHMM = planTime.trim().ifBlank { "09:00" },
                        paused = cur?.paused ?: false,
                        paidMonths = (cur?.paidMonths ?: 0).coerceAtMost(dur),
                        completedDatesJson = cur?.completedDatesJson ?: "[]",
                        historyJson = cur?.historyJson ?: "[]",
                        lastTriggeredMonthKey = cur?.lastTriggeredMonthKey.orEmpty(),
                        createdAt = cur?.createdAt ?: System.currentTimeMillis()
                    )
                    scope.launch {
                        val savedId = dao.upsertSavingsPlan(plan)
                        SavingsAlarmScheduler.schedulePlan(context, plan.copy(id = savedId))
                    }
                    showPlanDialog = false
                }) { Text("Save Plan") }
            },
            dismissButton = { TextButton(onClick = { showPlanDialog = false }) { Text("Cancel") } }
        )
    }

    promptPlan?.let { pl ->
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val monthKey = todayIso.take(7)
        AlertDialog(
            onDismissRequest = { promptPlan = null },
            containerColor = YCard,
            title = { Text("የወርሃዊ ቁጠባ ጊዜዎ ደርሷል!", color = YGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${pl.title} · ${pl.monthlyAmount.toLong()} ብር", color = YCream, fontWeight = FontWeight.Bold)
                    Text("Progress: ${pl.paidMonths}/${pl.durationMonths} months completed.", color = YMuted, fontSize = 12.sp)
                    Text(
                        "ማሳሰቢያ፡ ይህ የግል ቁጠባ መዝገብ ብቻ ነው (ከባንክ ጋር ራስ-ሰር ዝውውር አያደርግም)።",
                        color = YMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val nextPaid = (pl.paidMonths + 1).coerceAtMost(pl.durationMonths)
                        val dates = runCatching { JSONArray(pl.completedDatesJson) }.getOrElse { JSONArray() }.apply { put(todayIso) }
                        val hist = runCatching { JSONArray(pl.historyJson) }.getOrElse { JSONArray() }.apply {
                            put(JSONObject().apply {
                                put("dateIso", todayIso)
                                put("action", "SAVED")
                                put("amount", pl.monthlyAmount)
                            })
                        }
                        dao.upsertSavingsPlan(
                            pl.copy(
                                paidMonths = nextPaid,
                                completedDatesJson = dates.toString(),
                                historyJson = hist.toString(),
                                lastTriggeredMonthKey = monthKey
                            )
                        )
                        dao.insertSavingsRecord(
                            SavingsRecordEntity(
                                amount = pl.monthlyAmount,
                                type = "deposit",
                                dateIso = todayIso,
                                description = "ቁጠባ Plan Confirmed: ${pl.title}",
                                notes = "Personal tracking entry only (no real bank transfer)",
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    }
                    promptPlan = null
                }) { Text("YES / አረጋግጥ") }
            },
            dismissButton = {
                TextButton(onClick = { promptPlan = null }) { Text("LATER / በኋላ", color = YMuted) }
            }
        )
    }

    val filteredRecords = records.filter { txFilter == "ALL" || it.type.equals(txFilter, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(YBg).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ቁጠባ (Savings & Budget Manager)", fontWeight = FontWeight.Bold, color = YCream, fontSize = 18.sp)
                IconButton(onClick = {
                    val sb = StringBuilder("ቁጠባ Financial Summary\n")
                    sb.append("12-Month Target: ${totalMonthlyGoal.toLong()} ብር\n")
                    sb.append("Net Recorded: ${netTxSaved.toLong()} ብር\n\nTransactions:\n")
                    records.take(30).forEach { r ->
                        sb.append("- ${r.dateIso} [${r.type}] ${r.description}: ${r.amount.toLong()} ብር\n")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "ቁጠባ Financial Report")
                        putExtra(Intent.EXTRA_TEXT, sb.toString())
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Savings Report"))
                }) { Icon(Icons.Default.Share, contentDescription = "Export Report", tint = YGold) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = YCard),
                    border = BorderStroke(1.dp, YGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(YtTheme.colors.cornerRadiusDp.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("12-Month Target", color = YMuted, fontSize = 11.sp)
                        Text("${totalMonthlyGoal.toLong()} ብር", color = YGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = YCard),
                    border = BorderStroke(1.dp, YDivider),
                    shape = RoundedCornerShape(YtTheme.colors.cornerRadiusDp.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Net Recorded", color = YMuted, fontSize = 11.sp)
                        Text("${netTxSaved.toLong()} ብር", color = YSuccess, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = YCard), border = BorderStroke(1.dp, YDivider)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Monthly Progress Chart (Tap any month below to edit)", color = YCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    val barCol = YGold
                    Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                        val maxVal = max(100.0, months.maxOfOrNull { it.monthlySavings } ?: 100.0)
                        val count = max(1, months.size)
                        val barW = size.width / (count * 1.4f)
                        months.forEachIndexed { idx, row ->
                            val ratio = (row.monthlySavings / maxVal).toFloat().coerceIn(0f, 1f)
                            val bh = ratio * (size.height - 12f)
                            val left = idx * (size.width / count) + barW * 0.2f
                            drawRect(barCol, topLeft = Offset(left, size.height - bh), size = Size(barW, bh))
                        }
                    }
                }
            }
        }
        item {
            val monthsConfig by rememberSectionDisplayConfig(
                sectionKey = "yibe_savings_months",
                defaultSortField = GlobalSortField.DATE,
                defaultSortDirection = GlobalSortDirection.ASCENDING
            )
            val monthItems = remember(months) {
                months.map { m ->
                    GlobalDisplayItem(
                        data = m,
                        id = "savm_${m.monthNumber}",
                        title = "${m.monthNumber}. ${m.ethiopianLabel} (${m.gregorianLabel})",
                        subtitle = "Monthly: ${m.monthlySavings.toLong()} ብር · Annual Proj: ${m.annualSavings.toLong()} ብር",
                        typeLabel = "Savings Month",
                        sizeLabel = "${m.monthlySavings.toLong()} ብር",
                        sizeSortValue = m.monthlySavings,
                        dateLabel = "Month ${m.monthNumber}",
                        dateSortEpochMs = m.monthNumber.toLong()
                    )
                }
            }
            val monthResult = remember(monthItems, monthsConfig) {
                applyDisplayFilterAndSort(monthItems, monthsConfig)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlobalSectionToolbar(
                    sectionKey = "yibe_savings_months",
                    sectionTitle = "ቁጠባ · 12-Month Plan",
                    config = monthsConfig,
                    visibleCount = monthResult.visibleItems.size,
                    hiddenCount = monthResult.hiddenCount,
                    allowMultiSelect = false
                )
                GlobalCollectionContainer(
                    result = monthResult,
                    config = monthsConfig,
                    scrollable = false,
                    emptyTitle = "No Months Visible",
                    onItemClick = { d ->
                        val m = d.data
                        editingMonth = m
                        monthSavingsInput = m.monthlySavings.toLong().toString()
                        monthIncomeInput = m.income.toLong().toString()
                        monthExpenseInput = m.expenses.toLong().toString()
                    },
                    onEdit = { d ->
                        val m = d.data
                        editingMonth = m
                        monthSavingsInput = m.monthlySavings.toLong().toString()
                        monthIncomeInput = m.income.toLong().toString()
                        monthExpenseInput = m.expenses.toLong().toString()
                    },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_savings_months", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_savings_months", true) }
                )
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = YCard), border = BorderStroke(1.dp, YDivider)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Log Transaction & Schedule Monthly Alarm", color = YCream, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = txAmount, onValueChange = { txAmount = it }, label = { Text("Amount") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = txDesc, onValueChange = { txDesc = it }, label = { Text("Description") }, modifier = Modifier.weight(2f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("deposit", "income", "expense", "withdrawal").forEach { tp ->
                            FilterChip(selected = txType == tp, onClick = { txType = tp }, label = { Text(tp.replaceFirstChar { it.uppercase() }, fontSize = 11.sp) })
                        }
                        Button(onClick = {
                            val amt = txAmount.toDoubleOrNull() ?: return@Button
                            scope.launch {
                                dao.insertSavingsRecord(
                                    SavingsRecordEntity(
                                        amount = amt,
                                        type = txType,
                                        dateIso = EthiopianCalendarUtil.todayIso(),
                                        description = txDesc.ifBlank { txType },
                                        notes = "",
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            txAmount = ""; txDesc = ""
                        }) { Text("Add TX") }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val entity = SavingsAlarmEntity(title = "ወርሃዊ ቁጠባ Reminder", dayOfMonth = 28, hour = 20, minute = 0, amount = 3000.0, enabled = true)
                                val id = dao.upsertSavingsAlarm(entity)
                                SavingsAlarmScheduler.schedule(context, entity.copy(id = id))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YGold, contentColor = YOnPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Monthly Savings Alarm (Day 28 · 20:00)", fontWeight = FontWeight.Bold) }
                    alarms.forEach { al ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${al.title} (Day ${al.dayOfMonth})", color = YIvory, fontSize = 12.sp)
                            TextButton(onClick = { promptAlarm = al }) { Text("Confirm Now", color = YGold) }
                        }
                    }
                    if (confirmations.isNotEmpty()) {
                        Text("Recent Confirmations: ${confirmations.size}", color = YMuted, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            val totalPlanGoal = plans.sumOf { it.durationMonths * it.monthlyAmount }
            val totalPlanSaved = plans.sumOf { it.paidMonths * it.monthlyAmount }
            val overallRatio = if (totalPlanGoal > 0.0) (totalPlanSaved / totalPlanGoal).toFloat().coerceIn(0f, 1f) else 0f
            Card(colors = CardDefaults.cardColors(containerColor = YCard), border = BorderStroke(1.dp, YGold.copy(alpha = 0.5f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto Monthly Savings Plans (1–12+ ወር)", color = YGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Personal reminder & tracking plans only — no automatic bank transfers.", color = YMuted, fontSize = 11.sp)
                        }
                        Button(onClick = { openPlanEditor(null) }) { Text("+ Plan") }
                    }
                    if (plans.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Saved: ${totalPlanSaved.toLong()} ብር", color = YSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Goal: ${totalPlanGoal.toLong()} ብር", color = YCream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(progress = { overallRatio }, modifier = Modifier.fillMaxWidth())
                    }
                    plans.forEach { pl ->
                        val ratio = (pl.paidMonths.toFloat() / pl.durationMonths.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val remainingAmt = ((pl.durationMonths - pl.paidMonths).coerceAtLeast(0) * pl.monthlyAmount).toLong()
                        Card(colors = CardDefaults.cardColors(containerColor = YBg), border = BorderStroke(1.dp, YDivider)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pl.title, color = YCream, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            "${pl.monthlyAmount.toLong()} ብር/mo · Day ${pl.savingsDay} @ ${pl.notificationTimeHHMM} · ${pl.paidMonths}/${pl.durationMonths} mo · Rem: $remainingAmt ብር",
                                            color = YMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(if (pl.paused) "PAUSED" else "ACTIVE", color = if (pl.paused) YMuted else YSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { promptPlan = pl }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                        Text("Test Due", fontSize = 11.sp)
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            val upd = pl.copy(paused = !pl.paused)
                                            dao.upsertSavingsPlan(upd)
                                            if (upd.paused) SavingsAlarmScheduler.cancelPlan(context, upd.id) else SavingsAlarmScheduler.schedulePlan(context, upd)
                                        }
                                    }) { Text(if (pl.paused) "Resume" else "Pause", fontSize = 11.sp) }
                                    TextButton(onClick = { openPlanEditor(pl) }) { Text("Edit", fontSize = 11.sp) }
                                    TextButton(onClick = {
                                        scope.launch {
                                            SavingsAlarmScheduler.cancelPlan(context, pl.id)
                                            dao.deleteSavingsPlan(pl)
                                        }
                                    }) { Text("Delete", color = YtTheme.colors.error, fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            val txConfig by rememberSectionDisplayConfig(sectionKey = "yibe_savings_records")
            var multiSelectTx by remember { mutableStateOf(false) }
            var selectedTxIds by remember { mutableStateOf(emptySet<String>()) }
            var confirmBulkDelTx by remember { mutableStateOf(false) }

            val txItems = remember(filteredRecords) {
                filteredRecords.map { rec ->
                    val isPositive = rec.type == "deposit" || rec.type == "income"
                    GlobalDisplayItem(
                        data = rec,
                        id = "tx_${rec.id}",
                        title = rec.description.ifBlank { rec.type },
                        subtitle = "${rec.dateIso} · ${rec.type}",
                        typeLabel = rec.type.replaceFirstChar { it.uppercase() },
                        sizeLabel = "${if (isPositive) "+" else "-"}${rec.amount.toLong()} ብር",
                        sizeSortValue = rec.amount,
                        dateLabel = rec.dateIso,
                        dateSortEpochMs = rec.createdAt
                    )
                }
            }
            val txResult = remember(txItems, txConfig) {
                applyDisplayFilterAndSort(txItems, txConfig)
            }

            if (confirmBulkDelTx) {
                val targets = txResult.visibleItems.filter { selectedTxIds.contains(it.id) }.map { it.data }
                AlertDialog(
                    onDismissRequest = { confirmBulkDelTx = false },
                    title = { Text("Delete ${targets.size} Transaction(s)?", color = YCream) },
                    text = { Text("Remove selected savings transactions?", color = YMuted) },
                    confirmButton = {
                        Button(onClick = {
                            scope.launch { targets.forEach { dao.deleteSavingsRecord(it) } }
                            selectedTxIds = emptySet()
                            multiSelectTx = false
                            confirmBulkDelTx = false
                        }) { Text("Delete All") }
                    },
                    dismissButton = { TextButton(onClick = { confirmBulkDelTx = false }) { Text("Cancel") } },
                    containerColor = YCard
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Transaction History (${filteredRecords.size})", color = YCream, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("ALL", "deposit", "income", "expense", "withdrawal").forEach { f ->
                        FilterChip(selected = txFilter == f, onClick = { txFilter = f }, label = { Text(f, fontSize = 11.sp) })
                    }
                }
                GlobalSectionToolbar(
                    sectionKey = "yibe_savings_records",
                    sectionTitle = "ቁጠባ · Transactions",
                    config = txConfig,
                    visibleCount = txResult.visibleItems.size,
                    hiddenCount = txResult.hiddenCount,
                    multiSelectActive = multiSelectTx,
                    selectedCount = selectedTxIds.size,
                    onToggleMultiSelect = {
                        multiSelectTx = !multiSelectTx
                        if (!multiSelectTx) selectedTxIds = emptySet()
                    },
                    onSelectAll = { selectedTxIds = txResult.visibleItems.map { it.id }.toSet() },
                    onClearSelection = { selectedTxIds = emptySet() },
                    onBulkHideOrUnhide = { hide ->
                        GlobalDisplayStore.setItemsHidden(context, "yibe_savings_records", selectedTxIds, hide)
                        selectedTxIds = emptySet()
                    },
                    onBulkDelete = { if (selectedTxIds.isNotEmpty()) confirmBulkDelTx = true }
                )
                GlobalCollectionContainer(
                    result = txResult,
                    config = txConfig,
                    scrollable = false,
                    emptyTitle = "No Transactions Recorded",
                    emptySubtitle = "Log a deposit, income, or expense above.",
                    multiSelectActive = multiSelectTx,
                    selectedIds = selectedTxIds,
                    onToggleSelect = { d ->
                        selectedTxIds = if (selectedTxIds.contains(d.id)) selectedTxIds - d.id else selectedTxIds + d.id
                    },
                    onDelete = { deletingRecord = it.data },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_savings_records", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_savings_records", true) }
                )
            }
        }
    }
}

@Composable
fun AstrologyScreen(dao: YtDao) {
    ZodiacSystemRootScreen(dao = dao)
}

@Composable
fun RecipesCookingScreen(app: YtApplication, dao: YtDao) {
    RecipesCookingFullScreen(app = app, dao = dao)
}

@Composable
fun MonthlyTrackerScreen(dao: YtDao) {
    val dayRecords by dao.observeMonthlyDayRecords().collectAsState(initial = emptyList())
    val goals by dao.observeMonthlyGoals().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedDateIso by remember { mutableStateOf(EthiopianCalendarUtil.todayIso()) }
    var noteInput by remember { mutableStateOf("") }
    var moodInput by remember { mutableStateOf("Good") }
    var goalInput by remember { mutableStateOf("") }
    var deletingGoal by remember { mutableStateOf<MonthlyGoalEntity?>(null) }

    val existing = dayRecords.firstOrNull { it.dateIso == selectedDateIso }
    LaunchedEffect(selectedDateIso, existing) {
        noteInput = existing?.notes ?: ""
        moodInput = existing?.mood ?: "Good"
    }

    deletingGoal?.let { g ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete Monthly Goal?", color = YCream) },
            text = { Text("Remove \"${g.title}\"?", color = YMuted) },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.deleteMonthlyGoal(g) }
                    deletingGoal = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingGoal = null }) { Text("Cancel") } },
            containerColor = YCard
        )
    }

    val completedGoals = goals.count { it.currentValue >= it.targetValue }

    LazyColumn(Modifier.fillMaxSize().background(YBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            val eth = EthiopianCalendarUtil.isoToEthiopian(selectedDateIso)
            Text("ወርሃዊ መከታተያ (Monthly Activity & Goal Tracker)", fontWeight = FontWeight.Bold, color = YCream, fontSize = 18.sp)
            Text("Selected: $selectedDateIso · Eth: ${eth.formattedNumeric} (${eth.monthNameAmharic})", color = YGold, fontSize = 12.sp)
            Card(colors = CardDefaults.cardColors(containerColor = YCard), border = BorderStroke(1.dp, YGold.copy(alpha = 0.45f)), modifier = Modifier.padding(top = 6.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Logged Days: ${dayRecords.size}", color = YIvory, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Goals Done: $completedGoals / ${goals.size}", color = YSuccess, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = YCard), border = BorderStroke(1.dp, YDivider)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = selectedDateIso, onValueChange = { selectedDateIso = it }, label = { Text("Date YYYY-MM-DD") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Great", "Good", "Focused", "Rest").forEach { m ->
                            FilterChip(selected = moodInput == m, onClick = { moodInput = m }, label = { Text(m, fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(value = noteInput, onValueChange = { noteInput = it }, label = { Text("Daily Log / Goals") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            scope.launch {
                                dao.upsertMonthlyDayRecord(
                                    MonthlyDayRecordEntity(selectedDateIso, "[]", noteInput, noteInput, moodInput, 0.0)
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YGold, contentColor = YOnPrimary)
                    ) { Text("Save Day Activity", fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = goalInput, onValueChange = { goalInput = it }, label = { Text("New Monthly Goal") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (goalInput.isNotBlank()) {
                        scope.launch {
                            dao.upsertMonthlyGoal(MonthlyGoalEntity(title = goalInput.trim(), category = "Personal", targetValue = 100.0, currentValue = 0.0, monthKey = selectedDateIso.take(7)))
                            goalInput = ""
                        }
                    }
                }) { Text("Add") }
            }
        }
        item {
            val goalConfig by rememberSectionDisplayConfig(sectionKey = "yibe_monthly_goals")
            var multiSelectGoals by remember { mutableStateOf(false) }
            var selectedGoalIds by remember { mutableStateOf(emptySet<String>()) }
            var confirmBulkDelGoals by remember { mutableStateOf(false) }

            val goalItems = remember(goals) {
                goals.map { g ->
                    val pct = ((g.currentValue / g.targetValue.coerceAtLeast(1.0)) * 100.0).toInt().coerceIn(0, 100)
                    GlobalDisplayItem(
                        data = g,
                        id = "goal_${g.id}",
                        title = g.title,
                        subtitle = "${g.currentValue.toInt()} / ${g.targetValue.toInt()} ($pct%) · ${g.monthKey}",
                        typeLabel = g.category,
                        sizeLabel = "$pct%",
                        sizeSortValue = g.currentValue,
                        dateLabel = g.monthKey,
                        dateSortEpochMs = g.id,
                        isChecked = g.currentValue >= g.targetValue
                    )
                }
            }
            val goalResult = remember(goalItems, goalConfig) {
                applyDisplayFilterAndSort(goalItems, goalConfig)
            }

            if (confirmBulkDelGoals) {
                val targets = goalResult.visibleItems.filter { selectedGoalIds.contains(it.id) }.map { it.data }
                AlertDialog(
                    onDismissRequest = { confirmBulkDelGoals = false },
                    title = { Text("Delete ${targets.size} Goal(s)?", color = YCream) },
                    text = { Text("Remove selected monthly goals?", color = YMuted) },
                    confirmButton = {
                        Button(onClick = {
                            scope.launch { targets.forEach { dao.deleteMonthlyGoal(it) } }
                            selectedGoalIds = emptySet()
                            multiSelectGoals = false
                            confirmBulkDelGoals = false
                        }) { Text("Delete All") }
                    },
                    dismissButton = { TextButton(onClick = { confirmBulkDelGoals = false }) { Text("Cancel") } },
                    containerColor = YCard
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlobalSectionToolbar(
                    sectionKey = "yibe_monthly_goals",
                    sectionTitle = "ወርሃዊ መከታተያ · Goals",
                    config = goalConfig,
                    visibleCount = goalResult.visibleItems.size,
                    hiddenCount = goalResult.hiddenCount,
                    multiSelectActive = multiSelectGoals,
                    selectedCount = selectedGoalIds.size,
                    onToggleMultiSelect = {
                        multiSelectGoals = !multiSelectGoals
                        if (!multiSelectGoals) selectedGoalIds = emptySet()
                    },
                    onSelectAll = { selectedGoalIds = goalResult.visibleItems.map { it.id }.toSet() },
                    onClearSelection = { selectedGoalIds = emptySet() },
                    onBulkHideOrUnhide = { hide ->
                        GlobalDisplayStore.setItemsHidden(context, "yibe_monthly_goals", selectedGoalIds, hide)
                        selectedGoalIds = emptySet()
                    },
                    onBulkDelete = { if (selectedGoalIds.isNotEmpty()) confirmBulkDelGoals = true }
                )
                GlobalCollectionContainer(
                    result = goalResult,
                    config = goalConfig,
                    scrollable = false,
                    emptyTitle = "No Monthly Goals",
                    emptySubtitle = "Add a goal above to track progress.",
                    multiSelectActive = multiSelectGoals,
                    selectedIds = selectedGoalIds,
                    onToggleSelect = { d ->
                        selectedGoalIds = if (selectedGoalIds.contains(d.id)) selectedGoalIds - d.id else selectedGoalIds + d.id
                    },
                    onDelete = { deletingGoal = it.data },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_monthly_goals", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_monthly_goals", true) },
                    customRowActions = { d ->
                        val g = d.data
                        TextButton(onClick = {
                            scope.launch {
                                dao.upsertMonthlyGoal(g.copy(currentValue = (g.currentValue + 10.0).coerceAtMost(g.targetValue)))
                            }
                        }) { Text("+10%", color = YGold) }
                    }
                )
            }
        }
        if (dayRecords.isNotEmpty()) {
            item { Text("Recent Daily Logs (${dayRecords.size})", color = YGold, fontWeight = FontWeight.Bold) }
            items(dayRecords.take(7), key = { it.dateIso }) { dr ->
                Row(
                    Modifier.fillMaxWidth().clickable { selectedDateIso = dr.dateIso }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${dr.dateIso} (${dr.mood})", color = YCream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(dr.notes.take(40), color = YMuted, fontSize = 12.sp)
                }
                HorizontalDivider(color = YDivider)
            }
        }
    }
}
