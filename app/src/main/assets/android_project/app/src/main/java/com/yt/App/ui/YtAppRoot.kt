package com.yt.App.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yt.App.MainActivity
import com.yt.App.YtApplication
import com.yt.App.data.*
import com.yt.App.security.YtUserSettings
import com.yt.App.survey.one.drawplan.DrawPlanScreen
import com.yt.App.ui.display.*
import com.yt.App.ui.screens.*
import com.yt.App.ui.theme.*
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.youtube.record.YouTubeRecordScreen
import com.yt.App.youtube.videoedit.YouTubeVideoEditScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class YtRoute {
    ROOT,
    SERVEY, SERVEY_HOLDING, SERVEY_LEASE, SERVEY_VALUATION, SERVEY_FORMS_PDF, SERVEY_CALC, SERVEY_ZONING, SERVEY_DRAWPLAN,
    SERVEY_LAND_ADMIN, SERVEY_HOUSE_MAP, SERVEY_OLD_TO_LEASE, SERVEY_SITE_PLAN,
    YIBE, BANK_LIST, BANK_DETAIL, ID_CARD, EMAIL_LIST, GYM_HOME, SAVINGS, ASTROLOGY, RECIPES, MONTHLY_TRACKER, PURCHASE_LIST, ASBEZA, DAILY_SCHEDULE,
    YOUTUBE_HOME, YOUTUBE_RECORD, YOUTUBE_VIDEO_EDIT,
    NOTIFICATION_CENTER, SETTINGS_DATA
}

private fun routeLabel(route: YtRoute): String = when (route) {
    YtRoute.ROOT -> "Home"
    YtRoute.SERVEY -> "Servey"
    YtRoute.SERVEY_HOLDING -> "የይዞታ ማረጋገጫ"
    YtRoute.SERVEY_LEASE -> "ቀጠና የሊዝ አመት"
    YtRoute.SERVEY_VALUATION -> "ግምት"
    YtRoute.SERVEY_FORMS_PDF -> "ቅፅ PDF Forms"
    YtRoute.SERVEY_CALC -> "Calculator"
    YtRoute.SERVEY_ZONING -> "የቀጠና ምደባ"
    YtRoute.SERVEY_DRAWPLAN -> "1 / DRAWPLAN"
    YtRoute.SERVEY_LAND_ADMIN -> "የከተማ መሬት አስተዳደር"
    YtRoute.SERVEY_HOUSE_MAP -> "የቤት ካርታ አሰጣጥ"
    YtRoute.SERVEY_OLD_TO_LEASE -> "ነባር ወደ ሊዝ"
    YtRoute.SERVEY_SITE_PLAN -> "የይዞታ ሳይት አሰጣጥ"
    YtRoute.YIBE -> "Yibe"
    YtRoute.BANK_LIST -> "Bank Acc"
    YtRoute.BANK_DETAIL -> "Bank Detail"
    YtRoute.ID_CARD -> "መታወቂያ (ID Card)"
    YtRoute.EMAIL_LIST -> "Email & Social"
    YtRoute.GYM_HOME -> "GYM"
    YtRoute.SAVINGS -> "ቁጠባ (Savings)"
    YtRoute.ASTROLOGY -> "ኮከብ (Astrology)"
    YtRoute.RECIPES -> "ምግብ Recipes"
    YtRoute.MONTHLY_TRACKER -> "ወርሃዊ መከታተያ"
    YtRoute.PURCHASE_LIST -> "የሚገዙ እቃ"
    YtRoute.ASBEZA -> "Asbeza"
    YtRoute.DAILY_SCHEDULE -> "የቀን ዉሎ"
    YtRoute.YOUTUBE_HOME -> "YouTube"
    YtRoute.YOUTUBE_RECORD -> "Record Studio"
    YtRoute.YOUTUBE_VIDEO_EDIT -> "Video Edit"
    YtRoute.NOTIFICATION_CENTER -> "Notifications"
    YtRoute.SETTINGS_DATA -> "Settings & Data"
}

private fun parentRouteOf(route: YtRoute): YtRoute = when (route) {
    YtRoute.ROOT -> YtRoute.ROOT
    YtRoute.SERVEY, YtRoute.SERVEY_FORMS_PDF, YtRoute.YIBE, YtRoute.YOUTUBE_HOME,
    YtRoute.NOTIFICATION_CENTER, YtRoute.SETTINGS_DATA -> YtRoute.ROOT
    YtRoute.SERVEY_HOLDING, YtRoute.SERVEY_LEASE,
    YtRoute.SERVEY_VALUATION,
    YtRoute.SERVEY_CALC, YtRoute.SERVEY_ZONING,
    YtRoute.SERVEY_DRAWPLAN, YtRoute.SERVEY_LAND_ADMIN -> YtRoute.SERVEY
    YtRoute.SERVEY_HOUSE_MAP, YtRoute.SERVEY_OLD_TO_LEASE,
    YtRoute.SERVEY_SITE_PLAN -> YtRoute.SERVEY_LAND_ADMIN
    YtRoute.YOUTUBE_RECORD, YtRoute.YOUTUBE_VIDEO_EDIT -> YtRoute.YOUTUBE_HOME
    YtRoute.BANK_DETAIL -> YtRoute.BANK_LIST
    else -> YtRoute.YIBE
}

private fun breadcrumbsFor(route: YtRoute): List<YtRoute> {
    if (route == YtRoute.ROOT) return listOf(YtRoute.ROOT)
    val chain = mutableListOf<YtRoute>()
    var cur = route
    while (cur != YtRoute.ROOT && chain.size < 4) {
        chain.add(0, cur)
        cur = parentRouteOf(cur)
    }
    chain.add(0, YtRoute.ROOT)
    return chain
}

