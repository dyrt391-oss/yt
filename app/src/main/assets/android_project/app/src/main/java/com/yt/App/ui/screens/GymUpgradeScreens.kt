package com.yt.App.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yt.App.YtApplication
import com.yt.App.data.GymDayEntity
import com.yt.App.data.GymExerciseEntity
import com.yt.App.data.GymMuscleGroupEntity
import com.yt.App.data.GymSessionEntity
import com.yt.App.data.GymSettingsEntity
import com.yt.App.data.YtDao
import com.yt.App.gym.ActiveWorkoutUiState
import com.yt.App.gym.CardioSprintDrill
import com.yt.App.gym.GymMergePreviewItem
import com.yt.App.gym.GymProgramUpgrade
import com.yt.App.gym.GymWorkoutType
import com.yt.App.gym.WorkoutEngine
import com.yt.App.gym.WorkoutPhase
import com.yt.App.gym.WorkoutStep
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GymDarkBg: Color @Composable get() = YtTheme.colors.background
private val GymSurface: Color @Composable get() = YtTheme.colors.surface
private val GymBorder: Color @Composable get() = YtTheme.colors.border
private val GymGreen: Color @Composable get() = YtTheme.colors.primary
private val GymGreenSoft: Color @Composable get() = YtTheme.colors.primaryBright
private val GymGreenTextDark: Color @Composable get() = YtTheme.colors.onPrimary
private val GymTextMain: Color @Composable get() = YtTheme.colors.onSurface
private val GymTextMuted: Color @Composable get() = YtTheme.colors.textMuted

private fun formatMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

