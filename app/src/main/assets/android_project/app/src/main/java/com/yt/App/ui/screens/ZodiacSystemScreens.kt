package com.yt.App.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.alarm.ZodiacAlarmScheduler
import com.yt.App.data.YtDao
import com.yt.App.data.ZodiacExtendedStateEntity
import com.yt.App.data.ZodiacProfileEntity
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.zodiac.ZodiacKnowledgeAndEngine
import com.yt.App.zodiac.ZodiacSubView
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val CosmicNavy = Color(0xFF0A1128)
private val CosmicCard = Color(0xFF0F172A)
private val CosmicCardAlt = Color(0xFF1E293B)
private val CosmicPurple = Color(0xFF3B1E6D)
private val CosmicAqua = Color(0xFF2DD4BF)
private val CosmicEmerald = Color(0xFF10B981)
private val CosmicLavender = Color(0xFFA78BFA)
private val CosmicGold = Color(0xFFFCD34D)
private val CosmicBorder = Color(0xFF334155)
private val CosmicText = Color(0xFFF8FAFC)
private val CosmicMuted = Color(0xFFCBD5E1)

@Composable
fun ZodiacSystemRootScreen(dao: YtDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extState by dao.observeZodiacExtendedState().collectAsState(initial = null)
    val legacyProfile by dao.observeZodiacProfile().collectAsState(initial = null)

    val state = remember(extState, legacyProfile) {
        extState ?: ZodiacExtendedStateEntity(
            fullName = legacyProfile?.fullName ?: "",
            birthDateIso = legacyProfile?.birthDateIso ?: "1997-03-05",
            manualSignId = legacyProfile?.selectedSignId ?: ""
        )
    }

    var subView by remember { mutableStateOf(ZodiacSubView.HOME) }
    var compatPartnerId by remember { mutableStateOf("cancer") }

    val isAm = state.language != "EN"
    val activeSignId = remember(state.birthDateIso, state.manualSignId) {
        ZodiacKnowledgeAndEngine.resolveActiveSignId(state.manualSignId, state.birthDateIso)
    }
    val dossier = remember(activeSignId) { ZodiacKnowledgeAndEngine.getDossier(activeSignId) }
    val cuspInfo = remember(state.birthDateIso, state.birthTimeHHMM, state.birthCity) {
        ZodiacKnowledgeAndEngine.checkCuspAmbiguity(state.birthDateIso, state.birthTimeHHMM, state.birthCity)
    }
    val daily = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateDailyHoroscope15(activeSignId) }
    val weekly = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateWeeklyGuide(activeSignId) }
    val monthly = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateMonthlyGuide(activeSignId) }
    val luckyNums = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateLuckyNumbersReport(activeSignId) }
    val luckyDays = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateLuckyDaysReport(activeSignId) }
    val luckyHours = remember(activeSignId) { ZodiacKnowledgeAndEngine.generateLuckyHoursReport(activeSignId) }
    val compat = remember(activeSignId, compatPartnerId) {
        ZodiacKnowledgeAndEngine.computeCompatibility(activeSignId, compatPartnerId)
    }
    val currentEtSlotIdx = ZodiacKnowledgeAndEngine.currentEthiopianSlotIndex()

    val doneTaskIds = remember(state.doneTaskIdsJson) {
        runCatching {
            val arr = JSONArray(state.doneTaskIdsJson)
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        }.getOrElse { emptySet() }
    }

    val notifHistory = remember(state.notifHistoryJson) {
        runCatching {
            val arr = JSONArray(state.notifHistoryJson)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                Triple(o.optString("id"), o.optString("dateIso"), o.optString("status"))
            }
        }.getOrElse { emptyList() }
    }

    fun persistState(next: ZodiacExtendedStateEntity) {
        scope.launch {
            dao.upsertZodiacExtendedState(next)
            dao.upsertZodiacProfile(
                ZodiacProfileEntity(
                    id = 1,
                    fullName = next.fullName,
                    birthDateIso = next.birthDateIso,
                    selectedSignId = next.manualSignId.ifBlank {
                        ZodiacKnowledgeAndEngine.resolveActiveSignId("", next.birthDateIso)
                    }
                )
            )
            if (next.smartNotifEnabled) {
                ZodiacAlarmScheduler.scheduleDaily(context, next.preferredHour24.coerceIn(7, 21))
            } else {
                ZodiacAlarmScheduler.cancel(context)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicNavy)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cosmic Constellation Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CosmicCard),
                border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .background(
                                Brush.linearGradient(listOf(CosmicNavy, Color(0xFF1E1B4B), CosmicPurple)),
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stars = listOf(
                                Offset(size.width * 0.09f, size.height * 0.25f),
                                Offset(size.width * 0.22f, size.height * 0.56f),
                                Offset(size.width * 0.36f, size.height * 0.28f),
                                Offset(size.width * 0.52f, size.height * 0.62f),
                                Offset(size.width * 0.68f, size.height * 0.24f),
                                Offset(size.width * 0.86f, size.height * 0.48f)
                            )
                            for (i in 0 until stars.lastIndex) {
                                drawLine(
                                    color = CosmicAqua.copy(alpha = 0.35f),
                                    start = stars[i],
                                    end = stars[i + 1],
                                    strokeWidth = 2f
                                )
                            }
                            stars.forEachIndexed { i, pt ->
                                drawCircle(
                                    color = if (i % 2 == 0) CosmicGold else CosmicAqua,
                                    radius = 4f,
                                    center = pt
                                )
                            }
                            // Two Fishes Pisces Curves on Right Side
                            val cx = size.width * 0.84f
                            val cy = size.height * 0.50f
                            drawCircle(
                                color = CosmicAqua.copy(alpha = 0.4f),
                                radius = 34f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.5f)
                            )
                            val fishTop = Path().apply {
                                moveTo(cx - 20f, cy - 10f)
                                cubicTo(cx - 6f, cy - 22f, cx + 12f, cy - 20f, cx + 20f, cy - 6f)
                            }
                            drawPath(fishTop, CosmicEmerald, style = Stroke(width = 5f, cap = StrokeCap.Round))
                            val fishBottom = Path().apply {
                                moveTo(cx + 20f, cy + 10f)
                                cubicTo(cx + 6f, cy + 22f, cx - 12f, cy + 20f, cx - 20f, cy + 6f)
                            }
                            drawPath(fishBottom, CosmicLavender, style = Stroke(width = 5f, cap = StrokeCap.Round))
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                "YT / ኮከብ / · ${dossier.symbol} ${if (isAm) dossier.nameAm else dossier.nameEn}",
                                color = CosmicText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                if (isAm) dossier.motifAm else dossier.motifEn,
                                color = CosmicAqua,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { persistState(state.copy(language = if (isAm) "EN" else "AM")) },
                            border = BorderStroke(1.dp, CosmicLavender.copy(alpha = 0.6f))
                        ) {
                            Text(if (isAm) "English" else "አማርኛ", color = CosmicText, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                ZodiacAlarmScheduler.triggerImmediateSample(
                                    context,
                                    state.preferredHour24.coerceIn(7, 21)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CosmicAqua, contentColor = Color(0xFF052E16))
                        ) {
                            Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAm) "የናሙና ማሳሰቢያ ላክ" else "Sample Alert", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Text(
                        if (isAm) "የኢትዮጵያ የቀን ሰዓት ገደብ፦ ማሳሰቢያዎች ከጠዋት 1:00 (07:00) እስከ ማታ 3:00 (21:00) ብቻ ይላካሉ።"
                        else "Ethiopian Time Window: Reminders are strictly delivered only between 07:00 and 21:00 ET.",
                        color = CosmicMuted,
                        fontSize = 11.sp
                    )

                    // 12-Sign Selector Row
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ZodiacKnowledgeAndEngine.ZODIAC_DOSSIERS.forEach { z ->
                            val sel = z.id == dossier.id
                            Surface(
                                color = if (sel) CosmicAqua else CosmicCardAlt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (sel) CosmicAqua else CosmicBorder),
                                modifier = Modifier.clickable {
                                    persistState(state.copy(manualSignId = z.id))
                                }
                            ) {
                                Text(
                                    "${z.symbol} ${if (isAm) z.nameAm.split(" ").first() else z.nameEn}",
                                    color = if (sel) Color(0xFF052E16) else CosmicText,
                                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sub-View Navigation Strip (All 22 Views)
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (subView != ZodiacSubView.HOME) {
                    FilledTonalButton(
                        onClick = { subView = ZodiacSubView.HOME },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CosmicAqua,
                            contentColor = Color(0xFF052E16)
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAm) "መነሻ" else "Hub", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                ZodiacSubView.values().forEach { v ->
                    val active = subView == v
                    FilterChip(
                        selected = active,
                        onClick = { subView = v },
                        label = { Text(if (isAm) v.labelAm else v.labelEn, fontSize = 11.sp) }
                    )
                }
            }
        }

        // Subview Content
        when (subView) {
            ZodiacSubView.HOME -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CosmicCard),
                        border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (isAm) "የዛሬ ዋና ትኩረት · ጉልበት ${daily.energyScore}/10" else "Today's Spotlight · Energy ${daily.energyScore}/10",
                                color = CosmicAqua,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(if (isAm) daily.overviewAm else daily.overviewEn, color = CosmicText, fontSize = 13.sp, lineHeight = 19.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${if (isAm) "ቁጥር" else "No."}: ${daily.luckyNumber}", color = CosmicGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("${if (isAm) "ቀን" else "Day"}: ${if (isAm) dossier.luckyDayAm else dossier.luckyDayEn}", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(daily.luckyHourSlot.ethiopianLabelAm, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
                val tiles = ZodiacSubView.values().filter { it != ZodiacSubView.HOME }.chunked(2)
                items(tiles) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { v ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CosmicCard),
                                border = BorderStroke(1.dp, CosmicBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { subView = v }
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (isAm) v.labelAm else v.labelEn, color = CosmicText, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (isAm) v.labelEn else v.labelAm, color = CosmicMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            ZodiacSubView.PROFILE -> {
                item {
                    var nameInput by remember(state.fullName) { mutableStateOf(state.fullName) }
                    var dobInput by remember(state.birthDateIso) { mutableStateOf(state.birthDateIso.ifBlank { "1997-03-05" }) }
                    var timeInput by remember(state.birthTimeHHMM) { mutableStateOf(state.birthTimeHHMM) }
                    var cityInput by remember(state.birthCity) { mutableStateOf(state.birthCity) }

                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicBorder)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (isAm) "የግል መገለጫ" else "Personal Profile", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text(if (isAm) "ሙሉ ስም" else "Full Name") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(
                                value = dobInput,
                                onValueChange = { dobInput = it },
                                label = { Text("Birth Date YYYY-MM-DD (Eth: ${EthiopianCalendarUtil.isoToEthiopian(dobInput).formattedNumeric})") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(value = timeInput, onValueChange = { timeInput = it }, label = { Text(if (isAm) "የትውልድ ሰዓት (አማራጭ HH:MM)" else "Birth Time (Optional HH:MM)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = cityInput, onValueChange = { cityInput = it }, label = { Text(if (isAm) "የትውልድ ከተማ (አማራጭ)" else "Birth City (Optional)") }, modifier = Modifier.fillMaxWidth())

                            Surface(
                                color = if (cuspInfo.isNearCusp) Color(0xFF451A03) else CosmicCardAlt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (cuspInfo.isNearCusp) CosmicGold else CosmicBorder)
                            ) {
                                Text(
                                    if (isAm) cuspInfo.noteAm else cuspInfo.noteEn,
                                    color = CosmicText,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Button(
                                onClick = {
                                    persistState(
                                        state.copy(
                                            fullName = nameInput.trim(),
                                            birthDateIso = dobInput.trim(),
                                            birthTimeHHMM = timeInput.trim(),
                                            birthCity = cityInput.trim()
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CosmicAqua, contentColor = Color(0xFF052E16))
                            ) {
                                Text(if (isAm) "መገለጫ አስቀምጥ" else "Save Profile", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            ZodiacSubView.SIGNS -> {
                items(ZodiacKnowledgeAndEngine.ZODIAC_DOSSIERS, key = { it.id }) { z ->
                    val isAct = z.id == dossier.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CosmicCard),
                        border = BorderStroke(1.dp, if (isAct) CosmicAqua else CosmicBorder)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${z.symbol} ${if (isAm) z.nameAm else z.nameEn}", color = CosmicText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                TextButton(onClick = { persistState(state.copy(manualSignId = z.id)) }) {
                                    Text(if (isAct) "ACTIVE" else if (isAm) "ምረጥ" else "Select", color = CosmicAqua)
                                }
                            }
                            Text(if (isAm) z.dateRangeAm else z.dateRangeEn, color = CosmicMuted, fontSize = 11.sp)
                            Text(if (isAm) z.overviewAm else z.overviewEn, color = CosmicText, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.PERSONALITY -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${dossier.symbol} ${if (isAm) dossier.nameAm else dossier.nameEn}", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(if (isAm) dossier.overviewAm else dossier.overviewEn, color = CosmicText, fontSize = 13.sp)
                            Text(if (isAm) dossier.rulerNoteAm else dossier.rulerNoteEn, color = CosmicLavender, fontSize = 12.sp)
                            HorizontalDivider(color = CosmicBorder)
                            Text(if (isAm) "ጥንካሬዎች" else "Core Strengths", color = CosmicEmerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            (if (isAm) dossier.strengthsAm else dossier.strengthsEn).forEach {
                                Text("• $it", color = CosmicText, fontSize = 12.sp)
                            }
                            HorizontalDivider(color = CosmicBorder)
                            Text(if (isAm) "የእድገት መስኮች" else "Growth Areas", color = CosmicLavender, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            (if (isAm) dossier.growthAreasAm else dossier.growthAreasEn).forEach {
                                Text("• $it", color = CosmicText, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            ZodiacSubView.LUCKY_NUMBERS -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicGold.copy(alpha = 0.45f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (isAm) "የዕድል ቁጥሮች" else "Lucky Numbers", color = CosmicGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (isAm) "ዋና" else "Primary", color = CosmicMuted, fontSize = 11.sp)
                                    Text("${luckyNums.primary}", color = CosmicGold, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (isAm) "ተጨማሪ" else "Secondary", color = CosmicMuted, fontSize = 11.sp)
                                    Text("${luckyNums.secondary}", color = CosmicAqua, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (isAm) "ደጋፊ" else "Support", color = CosmicMuted, fontSize = 11.sp)
                                    Text("${luckyNums.supporting}", color = CosmicLavender, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                                }
                            }
                            Text(if (isAm) luckyNums.explanationAm else luckyNums.explanationEn, color = CosmicText, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.LUCKY_DAYS -> {
                items(luckyDays, key = { it.weekdayIndex }) { d ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CosmicCard),
                        border = BorderStroke(1.dp, if (d.isTraditionalBest) CosmicEmerald else CosmicBorder)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${if (isAm) d.dayAm else d.dayEn} · ${d.nextDateIso}", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${d.score}%", color = CosmicGold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                            Text(if (isAm) d.categoryAm else d.categoryEn, color = CosmicText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (isAm) d.actionAm else d.actionEn, color = CosmicMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.LUCKY_HOURS -> {
                items(luckyHours.indices.toList()) { idx ->
                    val slot = luckyHours[idx]
                    val isNow = idx == currentEtSlotIdx
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CosmicCard),
                        border = BorderStroke(1.dp, if (isNow) CosmicAqua else CosmicBorder)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isAm) slot.ethiopianLabelAm else slot.ethiopianLabelEn, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${slot.score}%", color = CosmicGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Text(slot.gregorianLabel, color = CosmicMuted, fontSize = 11.sp)
                            Text(if (isAm) slot.actionAm else slot.actionEn, color = CosmicText, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.LUCKY_COLORS -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicLavender.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (isAm) "የዕድል ቀለሞችና የልደት ድንጋይ" else "Colors & Birthstone", color = CosmicLavender, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            dossier.colorHexes.forEachIndexed { idx, hex ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(28.dp).background(Color(hex), CircleShape))
                                    Text(if (isAm) dossier.colorsAm.getOrElse(idx) { "" } else dossier.colorsEn.getOrElse(idx) { "" }, color = CosmicText, fontSize = 13.sp)
                                }
                            }
                            HorizontalDivider(color = CosmicBorder)
                            Text(if (isAm) dossier.birthstoneAm else dossier.birthstoneEn, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(if (isAm) dossier.birthstoneMeaningAm else dossier.birthstoneMeaningEn, color = CosmicMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.DAILY -> {
                val points = listOf(
                    (if (isAm) "1. አጠቃላይ መልዕክት" else "1. Overview") to (if (isAm) daily.overviewAm else daily.overviewEn),
                    (if (isAm) "2. ፍቅር" else "2. Love") to (if (isAm) daily.loveAm else daily.loveEn),
                    (if (isAm) "3. ሥራና ትምህርት" else "3. Work & Study") to (if (isAm) daily.workStudyAm else daily.workStudyEn),
                    (if (isAm) "4. ገንዘብና ቁጠባ" else "4. Money") to (if (isAm) daily.moneyAm else daily.moneyEn),
                    (if (isAm) "5. ስሜታዊ ሚዛን" else "5. Emotional") to (if (isAm) daily.emotionalAm else daily.emotionalEn),
                    (if (isAm) "6. ውሳኔ" else "6. Decision") to (if (isAm) daily.decisionAm else daily.decisionEn),
                    (if (isAm) "7. የዕድል ቁጥር" else "7. Lucky Number") to "${daily.luckyNumber}",
                    (if (isAm) "8. የዕድል ቀለም" else "8. Lucky Color") to (if (isAm) daily.luckyColorAm else daily.luckyColorEn),
                    (if (isAm) "9. የዕድል ሰዓት (ET)" else "9. Lucky Hour (ET)") to daily.luckyHourSlot.ethiopianLabelAm,
                    (if (isAm) "10. የግንኙነት ቃና" else "10. Tone") to (if (isAm) daily.relationshipToneAm else daily.relationshipToneEn),
                    (if (isAm) "11. ዛሬ ማድረግ" else "11. To Do") to (if (isAm) daily.todoAm else daily.todoEn),
                    (if (isAm) "12. ዛሬ መጠንቀቅ" else "12. Avoid") to (if (isAm) daily.avoidAm else daily.avoidEn),
                    (if (isAm) "13. የምሽት ማሰላሰያ" else "13. Evening Reflection") to (if (isAm) daily.eveningReflectionAm else daily.eveningReflectionEn),
                    (if (isAm) "14. ትኩረት %" else "14. Focus %") to "${daily.focusPct}%",
                    (if (isAm) "15. መሪ ቃል" else "15. Affirmation") to (if (isAm) daily.affirmationAm else daily.affirmationEn)
                )
                items(points) { (k, v) ->
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicBorder)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(k, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(v, color = CosmicText, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.WEEKLY -> {
                items(weekly, key = { it.weekdayIndex }) { w ->
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, if (w.isPowerDay) CosmicEmerald else CosmicBorder)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(if (isAm) w.dayAm else w.dayEn, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(if (isAm) w.focusAm else w.focusEn, color = CosmicText, fontSize = 12.sp)
                            }
                            Text("${w.energy}/10", color = CosmicGold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }

            ZodiacSubView.MONTHLY -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicLavender.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAm) monthly.themeAm else monthly.themeEn, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Goal: ${if (isAm) monthly.mainGoalAm else monthly.mainGoalEn}", color = CosmicText, fontSize = 12.sp)
                            Text("Work: ${if (isAm) monthly.workActionAm else monthly.workActionEn}", color = CosmicMuted, fontSize = 12.sp)
                            Text("Money: ${if (isAm) monthly.moneyActionAm else monthly.moneyActionEn}", color = CosmicMuted, fontSize = 12.sp)
                            Text("Growth: ${if (isAm) monthly.growthActionAm else monthly.growthActionEn}", color = CosmicMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.LOVE -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAm) "ፍቅር እና ግንኙነት" else "Love & Connection", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(if (isAm) dossier.loveAm else dossier.loveEn, color = CosmicText, fontSize = 13.sp)
                        }
                    }
                }
            }

            ZodiacSubView.COMPATIBILITY -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicLavender.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isAm) "12×12 ስምምነት" else "12×12 Compatibility", color = CosmicLavender, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${compat.score}%", color = CosmicAqua, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ZodiacKnowledgeAndEngine.ZODIAC_DOSSIERS.forEach { z ->
                                    FilterChip(
                                        selected = compatPartnerId == z.id,
                                        onClick = { compatPartnerId = z.id },
                                        label = { Text("${z.symbol} ${z.nameEn}", fontSize = 11.sp) }
                                    )
                                }
                            }
                            Text(if (isAm) compat.harmonyAm else compat.harmonyEn, color = CosmicGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(if (isAm) compat.loveToneAm else compat.loveToneEn, color = CosmicText, fontSize = 12.sp)
                            Text(if (isAm) compat.workAm else compat.workEn, color = CosmicMuted, fontSize = 12.sp)
                            Text(if (isAm) compat.tipsAm else compat.tipsEn, color = CosmicAqua, fontSize = 12.sp)
                        }
                    }
                }
            }

            ZodiacSubView.CAREER -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicEmerald.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAm) "ሥራ እና ትምህርት" else "Career & Study", color = CosmicEmerald, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            (if (isAm) dossier.careersAm else dossier.careersEn).forEach {
                                Text("• $it", color = CosmicText, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            ZodiacSubView.MONEY -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicGold.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAm) "ገንዘብ እና ቁጠባ (ባህላዊ ማሰላሰያ)" else "Money Reflection", color = CosmicGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(if (isAm) dossier.moneyAm else dossier.moneyEn, color = CosmicText, fontSize = 13.sp)
                        }
                    }
                }
            }

            ZodiacSubView.HEALTH -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isAm) "ጤና እና እረፍት" else "Wellness & Mindfulness", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(if (isAm) dossier.wellnessAm else dossier.wellnessEn, color = CosmicText, fontSize = 13.sp)
                        }
                    }
                }
            }

            ZodiacSubView.TODO, ZodiacSubView.AVOID -> {
                val isTodo = subView == ZodiacSubView.TODO
                val list = if (isTodo) {
                    if (isAm) dossier.doItemsAm else dossier.doItemsEn
                } else {
                    if (isAm) dossier.avoidItemsAm else dossier.avoidItemsEn
                }
                items(list.indices.toList()) { idx ->
                    val key = "${dossier.id}:${subView.id}:$idx"
                    val checked = doneTaskIds.contains(key)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CosmicCard),
                        border = BorderStroke(1.dp, if (checked) CosmicEmerald else CosmicBorder),
                        modifier = Modifier.clickable {
                            val nextSet = if (checked) doneTaskIds - key else doneTaskIds + key
                            persistState(state.copy(doneTaskIdsJson = JSONArray(nextSet.toList()).toString()))
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                list[idx],
                                color = CosmicText,
                                fontSize = 13.sp,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(checked = checked, onCheckedChange = null)
                        }
                    }
                }
            }

            ZodiacSubView.NOTIFICATIONS -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (isAm) "የቀን ሰዓት ማሳሰቢያ (07:00–21:00 ET)" else "Daytime Alerts (07:00–21:00 ET)", color = CosmicText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Switch(
                                    checked = state.smartNotifEnabled,
                                    onCheckedChange = { on -> persistState(state.copy(smartNotifEnabled = on)) }
                                )
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ZodiacKnowledgeAndEngine.ETHIOPIAN_DAYTIME_SLOTS.forEach { slot ->
                                    FilterChip(
                                        selected = state.preferredHour24 == slot.hour24,
                                        onClick = { persistState(state.copy(preferredHour24 = slot.hour24)) },
                                        label = { Text(if (isAm) slot.etHourLabelAm else slot.etHourLabelEn, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Button(
                                onClick = { ZodiacAlarmScheduler.triggerImmediateSample(context, state.preferredHour24.coerceIn(7, 21)) },
                                colors = ButtonDefaults.buttonColors(containerColor = CosmicAqua, contentColor = Color(0xFF052E16))
                            ) {
                                Text(if (isAm) "አሁን ሙከራ ማሳሰቢያ ላክ" else "Send Test Notification Now", fontWeight = FontWeight.Bold)
                            }
                            Text(
                                "Note: On Xiaomi/TECNO/Infinix/Samsung devices, exempt YT App from Battery Optimization and avoid Force-Stopping so background alarms stay active.",
                                color = CosmicMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            ZodiacSubView.HISTORY -> {
                if (notifHistory.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicBorder)) {
                            Text(
                                if (isAm) "እስካሁን የተመዘገበ ማሳሰቢያ የለም።" else "No reminder logs yet.",
                                color = CosmicMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(notifHistory, key = { it.first }) { (_, dateIso, status) ->
                        Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicBorder)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dateIso, color = CosmicText, fontSize = 13.sp)
                                Text(status, color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            ZodiacSubView.SETTINGS -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicBorder)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAm) "የኮከብ ቅንብሮች" else "Zodiac Settings", color = CosmicText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Button(onClick = { persistState(state.copy(language = if (isAm) "EN" else "AM")) }) {
                                Text(if (isAm) "ቋንቋ ቀይር (English)" else "Switch Language (አማርኛ)")
                            }
                            OutlinedButton(onClick = { persistState(state.copy(manualSignId = "", doneTaskIdsJson = "[]")) }) {
                                Text(if (isAm) "ምልክቶችን ዳግም አስጀምር" else "Reset Checklists & Auto Sign", color = CosmicText)
                            }
                        }
                    }
                }
            }

            ZodiacSubView.ABOUT -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CosmicCard), border = BorderStroke(1.dp, CosmicAqua.copy(alpha = 0.4f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isAm) "ስለ YT / ኮከብ /" else "About YT / Zodiac /", color = CosmicAqua, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                if (isAm) "ይህ ክፍል ለባህላዊ እውቀት፣ ለግል ማሰላሰያና ለመዝናኛ የቀረበ ነው። ለቁማር፣ ለሎተሪ ወይም ለህክምና/ፋይናንስ ዋስትና አይውልም።"
                                else "Provided for cultural reflection and personal entertainment only. Not intended for gambling/lottery, financial guarantees, or medical advice.",
                                color = CosmicText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Persistent Disclaimer Footer
        item {
            Text(
                if (isAm) "ማሳሰቢያ፡ ለባህላዊ እውቀትና ለግል ማሰላሰያ ብቻ (ለሎተሪ፣ ለቁማር ወይም ለህክምና አይውልም)።"
                else "Cultural & personal reflection only (not for gambling, lotteries, financial profit guarantees, or medical advice).",
                color = CosmicMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }
}