private fun highlightMatchText(text: String, query: String, highlightColor: Color): AnnotatedString {
    val clean = query.trim()
    if (clean.isEmpty()) return AnnotatedString(text)
    val lowerText = text.lowercase()
    val tokens = clean.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            var matchedLen = 0
            for (tk in tokens) {
                if (lowerText.startsWith(tk, startIndex = idx) && tk.length > matchedLen) {
                    matchedLen = tk.length
                }
            }
            if (matchedLen > 0) {
                withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.ExtraBold)) {
                    append(text.substring(idx, idx + matchedLen))
                }
                idx += matchedLen
            } else {
                append(text[idx])
                idx++
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YtAppRoot(
    app: YtApplication,
    activity: FragmentActivity,
    userSettings: YtUserSettings,
    onUpdateSettings: (YtUserSettings) -> Unit,
    pendingOpenRoute: String? = null,
    onConsumeOpenRoute: () -> Unit = {},
    pendingDailyProgramId: Long = 0L,
    pendingDailyAlarmKind: String = "",
    onConsumeDailyAlarm: () -> Unit = {},
    pendingSavingsPlanId: Long = 0L,
    onConsumeSavingsPlanPrompt: () -> Unit = {}
) {
    val dao = app.database.ytDao()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = YtTheme.colors

    var isLocked by remember { mutableStateOf(app.crypto.shouldRequireUnlock()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (app.crypto.shouldRequireUnlock()) {
                    isLocked = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val initialRoute = remember {
        val last = app.crypto.getLastRouteName()
        val candidate = if (last.isNotBlank()) last else userSettings.defaultRouteName
        YtRoute.values().firstOrNull { it.name == candidate } ?: YtRoute.ROOT
    }

    var route by remember { mutableStateOf(initialRoute) }
    LaunchedEffect(pendingOpenRoute) {
        if (!pendingOpenRoute.isNullOrBlank()) {
            YtRoute.values().firstOrNull { it.name == pendingOpenRoute }?.let { target ->
                route = target
            }
            onConsumeOpenRoute()
        }
    }
    var selectedBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var selectedPurchaseDomain by remember { mutableStateOf("furniture") }
    var serveyExpanded by remember { mutableStateOf(false) }
    var yibeExpanded by remember { mutableStateOf(false) }
    var youtubeExpanded by remember { mutableStateOf(false) }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchCategory by remember { mutableStateOf("ALL") }
    var searchResults by remember { mutableStateOf<List<GlobalSearchResult>>(emptyList()) }
    var searchHistory by remember { mutableStateOf(app.crypto.getSearchHistory()) }
    var isSearching by remember { mutableStateOf(false) }

    var dashboardSummary by remember { mutableStateOf(DashboardLiveSummary()) }
    var recentRoutes by remember { mutableStateOf(app.crypto.getRecentRoutes()) }

    var clockText by remember { mutableStateOf(EthiopianCalendarUtil.formatClock12h()) }
    var todayEth by remember { mutableStateOf(EthiopianCalendarUtil.todayEthiopian()) }
    var todayGregorian by remember { mutableStateOf(EthiopianCalendarUtil.todayIso()) }
    var primaryCalEth by remember(userSettings.defaultCalendarMode) {
        mutableStateOf(userSettings.defaultCalendarMode != "GREGORIAN")
    }

    val savingsAlarms by dao.observeSavingsAlarms().collectAsState(initial = emptyList())
    val savingsConfirmations by dao.observeSavingsConfirmations().collectAsState(initial = emptyList())
    val smartDailyPrograms by dao.observeSmartDailyPrograms().collectAsState(initial = emptyList())
    val savingsPlans by dao.observeSavingsPlans().collectAsState(initial = emptyList())
    var dismissedPromptIds by remember { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = EthiopianCalendarUtil.formatClock12h()
            todayEth = EthiopianCalendarUtil.todayEthiopian()
            todayGregorian = EthiopianCalendarUtil.todayIso()
            delay(1000L)
        }
    }

    // Selective FLAG_SECURE + Route Persistence + Dashboard Summary Refresh
    LaunchedEffect(route) {
        val isSensitive = route == YtRoute.BANK_LIST ||
            route == YtRoute.BANK_DETAIL ||
            route == YtRoute.ID_CARD ||
            route == YtRoute.EMAIL_LIST ||
            route == YtRoute.SETTINGS_DATA
        (activity as? MainActivity)?.setSensitiveScreenProtection(isSensitive)
        app.crypto.setLastRouteName(route.name)
        app.crypto.recordRecentRoute(route.name)
        recentRoutes = app.crypto.getRecentRoutes()
        if (route == YtRoute.ROOT) {
            dashboardSummary = GlobalSearchRepository.loadDashboardSummary(app.database)
        }
    }

    LaunchedEffect(searchOpen, searchQuery, searchCategory) {
        if (searchOpen && searchQuery.isNotBlank()) {
            isSearching = true
            delay(120L)
            searchResults = GlobalSearchRepository.searchDatabase(
                db = app.database,
                rawQuery = searchQuery,
                categoryFilter = searchCategory
            )
            isSearching = false
        } else {
            searchResults = emptyList()
            isSearching = false
        }
    }

    val navigateTo: (YtRoute) -> Unit = { target ->
        route = target
        searchOpen = false
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = !isLocked && (drawerState.isOpen || searchOpen || route != YtRoute.ROOT)) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            searchOpen -> searchOpen = false
            else -> route = parentRouteOf(route)
        }
    }

    if (isLocked) {
        AppLockGateOverlay(
            app = app,
            activity = activity,
            onUnlocked = { isLocked = false }
        )
        return
    }

    // Automatic In-App Monthly Savings Alarm Confirmation Prompt ("በዚህ ቀን ቁጠባ አድርገሃል?")
    val pendingSavingsAlarm = remember(savingsAlarms, savingsConfirmations, todayGregorian, dismissedPromptIds) {
        val parts = todayGregorian.split("-")
        val yr = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val mo = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val dom = parts.getOrNull(2)?.toIntOrNull() ?: 1
        savingsAlarms.firstOrNull { al ->
            al.enabled &&
                al.dayOfMonth == dom &&
                !dismissedPromptIds.contains(al.id) &&
                savingsConfirmations.none { cfm -> cfm.scheduleId == al.id && cfm.year == yr && cfm.month == mo }
        }
    }
    pendingSavingsAlarm?.let { al ->
        AlertDialog(
            onDismissRequest = { dismissedPromptIds = dismissedPromptIds + al.id },
            containerColor = c.surface,
            title = { Text("በዚህ ቀን ቁጠባ አድርገሃል?", color = c.primaryBright, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(al.title, color = c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        "Scheduled Monthly Amount: ${al.amount.toLong()} ብር (Day ${al.dayOfMonth})",
                        color = c.textMuted,
                        fontSize = 12.sp
                    )
                    Text(
                        "Eth: ${todayEth.monthNameAmharic} ${todayEth.day}, ${todayEth.year} · Greg: $todayGregorian",
                        color = c.primary,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parts = todayGregorian.split("-")
                        val yr = parts.getOrNull(0)?.toIntOrNull() ?: 2026
                        val mo = parts.getOrNull(1)?.toIntOrNull() ?: 1
                        scope.launch {
                            dao.insertSavingsConfirmation(
                                SavingsConfirmationEntity(
                                    scheduleId = al.id,
                                    year = yr,
                                    month = mo,
                                    confirmedDateIso = todayGregorian,
                                    didSave = true,
                                    amount = al.amount
                                )
                            )
                            dao.insertSavingsRecord(
                                SavingsRecordEntity(
                                    amount = al.amount,
                                    type = "deposit",
                                    dateIso = todayGregorian,
                                    description = "ቁጠባ Confirmed: ${al.title}",
                                    notes = "Confirmed from monthly reminder prompt",
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) { Text("አዎ (Yes — Saved)", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val parts = todayGregorian.split("-")
                        val yr = parts.getOrNull(0)?.toIntOrNull() ?: 2026
                        val mo = parts.getOrNull(1)?.toIntOrNull() ?: 1
                        scope.launch {
                            dao.insertSavingsConfirmation(
                                SavingsConfirmationEntity(
                                    scheduleId = al.id,
                                    year = yr,
                                    month = mo,
                                    confirmedDateIso = todayGregorian,
                                    didSave = false,
                                    amount = 0.0
                                )
                            )
                        }
                    }) { Text("አልተፈጸመም (No)", color = c.textMuted) }
                }
            }
        )
    }

    // Deep-linked Smart Daily Schedule Start/End Alarm Dialog
    val pendingDailyProgram = remember(pendingDailyProgramId, smartDailyPrograms) {
        if (pendingDailyProgramId > 0L) smartDailyPrograms.firstOrNull { it.id == pendingDailyProgramId } else null
    }
    pendingDailyProgram?.let { prog ->
        val ctx = LocalContext.current
        if (pendingDailyAlarmKind.equals("END", ignoreCase = true)) {
            AlertDialog(
                onDismissRequest = onConsumeDailyAlarm,
                containerColor = c.surface,
                title = { Text("የፕሮግራም መጠናቀቂያ ምርመራ", color = c.primaryBright, fontWeight = FontWeight.Bold) },
                text = { Text("የ${prog.title} ፕሮግራም ጊዜ ተጠናቋል። ተግባሩን ጨርሰሃል?", color = c.onSurface) },
                confirmButton = {
                    Button(onClick = {
                        ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                            action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_YES
                            putExtra("program_id", prog.id)
                        })
                        onConsumeDailyAlarm()
                    }) { Text("YES / ጨርሻለሁ") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                                action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_NO
                                putExtra("program_id", prog.id)
                            })
                            onConsumeDailyAlarm()
                        }) { Text("NO", color = c.error) }
                        TextButton(onClick = {
                            ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                                action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_CONTINUE
                                putExtra("program_id", prog.id)
                            })
                            onConsumeDailyAlarm()
                        }) { Text("+15m ቀጥል", color = c.primary) }
                    }
                }
            )
        } else {
            val uName = userSettings.dailyUserName.ifBlank { "ወዳጄ" }
            AlertDialog(
                onDismissRequest = onConsumeDailyAlarm,
                containerColor = c.surface,
                title = { Text("የቀን ውሎ · ${prog.title}", color = c.primaryBright, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ሰላም $uName! አሁን ${prog.startTimeHHMM} ሰዓት ሆኗል።", color = c.onSurface, fontWeight = FontWeight.Bold)
                        Text("${prog.startTimeHHMM} – ${prog.endTimeHHMM} · ${prog.description}", color = c.textMuted, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                            action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_START
                            putExtra("program_id", prog.id)
                        })
                        onConsumeDailyAlarm()
                    }) { Text("እሺ / START") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                                action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_SNOOZE
                                putExtra("program_id", prog.id)
                                putExtra("snooze_minutes", userSettings.alarmSnoozeMinutes)
                            })
                            onConsumeDailyAlarm()
                        }) { Text("Snooze ${userSettings.alarmSnoozeMinutes}m", color = c.primary) }
                        TextButton(onClick = {
                            ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.DailyScheduleAlarmReceiver::class.java).apply {
                                action = com.yt.App.alarm.DailyScheduleAlarmScheduler.ACTION_USER_DISMISS
                                putExtra("program_id", prog.id)
                            })
                            onConsumeDailyAlarm()
                        }) { Text("Dismiss", color = c.textMuted) }
                    }
                }
            )
        }
    }

    // Deep-linked Auto Monthly Savings Plan Due Prompt
    val pendingAutoPlan = remember(pendingSavingsPlanId, savingsPlans) {
        if (pendingSavingsPlanId > 0L) savingsPlans.firstOrNull { it.id == pendingSavingsPlanId } else null
    }
    pendingAutoPlan?.let { pl ->
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = onConsumeSavingsPlanPrompt,
            containerColor = c.surface,
            title = { Text("የወርሃዊ ቁጠባ ጊዜዎ ደርሷል!", color = c.primaryBright, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${pl.title} · ${pl.monthlyAmount.toLong()} ብር", color = c.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("Progress: ${pl.paidMonths}/${pl.durationMonths} months completed.", color = c.textMuted, fontSize = 12.sp)
                    Text("የግል ቁጠባ መዝገብ ብቻ (ከባንክ ጋር ራስ-ሰር ዝውውር አያደርግም)።", color = c.textMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.SavingsAlarmReceiver::class.java).apply {
                        action = com.yt.App.alarm.SavingsAlarmScheduler.ACTION_YES
                        putExtra("savings_plan_id", pl.id)
                        putExtra("title", pl.title)
                        putExtra("amount", pl.monthlyAmount)
                    })
                    onConsumeSavingsPlanPrompt()
                }) { Text("YES / አረጋግጥ") }
            },
            dismissButton = {
                TextButton(onClick = {
                    ctx.sendBroadcast(android.content.Intent(ctx, com.yt.App.alarm.SavingsAlarmReceiver::class.java).apply {
                        action = com.yt.App.alarm.SavingsAlarmScheduler.ACTION_LATER
                        putExtra("savings_plan_id", pl.id)
                        putExtra("title", pl.title)
                        putExtra("amount", pl.monthlyAmount)
                    })
                    onConsumeSavingsPlanPrompt()
                }) { Text("በኋላ / LATER", color = c.textMuted) }
            }
        )
    }

    val animDuration = if (userSettings.animationsEnabled) 210 else 0
    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = c.primaryContainer,
        selectedTextColor = c.primary,
        selectedIconColor = c.primary,
        unselectedTextColor = c.onSurface,
        unselectedIconColor = c.textMuted
    )

    val showBottomNav = !searchOpen && route != YtRoute.SERVEY_DRAWPLAN &&
        route != YtRoute.YOUTUBE_VIDEO_EDIT && route != YtRoute.YOUTUBE_RECORD

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.surface,
                drawerContentColor = c.onSurface,
                windowInsets = DrawerDefaults.windowInsets,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = c.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "ROOT · YT Workspace",
                                    color = c.primary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${todayEth.monthNameAmharic} ${todayEth.day}, ${todayEth.year} ዓ.ም",
                                    color = c.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            if (app.crypto.isAppLockEnabled()) {
                                IconButton(onClick = {
                                    app.crypto.forceLockSession()
                                    isLocked = true
                                    scope.launch { drawerState.close() }
                                }) {
                                    Icon(Icons.Default.Lock, contentDescription = "Lock Now", tint = c.primary)
                                }
                            }
                        }
                    }

                    NavigationDrawerItem(
                        label = { Text("Servey & Yibe (Home)", fontWeight = FontWeight.SemiBold) },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        selected = route == YtRoute.ROOT,
                        onClick = { navigateTo(YtRoute.ROOT) },
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(12.dp)
                    )

                    HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))

                    // Servey Group
                    DrawerGroupHeader(
                        title = "Servey/",
                        icon = Icons.Default.Apartment,
                        expanded = serveyExpanded,
                        onClick = { serveyExpanded = !serveyExpanded }
                    )
                    AnimatedVisibility(
                        visible = serveyExpanded,
                        enter = expandVertically(tween(animDuration)) + fadeIn(tween(animDuration)),
                        exit = shrinkVertically(tween(animDuration)) + fadeOut(tween(animDuration))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                Triple("1 / DRAWPLAN (2D/3D CAD)", Icons.Default.Architecture, YtRoute.SERVEY_DRAWPLAN),
                                Triple("ግምት (Yt/survey/ግምት/)", Icons.AutoMirrored.Filled.ReceiptLong, YtRoute.SERVEY_VALUATION),
                                Triple("የቀጠና ምደባ", Icons.Default.Map, YtRoute.SERVEY_ZONING),
                                Triple("ቀጠና የሊዝ አመት", Icons.Default.Layers, YtRoute.SERVEY_LEASE),
                                Triple("የከተማ መሬት አስተዳደር", Icons.Default.Business, YtRoute.SERVEY_LAND_ADMIN),
                                Triple("Calculator (Scientific)", Icons.Default.Calculate, YtRoute.SERVEY_CALC),
                                Triple("የይዞታ ማረጋገጫ አሰጣጥ", Icons.Default.Apartment, YtRoute.SERVEY_HOLDING),
                                Triple("የቤት ካርታ አሰጣጥ", Icons.Default.HomeWork, YtRoute.SERVEY_HOUSE_MAP),
                                Triple("ነባር ወደ ሊዝ አግባብ", Icons.Default.SwapHoriz, YtRoute.SERVEY_OLD_TO_LEASE),
                                Triple("የይዞታ ሳይት አሰጣጥ", Icons.Default.Explore, YtRoute.SERVEY_SITE_PLAN)
                            ).forEach { (lbl, icon, dst) ->
                                NavigationDrawerItem(
                                    label = { Text(lbl, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    icon = { Icon(icon, contentDescription = null) },
                                    selected = route == dst,
                                    onClick = { navigateTo(dst) },
                                    colors = drawerItemColors,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))

                    // Yibe Group
                    DrawerGroupHeader(
                        title = "Yibe/",
                        icon = Icons.Default.AccountBalance,
                        expanded = yibeExpanded,
                        onClick = { yibeExpanded = !yibeExpanded }
                    )
                    AnimatedVisibility(
                        visible = yibeExpanded,
                        enter = expandVertically(tween(animDuration)) + fadeIn(tween(animDuration)),
                        exit = shrinkVertically(tween(animDuration)) + fadeOut(tween(animDuration))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NavigationDrawerItem(
                                label = { Text("Bank Acc/") },
                                icon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },
                                selected = route == YtRoute.BANK_LIST || route == YtRoute.BANK_DETAIL,
                                onClick = { navigateTo(YtRoute.BANK_LIST) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("መታወቂያ (ID Card)/") },
                                icon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                selected = route == YtRoute.ID_CARD,
                                onClick = { navigateTo(YtRoute.ID_CARD) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("Email & Social/") },
                                icon = { Icon(Icons.Default.Email, contentDescription = null) },
                                selected = route == YtRoute.EMAIL_LIST,
                                onClick = { navigateTo(YtRoute.EMAIL_LIST) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("GYM/") },
                                icon = { Icon(Icons.Default.FitnessCenter, contentDescription = null) },
                                selected = route == YtRoute.GYM_HOME,
                                onClick = { navigateTo(YtRoute.GYM_HOME) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("የሚገዙ እቃ/") },
                                icon = { Icon(Icons.Default.ShoppingBag, contentDescription = null) },
                                selected = route == YtRoute.PURCHASE_LIST,
                                onClick = {
                                    selectedPurchaseDomain = "furniture"
                                    navigateTo(YtRoute.PURCHASE_LIST)
                                },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            listOf(
                                Triple("asbeza/", Icons.Default.ShoppingBasket, YtRoute.ASBEZA),
                                Triple("የቀን ዉሎ/", Icons.Default.CalendarMonth, YtRoute.DAILY_SCHEDULE),
                                Triple("ወርሃዊ መከታተያ/", Icons.Default.DateRange, YtRoute.MONTHLY_TRACKER),
                                Triple("ቁጠባ/", Icons.Default.Savings, YtRoute.SAVINGS),
                                Triple("ኮከብ/", Icons.Default.Star, YtRoute.ASTROLOGY),
                                Triple("ምግብ · የምግብ አሰራር/", Icons.AutoMirrored.Filled.MenuBook, YtRoute.RECIPES)
                            ).forEach { (lbl, icon, dst) ->
                                NavigationDrawerItem(
                                    label = { Text(lbl) },
                                    icon = { Icon(icon, contentDescription = null) },
                                    selected = route == dst,
                                    onClick = { navigateTo(dst) },
                                    colors = drawerItemColors,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))

                    // YouTube Group
                    DrawerGroupHeader(
                        title = "YouTube/",
                        icon = Icons.Default.VideoLibrary,
                        expanded = youtubeExpanded,
                        onClick = { youtubeExpanded = !youtubeExpanded }
                    )
                    AnimatedVisibility(
                        visible = youtubeExpanded,
                        enter = expandVertically(tween(animDuration)) + fadeIn(tween(animDuration)),
                        exit = shrinkVertically(tween(animDuration)) + fadeOut(tween(animDuration))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NavigationDrawerItem(
                                label = { Text("record/") },
                                icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                                selected = route == YtRoute.YOUTUBE_RECORD,
                                onClick = { navigateTo(YtRoute.YOUTUBE_RECORD) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("Video edit/") },
                                icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                                selected = route == YtRoute.YOUTUBE_VIDEO_EDIT,
                                onClick = { navigateTo(YtRoute.YOUTUBE_VIDEO_EDIT) },
                                colors = drawerItemColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))
                    NavigationDrawerItem(
                        label = { Text("ቅፅ/ (PDF Forms)", fontWeight = FontWeight.SemiBold) },
                        icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                        selected = route == YtRoute.SERVEY_FORMS_PDF,
                        onClick = { navigateTo(YtRoute.SERVEY_FORMS_PDF) },
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(12.dp)
                    )

                    HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "System & Backup",
                        color = c.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("Notification Center (${dashboardSummary.activeAlarmsCount})") },
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        selected = route == YtRoute.NOTIFICATION_CENTER,
                        onClick = { navigateTo(YtRoute.NOTIFICATION_CENTER) },
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("Settings & Data Center") },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        selected = route == YtRoute.SETTINGS_DATA,
                        onClick = { navigateTo(YtRoute.SETTINGS_DATA) },
                        colors = drawerItemColors,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = c.background,
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            topBar = {
                Column(modifier = Modifier.background(c.surface)) {
                    TopAppBar(
                        windowInsets = TopAppBarDefaults.windowInsets,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = c.surface,
                            titleContentColor = c.onSurface,
                            navigationIconContentColor = c.primary
                        ),
                        title = {
                            Text(
                                text = when (route) {
                                    YtRoute.ROOT -> "YT · Servey & Yibe"
                                    YtRoute.SERVEY_DRAWPLAN -> "YT / Servey / DRAWPLAN"
                                    YtRoute.SERVEY_FORMS_PDF -> "YT / ቅፅ"
                                    YtRoute.SERVEY, YtRoute.SERVEY_HOLDING, YtRoute.SERVEY_LEASE,
                                    YtRoute.SERVEY_VALUATION,
                                    YtRoute.SERVEY_CALC, YtRoute.SERVEY_ZONING,
                                    YtRoute.SERVEY_LAND_ADMIN, YtRoute.SERVEY_HOUSE_MAP,
                                    YtRoute.SERVEY_OLD_TO_LEASE, YtRoute.SERVEY_SITE_PLAN -> "YT / Servey"
                                    YtRoute.YOUTUBE_HOME -> "YT / YouTube"
                                    YtRoute.YOUTUBE_RECORD -> "YT / YouTube / Record"
                                    YtRoute.YOUTUBE_VIDEO_EDIT -> "YT / YouTube / Video Edit"
                                    YtRoute.NOTIFICATION_CENTER -> "Notifications & Alarms"
                                    YtRoute.SETTINGS_DATA -> "Settings & Data Center"
                                    else -> "YT / Yibe"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            if (route != YtRoute.ROOT) {
                                IconButton(onClick = { route = parentRouteOf(route) }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.primary)
                                }
                            } else {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open Drawer", tint = c.primary)
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                onUpdateSettings(userSettings.copy(darkTheme = !userSettings.darkTheme))
                            }) {
                                Icon(
                                    if (userSettings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Toggle Light/Dark Theme",
                                    tint = c.textMuted
                                )
                            }
                            IconButton(onClick = { navigateTo(YtRoute.NOTIFICATION_CENTER) }) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = c.primary)
                            }
                            if (app.crypto.isAppLockEnabled()) {
                                IconButton(onClick = {
                                    app.crypto.forceLockSession()
                                    isLocked = true
                                }) {
                                    Icon(Icons.Default.Lock, contentDescription = "Lock App", tint = c.primary)
                                }
                            }
                            IconButton(onClick = { searchOpen = !searchOpen }) {
                                Icon(
                                    if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "Global Search",
                                    tint = c.primary
                                )
                            }
                        }
                    )

                    // Breadcrumb trail for nested routes
                    if (route != YtRoute.ROOT && !searchOpen) {
                        val crumbs = breadcrumbsFor(route)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.surfaceSubtle)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            crumbs.forEachIndexed { idx, r ->
                                if (idx > 0) {
                                    Text("›", color = c.textMuted, fontSize = 12.sp)
                                }
                                val isLast = idx == crumbs.lastIndex
                                Text(
                                    text = routeLabel(r),
                                    color = if (isLast) c.primary else c.textMuted,
                                    fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable(enabled = !isLast) { navigateTo(r) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = c.border)
                }
            },
            bottomBar = {
                if (showBottomNav) {
                    val activeGroup = when (route) {
                        YtRoute.ROOT -> YtRoute.ROOT
                        YtRoute.SERVEY_FORMS_PDF -> YtRoute.SERVEY_FORMS_PDF
                        YtRoute.SERVEY, YtRoute.SERVEY_HOLDING, YtRoute.SERVEY_LEASE,
                        YtRoute.SERVEY_VALUATION, YtRoute.SERVEY_CALC,
                        YtRoute.SERVEY_ZONING, YtRoute.SERVEY_DRAWPLAN,
                        YtRoute.SERVEY_LAND_ADMIN, YtRoute.SERVEY_HOUSE_MAP,
                        YtRoute.SERVEY_OLD_TO_LEASE, YtRoute.SERVEY_SITE_PLAN -> YtRoute.SERVEY
                        YtRoute.YOUTUBE_HOME, YtRoute.YOUTUBE_RECORD, YtRoute.YOUTUBE_VIDEO_EDIT -> YtRoute.YOUTUBE_HOME
                        YtRoute.SETTINGS_DATA, YtRoute.NOTIFICATION_CENTER -> YtRoute.SETTINGS_DATA
                        else -> YtRoute.YIBE
                    }
                    Surface(
                        color = c.surface,
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        NavigationBar(
                            containerColor = c.surface,
                            tonalElevation = 0.dp
                        ) {
                            listOf(
                                Triple(YtRoute.ROOT, "Home", Icons.Default.Home),
                                Triple(YtRoute.SERVEY, "Servey", Icons.Default.Apartment),
                                Triple(YtRoute.YIBE, "Yibe", Icons.Default.AccountBalanceWallet),
                                Triple(YtRoute.YOUTUBE_HOME, "YouTube", Icons.Default.VideoLibrary),
                                Triple(YtRoute.SETTINGS_DATA, "Settings", Icons.Default.Settings)
                            ).forEach { (dst, lbl, ic) ->
                                val selected = activeGroup == dst
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dst) },
                                    icon = { Icon(ic, contentDescription = lbl, modifier = Modifier.size(20.dp)) },
                                    label = {
                                        Text(
                                            lbl,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = c.primary,
                                        selectedTextColor = c.primary,
                                        indicatorColor = c.primaryContainer,
                                        unselectedIconColor = c.textMuted,
                                        unselectedTextColor = c.textMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .fillMaxSize()
                    .background(c.background)
            ) {
                AnimatedContent(
                    targetState = route,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        (fadeIn(tween(animDuration)) + slideInVertically(tween(animDuration)) { it / 22 })
                            .togetherWith(fadeOut(tween(animDuration)))
                    },
                    label = "YtRouteTransition"
                ) { currentRoute ->
                    when (currentRoute) {
                        YtRoute.ROOT -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Architectural Masthead + Ethiopian Calendar / Live Clock Toggle Hero Card
                            YtCard(highlighted = true) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "YT · UNIFIED WORKSPACE",
                                                color = c.primary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                userSettings.workspaceTitle.ifBlank { "Survey, Yibe & YouTube" },
                                                color = c.primaryBright,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 18.sp
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                clockText,
                                                color = c.onBackground,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp
                                            )
                                            Text(
                                                "${todayEth.monthNameAmharic} ${todayEth.day}, ${todayEth.year}",
                                                color = c.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    // Clickable Primary Ethiopian / Gregorian Toggle Pill (1:1 parity with Web GlobalHeaderBar)
                                    Surface(
                                        color = c.surfaceSubtle,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { primaryCalEth = !primaryCalEth }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = c.primary, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = if (primaryCalEth) {
                                                        "Eth: ${todayEth.monthNameAmharic} ${todayEth.day}, ${todayEth.year} (${todayEth.formattedNumeric}) · Greg: $todayGregorian"
                                                    } else {
                                                        "Greg: $todayGregorian · Eth: ${todayEth.formattedNumeric} (${todayEth.monthNameAmharic})"
                                                    },
                                                    color = c.onSurface,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            YtBadge(
                                                text = if (primaryCalEth) "Eth ⇄ Greg" else "Greg ⇄ Eth",
                                                color = c.primary,
                                                containerColor = c.primaryContainer
                                            )
                                        }
                                    }
                                }
                            }

                            // Interactive Search Shortcut Bar
                            Surface(
                                color = c.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .ytPressScale()
                                    .clickable { searchOpen = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = c.primary)
                                    Text(
                                        "Search across Survey, DrawPlan, ቁጠባ, Recipes, ኮከብ, YouTube...",
                                        color = c.textMuted,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Active Reminders Indicator Banner
                            if (dashboardSummary.activeAlarmsCount > 0) {
                                Surface(
                                    color = c.primaryContainer.copy(alpha = if (c.isDark) 0.5f else 0.7f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, c.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .ytPressScale()
                                        .clickable { navigateTo(YtRoute.NOTIFICATION_CENTER) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = c.primary)
                                            Text(
                                                "${dashboardSummary.activeAlarmsCount} Active Reminder(s) (GYM & ቁጠባ)",
                                                color = c.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text("Manage →", color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            YtSectionHeader(
                                title = "Main Modules",
                                subtitle = "01–06 Direct Workspaces · Servey, Yibe, YouTube, PDF, Calculator & DrawPlan"
                            )

                            val rootViewConfig by rememberSectionDisplayConfig(
                                sectionKey = "root_workspaces",
                                defaultViewMode = GlobalViewMode.GRID,
                                defaultSortField = GlobalSortField.NAME,
                                defaultSortDirection = GlobalSortDirection.ASCENDING
                            )
                            val rootWorkspaceItems = remember(dashboardSummary) {
                                listOf(
                                    GlobalDisplayItem(
                                        data = YtRoute.SERVEY,
                                        id = "ws_servey",
                                        title = "01. Servey/",
                                        subtitle = "${dashboardSummary.drawPlanCount} CAD · ${dashboardSummary.estimateCount} Est",
                                        typeLabel = "CAD & Survey",
                                        sizeLabel = "${dashboardSummary.drawPlanCount + dashboardSummary.estimateCount} items",
                                        sizeSortValue = (dashboardSummary.drawPlanCount + dashboardSummary.estimateCount).toDouble(),
                                        dateLabel = "Module 01",
                                        dateSortEpochMs = 8L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.YIBE,
                                        id = "ws_yibe",
                                        title = "02. Yibe/",
                                        subtitle = "Net ${dashboardSummary.netSavingsBalance.toLong()} ብር · ${dashboardSummary.pendingPurchaseCount} Pending · Banks(${dashboardSummary.bankCount})",
                                        typeLabel = "Personal & Finance",
                                        sizeLabel = "${dashboardSummary.bankCount + dashboardSummary.pendingPurchaseCount} active",
                                        sizeSortValue = (dashboardSummary.bankCount + dashboardSummary.pendingPurchaseCount).toDouble(),
                                        dateLabel = "Module 02",
                                        dateSortEpochMs = 7L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.YOUTUBE_HOME,
                                        id = "ws_youtube",
                                        title = "03. YouTube Studio/",
                                        subtitle = "${dashboardSummary.youtubeRecordCount} Record Script(s) · ${dashboardSummary.youtubeVideoCount} Video Project(s)",
                                        typeLabel = "Video Studio",
                                        sizeLabel = "${dashboardSummary.youtubeRecordCount + dashboardSummary.youtubeVideoCount} projects",
                                        sizeSortValue = (dashboardSummary.youtubeRecordCount + dashboardSummary.youtubeVideoCount).toDouble(),
                                        dateLabel = "Module 03",
                                        dateSortEpochMs = 6L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.SERVEY_FORMS_PDF,
                                        id = "ws_pdf_tools",
                                        title = "04. ቅፅ/",
                                        subtitle = "${dashboardSummary.pdfFormCount} PDF document(s) · Amharic Ref A/B, Split, Merge & Forms",
                                        typeLabel = "PDF Studio",
                                        sizeLabel = "${dashboardSummary.pdfFormCount} docs",
                                        sizeSortValue = dashboardSummary.pdfFormCount.toDouble(),
                                        dateLabel = "Module 04",
                                        dateSortEpochMs = 5L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.SERVEY_CALC,
                                        id = "ws_calculator",
                                        title = "05. Calculator",
                                        subtitle = "Scientific Math (DEG/RAD), Memory Registers & Tape History",
                                        typeLabel = "Scientific Calc",
                                        sizeLabel = "Ready",
                                        sizeSortValue = 1.0,
                                        dateLabel = "Module 05",
                                        dateSortEpochMs = 4L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.SERVEY_DRAWPLAN,
                                        id = "ws_drawplan",
                                        title = "06. DrawPlan (SITE / 3D)",
                                        subtitle = "${dashboardSummary.drawPlanCount} Saved Plan(s) · 2D/3D Floor Plan & Land Survey",
                                        typeLabel = "CAD & Plan",
                                        sizeLabel = "${dashboardSummary.drawPlanCount} plans",
                                        sizeSortValue = dashboardSummary.drawPlanCount.toDouble(),
                                        dateLabel = "Module 06",
                                        dateSortEpochMs = 3L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.NOTIFICATION_CENTER,
                                        id = "ws_notifications",
                                        title = "Notification Center",
                                        subtitle = "${dashboardSummary.activeAlarmsCount} Active Reminder(s) · Alerts & Vibration",
                                        typeLabel = "Reminders",
                                        sizeLabel = "${dashboardSummary.activeAlarmsCount} alarms",
                                        sizeSortValue = dashboardSummary.activeAlarmsCount.toDouble(),
                                        dateLabel = "Tools",
                                        dateSortEpochMs = 2L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.SETTINGS_DATA,
                                        id = "ws_settings",
                                        title = "Settings & Data Center",
                                        subtitle = "Theme, Lock, AES-256 Backup & Integrity Check",
                                        typeLabel = "Settings",
                                        sizeLabel = "Vault",
                                        sizeSortValue = 1.0,
                                        dateLabel = "Tools",
                                        dateSortEpochMs = 1L
                                    )
                                )
                            }
                            val rootResult = remember(rootWorkspaceItems, rootViewConfig) {
                                applyDisplayFilterAndSort(rootWorkspaceItems, rootViewConfig)
                            }
                            val rootCtx = LocalContext.current
                            GlobalSectionToolbar(
                                sectionKey = "root_workspaces",
                                sectionTitle = "Home Workspaces",
                                config = rootViewConfig,
                                visibleCount = rootResult.visibleItems.size,
                                hiddenCount = rootResult.hiddenCount,
                                allowMultiSelect = false
                            )
                            GlobalCollectionContainer(
                                result = rootResult,
                                config = rootViewConfig,
                                scrollable = false,
                                onItemClick = { navigateTo(it.data) },
                                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(rootCtx, "root_workspaces", it.id) },
                                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(rootCtx, "root_workspaces", true) }
                            )

                            // Quick Action APK Icon Launchers
                            Text("Quick Launchers", fontWeight = FontWeight.Bold, color = c.onBackground, fontSize = 14.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(
                                    Triple("DrawPlan", Icons.Default.Architecture, YtRoute.SERVEY_DRAWPLAN),
                                    Triple("መሬት", Icons.Default.Business, YtRoute.SERVEY_LAND_ADMIN),
                                    Triple("የቀን ዉሎ", Icons.Default.CalendarMonth, YtRoute.DAILY_SCHEDULE),
                                    Triple("ቁጠባ", Icons.Default.Savings, YtRoute.SAVINGS),
                                    Triple("Email", Icons.Default.Email, YtRoute.EMAIL_LIST),
                                    Triple("GYM", Icons.Default.FitnessCenter, YtRoute.GYM_HOME),
                                    Triple("Record", Icons.Default.Mic, YtRoute.YOUTUBE_RECORD),
                                    Triple("Video", Icons.Default.Movie, YtRoute.YOUTUBE_VIDEO_EDIT),
                                    Triple("Settings", Icons.Default.Settings, YtRoute.SETTINGS_DATA)
                                ).forEach { (lbl, ic, dst) ->
                                    Surface(
                                        color = c.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, c.border),
                                        modifier = Modifier
                                            .width(74.dp)
                                            .ytPressScale()
                                            .clickable { navigateTo(dst) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Surface(
                                                color = c.primaryContainer,
                                                shape = RoundedCornerShape(11.dp),
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(ic, contentDescription = lbl, modifier = Modifier.size(20.dp), tint = c.primary)
                                                }
                                            }
                                            Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            // Recently Opened Sections
                            if (recentRoutes.isNotEmpty()) {
                                Text("Recently Opened", fontWeight = FontWeight.Bold, color = c.onBackground, fontSize = 14.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recentRoutes.mapNotNull { rName ->
                                        YtRoute.values().firstOrNull { it.name == rName }
                                    }.forEach { r ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { navigateTo(r) },
                                            label = { Text(routeLabel(r), fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            // Recent Database Activity Feed
                            if (dashboardSummary.recentActivities.isNotEmpty()) {
                                YtCard {
                                    Text("Recent Database Activity", fontWeight = FontWeight.Bold, color = c.primary, fontSize = 13.sp)
                                    dashboardSummary.recentActivities.forEach { act ->
                                        Text("• $act", color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        YtRoute.SERVEY -> Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val serveyCfg by rememberSectionDisplayConfig(
                                sectionKey = "servey_hub",
                                defaultViewMode = GlobalViewMode.GRID,
                                defaultSortField = GlobalSortField.DATE,
                                defaultSortDirection = GlobalSortDirection.DESCENDING
                            )
                            val serveyCtx = LocalContext.current
                            var serveyQuery by remember { mutableStateOf("") }
                            var showDirectives by remember { mutableStateOf(false) }
                            val serveyItems = remember(serveyQuery) {
                                listOf(
                                    GlobalDisplayItem(YtRoute.SERVEY_DRAWPLAN, "servey_drawplan", "1 / DRAWPLAN — SITE & 2D/3D Floor Plan", "2D CAD, 3D View, Land Survey & PNG/JSON", "CAD Plan", "Interactive", 11.0, "Workspace", 11L),
                                    GlobalDisplayItem(YtRoute.SERVEY_VALUATION, "servey_valuation", "ግምት (Yt/survey/ግምት/)", "ሀ(3) & ለ(9) · AUTO/MANUAL · % Land Value & A4 PDF", "ግምት", "12 Sections", 10.0, "Workspace", 10L),
                                    GlobalDisplayItem(YtRoute.SERVEY_ZONING, "servey_zoning", "የቀጠና ምደባ (10 Categories)", "Searchable Zoning Codes, Custom Add & Copy", "Zoning", "10 Categories", 9.0, "Workspace", 9L),
                                    GlobalDisplayItem(YtRoute.SERVEY_LEASE, "servey_lease", "ቀጠና የሊዝ አመት", "Editable Urban Lease Zone Table + CSV/PDF Export", "Table", "Schedule", 8.0, "Workspace", 8L),
                                    GlobalDisplayItem(YtRoute.SERVEY_LAND_ADMIN, "servey_land_admin", "የከተማ መሬት አስተዳደር አገልግሎት/", "Service Records CRUD, Holding, Map, Lease & Site", "Land Admin", "5 Services", 6.0, "Workspace", 6L),
                                    GlobalDisplayItem(YtRoute.SERVEY_CALC, "servey_calc", "Scientific Calculator", "DEG/RAD, Memory (M+/MC), Trig & History", "Tool", "Scientific", 5.0, "Workspace", 5L),
                                    GlobalDisplayItem(YtRoute.SERVEY_HOLDING, "servey_holding", "የይዞታ ማረጋገጫ አሰጣጥ (12 Steps)", "Case Example, Sub-bullets, Notes & PDF Export", "Checklist", "12 Steps", 4.0, "Workspace", 4L),
                                    GlobalDisplayItem(YtRoute.SERVEY_HOUSE_MAP, "servey_house_map", "የቤት ካርታ አሰጣጥ", "12 Map Workflow Steps, 15 Text Specs & Print Rule", "Map Rule", "12 Steps", 3.0, "Workspace", 3L),
                                    GlobalDisplayItem(YtRoute.SERVEY_OLD_TO_LEASE, "servey_old_to_lease", "ነባር ይዞታ ወደ ሊዝ የመዞር አግባብ", "Rights Transition Principles, Notes & PDF Guide", "Principles", "5 Sections", 2.0, "Workspace", 2L),
                                    GlobalDisplayItem(YtRoute.SERVEY_SITE_PLAN, "servey_site_plan", "የከተማ ቦታ የይዞታ ሳይት አሰጣጥ", "Site Plan Inspection, 7 Checkpoints & Print Export", "Site Plan", "7 Checks", 1.0, "Workspace", 1L)
                                ).filter {
                                    serveyQuery.isBlank() || it.title.contains(serveyQuery, ignoreCase = true) || it.subtitle.contains(serveyQuery, ignoreCase = true)
                                }
                            }
                            val serveyRes = remember(serveyItems, serveyCfg) { applyDisplayFilterAndSort(serveyItems, serveyCfg) }

                            YtSectionHeader(
                                title = "${ServeyCanonicalData.SERVEY_ROOT_LABEL} · ${ServeyCanonicalData.SERVEY_ROOT_TITLE}",
                                subtitle = ServeyCanonicalData.SERVEY_ROOT_SUBTITLE,
                                trailing = {
                                    FilledTonalButton(
                                        onClick = { showDirectives = !showDirectives },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            if (showDirectives) "መመሪያ ደብቅ" else "መመሪያ (1–10)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            )
                            AnimatedVisibility(visible = showDirectives) {
                                YtCard(highlighted = true) {
                                    Column(
                                        modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(ServeyCanonicalData.SERVEY_ROOT_GUIDANCE, color = c.onSurface, fontSize = 11.sp, lineHeight = 16.sp)
                                        HorizontalDivider(color = c.border, modifier = Modifier.padding(vertical = 4.dp))
                                        ServeyCanonicalData.FINAL_GUIDELINES_10.forEachIndexed { idx, line ->
                                            Text("${idx + 1}. $line", color = c.textMuted, fontSize = 11.sp, lineHeight = 15.sp)
                                        }
                                    }
                                }
                            }
                            YtSearchField(
                                value = serveyQuery,
                                onValueChange = { serveyQuery = it },
                                placeholder = "Search Servey subsections..."
                            )
                            GlobalSectionToolbar(
                                sectionKey = "servey_hub",
                                sectionTitle = "Servey/",
                                config = serveyCfg,
                                visibleCount = serveyRes.visibleItems.size,
                                hiddenCount = serveyRes.hiddenCount,
                                allowMultiSelect = false
                            )
                            GlobalCollectionContainer(
                                result = serveyRes,
                                config = serveyCfg,
                                modifier = Modifier.weight(1f),
                                onItemClick = { navigateTo(it.data) },
                                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(serveyCtx, "servey_hub", it.id) },
                                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(serveyCtx, "servey_hub", true) }
                            )
                        }

                        YtRoute.SERVEY_DRAWPLAN -> DrawPlanScreen(dao = dao)
                        YtRoute.SERVEY_VALUATION -> BuildingEstimateScreen(dao = dao)
                        YtRoute.SERVEY_FORMS_PDF -> PdfFormsScreen(dao = dao)
                        YtRoute.SERVEY_LAND_ADMIN -> LandAdminServiceScreen(
                            onOpenSection = { key ->
                                when (key) {
                                    "holding_verification" -> navigateTo(YtRoute.SERVEY_HOLDING)
                                    "house_map" -> navigateTo(YtRoute.SERVEY_HOUSE_MAP)
                                    "old_to_lease" -> navigateTo(YtRoute.SERVEY_OLD_TO_LEASE)
                                    "site_plan" -> navigateTo(YtRoute.SERVEY_SITE_PLAN)
                                }
                            }
                        )
                        YtRoute.SERVEY_CALC -> ScientificCalculatorScreen(
                            preferredCurrency = userSettings.preferredCurrency
                        )
                        YtRoute.SERVEY_HOLDING -> HoldingVerificationScreen()
                        YtRoute.SERVEY_HOUSE_MAP -> HouseMapScreen()
                        YtRoute.SERVEY_OLD_TO_LEASE -> OldToLeaseScreen()
                        YtRoute.SERVEY_SITE_PLAN -> SitePlanScreen()
                        YtRoute.SERVEY_LEASE -> LeaseZoneTableScreen()
                        YtRoute.SERVEY_ZONING -> ZoningClassificationScreen()

                        YtRoute.YIBE -> Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val yibeCfg by rememberSectionDisplayConfig(
                                sectionKey = "yibe_hub",
                                defaultViewMode = GlobalViewMode.GRID,
                                defaultSortField = GlobalSortField.DATE,
                                defaultSortDirection = GlobalSortDirection.DESCENDING
                            )
                            val yibeCtx = LocalContext.current
                            var yibeQuery by remember { mutableStateOf("") }
                            val yibeItems = remember(yibeQuery) {
                                listOf(
                                    GlobalDisplayItem("SAVINGS" to "", "yibe_savings", "ቁጠባ/ (Savings & Budget)", "12-Month Plan, Transactions & Monthly Reminders", "Finance", "Ledger", 14.0, "Section", 14L),
                                    GlobalDisplayItem("MONTHLY_TRACKER" to "", "yibe_monthly", "ወርሃዊ መከታተያ/ (Monthly Tracker)", "Daily Logs, Mood & Monthly Goal Progress", "Tracker", "Goals", 13.0, "Section", 13L),
                                    GlobalDisplayItem("ASTROLOGY" to "", "yibe_astro", "ኮከብ/ (Astrology & 2027)", "Zodiac Profile, Career Matches & Forecasts", "Personal", "12 Signs", 12.0, "Section", 12L),
                                    GlobalDisplayItem("RECIPES" to "", "yibe_recipes", "ምግብ · የምግብ አሰራር/ (34 Recipes)", "Step-by-Step Timers, Cooking History & Asbeza", "Kitchen", "34 Recipes", 11.0, "Section", 11L),
                                    GlobalDisplayItem("BANK_LIST" to "", "yibe_banks", "Bank Acc/", "Keystore AES-256 Encrypted Bank Vault & Passbook Photos", "Vault", "Encrypted", 10.5, "Section", 11L),
                                    GlobalDisplayItem("ID_CARD" to "", "yibe_id_card", "መታወቂያ/ (ID Card Vault)", "National, Kebele & Passport IDs with Front & Back Free-Crop Photos", "Vault", "Front + Back", 10.0, "Section", 10L),
                                    GlobalDisplayItem("EMAIL_LIST" to "", "yibe_emails", "Email & Social Media/", "Encrypted Emails, Social Accounts & Compose Drafts", "Vault", "Encrypted", 9.0, "Section", 9L),
                                    GlobalDisplayItem("GYM_HOME" to "", "yibe_gym", "GYM/", "Weekly Workouts, 10s Form Clips, Nutrition & History", "Fitness", "Studio", 8.0, "Section", 8L),
                                    GlobalDisplayItem("PURCHASE" to "furniture", "yibe_p_furniture", "የሚገዙ እቃ / ፈርኒቸር", "Furniture Shopping List with Crop & Inline Images", "Shopping", "Furniture", 7.0, "Section", 7L),
                                    GlobalDisplayItem("PURCHASE" to "home_goods", "yibe_p_home", "የሚገዙ እቃ / የቤት እቃ", "Home Goods Shopping List with Inline Photos", "Shopping", "Home", 6.0, "Section", 6L),
                                    GlobalDisplayItem("PURCHASE" to "clothing", "yibe_p_clothing", "የሚገዙ ልብሶች/", "Clothing List with Photos & Quantity Notes", "Shopping", "Clothing", 5.0, "Section", 5L),
                                    GlobalDisplayItem("PURCHASE" to "cosmotics", "yibe_p_cosmotics", "cosmotics/", "Cosmetics Shopping List & Photo Cards", "Shopping", "Cosmetics", 4.0, "Section", 4L),
                                    GlobalDisplayItem("PURCHASE" to "food", "yibe_p_food", "food/", "Food Purchase List with Inline Photos", "Shopping", "Food", 3.0, "Section", 3L),
                                    GlobalDisplayItem("ASBEZA" to "", "yibe_asbeza", "asbeza/", "Ethiopian Grocery & Pantry Manager", "Grocery", "Batch Add", 2.0, "Section", 2L),
                                    GlobalDisplayItem("DAILY_SCHEDULE" to "", "yibe_schedule", "የቀን ዉሎ/", "Weekly Day-by-Day Hourly Planner", "Schedule", "7 Days", 1.0, "Section", 1L)
                                ).filter {
                                    yibeQuery.isBlank() || it.title.contains(yibeQuery, ignoreCase = true) || it.subtitle.contains(yibeQuery, ignoreCase = true)
                                }
                            }
                            val yibeRes = remember(yibeItems, yibeCfg) { applyDisplayFilterAndSort(yibeItems, yibeCfg) }

                            YtSectionHeader(
                                title = "Yibe/ · Personal, Vault & Lifestyle",
                                subtitle = "Savings, Vaults, GYM, Recipes, Shopping & Daily Planner"
                            )
                            YtSearchField(
                                value = yibeQuery,
                                onValueChange = { yibeQuery = it },
                                placeholder = "Search Yibe subsections..."
                            )
                            GlobalSectionToolbar(
                                sectionKey = "yibe_hub",
                                sectionTitle = "Yibe/",
                                config = yibeCfg,
                                visibleCount = yibeRes.visibleItems.size,
                                hiddenCount = yibeRes.hiddenCount,
                                allowMultiSelect = false
                            )
                            GlobalCollectionContainer(
                                result = yibeRes,
                                config = yibeCfg,
                                modifier = Modifier.weight(1f),
                                onItemClick = { item ->
                                    val (dstKey, pDomain) = item.data
                                    if (dstKey == "PURCHASE") {
                                        selectedPurchaseDomain = pDomain
                                        navigateTo(YtRoute.PURCHASE_LIST)
                                    } else {
                                        navigateTo(YtRoute.valueOf(dstKey))
                                    }
                                },
                                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(yibeCtx, "yibe_hub", it.id) },
                                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(yibeCtx, "yibe_hub", true) }
                            )
                        }

                        YtRoute.SAVINGS -> SavingsScreen(dao = dao)
                        YtRoute.ASTROLOGY -> AstrologyScreen(dao = dao)
                        YtRoute.RECIPES -> RecipesCookingScreen(app = app, dao = dao)
                        YtRoute.MONTHLY_TRACKER -> MonthlyTrackerScreen(dao = dao)
                        YtRoute.NOTIFICATION_CENTER -> NotificationCenterScreen(app = app)
                        YtRoute.SETTINGS_DATA -> SettingsAndDataCenterScreen(
                            app = app,
                            activity = activity,
                            userSettings = userSettings,
                            onUpdateSettings = onUpdateSettings
                        )

                        YtRoute.YOUTUBE_HOME -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val ytCfg by rememberSectionDisplayConfig(
                                sectionKey = "youtube_hub",
                                defaultViewMode = GlobalViewMode.GRID,
                                defaultSortField = GlobalSortField.DATE,
                                defaultSortDirection = GlobalSortDirection.DESCENDING
                            )
                            val ytCtx = LocalContext.current
                            val ytItems = remember(dashboardSummary) {
                                listOf(
                                    GlobalDisplayItem(
                                        data = YtRoute.YOUTUBE_RECORD,
                                        id = "yt_record",
                                        title = "record/ — YouTube Record Studio & Smart Teleprompter",
                                        subtitle = "Amharic PDF Extraction, AI Recap Organizer, 1–5s Auto-Pause Teleprompter, Voice Enhancement & WAV/M4A Export",
                                        typeLabel = "Audio & Script",
                                        sizeLabel = "${dashboardSummary.youtubeRecordCount} scripts",
                                        sizeSortValue = dashboardSummary.youtubeRecordCount.toDouble(),
                                        dateLabel = "Studio",
                                        dateSortEpochMs = 2L
                                    ),
                                    GlobalDisplayItem(
                                        data = YtRoute.YOUTUBE_VIDEO_EDIT,
                                        id = "yt_video_edit",
                                        title = "video edit/ — Full 8-Track Video Editing Studio",
                                        subtitle = "Section Timeline (SE1–SE4+), Video + Overlay Ripple Engine, Color/FX, Keyframes & MP4 Export",
                                        typeLabel = "Video Editor",
                                        sizeLabel = "${dashboardSummary.youtubeVideoCount} projects",
                                        sizeSortValue = dashboardSummary.youtubeVideoCount.toDouble(),
                                        dateLabel = "Studio",
                                        dateSortEpochMs = 1L
                                    )
                                )
                            }
                            val ytRes = remember(ytItems, ytCfg) { applyDisplayFilterAndSort(ytItems, ytCfg) }

                            YtSectionHeader(
                                title = "YouTube Production Studio",
                                subtitle = "Script Teleprompter Recording & Multi-Track Timeline Editor"
                            )
                            GlobalSectionToolbar(
                                sectionKey = "youtube_hub",
                                sectionTitle = "YouTube Studio/",
                                config = ytCfg,
                                visibleCount = ytRes.visibleItems.size,
                                hiddenCount = ytRes.hiddenCount,
                                allowMultiSelect = false
                            )
                            GlobalCollectionContainer(
                                result = ytRes,
                                config = ytCfg,
                                modifier = Modifier.weight(1f),
                                onItemClick = { navigateTo(it.data) },
                                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(ytCtx, "youtube_hub", it.id) },
                                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(ytCtx, "youtube_hub", true) }
                            )
                        }
                        YtRoute.YOUTUBE_RECORD -> YouTubeRecordScreen(dao = dao)
                        YtRoute.YOUTUBE_VIDEO_EDIT -> YouTubeVideoEditScreen(dao = dao)

                        YtRoute.BANK_LIST -> BankVaultScreen(
                            app = app,
                            onSelectBank = { b ->
                                selectedBank = b
                                navigateTo(YtRoute.BANK_DETAIL)
                            }
                        )
                        YtRoute.BANK_DETAIL -> BankDetailScreen(
                            app = app,
                            initialBank = selectedBank,
                            onDeleted = {
                                selectedBank = null
                                route = YtRoute.BANK_LIST
                            }
                        )
                        YtRoute.ID_CARD -> IdCardVaultScreen(app = app)
                        YtRoute.EMAIL_LIST -> EmailManagerScreen(app = app)

                        YtRoute.GYM_HOME -> {
                            GymUpgradeRootScreen(
                                app = app,
                                dao = dao,
                                cardColor = c.surface,
                                accentColor = c.primary,
                                textMain = c.onBackground,
                                textMuted = c.textMuted,
                                outlineColor = c.border
                            )
                        }

                        YtRoute.PURCHASE_LIST -> PurchaseDomainScreen(dao = dao, domain = selectedPurchaseDomain)
                        YtRoute.ASBEZA -> AsbezaManagerScreen(dao = dao)
                        YtRoute.DAILY_SCHEDULE -> DailyScheduleManagerScreen(
                            dao = dao,
                            dailyUserName = userSettings.dailyUserName,
                            onSaveDailyUserName = { newName ->
                                onUpdateSettings(userSettings.copy(dailyUserName = newName))
                            }
                        )
                    }
                }

                // Full-Database Live Offline Search Overlay
                AnimatedVisibility(
                    visible = searchOpen,
                    enter = fadeIn(tween(animDuration)),
                    exit = fadeOut(tween(animDuration))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(c.background.copy(alpha = 0.98f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        YtSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search Database (DrawPlan, ቁጠባ, Recipes, Zoning, YouTube...)"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("ALL", "Servey", "ቅፅ", "Yibe", "YouTube", "System").forEach { cat ->
                                FilterChip(
                                    selected = searchCategory == cat,
                                    onClick = { searchCategory = cat },
                                    label = { Text(cat, fontSize = 12.sp) }
                                )
                            }
                        }

                        if (searchQuery.isBlank()) {
                            if (searchHistory.isNotEmpty()) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Search History", color = c.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    TextButton(onClick = {
                                        app.crypto.clearSearchHistory()
                                        searchHistory = emptyList()
                                    }) { Text("Clear", fontSize = 12.sp) }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    searchHistory.forEach { term ->
                                        AssistChip(
                                            onClick = { searchQuery = term },
                                            label = { Text(term, fontSize = 12.sp) }
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    "Type any Amharic or English keyword (minor typos supported offline). Note: Protected credentials like Bank PINs and passwords are excluded from search.",
                                    color = c.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                        } else if (isSearching) {
                            YtLoadingState(message = "Searching offline SQLite records...")
                        } else if (searchResults.isEmpty()) {
                            YtEmptyState(
                                icon = Icons.Default.SearchOff,
                                title = "No matching records found for \"$searchQuery\"",
                                subtitle = "Try another keyword or clear category filters."
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(searchResults, key = { it.id }) { res ->
                                    YtCard(
                                        onClick = {
                                            app.crypto.addSearchHistory(searchQuery)
                                            searchHistory = app.crypto.getSearchHistory()
                                            res.purchaseDomain?.let { dom -> selectedPurchaseDomain = dom }
                                            val target = YtRoute.values().firstOrNull { it.name == res.routeName } ?: YtRoute.ROOT
                                            navigateTo(target)
                                        }
                                    ) {
                                        Text(
                                            "${res.category} · ${res.subCategory}",
                                            color = c.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            highlightMatchText(res.title, searchQuery, c.primary),
                                            color = c.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        if (res.subtitle.isNotBlank()) {
                                            Text(
                                                highlightMatchText(res.subtitle, searchQuery, c.primary),
                                                color = c.textMuted,
                                                fontSize = 12.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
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
    }
}

@Composable
private fun DrawerGroupHeader(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val c = YtTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (expanded) c.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Text(title, color = c.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Icon(
            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = c.primary
        )
    }
}