@Composable
fun GymUpgradeRootScreen(
    app: YtApplication,
    dao: YtDao,
    cardColor: Color,
    accentColor: Color,
    textMain: Color,
    textMuted: Color,
    outlineColor: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("yt_gym_upgrade_v1", Context.MODE_PRIVATE) }

    val activeState by app.workoutEngine.state.collectAsState()
    val gymDays by dao.observeGymDays().collectAsState(initial = emptyList())
    val allExercises by dao.observeAllExercises().collectAsState(initial = emptyList())
    val gymSettings by dao.observeSettings().collectAsState(initial = GymSettingsEntity())
    val gymSessions by dao.observeSessions().collectAsState(initial = emptyList())

    var expandedManageDay by remember { mutableStateOf<String?>(null) }
    var dayMusclesMap by remember { mutableStateOf<Map<String, List<GymMuscleGroupEntity>>>(emptyMap()) }
    var pendingVideoExercise by remember { mutableStateOf<GymExerciseEntity?>(null) }
    var trimTargetExercise by remember { mutableStateOf<GymExerciseEntity?>(null) }
    var trimSourceUri by remember { mutableStateOf<Uri?>(null) }
    var editingExercisePair by remember { mutableStateOf<Pair<GymExerciseEntity, Boolean>?>(null) }
    var previewMediaExerciseId by remember { mutableStateOf<Long?>(null) }
    var mediaStatusMessage by remember { mutableStateOf<String?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val ex = pendingVideoExercise
        pendingVideoExercise = null
        if (uri != null && ex != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            trimTargetExercise = ex
            trimSourceUri = uri
            editingExercisePair = null
        }
    }

    LaunchedEffect(gymDays, allExercises) {
        val muscles = dao.getAllMuscles().sortedBy { it.sortOrder }
        dayMusclesMap = muscles.groupBy { it.dayName }
    }

    var activeTab by remember { mutableStateOf(if (activeState.phase != WorkoutPhase.IDLE) 2 else 0) }
    var selectedDayName by remember { mutableStateOf("Monday") }
    var selectedWeek by remember { mutableStateOf(prefs.getInt("week", 1).coerceIn(1, 2)) }
    var selectedWorkoutType by remember {
        mutableStateOf(
            if (selectedDayName == "Tuesday" || selectedDayName == "Friday") {
                GymWorkoutType.WORKOUT_B
            } else {
                GymWorkoutType.WORKOUT_A
            }
        )
    }
    var selectedRound by remember { mutableStateOf(1) }
    var setsMode by remember { mutableStateOf(prefs.getString("sets_mode", "balanced_90") ?: "balanced_90") }
    var autoPauseEnabled by remember { mutableStateOf(prefs.getBoolean("auto_pause", true)) }
    var waterGlasses by remember { mutableStateOf(prefs.getInt("water_glasses", 3).coerceIn(0, 20)) }
    var completedHighlightDay by remember { mutableStateOf<String?>(null) }

    var checkedKeys by remember {
        mutableStateOf(prefs.getStringSet("checked_keys", emptySet())?.toSet() ?: emptySet())
    }
    var warmUpDone by remember { mutableStateOf(false) }
    var coolDownDone by remember { mutableStateOf(false) }

    // Live Rest Countdown & Session Stopwatch
    var restSecondsLeft by remember { mutableStateOf(0) }
    var restTimerLabel by remember { mutableStateOf("") }
    var restTimerPaused by remember { mutableStateOf(false) }
    var sessionElapsedSec by remember { mutableStateOf(0) }
    var sessionClockRunning by remember { mutableStateOf(false) }

    // Non-destructive merge preview state
    var showMergePreview by remember { mutableStateOf(false) }
    var mergePreviewItems by remember { mutableStateOf<List<GymMergePreviewItem>>(emptyList()) }
    var mergeStatusMsg by remember { mutableStateOf<String?>(null) }

    var showStopConfirm by remember { mutableStateOf(false) }
    var isFullScreenSession by remember { mutableStateOf(activeState.phase != WorkoutPhase.IDLE) }
    var startNoticeMsg by remember { mutableStateOf<String?>(null) }
    var actualRepsInput by remember { mutableStateOf("") }
    var actualWeightInput by remember { mutableStateOf("") }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var savedDayPreviewPairs by remember { mutableStateOf<List<Pair<GymMuscleGroupEntity, List<GymExerciseEntity>>>>(emptyList()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                app.workoutEngine.syncWithWallClock()
                app.workoutEngine.resumeIfRestored()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(activeState.currentIndex, activeState.phase) {
        if (activeState.phase == WorkoutPhase.EXERCISE_RUNNING) {
            val st = activeState.steps.getOrNull(activeState.currentIndex)
            actualRepsInput = st?.exercise?.repsTarget ?: ""
            actualWeightInput = st?.exercise?.weightTarget ?: ""
        }
    }

    LaunchedEffect(selectedDayName, gymDays, allExercises) {
        val muscles = dao.getAllMuscles().filter { it.dayName == selectedDayName }.sortedBy { it.sortOrder }
        savedDayPreviewPairs = muscles.map { m -> m to dao.getExercisesForMuscle(m.id).sortedBy { it.number } }
            .filter { it.second.isNotEmpty() }
    }

    LaunchedEffect(restSecondsLeft, restTimerPaused) {
        if (restSecondsLeft > 0 && !restTimerPaused) {
            delay(1000L)
            restSecondsLeft = (restSecondsLeft - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(sessionClockRunning) {
        while (sessionClockRunning) {
            delay(1000L)
            sessionElapsedSec += 1
        }
    }

    LaunchedEffect(selectedDayName) {
        startNoticeMsg = null
        val spec = GymProgramUpgrade.weeklySchedule.firstOrNull { it.dayName == selectedDayName }
        if (spec?.workoutType == GymWorkoutType.WORKOUT_A) selectedWorkoutType = GymWorkoutType.WORKOUT_A
        else if (spec?.workoutType == GymWorkoutType.WORKOUT_B) selectedWorkoutType = GymWorkoutType.WORKOUT_B
    }

    fun isStrengthDayName(day: String): Boolean {
        return day == "Monday" || day == "Tuesday" || day == "Thursday" || day == "Friday"
    }

    fun startSavedDayWorkout(dayName: String, interleaveCircuit: Boolean = isStrengthDayName(dayName)) {
        if (activeState.phase != WorkoutPhase.IDLE) {
            isFullScreenSession = true
            return
        }
        scope.launch {
            val dayEntity = gymDays.firstOrNull { it.dayName == dayName }
            if (dayEntity?.isRestDay == true) {
                startNoticeMsg = "$dayName is marked as a Rest Day — Rest & recovery only."
                return@launch
            }
            val muscles = dao.getAllMuscles().filter { it.dayName == dayName }.sortedBy { it.sortOrder }
            val pairs = muscles.map { m -> m to dao.getExercisesForMuscle(m.id).sortedBy { it.number } }
            val savedTotal = pairs.sumOf { it.second.size }
            val finalPairs = if (savedTotal > 0) {
                pairs.filter { it.second.isNotEmpty() }
            } else if (dayName == "Wednesday") {
                listOf(
                    GymMuscleGroupEntity(id = -101L, dayName = "Wednesday", name = "Cardio & Stretching", sortOrder = 0) to
                        GymProgramUpgrade.wednesdayCardioPlan.mapIndexed { idx, dr ->
                            GymExerciseEntity(
                                id = -1000L - idx,
                                muscleGroupId = -101L,
                                name = dr.title,
                                number = idx + 1,
                                round = 1,
                                countdownTarget = if (idx == 0) 180 else if (idx == 1) 1200 else 600,
                                setsCount = 1,
                                repsTarget = dr.durationOrReps,
                                instructions = "${dr.instructionAmharic} · ${dr.restLabel}",
                                restSeconds = 45,
                                isTimed = true
                            )
                        }
                )
            } else if (dayName == "Saturday") {
                listOf(
                    GymMuscleGroupEntity(id = -102L, dayName = "Saturday", name = "Sprint & Agility", sortOrder = 0) to
                        GymProgramUpgrade.saturdaySprintPlan.mapIndexed { idx, dr ->
                            GymExerciseEntity(
                                id = -2000L - idx,
                                muscleGroupId = -102L,
                                name = dr.title,
                                number = idx + 1,
                                round = 1,
                                countdownTarget = if (idx == 0) 600 else if (idx == 3) 480 else 0,
                                setsCount = if (idx == 1) 5 else if (idx == 2) 4 else 1,
                                repsTarget = dr.durationOrReps,
                                instructions = "${dr.instructionAmharic} · ${dr.restLabel}",
                                restSeconds = if (idx == 1) 90 else if (idx == 2) 75 else 60,
                                isTimed = idx == 0 || idx == 3
                            )
                        }
                )
            } else {
                emptyList()
            }

            if (finalPairs.isEmpty()) {
                startNoticeMsg = "No exercises saved for $dayName yet. Use 'Preview Additions' -> 'Confirm Safe Append Only' or add exercises in Weekly Days."
                return@launch
            }
            val cfg = gymSettings ?: GymSettingsEntity()
            val roundsToRun = if (savedTotal > 0) (dayEntity?.rounds ?: cfg.defaultRounds).coerceAtLeast(1) else 1
            app.workoutEngine.startWorkout(
                dayName = dayName,
                rounds = roundsToRun,
                musclesWithExercises = finalPairs,
                prepSeconds = cfg.readySeconds.coerceAtLeast(10),
                restSeconds = cfg.restSeconds.coerceAtLeast(30),
                interleaveCircuit = interleaveCircuit && isStrengthDayName(dayName),
                roundRestSeconds = 120,
                weekOffset = if (selectedWeek == 2) 3 else 0
            )
            startNoticeMsg = null
            isFullScreenSession = true
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("End Active Workout?") },
            text = { Text("End the current workout session and clear the active timer?") },
            confirmButton = {
                Button(onClick = {
                    showStopConfirm = false
                    isFullScreenSession = false
                    app.workoutEngine.stop()
                }) { Text("Yes, End Workout") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showStopConfirm = false }) { Text("Keep Training") }
            }
        )
    }

    if (confirmAction != null) {
        val actionType = confirmAction
        val (dlgTitle, dlgBody, dlgBtn) = when (actionType) {
            "cancel_prep" -> Triple("Cancel Workout Preparation?", "Cancel before starting? No exercises will be logged.", "Yes, Cancel")
            "finish" -> Triple("Mark Exercise DONE?", "Save this exercise as completed and advance to rest / next step?", "Yes, DONE")
            "skip" -> Triple("Skip Current Exercise?", "Skip this exercise and move to the next scheduled exercise?", "Yes, Skip")
            "skip_rest" -> Triple("Skip Rest Time?", "Skip remaining rest time and prepare the next exercise?", "Yes, Skip Rest")
            "skip_round_rest" -> Triple("Start Next Round Early?", "Skip between-rounds rest and start Round ${activeState.currentRound + 1}?", "Yes, Start Round")
            else -> Triple("End Active Workout?", "End the current workout session and clear the active timer?", "Yes, End Workout")
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(dlgTitle) },
            text = { Text(dlgBody) },
            confirmButton = {
                Button(onClick = {
                    confirmAction = null
                    when (actionType) {
                        "cancel_prep", "end" -> {
                            isFullScreenSession = false
                            app.workoutEngine.stop()
                        }
                        "finish" -> app.workoutEngine.finishCurrentExerciseManually(actualRepsInput, actualWeightInput)
                        "skip", "skip_rest" -> app.workoutEngine.skipCurrentExercise()
                        "skip_round_rest" -> app.workoutEngine.startNextRound()
                    }
                }) { Text(dlgBtn) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmAction = null }) { Text("Keep Going") }
            }
        )
    }

    val activeTrimExercise = trimTargetExercise
    val activeTrimUri = trimSourceUri
    if (activeTrimExercise != null && activeTrimUri != null) {
        GymVideoTrimDialog(
            exercise = activeTrimExercise,
            sourceUri = activeTrimUri,
            onDismiss = {
                trimTargetExercise = null
                trimSourceUri = null
            },
            onSavedClip = { outFile, mimeType ->
                scope.launch {
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, activeTrimExercise.mediaUri)
                    dao.updateExercise(
                        activeTrimExercise.copy(
                            mediaUri = outFile.absolutePath,
                            mediaType = mimeType
                        )
                    )
                    mediaStatusMessage = "Saved 10s video clip for ${activeTrimExercise.name}."
                    trimTargetExercise = null
                    trimSourceUri = null
                    previewMediaExerciseId = activeTrimExercise.id
                }
            }
        )
    }

    val editingPair = editingExercisePair
    if (editingPair != null) {
        val (editEx, isNewEx) = editingPair
        GymExerciseEditorDialog(
            initialExercise = editEx,
            isNew = isNewEx,
            onDismiss = { editingExercisePair = null },
            onSave = { updated ->
                scope.launch {
                    if (isNewEx) {
                        dao.insertExercise(updated)
                        mediaStatusMessage = "Added exercise '${updated.name}'."
                    } else {
                        dao.updateExercise(updated)
                        mediaStatusMessage = "Updated '${updated.name}'."
                    }
                    editingExercisePair = null
                }
            },
            onRequestPickVideo = { updatedDraft ->
                scope.launch {
                    dao.updateExercise(updatedDraft)
                    pendingVideoExercise = updatedDraft
                    videoPickerLauncher.launch(arrayOf("video/*"))
                }
            },
            onRemoveVideo = { updatedDraft ->
                scope.launch {
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, updatedDraft.mediaUri)
                    val cleared = updatedDraft.copy(mediaUri = null, mediaType = null)
                    dao.updateExercise(cleared)
                    editingExercisePair = cleared to false
                    mediaStatusMessage = "Removed video from '${cleared.name}'."
                }
            }
        )
    }

    if (isFullScreenSession && activeState.phase != WorkoutPhase.IDLE) {
        WorkoutSessionFullScreenDialog(
            app = app,
            activeState = activeState,
            liveExercisesById = allExercises.associateBy { it.id },
            actualRepsInput = actualRepsInput,
            actualWeightInput = actualWeightInput,
            onRepsChange = { actualRepsInput = it },
            onWeightChange = { actualWeightInput = it },
            onMinimize = { isFullScreenSession = false },
            onConfirmAction = { confirmAction = it },
            onOpenNutritionForDay = { completedDay ->
                scope.launch { app.workoutEngine.finishAndSave() }
                selectedDayName = completedDay
                completedHighlightDay = completedDay
                isFullScreenSession = false
                activeTab = 1
            },
            onSaveAndHistory = {
                scope.launch { app.workoutEngine.finishAndSave() }
                isFullScreenSession = false
                activeTab = 2
            }
        )
    }

    val daySpec = GymProgramUpgrade.weeklySchedule.firstOrNull { it.dayName == selectedDayName }
        ?: GymProgramUpgrade.weeklySchedule.first()
    val isStrengthDay = daySpec.workoutType == GymWorkoutType.WORKOUT_A || daySpec.workoutType == GymWorkoutType.WORKOUT_B
    val savedDayEntity = gymDays.firstOrNull { it.dayName == selectedDayName }
    val dayIsRest = daySpec.workoutType == GymWorkoutType.FULL_REST || savedDayEntity?.isRestDay == true

    val rounds = remember(selectedWorkoutType, selectedWeek) {
        GymProgramUpgrade.getCircuitRounds(selectedWorkoutType, selectedWeek)
    }
    val timeBudget = remember(rounds, setsMode) {
        GymProgramUpgrade.calculateTimeBudget(rounds, setsMode)
    }
    val currentRoundObj = rounds.firstOrNull { it.roundNumber == selectedRound } ?: rounds.firstOrNull()

    val allCircuitKeys = remember(rounds, selectedWeek, selectedWorkoutType) {
        rounds.flatMap { r ->
            r.exercises.map { ex ->
                "w${selectedWeek}_${selectedWorkoutType.name}_r${r.roundNumber}_${ex.muscleGroup}_${ex.slotNumber}"
            }
        }
    }
    val checkedCount = allCircuitKeys.count { it in checkedKeys }

    fun savePrefs(nextChecked: Set<String> = checkedKeys, nextWeek: Int = selectedWeek, nextMode: String = setsMode) {
        prefs.edit()
            .putStringSet("checked_keys", nextChecked)
            .putInt("week", nextWeek)
            .putString("sets_mode", nextMode)
            .putBoolean("auto_pause", autoPauseEnabled)
            .putInt("water_glasses", waterGlasses)
            .apply()
    }

    fun startRest(seconds: Int, label: String) {
        restTimerLabel = label
        restSecondsLeft = seconds
        restTimerPaused = false
        if (!sessionClockRunning) sessionClockRunning = true
    }

    val gymDaysConfig by rememberSectionDisplayConfig(
        sectionKey = "yibe_gym_days",
        defaultViewMode = GlobalViewMode.DETAILED_LIST,
        defaultSortField = GlobalSortField.DATE,
        defaultSortDirection = GlobalSortDirection.ASCENDING
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section Header & Tab Strip
        item {
            Surface(
                color = GymDarkBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GymGreen.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("YIBE GYM · የ2 ሳምንት ፕሮግራም", color = GymGreenSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Organized Circuit Studio & Nutrition", color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                        Surface(
                            color = GymSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GymBorder)
                        ) {
                            Text(
                                "${sessionElapsedSec / 60}m ${sessionElapsedSec % 60}s",
                                color = GymGreenSoft,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = listOf(
                            Triple(0, "2-Wk Studio", Icons.Default.CalendarMonth),
                            Triple(1, "Food (ምግብ)", Icons.Default.Restaurant),
                            Triple(2, "Workout & Days", Icons.Default.FitnessCenter)
                        )
                        tabs.forEach { (idx, label, icon) ->
                            val selected = activeTab == idx
                            Surface(
                                color = if (selected) GymGreen.copy(alpha = 0.2f) else GymSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) GymGreen else GymBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeTab = idx }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Surface(
                                        color = if (selected) GymGreen else GymDarkBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                icon,
                                                contentDescription = label,
                                                tint = if (selected) GymGreenTextDark else GymGreenSoft,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        label,
                                        color = if (selected) GymGreenSoft else GymTextMain,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            // 1. Fitness Goals
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GymProgramUpgrade.goals.forEachIndexed { i, goal ->
                        Surface(
                            color = GymSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GymBorder),
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("0${i + 1}. ${goal.english} · ${goal.amharic}", color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(goal.focus, color = GymTextMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 2. Non-Destructive Sync Preview Box
            item {
                Surface(
                    color = GymDarkBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GymBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ነባሩ ፕሮግራምና History ሳይነኩ ይጠበቃሉ",
                                color = GymTextMain,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                scope.launch {
                                    mergePreviewItems = GymProgramUpgrade.previewMissingMerge(dao, gymDays)
                                    showMergePreview = !showMergePreview
                                    mergeStatusMsg = null
                                }
                            }) {
                                Text(if (showMergePreview) "Hide Preview" else "Preview Additions", color = GymGreenSoft, fontSize = 12.sp)
                            }
                        }
                        mergeStatusMsg?.let { msg ->
                            Text(msg, color = GymGreenSoft, fontSize = 12.sp)
                        }
                        if (showMergePreview) {
                            if (mergePreviewItems.isEmpty()) {
                                Text("ሁሉም የ2 ሳምንት Exercises በSQLite ዳታቤዝ ውስጥ ተሟልተዋል።", color = GymTextMuted, fontSize = 12.sp)
                            } else {
                                mergePreviewItems.forEach { p ->
                                    Text(
                                        "${p.dayName} (${p.timeWindow}): +${p.exercisesToAddCount} New · Preserved: ${p.existingPreservedCount}",
                                        color = GymTextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val added = GymProgramUpgrade.applyAdditiveMerge(dao, gymDays)
                                            showMergePreview = false
                                            mergeStatusMsg = "$added አዳዲስ Exercises በደህንነት ተጨምረዋል (ነባር መዝገቦች ተጠብቀዋል)።"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark)
                                ) {
                                    Text("Confirm Safe Append Only", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 3. 7-Day Preserved Schedule Selector
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GymProgramUpgrade.weeklySchedule.forEach { spec ->
                        val selected = spec.dayName == selectedDayName
                        Surface(
                            color = if (selected) GymGreen else GymSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) GymGreenSoft else GymBorder),
                            modifier = Modifier.clickable {
                                selectedDayName = spec.dayName
                                completedHighlightDay = null
                            }
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    "${spec.amharicDay} · ${spec.dayName.take(3)}",
                                    color = if (selected) GymGreenTextDark else GymTextMain,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    spec.timeWindow,
                                    color = if (selected) GymGreenTextDark else GymGreenSoft,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // 4. Visible Rest Timers Card
            item {
                Surface(
                    color = GymSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GymBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Rest Timers (የእረፍት ሰዓቶች)", color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Auto-Timer", color = GymTextMuted, fontSize = 11.sp)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = autoPauseEnabled,
                                    onCheckedChange = {
                                        autoPauseEnabled = it
                                        savePrefs()
                                    }
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { startRest(75, "Between Sets (60–90s)") }) {
                                Text("Sets: 60–90s", fontSize = 12.sp, color = GymGreenSoft)
                            }
                            OutlinedButton(onClick = { startRest(60, "Between Exercises (60s)") }) {
                                Text("Ex: 60s", fontSize = 12.sp, color = GymGreenSoft)
                            }
                            OutlinedButton(onClick = { startRest(120, "Between Rounds (2m)") }) {
                                Text("Round: 2m", fontSize = 12.sp, color = GymGreenSoft)
                            }
                            OutlinedButton(onClick = { startRest(150, "Heavy Compound (2–3m)") }) {
                                Text("Compound: 2–3m", fontSize = 12.sp, color = GymGreenSoft)
                            }
                        }

                        if (restSecondsLeft > 0) {
                            Surface(
                                color = GymDarkBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(2.dp, GymGreen),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(restTimerLabel, color = GymGreenSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("${restSecondsLeft}s", color = GymTextMain, fontSize = 26.sp, fontWeight = FontWeight.Black)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { restTimerPaused = !restTimerPaused }) {
                                            Text(if (restTimerPaused) "Resume" else "Pause", color = GymTextMain)
                                        }
                                        Button(
                                            onClick = { restSecondsLeft = 0 },
                                            colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark)
                                        ) {
                                            Text("Done", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Main Day Program Card + Automated Workout Entry
            item {
                Surface(
                    color = GymSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GymGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${daySpec.amharicDay} · ${daySpec.timeWindow}", color = GymGreenSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(daySpec.titleAmharic, color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(daySpec.notesAmharic, color = GymTextMuted, fontSize = 12.sp)

                        if (activeState.phase != WorkoutPhase.IDLE) {
                            Button(
                                onClick = { isFullScreenSession = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("CONTINUE WORKOUT (${activeState.dayName ?: ""} · R${activeState.currentRound}/${activeState.totalRounds})", fontWeight = FontWeight.ExtraBold)
                            }
                        } else if (!dayIsRest) {
                            Button(
                                onClick = { startSavedDayWorkout(selectedDayName, isStrengthDay) },
                                colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("START TODAY WORKOUT", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { activeTab = 1 },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Rest Day · View Sunday Nutrition (ምግብ)", color = GymGreenSoft, fontWeight = FontWeight.Bold)
                            }
                        }

                        val savedExCount = savedDayPreviewPairs.sumOf { it.second.size }
                        if (!dayIsRest && savedExCount > 0) {
                            Surface(
                                color = GymDarkBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GymBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Saved Program (${selectedDayName}): ${savedDayPreviewPairs.size} Muscle(s) · $savedExCount Exercise(s) · ${(savedDayEntity?.rounds ?: 3)} Round(s)",
                                        color = GymGreenSoft,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    savedDayPreviewPairs.forEach { (mg, exs) ->
                                        Text(
                                            "${mg.name}: ${exs.joinToString(", ") { e -> "${e.name} (${e.setsCount}×${e.repsTarget.ifBlank { "${e.countdownTarget}s" }})" }}",
                                            color = GymTextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        startNoticeMsg?.let { msg ->
                            Text(msg, color = YtTheme.colors.warning, fontSize = 12.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { sessionClockRunning = !sessionClockRunning },
                                colors = ButtonDefaults.buttonColors(containerColor = GymDarkBg, contentColor = GymGreenSoft)
                            ) {
                                Text(if (sessionClockRunning) "Pause Clock" else "Start Clock")
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        val doneCount = if (isStrengthDay) maxOf(checkedCount, 1) else 3
                                        dao.insertSession(
                                            GymSessionEntity(
                                                dayName = selectedDayName,
                                                completedAt = System.currentTimeMillis(),
                                                durationSeconds = if (sessionElapsedSec > 0) sessionElapsedSec else timeBudget.totalMinutes * 60,
                                                roundsCompleted = if (isStrengthDay) 3 else 1,
                                                exercisesCompleted = doneCount
                                            )
                                        )
                                        sessionClockRunning = false
                                        restSecondsLeft = 0
                                        completedHighlightDay = selectedDayName
                                        activeTab = 1
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GymDarkBg, contentColor = GymTextMain)
                            ) {
                                Text("Quick Log Done", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (isStrengthDay) {
                // Week 1 / Week 2 + Workout A / B + 90-Min Time Budget
                item {
                    Surface(
                        color = GymDarkBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GymBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1 to "Week 1 (Ex 1–3)", 2 to "Week 2 (Ex 4–6)").forEach { (wk, label) ->
                                    FilterChip(
                                        selected = selectedWeek == wk,
                                        onClick = {
                                            selectedWeek = wk
                                            savePrefs(nextWeek = wk)
                                        },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GymGreen,
                                            selectedLabelColor = GymGreenTextDark
                                        )
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    GymWorkoutType.WORKOUT_A to "Workout A",
                                    GymWorkoutType.WORKOUT_B to "Workout B"
                                ).forEach { (wt, label) ->
                                    FilterChip(
                                        selected = selectedWorkoutType == wt,
                                        onClick = { selectedWorkoutType = wt },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GymGreen,
                                            selectedLabelColor = GymGreenTextDark
                                        )
                                    )
                                }
                            }

                            Text(
                                "90-Min Budget: ${timeBudget.warmUpMinutes}m Warm-up + ${timeBudget.roundsMinutes}m Rounds/Rest + ${timeBudget.coolDownMinutes}m Cool-down = ${timeBudget.totalMinutes} min",
                                color = if (timeBudget.within90MinBudget) GymGreenSoft else YtTheme.colors.warning,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("balanced_90" to "Balanced", "2_sets" to "2 Sets", "3_sets" to "3 Sets").forEach { (id, lbl) ->
                                    FilterChip(
                                        selected = setsMode == id,
                                        onClick = {
                                            setsMode = id
                                            savePrefs(nextMode = id)
                                        },
                                        label = { Text(lbl, fontSize = 12.sp) }
                                    )
                                }
                            }

                            // Warm-up & Cool-down
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = warmUpDone,
                                    onClick = { warmUpDone = !warmUpDone },
                                    label = { Text("10m Warm-up", fontSize = 12.sp) }
                                )
                                FilterChip(
                                    selected = coolDownDone,
                                    onClick = { coolDownDone = !coolDownDone },
                                    label = { Text("5–10m Cool-down", fontSize = 12.sp) }
                                )
                            }

                            val progressFrac = if (allCircuitKeys.isNotEmpty()) {
                                checkedCount.toFloat() / allCircuitKeys.size.toFloat()
                            } else 0f
                            Text("Circuit Progress: $checkedCount / ${allCircuitKeys.size}", color = GymTextMain, fontSize = 12.sp)
                            LinearProgressIndicator(
                                progress = { progressFrac.coerceIn(0f, 1f) },
                                color = GymGreen,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (1..3).forEach { r ->
                                    FilterChip(
                                        selected = selectedRound == r,
                                        onClick = { selectedRound = r },
                                        label = { Text("Round $r") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GymGreen,
                                            selectedLabelColor = GymGreenTextDark
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Round Interleaved Exercises
                if (currentRoundObj != null) {
                    items(currentRoundObj.exercises) { ex ->
                        val exKey = "w${selectedWeek}_${selectedWorkoutType.name}_r${currentRoundObj.roundNumber}_${ex.muscleGroup}_${ex.slotNumber}"
                        val isDone = exKey in checkedKeys
                        val setsCount = when (setsMode) {
                            "2_sets" -> 2
                            "3_sets" -> 3
                            else -> ex.defaultSets
                        }
                        Surface(
                            color = if (isDone) YtTheme.colors.successContainer else GymSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isDone) GymGreen else GymBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isDone,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) checkedKeys + exKey else checkedKeys - exKey
                                            checkedKeys = next
                                            savePrefs(nextChecked = next)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = GymGreen, checkmarkColor = GymGreenTextDark)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${ex.muscleGroup}${if (ex.isHeavyCompound) " · Heavy Compound" else ""}",
                                            color = GymGreenSoft,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(ex.name, color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(ex.amharicCue, color = GymTextMuted, fontSize = 12.sp)
                                    }
                                }
                                Text(
                                    "$setsCount Sets (${ex.setsLabel}) × ${ex.repsTarget} · Set Rest ${if (ex.isHeavyCompound) "120–180s" else "60–90s"} · Ex Rest 60s",
                                    color = GymTextMain,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { startRest(ex.restBetweenSetsSeconds, "Set Rest (${ex.muscleGroup})") }) {
                                        Text("Set Rest ${ex.restBetweenSetsSeconds}s", color = GymGreenSoft, fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = { startRest(ex.restAfterExerciseSeconds, "Next Exercise Rest") }) {
                                        Text("Next Ex ${ex.restAfterExerciseSeconds}s", color = GymTextMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (daySpec.workoutType == GymWorkoutType.CARDIO_STRETCH) {
                items(GymProgramUpgrade.wednesdayCardioPlan) { drill ->
                    DrillCard(drill)
                }
            } else if (daySpec.workoutType == GymWorkoutType.SPRINT_AGILITY) {
                items(GymProgramUpgrade.saturdaySprintPlan) { drill ->
                    DrillCard(drill)
                }
            } else {
                item {
                    Surface(
                        color = GymSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GymBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("እሁድ — ሙሉ እረፍት (Full Rest Day)", color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("የጡንቻ እድገትና ማገገም የሚከናወነው በእረፍት ቀን ነው፤ በቂ ውሃ እና የቤት ምግብ ይውሰዱ።", color = GymTextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        } else if (activeTab == 1) {
            // POST-WORKOUT AMHARIC HOME NUTRITION
            if (completedHighlightDay != null) {
                item {
                    Surface(
                        color = YtTheme.colors.successContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GymGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Workout ተጠናቋል! የዛሬው ($completedHighlightDay) ከስፖርት በኋላ የቤት ምግብ ከታች ቀርቧል።",
                            color = GymGreenSoft,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(14.dp),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GymProgramUpgrade.weeklySchedule.forEach { spec ->
                        FilterChip(
                            selected = spec.dayName == selectedDayName,
                            onClick = { selectedDayName = spec.dayName },
                            label = { Text(spec.amharicDay) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GymGreen,
                                selectedLabelColor = GymGreenTextDark
                            )
                        )
                    }
                }
            }

            val meal = GymProgramUpgrade.postWorkoutNutritionByDay[selectedDayName]
            if (meal != null) {
                item {
                    Surface(
                        color = GymSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GymGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(meal.amharicDay, color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(meal.workoutFocusAmharic, color = GymTextMuted, fontSize = 12.sp)
                            HorizontalDivider(color = GymBorder)
                            Text("ዋና የቤት ምግብ", color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(meal.mainMealAmharic, color = GymTextMain, fontSize = 14.sp)
                            Text("ተጨማሪ እና መጠጥ", color = GymGreenSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(meal.snackAndDrinkAmharic, color = GymTextMain, fontSize = 14.sp)
                            Text("የውሃ ማስታወሻ: ${meal.hydrationReminderAmharic}", color = GymGreenSoft, fontSize = 13.sp)
                            Text(meal.timingNoteAmharic, color = GymTextMuted, fontSize = 12.sp)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ውሃ: $waterGlasses ብርጭቆ (${waterGlasses * 250} ml)", color = GymTextMain, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        waterGlasses = (waterGlasses - 1).coerceAtLeast(0)
                                        savePrefs()
                                    }) { Text("-") }
                                    Button(
                                        onClick = {
                                            waterGlasses = (waterGlasses + 1).coerceAtMost(20)
                                            savePrefs()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark)
                                    ) { Text("+") }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // EXISTING WORKOUT ENGINE & WEEKLY DAYS & HISTORY (100% PRESERVED)
            item {
                Text("GYM Weekly Plan & Automated Workout Engine", fontWeight = FontWeight.Bold, color = textMain)
            }

            if (activeState.phase != WorkoutPhase.IDLE) {
                item {
                    val phaseColor = when (activeState.phase) {
                        WorkoutPhase.PREPARATION -> Color(0xFF3B82F6)
                        WorkoutPhase.EXERCISE_RUNNING -> Color(0xFF22C55E)
                        WorkoutPhase.EXERCISE_DONE -> Color(0xFF10B981)
                        WorkoutPhase.RESTING, WorkoutPhase.NEXT_EXERCISE -> Color(0xFFF97316)
                        WorkoutPhase.ROUND_COMPLETED, WorkoutPhase.NEXT_ROUND -> Color(0xFFA855F7)
                        WorkoutPhase.WORKOUT_COMPLETED -> accentColor
                        WorkoutPhase.IDLE -> accentColor
                    }
                    val step = activeState.steps.getOrNull(activeState.currentIndex)
                    val nextStep = activeState.steps.getOrNull(activeState.currentIndex + 1)
                    Surface(
                        color = cardColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, phaseColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "${activeState.dayName ?: ""} · ROUND ${activeState.currentRound}/${activeState.totalRounds} · ${activeState.phase.name}",
                                color = phaseColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (activeState.phase == WorkoutPhase.WORKOUT_COMPLETED) {
                                Text("WORKOUT COMPLETED!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = textMain)
                                Text(
                                    "Completed: ${activeState.completedStepIndices.size} · Skipped: ${activeState.skippedStepIndices.size} · Duration: ${activeState.elapsedActiveSeconds}s",
                                    color = textMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val completedDay = activeState.dayName ?: selectedDayName
                                        scope.launch { app.workoutEngine.finishAndSave() }
                                        selectedDayName = completedDay
                                        completedHighlightDay = completedDay
                                        activeTab = 1
                                    }) {
                                        Text("Save & View Food")
                                    }
                                    OutlinedButton(onClick = { scope.launch { app.workoutEngine.finishAndSave() } }) {
                                        Text("Done")
                                    }
                                }
                            } else if (activeState.phase == WorkoutPhase.ROUND_COMPLETED) {
                                Text("ROUND ${activeState.currentRound} COMPLETED", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = phaseColor)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { app.workoutEngine.startNextRound() }) {
                                        Text("ROUND ${activeState.currentRound + 1} START")
                                    }
                                    OutlinedButton(onClick = { showStopConfirm = true }) {
                                        Text("Stop Workout")
                                    }
                                }
                            } else {
                                if (step != null) {
                                    Text(
                                        if (activeState.phase == WorkoutPhase.RESTING) "REST" else "Exercise ${step.exerciseIndexInRound}/${step.exercisesPerRound}: ${step.exercise.name} · Round ${step.round}",
                                        fontWeight = FontWeight.Bold,
                                        color = textMain
                                    )
                                }
                                Text(
                                    when (activeState.phase) {
                                        WorkoutPhase.EXERCISE_DONE -> "DONE"
                                        WorkoutPhase.PREPARATION -> "${activeState.secondsRemaining}"
                                        WorkoutPhase.EXERCISE_RUNNING -> {
                                            if (activeState.phaseTotalSeconds > 0) formatMmSs(activeState.secondsRemaining)
                                            else "Elapsed ${formatMmSs(activeState.exerciseElapsedSeconds)}"
                                        }
                                        else -> formatMmSs(activeState.secondsRemaining)
                                    },
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Black,
                                    color = phaseColor
                                )
                                val totalSec = activeState.phaseTotalSeconds.coerceAtLeast(1)
                                LinearProgressIndicator(
                                    progress = { ((totalSec - activeState.secondsRemaining).toFloat() / totalSec.toFloat()).coerceIn(0f, 1f) },
                                    color = phaseColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (nextStep != null) {
                                    Text("Next: ${nextStep.exercise.name} (Round ${nextStep.round})", color = textMuted)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { isFullScreenSession = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark)
                                    ) {
                                        Text("Open Full Screen", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(onClick = { app.workoutEngine.togglePause() }) {
                                        Text(if (activeState.isPaused) "Resume" else "Pause")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        confirmAction = if (activeState.phase == WorkoutPhase.RESTING || activeState.phase == WorkoutPhase.NEXT_EXERCISE) {
                                            "skip_rest"
                                        } else {
                                            "skip"
                                        }
                                    }) {
                                        Text(if (activeState.phase == WorkoutPhase.RESTING) "Skip Rest" else "Skip Ex")
                                    }
                                    OutlinedButton(onClick = { showStopConfirm = true }) {
                                        Text("End Workout")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            mediaStatusMessage?.let { status ->
                item {
                    Surface(
                        color = Color(0xFF142D1E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GymGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(status, color = GymGreenSoft, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { mediaStatusMessage = null }) {
                                Text("OK", color = GymTextMain, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            item {
                val gymDayItems = remember(gymDays, dayMusclesMap, allExercises) {
                    gymDays.mapIndexed { idx, d ->
                        val musclesForDay = dayMusclesMap[d.dayName].orEmpty()
                        val exCountForDay = musclesForDay.sumOf { mg -> allExercises.count { it.muscleGroupId == mg.id } }
                        val videoCountForDay = musclesForDay.sumOf { mg ->
                            allExercises.count { it.muscleGroupId == mg.id && !it.mediaUri.isNullOrBlank() }
                        }
                        val sub = when {
                            d.isRestDay -> "Full Rest Day"
                            d.dayName == "Wednesday" -> "Cardio & Stretching Recovery"
                            d.dayName == "Saturday" -> "Sprint & Agility Training"
                            else -> "${d.rounds} rounds · $exCountForDay exercises · $videoCountForDay video(s)"
                        }
                        GlobalDisplayItem(
                            data = d,
                            id = "gymday_${d.dayName}",
                            title = d.dayName,
                            subtitle = sub,
                            typeLabel = if (d.isRestDay) "Rest" else "Gym",
                            sizeLabel = "$exCountForDay ex",
                            sizeSortValue = exCountForDay.toDouble(),
                            dateLabel = "Day ${idx + 1}",
                            dateSortEpochMs = idx.toLong(),
                            isHighlighted = expandedManageDay == d.dayName
                        )
                    }
                }
                val gymDayResult = remember(gymDayItems, gymDaysConfig) {
                    applyDisplayFilterAndSort(gymDayItems, gymDaysConfig)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlobalSectionToolbar(
                        sectionKey = "yibe_gym_days",
                        sectionTitle = "GYM · Weekly Schedule",
                        config = gymDaysConfig,
                        visibleCount = gymDayResult.visibleItems.size,
                        hiddenCount = gymDayResult.hiddenCount,
                        allowMultiSelect = false
                    )
                    if (gymDaysConfig.viewMode != GlobalViewMode.DETAILED_LIST) {
                        GlobalCollectionContainer(
                            result = gymDayResult,
                            config = gymDaysConfig,
                            scrollable = false,
                            emptyTitle = "No Training Days Visible",
                            onItemClick = { item ->
                                val d = item.data
                                selectedDayName = d.dayName
                                if (d.isRestDay) {
                                    activeTab = 1
                                } else {
                                    expandedManageDay = if (expandedManageDay == d.dayName) null else d.dayName
                                    GlobalDisplayStore.setViewMode(context, "yibe_gym_days", GlobalViewMode.DETAILED_LIST)
                                }
                            },
                            onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_gym_days", it.id) },
                            onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_gym_days", true) },
                            customRowActions = { item ->
                                val d = item.data
                                val dayStrength = isStrengthDayName(d.dayName)
                                if (!d.isRestDay) {
                                    Button(
                                        onClick = {
                                            selectedDayName = d.dayName
                                            startSavedDayWorkout(d.dayName, dayStrength)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (activeState.phase != WorkoutPhase.IDLE) "CONT" else "START",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        )
                    } else if (gymDayResult.visibleItems.isEmpty()) {
                        GlobalCollectionContainer(
                            result = gymDayResult,
                            config = gymDaysConfig,
                            scrollable = false,
                            emptyTitle = "No Training Days Visible",
                            onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_gym_days", true) }
                        )
                    }
                }
            }

            if (gymDaysConfig.viewMode == GlobalViewMode.DETAILED_LIST) {
                val visibleDetailedDays = applyDisplayFilterAndSort(
                    gymDays.mapIndexed { idx, d ->
                        val musclesForDay = dayMusclesMap[d.dayName].orEmpty()
                        val exCountForDay = musclesForDay.sumOf { mg -> allExercises.count { it.muscleGroupId == mg.id } }
                        GlobalDisplayItem(
                            data = d,
                            id = "gymday_${d.dayName}",
                            title = d.dayName,
                            sizeSortValue = exCountForDay.toDouble(),
                            dateSortEpochMs = idx.toLong()
                        )
                    },
                    gymDaysConfig
                ).visibleItems
                items(visibleDetailedDays, key = { it.id }) { item ->
                val d = item.data
                val dayStrength = isStrengthDayName(d.dayName)
                val musclesForDay = dayMusclesMap[d.dayName].orEmpty()
                val exCountForDay = musclesForDay.sumOf { mg -> allExercises.count { it.muscleGroupId == mg.id } }
                val videoCountForDay = musclesForDay.sumOf { mg ->
                    allExercises.count { it.muscleGroupId == mg.id && !it.mediaUri.isNullOrBlank() }
                }
                val isExpanded = expandedManageDay == d.dayName

                Surface(
                    color = cardColor,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isExpanded) GymGreen else outlineColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.dayName, fontWeight = FontWeight.Bold, color = textMain)
                                Text(
                                    when {
                                        d.isRestDay -> "Full Rest Day"
                                        d.dayName == "Wednesday" -> "Cardio & Stretching Recovery"
                                        d.dayName == "Saturday" -> "Sprint & Agility Training"
                                        else -> "${d.rounds} rounds · $exCountForDay exercises · $videoCountForDay video(s)"
                                    },
                                    color = textMuted,
                                    fontSize = 12.sp
                                )
                            }
                            if (!d.isRestDay) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        expandedManageDay = if (isExpanded) null else d.dayName
                                    }) {
                                        Text(if (isExpanded) "Hide" else "Exercises", fontSize = 11.sp, color = GymGreenSoft)
                                    }
                                    Button(
                                        onClick = {
                                            selectedDayName = d.dayName
                                            startSavedDayWorkout(d.dayName, dayStrength)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark)
                                    ) {
                                        Text(
                                            if (activeState.phase != WorkoutPhase.IDLE) "CONTINUE" else "START",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(onClick = {
                                    selectedDayName = d.dayName
                                    activeTab = 1
                                }) {
                                    Text("Rest Nutrition", fontSize = 11.sp, color = GymGreenSoft)
                                }
                            }
                        }

                        if (isExpanded && !d.isRestDay) {
                            HorizontalDivider(color = outlineColor)
                            if (musclesForDay.isEmpty()) {
                                Text(
                                    "No muscle groups saved for ${d.dayName} yet. Use 'Preview Additions' on the Studio tab or tap below to add a group.",
                                    color = textMuted,
                                    fontSize = 12.sp
                                )
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        dao.insertMuscle(GymMuscleGroupEntity(dayName = d.dayName, name = "General Training", sortOrder = 0))
                                    }
                                }) {
                                    Text("+ Add Muscle Group", color = GymGreenSoft, fontSize = 12.sp)
                                }
                            } else {
                                musclesForDay.forEach { mg ->
                                    val exList = allExercises.filter { it.muscleGroupId == mg.id }.sortedBy { it.number }
                                    Surface(
                                        color = GymDarkBg,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, GymBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${mg.name} (${exList.size})",
                                                    color = GymGreenSoft,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                                TextButton(onClick = {
                                                    val nextNum = (exList.maxOfOrNull { it.number } ?: 0) + 1
                                                    editingExercisePair = GymExerciseEntity(
                                                        muscleGroupId = mg.id,
                                                        name = "",
                                                        number = nextNum,
                                                        round = 1,
                                                        countdownTarget = 0,
                                                        setsCount = 3,
                                                        repsTarget = "10-12 Reps",
                                                        restSeconds = 60,
                                                        isTimed = false
                                                    ) to true
                                                }) {
                                                    Text("+ Add Ex", color = GymGreenSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            exList.forEach { ex ->
                                                val hasMedia = !ex.mediaUri.isNullOrBlank()
                                                val showInlinePlayer = previewMediaExerciseId == ex.id
                                                Surface(
                                                    color = GymSurface,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, if (hasMedia) GymGreen.copy(alpha = 0.55f) else GymBorder),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Row(
                                                            Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(Modifier.weight(1f)) {
                                                                Text("#${ex.number} ${ex.name}", color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                                Text(
                                                                    "${ex.setsCount} sets · ${ex.repsTarget.ifBlank { "${ex.countdownTarget}s" }} · Rest ${ex.restSeconds}s" +
                                                                        if (hasMedia) " · 10s Video Attached" else "",
                                                                    color = if (hasMedia) GymGreenSoft else GymTextMuted,
                                                                    fontSize = 11.sp
                                                                )
                                                            }
                                                            IconButton(onClick = { editingExercisePair = ex to false }) {
                                                                Icon(Icons.Default.Edit, contentDescription = "Edit Exercise", tint = GymGreenSoft)
                                                            }
                                                        }

                                                        Row(
                                                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Button(
                                                                onClick = {
                                                                    pendingVideoExercise = ex
                                                                    videoPickerLauncher.launch(arrayOf("video/*"))
                                                                },
                                                                colors = ButtonDefaults.buttonColors(
                                                                    containerColor = YtTheme.colors.primaryContainer,
                                                                    contentColor = YtTheme.colors.onPrimaryContainer
                                                                ),
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                            ) {
                                                                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                                                                Spacer(Modifier.width(4.dp))
                                                                Text(if (hasMedia) "Replace 10s Video" else "Import 10s Video", fontSize = 11.sp)
                                                            }
                                                            if (hasMedia) {
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        previewMediaExerciseId = if (showInlinePlayer) null else ex.id
                                                                    },
                                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                                ) {
                                                                    Text(if (showInlinePlayer) "Hide Video" else "Play Video", color = GymGreenSoft, fontSize = 11.sp)
                                                                }
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        scope.launch {
                                                                            SafeMediaImportManager.deleteManagedFileIfOwned(context, ex.mediaUri)
                                                                            dao.updateExercise(ex.copy(mediaUri = null, mediaType = null))
                                                                            if (previewMediaExerciseId == ex.id) previewMediaExerciseId = null
                                                                            mediaStatusMessage = "Removed video from ${ex.name}."
                                                                        }
                                                                    },
                                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                                ) {
                                                                    Text("Remove", color = YtTheme.colors.error, fontSize = 11.sp)
                                                                }
                                                            }
                                                        }

                                                        if (showInlinePlayer && hasMedia) {
                                                            ExerciseVideoPlayerBox(
                                                                exerciseId = ex.id,
                                                                mediaUri = ex.mediaUri,
                                                                mediaType = ex.mediaType,
                                                                autoPlay = true,
                                                                compact = true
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
            }
            }

            if (gymSessions.isNotEmpty()) {
                item {
                    val gymHistConfig by rememberSectionDisplayConfig(sectionKey = "yibe_gym_history")
                    val gymHistItems = remember(gymSessions) {
                        gymSessions.mapIndexed { idx, s ->
                            val title = "${s.dayName} · ${s.roundsCompleted} rds · ${s.exercisesCompleted} ex"
                            val sub = buildString {
                                if (s.setsCompleted > 0) append("${s.setsCompleted} sets")
                                if (s.repsSummary.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(s.repsSummary)
                                }
                                if (s.weightSummary.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Weights: ${s.weightSummary}")
                                }
                            }
                            GlobalDisplayItem(
                                data = s,
                                id = "gymsess_${s.id}",
                                title = title,
                                subtitle = sub.ifBlank { "Workout completed" },
                                typeLabel = "Gym Session",
                                sizeLabel = formatMmSs(s.durationSeconds),
                                sizeSortValue = s.durationSeconds.toDouble(),
                                dateLabel = "#${idx + 1}",
                                dateSortEpochMs = s.id
                            )
                        }
                    }
                    val gymHistResult = remember(gymHistItems, gymHistConfig) {
                        applyDisplayFilterAndSort(gymHistItems, gymHistConfig)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Recent Workout History (${gymSessions.size})", fontWeight = FontWeight.Bold, color = textMain)
                        GlobalSectionToolbar(
                            sectionKey = "yibe_gym_history",
                            sectionTitle = "GYM · Workout History",
                            config = gymHistConfig,
                            visibleCount = gymHistResult.visibleItems.size,
                            hiddenCount = gymHistResult.hiddenCount,
                            allowMultiSelect = false
                        )
                        GlobalCollectionContainer(
                            result = gymHistResult,
                            config = gymHistConfig,
                            scrollable = false,
                            emptyTitle = "No Workout Sessions Visible",
                            onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_gym_history", it.id) },
                            onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_gym_history", true) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutSessionFullScreenDialog(
    app: YtApplication,
    activeState: ActiveWorkoutUiState,
    liveExercisesById: Map<Long, GymExerciseEntity>,
    actualRepsInput: String,
    actualWeightInput: String,
    onRepsChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onMinimize: () -> Unit,
    onConfirmAction: (String) -> Unit,
    onOpenNutritionForDay: (String) -> Unit,
    onSaveAndHistory: () -> Unit
) {
    val rawStep: WorkoutStep? = activeState.steps.getOrNull(activeState.currentIndex)
    val currentStep: WorkoutStep? = rawStep?.let { st ->
        val fresh = liveExercisesById[st.exercise.id]
        if (fresh != null) st.copy(exercise = fresh) else st
    }
    val nextStep: WorkoutStep? = activeState.steps.getOrNull(activeState.currentIndex + 1)?.let { st ->
        val fresh = liveExercisesById[st.exercise.id]
        if (fresh != null) st.copy(exercise = fresh) else st
    }
    val totalPlanned = activeState.steps.size.coerceAtLeast(1)
    val overallPct = (((activeState.completedStepIndices.size + activeState.skippedStepIndices.size).toFloat() / totalPlanned.toFloat()) * 100f)
        .toInt().coerceIn(0, 100)

    var autoNavSeconds by remember(activeState.phase) {
        mutableStateOf(if (activeState.phase == WorkoutPhase.WORKOUT_COMPLETED) 5 else -1)
    }

    LaunchedEffect(activeState.phase, autoNavSeconds) {
        if (activeState.phase == WorkoutPhase.WORKOUT_COMPLETED && autoNavSeconds > 0) {
            delay(1000L)
            autoNavSeconds -= 1
        } else if (activeState.phase == WorkoutPhase.WORKOUT_COMPLETED && autoNavSeconds == 0) {
            autoNavSeconds = -1
            onOpenNutritionForDay(activeState.dayName ?: "Monday")
        }
    }

    val phaseColor = when (activeState.phase) {
        WorkoutPhase.PREPARATION -> Color(0xFF3B82F6)
        WorkoutPhase.EXERCISE_RUNNING -> GymGreen
        WorkoutPhase.EXERCISE_DONE -> YtTheme.colors.success
        WorkoutPhase.RESTING, WorkoutPhase.NEXT_EXERCISE -> Color(0xFFF97316)
        WorkoutPhase.ROUND_COMPLETED, WorkoutPhase.NEXT_ROUND -> Color(0xFFA855F7)
        WorkoutPhase.WORKOUT_COMPLETED -> GymGreen
        WorkoutPhase.IDLE -> GymGreen
    }

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = GymDarkBg,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Bar + Live Session Progress Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${activeState.dayName ?: "Workout"} · ROUND ${activeState.currentRound}/${activeState.totalRounds}",
                            color = GymGreenSoft,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            buildString {
                                if (currentStep != null) {
                                    append("${currentStep.muscleName} · ${currentStep.exercise.name}")
                                    append(" · Set ${activeState.currentSet}/${currentStep.exercise.setsCount.coerceAtLeast(1)}")
                                }
                            },
                            color = GymTextMain,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Completed: ${activeState.completedStepIndices.size}/$totalPlanned ($overallPct%) · Elapsed: ${formatMmSs(activeState.elapsedActiveSeconds)}",
                            color = GymTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(onClick = onMinimize) {
                        Text("Minimize", color = GymTextMain, fontSize = 12.sp)
                    }
                }

                LinearProgressIndicator(
                    progress = { (overallPct / 100f).coerceIn(0f, 1f) },
                    color = GymGreen,
                    modifier = Modifier.fillMaxWidth()
                )

                if (activeState.isPaused && activeState.phase != WorkoutPhase.WORKOUT_COMPLETED) {
                    Surface(
                        color = YtTheme.colors.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, YtTheme.colors.warning),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("WORKOUT PAUSED — Timer Frozen", color = YtTheme.colors.warning, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Button(
                                onClick = { app.workoutEngine.togglePause() },
                                colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.warning, contentColor = YtTheme.colors.onPrimary)
                            ) {
                                Text("RESUME", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                when (activeState.phase) {
                    WorkoutPhase.WORKOUT_COMPLETED -> {
                        val completionTitle = WorkoutEngine.completionBannerTitle(activeState.dayName, activeState.sessionKind)
                        Surface(
                            color = YtTheme.colors.primaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(2.dp, GymGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(completionTitle, color = GymTextMain, fontWeight = FontWeight.Black, fontSize = 22.sp)
                                Text("${activeState.dayName ?: ""} · Date: ${activeState.workoutDateIso.ifBlank { "Today" }}", color = GymGreenSoft, fontSize = 13.sp)
                                Text("Total Workout Time: ${formatMmSs(activeState.elapsedActiveSeconds)}", color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "Rounds: ${maxOf(activeState.completedRounds.size, activeState.totalRounds)} · Exercises: ${activeState.completedStepIndices.size}/$totalPlanned · Sets: ${activeState.totalSetsCompletedAll}" +
                                        if (activeState.totalRepsCompletedAll > 0) " · Reps: ${activeState.totalRepsCompletedAll}" else "",
                                    color = GymGreenSoft,
                                    fontSize = 13.sp
                                )
                                if (activeState.weightRecords.isNotEmpty()) {
                                    Text(
                                        "Weights: ${activeState.weightRecords.joinToString(" · ")}",
                                        color = GymTextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                if (autoNavSeconds > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Opening Post-Workout Food in ${autoNavSeconds}s...", color = GymGreenSoft, fontSize = 12.sp)
                                        TextButton(onClick = { autoNavSeconds = -1 }) {
                                            Text("Cancel", color = YtTheme.colors.warning, fontSize = 12.sp)
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        autoNavSeconds = -1
                                        onOpenNutritionForDay(activeState.dayName ?: "Monday")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("View Post-Workout Food (ምግብ)", fontWeight = FontWeight.ExtraBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        autoNavSeconds = -1
                                        onSaveAndHistory()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save & View History", color = GymTextMain)
                                }
                            }
                        }
                    }

                    WorkoutPhase.PREPARATION -> {
                        val prepStep = currentStep
                        val isNewRoundLead = prepStep != null && prepStep.round > 1 && prepStep.exerciseIndexInRound == 1
                        Surface(
                            color = Color(0xFF3B82F6).copy(alpha = if (YtTheme.colors.isDark) 0.14f else 0.08f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(2.dp, phaseColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (prepStep != null) {
                                    if (isNewRoundLead) {
                                        Text(
                                            "ROUND ${prepStep.round} STARTING",
                                            color = Color(0xFF9333EA),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp
                                        )
                                    }
                                    Text(
                                        "ROUND ${prepStep.round}/${activeState.totalRounds} · ${prepStep.muscleName.uppercase()} — ${prepStep.exercise.name}",
                                        color = GymTextMain,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                                Text("STARTING IN", color = phaseColor, fontWeight = FontWeight.Black, fontSize = 15.sp)
                                Text("${activeState.secondsRemaining}", color = phaseColor, fontWeight = FontWeight.Black, fontSize = 76.sp)
                                val prepTotal = activeState.phaseTotalSeconds.coerceAtLeast(1)
                                LinearProgressIndicator(
                                    progress = { ((prepTotal - activeState.secondsRemaining).toFloat() / prepTotal.toFloat()).coerceIn(0f, 1f) },
                                    color = phaseColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (currentStep != null) {
                                    Surface(
                                        color = GymSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "Muscle: ${currentStep.muscleName} · Exercise #${currentStep.exercise.number}",
                                                color = phaseColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val meta = buildString {
                                                append("Sets: ${currentStep.exercise.setsCount.coerceAtLeast(1)}")
                                                if (currentStep.exercise.repsTarget.isNotBlank()) append(" · Reps: ${currentStep.exercise.repsTarget}")
                                                if (currentStep.exercise.weightTarget.isNotBlank()) append(" · Weight: ${currentStep.exercise.weightTarget}")
                                                if (currentStep.exercise.isTimed && currentStep.exercise.countdownTarget > 0) {
                                                    append(" · Duration: ${formatMmSs(currentStep.exercise.countdownTarget)}")
                                                }
                                            }
                                            Text(meta, color = GymTextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            if (currentStep.exercise.instructions.isNotBlank()) {
                                                Text(currentStep.exercise.instructions, color = GymTextMuted, fontSize = 12.sp)
                                            }
                                            val prepMedia = currentStep.exercise.mediaUri
                                            if (!prepMedia.isNullOrBlank()) {
                                                ExerciseVideoPlayerBox(
                                                    exerciseId = currentStep.exercise.id,
                                                    mediaUri = prepMedia,
                                                    mediaType = currentStep.exercise.mediaType,
                                                    autoPlay = false,
                                                    compact = true,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { app.workoutEngine.skipPreparation() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6), contentColor = Color.White),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Start Now", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { app.workoutEngine.togglePause() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (activeState.isPaused) "Resume" else "Pause", color = GymTextMain)
                                    }
                                    OutlinedButton(
                                        onClick = { onConfirmAction("cancel_prep") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("End", color = YtTheme.colors.error)
                                    }
                                }
                            }
                        }
                    }

                    WorkoutPhase.RESTING, WorkoutPhase.NEXT_EXERCISE -> {
                        Surface(
                            color = Color(0xFFF97316).copy(alpha = if (YtTheme.colors.isDark) 0.14f else 0.09f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(2.dp, phaseColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("REST TIME", color = phaseColor, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                Text(formatMmSs(activeState.secondsRemaining), color = phaseColor, fontWeight = FontWeight.Black, fontSize = 64.sp)
                                val restTotal = activeState.phaseTotalSeconds.coerceAtLeast(1)
                                LinearProgressIndicator(
                                    progress = { ((restTotal - activeState.secondsRemaining).toFloat() / restTotal.toFloat()).coerceIn(0f, 1f) },
                                    color = phaseColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (nextStep != null) {
                                    Surface(
                                        color = GymSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("Next · Round ${nextStep.round} · ${nextStep.muscleName}", color = GymGreenSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Text("#${nextStep.exercise.number} ${nextStep.exercise.name}", color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            val nextMeta = buildString {
                                                append("${nextStep.exercise.setsCount.coerceAtLeast(1)} Sets")
                                                if (nextStep.exercise.repsTarget.isNotBlank()) append(" · ${nextStep.exercise.repsTarget}")
                                                if (nextStep.exercise.weightTarget.isNotBlank()) append(" · ${nextStep.exercise.weightTarget}")
                                            }
                                            Text(nextMeta, color = GymTextMuted, fontSize = 11.sp)
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { app.workoutEngine.togglePause() }, modifier = Modifier.weight(1f)) {
                                        Text(if (activeState.isPaused) "Resume" else "Pause", color = GymTextMain)
                                    }
                                    OutlinedButton(onClick = { app.workoutEngine.addRestSeconds(30) }, modifier = Modifier.weight(1f)) {
                                        Text("+30s Rest", color = phaseColor)
                                    }
                                    OutlinedButton(onClick = { app.workoutEngine.resetRestTimer() }, modifier = Modifier.weight(1f)) {
                                        Text("Reset", color = GymTextMuted)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onConfirmAction("skip_rest") },
                                        colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("SKIP REST", fontWeight = FontWeight.ExtraBold)
                                    }
                                    OutlinedButton(onClick = { onConfirmAction("end") }, modifier = Modifier.weight(1f)) {
                                        Text("END WORKOUT", color = YtTheme.colors.error, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    WorkoutPhase.ROUND_COMPLETED, WorkoutPhase.NEXT_ROUND -> {
                        val nextRoundFirstStep = activeState.steps.firstOrNull { it.round == activeState.currentRound + 1 }
                        Surface(
                            color = Color(0xFFA855F7).copy(alpha = if (YtTheme.colors.isDark) 0.14f else 0.09f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(2.dp, phaseColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "ROUND ${activeState.currentRound} IS DONE",
                                    color = phaseColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 20.sp
                                )
                                Text(
                                    "ROUND ${activeState.currentRound + 1} STARTING IN",
                                    color = phaseColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(formatMmSs(activeState.secondsRemaining), color = phaseColor, fontWeight = FontWeight.Black, fontSize = 58.sp)
                                if (nextRoundFirstStep != null) {
                                    Text(
                                        "Next: ${nextRoundFirstStep.muscleName} — ${nextRoundFirstStep.exercise.name}",
                                        color = GymTextMain,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { app.workoutEngine.togglePause() }, modifier = Modifier.weight(1f)) {
                                        Text(if (activeState.isPaused) "Resume" else "Pause", color = GymTextMain)
                                    }
                                    OutlinedButton(onClick = { app.workoutEngine.addRestSeconds(30) }, modifier = Modifier.weight(1f)) {
                                        Text("+30s Rest", color = phaseColor)
                                    }
                                    OutlinedButton(onClick = { app.workoutEngine.resetRestTimer() }, modifier = Modifier.weight(1f)) {
                                        Text("Reset", color = GymTextMuted)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onConfirmAction("skip_round_rest") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA855F7), contentColor = Color.White),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("SKIP REST · ROUND ${activeState.currentRound + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = { onConfirmAction("end") }) {
                                        Text("END WORKOUT", color = YtTheme.colors.error, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // EXERCISE_RUNNING | EXERCISE_DONE
                        val targetSets = (currentStep?.exercise?.setsCount ?: 1).coerceAtLeast(1)
                        val isFinalSet = activeState.currentSet >= targetSets
                        val isTimed = currentStep != null &&
                            (currentStep.exercise.isTimed || (currentStep.exercise.repsTarget.isBlank() && currentStep.exercise.countdownTarget > 0))
                        Surface(
                            color = YtTheme.colors.successContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(2.dp, phaseColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "ROUND ${activeState.currentRound}/${activeState.totalRounds} · ${currentStep?.muscleName ?: ""}",
                                        color = GymGreenSoft,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "Set ${activeState.currentSet}/$targetSets (${activeState.completedSetsInStep} done)",
                                        color = YtTheme.colors.success,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Text(
                                    "#${currentStep?.exercise?.number ?: 1} ${currentStep?.exercise?.name ?: "Exercise"}",
                                    color = GymTextMain,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp
                                )
                                if (currentStep != null) {
                                    if (currentStep.exercise.instructions.isNotBlank()) {
                                        Text(currentStep.exercise.instructions, color = GymTextMuted, fontSize = 12.sp)
                                    }

                                    val targetsLine = buildString {
                                        append("Muscle: ${currentStep.muscleName}")
                                        append(" · Sets: $targetSets")
                                        if (currentStep.exercise.repsTarget.isNotBlank()) append(" · Reps: ${currentStep.exercise.repsTarget}")
                                        if (currentStep.exercise.weightTarget.isNotBlank()) append(" · Weight: ${currentStep.exercise.weightTarget}")
                                        if (isTimed && currentStep.exercise.countdownTarget > 0) {
                                            append(" · Duration: ${formatMmSs(currentStep.exercise.countdownTarget)}")
                                        }
                                    }
                                    Text(targetsLine, color = YtTheme.colors.success, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                                    val stepMedia = currentStep.exercise.mediaUri
                                    if (!stepMedia.isNullOrBlank()) {
                                        ExerciseVideoPlayerBox(
                                            exerciseId = currentStep.exercise.id,
                                            mediaUri = stepMedia,
                                            mediaType = currentStep.exercise.mediaType,
                                            autoPlay = activeState.phase == WorkoutPhase.EXERCISE_RUNNING && !activeState.isPaused,
                                            compact = false
                                        )
                                    }
                                }

                                if (isTimed && activeState.phaseTotalSeconds > 0) {
                                    Text(
                                        if (activeState.phase == WorkoutPhase.EXERCISE_DONE) "DONE" else formatMmSs(activeState.secondsRemaining),
                                        color = GymGreenSoft,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 54.sp
                                    )
                                    LinearProgressIndicator(
                                        progress = { ((activeState.phaseTotalSeconds - activeState.secondsRemaining).toFloat() / activeState.phaseTotalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                                        color = GymGreen,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Text(
                                        "Elapsed: ${formatMmSs(activeState.exerciseElapsedSeconds)}",
                                        color = GymGreenSoft,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 26.sp
                                    )
                                }

                                if (activeState.timerReachedZeroNotice) {
                                    Text(
                                        "Timer reached 00:00 — complete remaining sets (${activeState.completedSetsInStep}/$targetSets) or tap DONE!",
                                        color = YtTheme.colors.warning,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (activeState.phase == WorkoutPhase.EXERCISE_RUNNING) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = actualRepsInput,
                                            onValueChange = onRepsChange,
                                            label = { Text("Reps") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = actualWeightInput,
                                            onValueChange = onWeightChange,
                                            label = { Text("Weight (opt)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (isFinalSet) {
                                        Button(
                                            onClick = { app.workoutEngine.completeCurrentSet(actualRepsInput, actualWeightInput) },
                                            colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                            modifier = Modifier.fillMaxWidth().height(52.dp)
                                        ) {
                                            Text("DONE", fontWeight = FontWeight.Black, fontSize = 16.sp)
                                        }
                                    } else {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { app.workoutEngine.completeCurrentSet(actualRepsInput, actualWeightInput) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GymGreen, contentColor = GymGreenTextDark),
                                                modifier = Modifier.weight(1.4f).height(50.dp)
                                            ) {
                                                Text("COMPLETE SET ${activeState.currentSet}/$targetSets", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                            }
                                            Button(
                                                onClick = { onConfirmAction("finish") },
                                                colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.secondary, contentColor = YtTheme.colors.onSecondary),
                                                modifier = Modifier.weight(0.9f).height(50.dp)
                                            ) {
                                                Text("DONE", fontWeight = FontWeight.Black, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { app.workoutEngine.previousExercise() },
                                        enabled = activeState.currentIndex > 0,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Prev", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { app.workoutEngine.togglePause() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (activeState.isPaused) "RESUME" else "PAUSE", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { app.workoutEngine.restartCurrentExercise() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Restart", fontSize = 11.sp)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onConfirmAction("skip") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("SKIP EX", fontSize = 11.sp, color = GymGreenSoft)
                                    }
                                    OutlinedButton(
                                        onClick = { onConfirmAction("end") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("END WORKOUT", fontSize = 11.sp, color = YtTheme.colors.error)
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
private fun DrillCard(drill: CardioSprintDrill) {
    Surface(
        color = GymSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GymBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(drill.title, color = GymTextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("${drill.durationOrReps} · ${drill.restLabel}", color = GymGreenSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(drill.instructionAmharic, color = GymTextMuted, fontSize = 12.sp)
        }
    }
}
