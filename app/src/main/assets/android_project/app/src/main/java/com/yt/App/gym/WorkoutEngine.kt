package com.yt.App.gym

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.yt.App.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WorkoutPhase {
    IDLE,
    PREPARATION,
    EXERCISE_RUNNING,
    EXERCISE_DONE,
    RESTING,
    NEXT_EXERCISE,
    ROUND_COMPLETED,
    NEXT_ROUND,
    WORKOUT_COMPLETED
}

data class WorkoutStep(
    val stepIndex: Int,
    val round: Int,
    val exerciseIndexInRound: Int,
    val exercisesPerRound: Int,
    val muscleName: String,
    val exercise: GymExerciseEntity
)

data class WorkoutExerciseLog(
    val stepIndex: Int,
    val round: Int,
    val exerciseName: String,
    val muscleName: String,
    val status: String,
    val durationSeconds: Int,
    val setsCompleted: Int = 0,
    val actualReps: String = "",
    val actualWeight: String = ""
)

data class ActiveWorkoutUiState(
    val dayName: String? = null,
    val sessionKind: String = "STRENGTH",
    val programId: String? = null,
    val workoutDateIso: String = "",
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val restKind: String = "EXERCISE",
    val steps: List<WorkoutStep> = emptyList(),
    val currentIndex: Int = 0,
    val currentRound: Int = 1,
    val totalRounds: Int = 3,
    val exercisesPerRound: Int = 0,
    val currentSet: Int = 1,
    val completedSetsInStep: Int = 0,
    val totalSetsCompletedAll: Int = 0,
    val totalRepsCompletedAll: Int = 0,
    val weightRecords: List<String> = emptyList(),
    val secondsRemaining: Int = 0,
    val phaseTotalSeconds: Int = 0,
    val phaseEndsAtMs: Long = 0L,
    val exerciseElapsedSeconds: Int = 0,
    val timerReachedZeroNotice: Boolean = false,
    val isPaused: Boolean = false,
    val startedAtMs: Long = 0L,
    val elapsedActiveSeconds: Int = 0,
    val prepSeconds: Int = 10,
    val restSeconds: Int = 60,
    val roundRestSeconds: Int = 120,
    val completedStepIndices: Set<Int> = emptySet(),
    val skippedStepIndices: Set<Int> = emptySet(),
    val exerciseLogs: List<WorkoutExerciseLog> = emptyList(),
    val completedRounds: Set<Int> = emptySet(),
    val historyRecorded: Boolean = false
)

class WorkoutEngine(private val dao: YtDao, private val context: Context? = null) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    @Volatile
    private var recordedSessionStartedAtGuard: Long = -1L

    private val _state = MutableStateFlow(loadSnapshot() ?: ActiveWorkoutUiState())
    val state: StateFlow<ActiveWorkoutUiState> = _state.asStateFlow()

    companion object {
        fun sessionKindForDay(dayName: String?): String {
            return when (dayName) {
                "Wednesday" -> "RECOVERY"
                "Saturday" -> "SPRINT"
                "Sunday" -> "REST"
                else -> "STRENGTH"
            }
        }

        fun completionBannerTitle(dayName: String?, sessionKind: String = sessionKindForDay(dayName)): String {
            return when (sessionKind) {
                "RECOVERY" -> "RECOVERY SESSION DONE!"
                "SPRINT" -> "SPRINT & AGILITY SESSION DONE!"
                else -> "TODAY WORKOUT DONE!"
            }
        }
    }

    private fun isTimedPhase(phase: WorkoutPhase): Boolean {
        return phase == WorkoutPhase.PREPARATION ||
            phase == WorkoutPhase.EXERCISE_RUNNING ||
            phase == WorkoutPhase.EXERCISE_DONE ||
            phase == WorkoutPhase.RESTING ||
            phase == WorkoutPhase.NEXT_EXERCISE ||
            phase == WorkoutPhase.ROUND_COMPLETED ||
            phase == WorkoutPhase.NEXT_ROUND
    }

    private fun parseFirstInt(text: String): Int {
        val m = Regex("\\d+").find(text) ?: return 0
        return m.value.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    private fun playCueToneAndVibrate() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
            scope.launch {
                delay(280L)
                runCatching { tg.release() }
            }
        }
        val ctx = context ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(180L)
                }
            }
        }
    }

    fun startWorkout(
        dayName: String,
        rounds: Int,
        musclesWithExercises: List<Pair<GymMuscleGroupEntity, List<GymExerciseEntity>>>,
        prepSeconds: Int = 10,
        restSeconds: Int = 60,
        interleaveCircuit: Boolean = false,
        roundRestSeconds: Int = 120,
        weekOffset: Int = 0
    ) {
        if (_state.value.phase != WorkoutPhase.IDLE) return

        val safeRounds = rounds.coerceAtLeast(1)
        val sortedMuscles = musclesWithExercises.sortedBy { it.first.sortOrder }
        val steps = mutableListOf<WorkoutStep>()

        if (interleaveCircuit) {
            for (r in 1..safeRounds) {
                val roundItems = mutableListOf<Pair<String, GymExerciseEntity>>()
                for ((muscle, exercises) in sortedMuscles) {
                    val sortedEx = exercises.sortedBy { it.number }
                    if (sortedEx.isEmpty()) continue
                    val targetIdx = weekOffset + (r - 1)
                    val picked = sortedEx.getOrNull(targetIdx)
                        ?: sortedEx.drop(weekOffset).firstOrNull { it.round == r }
                        ?: sortedEx.firstOrNull { it.round == r }
                        ?: if (sortedEx.size == 1) sortedEx.first() else sortedEx.getOrNull((r - 1) % sortedEx.size)
                    if (picked != null) {
                        roundItems.add(muscle.name to picked)
                    }
                }
                val perRound = roundItems.size
                roundItems.forEachIndexed { idx, (muscleName, ex) ->
                    steps.add(
                        WorkoutStep(
                            stepIndex = steps.size,
                            round = r,
                            exerciseIndexInRound = idx + 1,
                            exercisesPerRound = perRound,
                            muscleName = muscleName,
                            exercise = ex
                        )
                    )
                }
            }
            if (steps.isEmpty()) return
        } else {
            val template = mutableListOf<Pair<String, GymExerciseEntity>>()
            for ((muscle, exercises) in sortedMuscles) {
                for (ex in exercises.sortedBy { it.number }) {
                    template.add(muscle.name to ex)
                }
            }
            if (template.isEmpty()) return

            val perRound = template.size
            for (r in 1..safeRounds) {
                template.forEachIndexed { idx, (muscleName, ex) ->
                    steps.add(
                        WorkoutStep(
                            stepIndex = steps.size,
                            round = r,
                            exerciseIndexInRound = idx + 1,
                            exercisesPerRound = perRound,
                            muscleName = muscleName,
                            exercise = ex
                        )
                    )
                }
            }
        }

        val perRound = steps.count { it.round == 1 }.coerceAtLeast(1)
        val safePrep = prepSeconds.coerceAtLeast(1)
        val safeRest = restSeconds.coerceAtLeast(5)
        val safeRoundRest = roundRestSeconds.coerceAtLeast(10)
        val nowMs = System.currentTimeMillis()
        val dateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
        val sessionKind = sessionKindForDay(dayName)
        recordedSessionStartedAtGuard = -1L

        tickerJob?.cancel()
        val next = ActiveWorkoutUiState(
            dayName = dayName,
            sessionKind = sessionKind,
            programId = "${dayName}_program",
            workoutDateIso = dateIso,
            phase = WorkoutPhase.PREPARATION,
            restKind = "EXERCISE",
            steps = steps,
            currentIndex = 0,
            currentRound = 1,
            totalRounds = safeRounds,
            exercisesPerRound = perRound,
            currentSet = 1,
            completedSetsInStep = 0,
            secondsRemaining = safePrep,
            phaseTotalSeconds = safePrep,
            phaseEndsAtMs = nowMs + safePrep * 1000L,
            isPaused = false,
            startedAtMs = nowMs,
            elapsedActiveSeconds = 0,
            prepSeconds = safePrep,
            restSeconds = safeRest,
            roundRestSeconds = safeRoundRest
        )
        _state.value = next
        persistSnapshot(next)
        ensureTickerRunning()
    }

    fun resumeIfRestored() {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.IDLE && curr.phase != WorkoutPhase.WORKOUT_COMPLETED) {
            syncWithWallClock()
            if (!_state.value.isPaused) {
                ensureTickerRunning()
            }
        }
    }

    fun syncWithWallClock(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.isPaused || curr.phaseEndsAtMs <= 0L || curr.phase == WorkoutPhase.IDLE || curr.phase == WorkoutPhase.WORKOUT_COMPLETED) {
            return
        }
        val remMs = curr.phaseEndsAtMs - nowMs
        val updated = if (remMs > 0L) {
            val newRem = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            val diff = (curr.secondsRemaining - newRem).coerceAtLeast(0)
            curr.copy(secondsRemaining = newRem, elapsedActiveSeconds = curr.elapsedActiveSeconds + diff)
        } else {
            val missed = (curr.secondsRemaining - 1).coerceAtLeast(0)
            tickOneSecond(curr.copy(secondsRemaining = 1, elapsedActiveSeconds = curr.elapsedActiveSeconds + missed), nowMs)
        }
        if (updated != curr) {
            _state.value = updated
            persistSnapshot(updated)
            if (updated.phase == WorkoutPhase.WORKOUT_COMPLETED && !updated.historyRecorded) {
                scope.launch { recordCompletedSession(updated) }
            }
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _state.value
                if (current.isPaused || !isTimedPhase(current.phase)) {
                    continue
                }
                val updated = tickOneSecond(current)
                if ((updated.phase == WorkoutPhase.PREPARATION && current.phase == WorkoutPhase.RESTING) ||
                    (updated.phase == WorkoutPhase.PREPARATION && current.phase == WorkoutPhase.ROUND_COMPLETED) ||
                    updated.phase == WorkoutPhase.EXERCISE_DONE ||
                    updated.phase == WorkoutPhase.WORKOUT_COMPLETED
                ) {
                    playCueToneAndVibrate()
                }
                _state.value = updated
                persistSnapshot(updated)
                if (updated.phase == WorkoutPhase.WORKOUT_COMPLETED && !updated.historyRecorded) {
                    recordCompletedSession(updated)
                }
            }
        }
    }

    private fun startExerciseState(
        current: ActiveWorkoutUiState,
        step: WorkoutStep,
        nowMs: Long,
        nextElapsed: Int
    ): ActiveWorkoutUiState {
        val isTimed = step.exercise.isTimed || (step.exercise.repsTarget.isBlank() && step.exercise.countdownTarget > 0)
        val target = if (isTimed && step.exercise.countdownTarget > 0) step.exercise.countdownTarget else 0
        return current.copy(
            phase = WorkoutPhase.EXERCISE_RUNNING,
            currentSet = current.currentSet.coerceAtLeast(1),
            secondsRemaining = target,
            phaseTotalSeconds = target,
            phaseEndsAtMs = if (target > 0) nowMs + target * 1000L else 0L,
            exerciseElapsedSeconds = 0,
            timerReachedZeroNotice = false,
            elapsedActiveSeconds = nextElapsed
        )
    }

    private fun afterExerciseCompletedState(
        current: ActiveWorkoutUiState,
        step: WorkoutStep,
        nowMs: Long,
        nextElapsed: Int
    ): ActiveWorkoutUiState {
        val isLastInRound = step.exerciseIndexInRound >= step.exercisesPerRound
        if (!isLastInRound) {
            val rest = (if (step.exercise.restSeconds > 0) step.exercise.restSeconds else current.restSeconds).coerceAtLeast(5)
            return current.copy(
                phase = WorkoutPhase.RESTING,
                restKind = "EXERCISE",
                secondsRemaining = rest,
                phaseTotalSeconds = rest,
                phaseEndsAtMs = nowMs + rest * 1000L,
                elapsedActiveSeconds = nextElapsed
            )
        }
        val doneRounds = current.completedRounds + step.round
        return if (step.round < current.totalRounds) {
            val roundRest = current.roundRestSeconds.coerceAtLeast(10)
            current.copy(
                phase = WorkoutPhase.ROUND_COMPLETED,
                restKind = "ROUND",
                secondsRemaining = roundRest,
                phaseTotalSeconds = roundRest,
                phaseEndsAtMs = nowMs + roundRest * 1000L,
                elapsedActiveSeconds = nextElapsed,
                completedRounds = doneRounds
            )
        } else {
            current.copy(
                phase = WorkoutPhase.WORKOUT_COMPLETED,
                secondsRemaining = 0,
                phaseTotalSeconds = 0,
                phaseEndsAtMs = 0L,
                elapsedActiveSeconds = nextElapsed,
                completedRounds = doneRounds
            )
        }
    }

    fun tickOneSecond(current: ActiveWorkoutUiState, nowMs: Long = System.currentTimeMillis()): ActiveWorkoutUiState {
        if (current.isPaused || !isTimedPhase(current.phase)) return current
        val nextElapsed = current.elapsedActiveSeconds + 1

        val step = current.steps.getOrNull(current.currentIndex)
            ?: return current.copy(phase = WorkoutPhase.WORKOUT_COMPLETED, secondsRemaining = 0, phaseEndsAtMs = 0L)

        // Rep-based exercise without countdown duration tracks elapsed time until sets / DONE pressed
        if (current.phase == WorkoutPhase.EXERCISE_RUNNING && current.phaseTotalSeconds == 0) {
            return current.copy(
                elapsedActiveSeconds = nextElapsed,
                exerciseElapsedSeconds = current.exerciseElapsedSeconds + 1
            )
        }

        if (current.secondsRemaining > 1) {
            return current.copy(
                secondsRemaining = current.secondsRemaining - 1,
                elapsedActiveSeconds = nextElapsed,
                exerciseElapsedSeconds = if (current.phase == WorkoutPhase.EXERCISE_RUNNING) {
                    current.exerciseElapsedSeconds + 1
                } else {
                    current.exerciseElapsedSeconds
                }
            )
        }

        return when (current.phase) {
            WorkoutPhase.PREPARATION -> startExerciseState(current, step, nowMs, nextElapsed)
            WorkoutPhase.EXERCISE_RUNNING -> {
                val targetSets = step.exercise.setsCount.coerceAtLeast(1)
                if (current.completedSetsInStep + 1 < targetSets) {
                    current.copy(
                        secondsRemaining = 0,
                        phaseEndsAtMs = 0L,
                        timerReachedZeroNotice = true,
                        elapsedActiveSeconds = nextElapsed,
                        exerciseElapsedSeconds = current.exerciseElapsedSeconds + 1
                    )
                } else {
                    val repsCnt = parseFirstInt(step.exercise.repsTarget)
                    val updatedLogs = current.exerciseLogs.filter { it.stepIndex != step.stepIndex } +
                        WorkoutExerciseLog(
                            stepIndex = step.stepIndex,
                            round = step.round,
                            exerciseName = step.exercise.name,
                            muscleName = step.muscleName,
                            status = "completed",
                            durationSeconds = step.exercise.countdownTarget,
                            setsCompleted = targetSets,
                            actualReps = step.exercise.repsTarget,
                            actualWeight = step.exercise.weightTarget
                        )
                    current.copy(
                        phase = WorkoutPhase.EXERCISE_DONE,
                        secondsRemaining = 2,
                        phaseTotalSeconds = 2,
                        phaseEndsAtMs = nowMs + 2000L,
                        completedSetsInStep = targetSets,
                        totalSetsCompletedAll = current.totalSetsCompletedAll + 1,
                        totalRepsCompletedAll = current.totalRepsCompletedAll + repsCnt,
                        elapsedActiveSeconds = nextElapsed,
                        completedStepIndices = current.completedStepIndices + step.stepIndex,
                        skippedStepIndices = current.skippedStepIndices - step.stepIndex,
                        exerciseLogs = updatedLogs
                    )
                }
            }
            WorkoutPhase.EXERCISE_DONE -> afterExerciseCompletedState(current, step, nowMs, nextElapsed)
            WorkoutPhase.RESTING, WorkoutPhase.NEXT_EXERCISE -> enterNextExercise(current, nowMs).copy(elapsedActiveSeconds = nextElapsed)
            WorkoutPhase.ROUND_COMPLETED, WorkoutPhase.NEXT_ROUND -> startNextRoundState(current, nowMs).copy(elapsedActiveSeconds = nextElapsed)
            else -> current
        }
    }

    fun completeCurrentSet(actualReps: String = "", actualWeight: String = "", nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.EXERCISE_RUNNING) return
        val step = curr.steps.getOrNull(curr.currentIndex) ?: return

        val targetSets = step.exercise.setsCount.coerceAtLeast(1)
        val nextCompletedSets = curr.completedSetsInStep + 1
        val repsStr = actualReps.ifBlank { step.exercise.repsTarget }
        val weightStr = actualWeight.ifBlank { step.exercise.weightTarget }
        val repsCnt = parseFirstInt(repsStr)
        val nextWeights = if (actualWeight.isNotBlank()) {
            curr.weightRecords + "${step.exercise.name}: ${actualWeight.trim()}"
        } else {
            curr.weightRecords
        }

        val updated = if (nextCompletedSets < targetSets) {
            val isTimed = step.exercise.isTimed || (step.exercise.repsTarget.isBlank() && step.exercise.countdownTarget > 0)
            val target = if (isTimed && step.exercise.countdownTarget > 0) step.exercise.countdownTarget else 0
            curr.copy(
                completedSetsInStep = nextCompletedSets,
                currentSet = nextCompletedSets + 1,
                totalSetsCompletedAll = curr.totalSetsCompletedAll + 1,
                totalRepsCompletedAll = curr.totalRepsCompletedAll + repsCnt,
                weightRecords = nextWeights,
                secondsRemaining = target,
                phaseTotalSeconds = target,
                phaseEndsAtMs = if (target > 0 && !curr.isPaused) nowMs + target * 1000L else 0L,
                timerReachedZeroNotice = false
            )
        } else {
            val logs = curr.exerciseLogs.filter { it.stepIndex != step.stepIndex } +
                WorkoutExerciseLog(
                    stepIndex = step.stepIndex,
                    round = step.round,
                    exerciseName = step.exercise.name,
                    muscleName = step.muscleName,
                    status = "completed",
                    durationSeconds = curr.exerciseElapsedSeconds.coerceAtLeast(1),
                    setsCompleted = nextCompletedSets,
                    actualReps = repsStr,
                    actualWeight = weightStr
                )
            val marked = curr.copy(
                completedSetsInStep = nextCompletedSets,
                totalSetsCompletedAll = curr.totalSetsCompletedAll + 1,
                totalRepsCompletedAll = curr.totalRepsCompletedAll + repsCnt,
                weightRecords = nextWeights,
                completedStepIndices = curr.completedStepIndices + step.stepIndex,
                skippedStepIndices = curr.skippedStepIndices - step.stepIndex,
                exerciseLogs = logs,
                timerReachedZeroNotice = false
            )
            afterExerciseCompletedState(marked, step, nowMs, curr.elapsedActiveSeconds)
        }

        _state.value = updated
        persistSnapshot(updated)
        if (updated.phase == WorkoutPhase.WORKOUT_COMPLETED && !updated.historyRecorded) {
            scope.launch { recordCompletedSession(updated) }
        }
    }

    fun finishCurrentExerciseManually(actualReps: String = "", actualWeight: String = "", nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.EXERCISE_RUNNING && curr.phase != WorkoutPhase.PREPARATION) return
        val step = curr.steps.getOrNull(curr.currentIndex) ?: return

        val targetSets = step.exercise.setsCount.coerceAtLeast(1)
        val setsDone = if (curr.completedSetsInStep > 0) curr.completedSetsInStep else targetSets
        val setsToAddToTotal = if (curr.completedSetsInStep == 0) targetSets else 0
        val repsStr = actualReps.ifBlank { step.exercise.repsTarget }
        val weightStr = actualWeight.ifBlank { step.exercise.weightTarget }
        val repsCnt = parseFirstInt(repsStr) * if (curr.completedSetsInStep == 0) setsDone else 1
        val nextWeights = if (actualWeight.isNotBlank()) {
            curr.weightRecords + "${step.exercise.name}: ${actualWeight.trim()}"
        } else {
            curr.weightRecords
        }
        val logs = curr.exerciseLogs.filter { it.stepIndex != step.stepIndex } +
            WorkoutExerciseLog(
                stepIndex = step.stepIndex,
                round = step.round,
                exerciseName = step.exercise.name,
                muscleName = step.muscleName,
                status = "completed",
                durationSeconds = curr.exerciseElapsedSeconds.coerceAtLeast(1),
                setsCompleted = setsDone,
                actualReps = repsStr,
                actualWeight = weightStr
            )
        val marked = curr.copy(
            completedSetsInStep = setsDone,
            totalSetsCompletedAll = curr.totalSetsCompletedAll + setsToAddToTotal,
            totalRepsCompletedAll = curr.totalRepsCompletedAll + repsCnt,
            weightRecords = nextWeights,
            completedStepIndices = curr.completedStepIndices + step.stepIndex,
            skippedStepIndices = curr.skippedStepIndices - step.stepIndex,
            exerciseLogs = logs,
            timerReachedZeroNotice = false
        )
        val updated = afterExerciseCompletedState(marked, step, nowMs, curr.elapsedActiveSeconds)
        _state.value = updated
        persistSnapshot(updated)
        if (updated.phase == WorkoutPhase.WORKOUT_COMPLETED && !updated.historyRecorded) {
            scope.launch { recordCompletedSession(updated) }
        }
    }

    fun previousExercise(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase == WorkoutPhase.IDLE || curr.currentIndex <= 0) return
        val targetIdx = curr.currentIndex - 1
        val step = curr.steps.getOrNull(targetIdx) ?: return
        val prep = curr.prepSeconds.coerceAtLeast(1)
        val updated = curr.copy(
            phase = WorkoutPhase.PREPARATION,
            restKind = "EXERCISE",
            currentIndex = targetIdx,
            currentRound = step.round,
            currentSet = 1,
            completedSetsInStep = 0,
            secondsRemaining = prep,
            phaseTotalSeconds = prep,
            phaseEndsAtMs = nowMs + prep * 1000L,
            exerciseElapsedSeconds = 0,
            timerReachedZeroNotice = false,
            isPaused = false
        )
        _state.value = updated
        persistSnapshot(updated)
    }

    fun addRestSeconds(extraSeconds: Int, nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.RESTING && curr.phase != WorkoutPhase.ROUND_COMPLETED) return
        val nextRem = (curr.secondsRemaining + extraSeconds).coerceAtLeast(1)
        val updated = curr.copy(
            secondsRemaining = nextRem,
            phaseTotalSeconds = maxOf(curr.phaseTotalSeconds, nextRem),
            phaseEndsAtMs = if (curr.isPaused) curr.phaseEndsAtMs else nowMs + nextRem * 1000L
        )
        _state.value = updated
        persistSnapshot(updated)
    }

    fun resetRestTimer(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.RESTING && curr.phase != WorkoutPhase.ROUND_COMPLETED) return
        val step = curr.steps.getOrNull(curr.currentIndex)
        val baseRest = if (curr.phase == WorkoutPhase.ROUND_COMPLETED) {
            curr.roundRestSeconds.coerceAtLeast(10)
        } else {
            (step?.exercise?.restSeconds?.takeIf { it > 0 } ?: curr.restSeconds).coerceAtLeast(5)
        }
        val updated = curr.copy(
            secondsRemaining = baseRest,
            phaseTotalSeconds = baseRest,
            phaseEndsAtMs = if (curr.isPaused) 0L else nowMs + baseRest * 1000L
        )
        _state.value = updated
        persistSnapshot(updated)
    }

    private fun enterNextExercise(current: ActiveWorkoutUiState, nowMs: Long = System.currentTimeMillis()): ActiveWorkoutUiState {
        val nextIdx = current.currentIndex + 1
        val nextStep = current.steps.getOrNull(nextIdx)
            ?: return current.copy(phase = WorkoutPhase.WORKOUT_COMPLETED, secondsRemaining = 0, phaseEndsAtMs = 0L)
        val prep = current.prepSeconds.coerceAtLeast(1)
        return current.copy(
            phase = WorkoutPhase.PREPARATION,
            restKind = "EXERCISE",
            currentIndex = nextIdx,
            currentRound = nextStep.round,
            currentSet = 1,
            completedSetsInStep = 0,
            secondsRemaining = prep,
            phaseTotalSeconds = prep,
            phaseEndsAtMs = nowMs + prep * 1000L,
            exerciseElapsedSeconds = 0,
            timerReachedZeroNotice = false,
            isPaused = false
        )
    }

    private fun startNextRoundState(current: ActiveWorkoutUiState, nowMs: Long = System.currentTimeMillis()): ActiveWorkoutUiState {
        if (current.phase != WorkoutPhase.ROUND_COMPLETED && current.phase != WorkoutPhase.NEXT_ROUND) {
            return current
        }
        val nextRound = current.currentRound + 1
        val nextIdx = current.steps.indexOfFirst { it.round == nextRound }
        if (nextIdx < 0) {
            return current.copy(phase = WorkoutPhase.WORKOUT_COMPLETED, secondsRemaining = 0, phaseEndsAtMs = 0L)
        }
        val prep = current.prepSeconds.coerceAtLeast(1)
        return current.copy(
            phase = WorkoutPhase.PREPARATION,
            restKind = "EXERCISE",
            currentIndex = nextIdx,
            currentRound = nextRound,
            currentSet = 1,
            completedSetsInStep = 0,
            secondsRemaining = prep,
            phaseTotalSeconds = prep,
            phaseEndsAtMs = nowMs + prep * 1000L,
            exerciseElapsedSeconds = 0,
            timerReachedZeroNotice = false,
            isPaused = false
        )
    }

    fun startNextRound() {
        val updated = startNextRoundState(_state.value)
        _state.value = updated
        persistSnapshot(updated)
        ensureTickerRunning()
    }

    fun skipPreparation() {
        val curr = _state.value
        if (curr.phase != WorkoutPhase.PREPARATION) return
        val step = curr.steps.getOrNull(curr.currentIndex) ?: return
        val updated = startExerciseState(curr, step, System.currentTimeMillis(), curr.elapsedActiveSeconds)
        _state.value = updated
        persistSnapshot(updated)
    }

    fun skipCurrentExercise() {
        val curr = _state.value
        if (curr.phase == WorkoutPhase.IDLE || curr.phase == WorkoutPhase.WORKOUT_COMPLETED) return
        if (curr.phase == WorkoutPhase.ROUND_COMPLETED || curr.phase == WorkoutPhase.NEXT_ROUND) {
            startNextRound()
            return
        }
        val step = curr.steps.getOrNull(curr.currentIndex) ?: return
        if (curr.phase == WorkoutPhase.RESTING || curr.phase == WorkoutPhase.NEXT_EXERCISE) {
            val updated = enterNextExercise(curr)
            _state.value = updated
            persistSnapshot(updated)
            return
        }

        val alreadyCompleted = curr.completedStepIndices.contains(step.stepIndex)
        val updatedSkipped = if (alreadyCompleted) curr.skippedStepIndices else curr.skippedStepIndices + step.stepIndex
        val updatedLogs = if (alreadyCompleted) {
            curr.exerciseLogs
        } else {
            curr.exerciseLogs.filter { it.stepIndex != step.stepIndex } +
                WorkoutExerciseLog(step.stepIndex, step.round, step.exercise.name, step.muscleName, "skipped", 0)
        }

        val isLastInRound = step.exerciseIndexInRound >= step.exercisesPerRound
        val nowMs = System.currentTimeMillis()
        val updated = if (isLastInRound) {
            val doneRounds = curr.completedRounds + step.round
            if (step.round < curr.totalRounds) {
                val roundRest = curr.roundRestSeconds.coerceAtLeast(10)
                curr.copy(
                    phase = WorkoutPhase.ROUND_COMPLETED,
                    restKind = "ROUND",
                    secondsRemaining = roundRest,
                    phaseTotalSeconds = roundRest,
                    phaseEndsAtMs = nowMs + roundRest * 1000L,
                    isPaused = false,
                    skippedStepIndices = updatedSkipped,
                    exerciseLogs = updatedLogs,
                    completedRounds = doneRounds
                )
            } else {
                curr.copy(
                    phase = WorkoutPhase.WORKOUT_COMPLETED,
                    secondsRemaining = 0,
                    phaseTotalSeconds = 0,
                    phaseEndsAtMs = 0L,
                    isPaused = false,
                    skippedStepIndices = updatedSkipped,
                    exerciseLogs = updatedLogs,
                    completedRounds = doneRounds
                )
            }
        } else {
            enterNextExercise(curr.copy(skippedStepIndices = updatedSkipped, exerciseLogs = updatedLogs), nowMs)
        }
        _state.value = updated
        persistSnapshot(updated)
        if (updated.phase == WorkoutPhase.WORKOUT_COMPLETED && !updated.historyRecorded) {
            scope.launch { recordCompletedSession(updated) }
        }
    }

    fun restartCurrentExercise() {
        val curr = _state.value
        if (curr.phase == WorkoutPhase.IDLE || curr.phase == WorkoutPhase.ROUND_COMPLETED || curr.phase == WorkoutPhase.WORKOUT_COMPLETED) {
            return
        }
        val step = curr.steps.getOrNull(curr.currentIndex) ?: return
        val updated = startExerciseState(
            curr.copy(
                currentSet = 1,
                completedSetsInStep = 0,
                isPaused = false,
                completedStepIndices = curr.completedStepIndices - step.stepIndex,
                skippedStepIndices = curr.skippedStepIndices - step.stepIndex,
                exerciseLogs = curr.exerciseLogs.filter { it.stepIndex != step.stepIndex }
            ),
            step,
            System.currentTimeMillis(),
            curr.elapsedActiveSeconds
        )
        _state.value = updated
        persistSnapshot(updated)
    }

    fun togglePause() {
        val curr = _state.value
        val nowPaused = !curr.isPaused
        val nowMs = System.currentTimeMillis()
        val next = curr.copy(
            isPaused = nowPaused,
            phaseEndsAtMs = if (!nowPaused && curr.secondsRemaining > 0) nowMs + curr.secondsRemaining * 1000L else 0L
        )
        _state.value = next
        persistSnapshot(next)
        if (!nowPaused) {
            ensureTickerRunning()
        }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        recordedSessionStartedAtGuard = -1L
        _state.value = ActiveWorkoutUiState()
        persistSnapshot(ActiveWorkoutUiState())
    }

    private suspend fun recordCompletedSession(snapshot: ActiveWorkoutUiState) {
        val day = snapshot.dayName ?: return
        val key = snapshot.startedAtMs
        synchronized(this) {
            if (_state.value.historyRecorded || (key > 0L && recordedSessionStartedAtGuard == key)) {
                return
            }
            recordedSessionStartedAtGuard = key
            _state.value = _state.value.copy(historyRecorded = true)
        }
        val duration = snapshot.elapsedActiveSeconds.coerceAtLeast(1)
        dao.insertSession(
            GymSessionEntity(
                dayName = day,
                completedAt = System.currentTimeMillis(),
                durationSeconds = duration,
                roundsCompleted = maxOf(snapshot.completedRounds.size, snapshot.totalRounds),
                exercisesCompleted = snapshot.completedStepIndices.size,
                setsCompleted = snapshot.totalSetsCompletedAll,
                repsSummary = if (snapshot.totalRepsCompletedAll > 0) "${snapshot.totalRepsCompletedAll} reps" else "",
                weightSummary = snapshot.weightRecords.joinToString(" · ")
            )
        )
        persistSnapshot(_state.value)
    }

    suspend fun finishAndSave() {
        val current = _state.value
        if (current.phase == WorkoutPhase.WORKOUT_COMPLETED && !current.historyRecorded) {
            recordCompletedSession(current)
        }
        stop()
    }

    private fun persistSnapshot(state: ActiveWorkoutUiState) {
        val prefs = context?.getSharedPreferences("yt_gym_workout_snapshot", Context.MODE_PRIVATE) ?: return
        if (state.phase == WorkoutPhase.IDLE) {
            prefs.edit().remove("active_json").apply()
            return
        }
        runCatching {
            val obj = JSONObject().apply {
                put("dayName", state.dayName ?: "")
                put("sessionKind", state.sessionKind)
                put("programId", state.programId ?: "")
                put("workoutDateIso", state.workoutDateIso)
                put("phase", state.phase.name)
                put("restKind", state.restKind)
                put("currentIndex", state.currentIndex)
                put("currentRound", state.currentRound)
                put("totalRounds", state.totalRounds)
                put("exercisesPerRound", state.exercisesPerRound)
                put("currentSet", state.currentSet)
                put("completedSetsInStep", state.completedSetsInStep)
                put("totalSetsCompletedAll", state.totalSetsCompletedAll)
                put("totalRepsCompletedAll", state.totalRepsCompletedAll)
                put("weightRecords", JSONArray(state.weightRecords))
                put("secondsRemaining", state.secondsRemaining)
                put("phaseTotalSeconds", state.phaseTotalSeconds)
                put("phaseEndsAtMs", state.phaseEndsAtMs)
                put("exerciseElapsedSeconds", state.exerciseElapsedSeconds)
                put("timerReachedZeroNotice", state.timerReachedZeroNotice)
                put("startedAtMs", state.startedAtMs)
                put("elapsedActiveSeconds", state.elapsedActiveSeconds)
                put("prepSeconds", state.prepSeconds)
                put("restSeconds", state.restSeconds)
                put("roundRestSeconds", state.roundRestSeconds)
                put("historyRecorded", state.historyRecorded)
                put("completedSteps", JSONArray(state.completedStepIndices.toList()))
                put("skippedSteps", JSONArray(state.skippedStepIndices.toList()))
                put("completedRounds", JSONArray(state.completedRounds.toList()))
                val logsArr = JSONArray()
                state.exerciseLogs.forEach { l ->
                    logsArr.put(JSONObject().apply {
                        put("stepIndex", l.stepIndex)
                        put("round", l.round)
                        put("exerciseName", l.exerciseName)
                        put("muscleName", l.muscleName)
                        put("status", l.status)
                        put("durationSeconds", l.durationSeconds)
                        put("setsCompleted", l.setsCompleted)
                        put("actualReps", l.actualReps)
                        put("actualWeight", l.actualWeight)
                    })
                }
                put("exerciseLogs", logsArr)
                val stepsArr = JSONArray()
                state.steps.forEach { s ->
                    stepsArr.put(JSONObject().apply {
                        put("stepIndex", s.stepIndex)
                        put("round", s.round)
                        put("exerciseIndexInRound", s.exerciseIndexInRound)
                        put("exercisesPerRound", s.exercisesPerRound)
                        put("muscleName", s.muscleName)
                        put("exId", s.exercise.id)
                        put("exMuscleId", s.exercise.muscleGroupId)
                        put("exName", s.exercise.name)
                        put("exNumber", s.exercise.number)
                        put("exTarget", s.exercise.countdownTarget)
                        put("exSets", s.exercise.setsCount)
                        put("exReps", s.exercise.repsTarget)
                        put("exWeight", s.exercise.weightTarget)
                        put("exInstructions", s.exercise.instructions)
                        put("exRest", s.exercise.restSeconds)
                        put("exIsTimed", s.exercise.isTimed)
                        put("exMediaUri", s.exercise.mediaUri ?: "")
                    })
                }
                put("steps", stepsArr)
            }
            prefs.edit().putString("active_json", obj.toString()).apply()
        }
    }

    private fun loadSnapshot(): ActiveWorkoutUiState? {
        val prefs = context?.getSharedPreferences("yt_gym_workout_snapshot", Context.MODE_PRIVATE) ?: return null
        val raw = prefs.getString("active_json", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val phaseName = obj.getString("phase")
            val phase = WorkoutPhase.valueOf(phaseName)
            if (phase == WorkoutPhase.IDLE) return null
            val stepsArr = obj.getJSONArray("steps")
            val steps = mutableListOf<WorkoutStep>()
            for (i in 0 until stepsArr.length()) {
                val s = stepsArr.getJSONObject(i)
                val uri = s.optString("exMediaUri", "").ifBlank { null }
                steps.add(
                    WorkoutStep(
                        stepIndex = s.getInt("stepIndex"),
                        round = s.getInt("round"),
                        exerciseIndexInRound = s.getInt("exerciseIndexInRound"),
                        exercisesPerRound = s.getInt("exercisesPerRound"),
                        muscleName = s.getString("muscleName"),
                        exercise = GymExerciseEntity(
                            id = s.getLong("exId"),
                            muscleGroupId = s.getLong("exMuscleId"),
                            name = s.getString("exName"),
                            number = s.getInt("exNumber"),
                            round = s.getInt("round"),
                            countdownTarget = s.getInt("exTarget"),
                            mediaUri = uri,
                            setsCount = s.optInt("exSets", 1),
                            repsTarget = s.optString("exReps", ""),
                            weightTarget = s.optString("exWeight", ""),
                            instructions = s.optString("exInstructions", ""),
                            restSeconds = s.optInt("exRest", 60),
                            isTimed = s.optBoolean("exIsTimed", false)
                        )
                    )
                )
            }
            if (steps.isEmpty()) return null
            val completed = mutableSetOf<Int>()
            val compArr = obj.optJSONArray("completedSteps")
            if (compArr != null) for (i in 0 until compArr.length()) completed.add(compArr.getInt(i))
            val skipped = mutableSetOf<Int>()
            val skipArr = obj.optJSONArray("skippedSteps")
            if (skipArr != null) for (i in 0 until skipArr.length()) skipped.add(skipArr.getInt(i))
            val rounds = mutableSetOf<Int>()
            val roundArr = obj.optJSONArray("completedRounds")
            if (roundArr != null) for (i in 0 until roundArr.length()) rounds.add(roundArr.getInt(i))
            val weights = mutableListOf<String>()
            val wArr = obj.optJSONArray("weightRecords")
            if (wArr != null) for (i in 0 until wArr.length()) weights.add(wArr.getString(i))
            val logs = mutableListOf<WorkoutExerciseLog>()
            val logsArr = obj.optJSONArray("exerciseLogs")
            if (logsArr != null) {
                for (i in 0 until logsArr.length()) {
                    val l = logsArr.getJSONObject(i)
                    logs.add(
                        WorkoutExerciseLog(
                            stepIndex = l.optInt("stepIndex"),
                            round = l.optInt("round", 1),
                            exerciseName = l.optString("exerciseName"),
                            muscleName = l.optString("muscleName"),
                            status = l.optString("status", "completed"),
                            durationSeconds = l.optInt("durationSeconds", 0),
                            setsCompleted = l.optInt("setsCompleted", 0),
                            actualReps = l.optString("actualReps", ""),
                            actualWeight = l.optString("actualWeight", "")
                        )
                    )
                }
            }
            val dayNameVal = obj.getString("dayName")

            ActiveWorkoutUiState(
                dayName = dayNameVal,
                sessionKind = obj.optString("sessionKind", sessionKindForDay(dayNameVal)),
                programId = obj.optString("programId", ""),
                workoutDateIso = obj.optString("workoutDateIso", ""),
                phase = phase,
                restKind = obj.optString("restKind", "EXERCISE"),
                steps = steps,
                currentIndex = obj.getInt("currentIndex"),
                currentRound = obj.getInt("currentRound"),
                totalRounds = obj.getInt("totalRounds"),
                exercisesPerRound = obj.getInt("exercisesPerRound"),
                currentSet = obj.optInt("currentSet", 1),
                completedSetsInStep = obj.optInt("completedSetsInStep", 0),
                totalSetsCompletedAll = obj.optInt("totalSetsCompletedAll", 0),
                totalRepsCompletedAll = obj.optInt("totalRepsCompletedAll", 0),
                weightRecords = weights,
                secondsRemaining = obj.getInt("secondsRemaining"),
                phaseTotalSeconds = obj.getInt("phaseTotalSeconds"),
                phaseEndsAtMs = 0L,
                exerciseElapsedSeconds = obj.optInt("exerciseElapsedSeconds", 0),
                timerReachedZeroNotice = obj.optBoolean("timerReachedZeroNotice", false),
                isPaused = isTimedPhase(phase),
                startedAtMs = obj.getLong("startedAtMs"),
                elapsedActiveSeconds = obj.getInt("elapsedActiveSeconds"),
                prepSeconds = obj.optInt("prepSeconds", 10),
                restSeconds = obj.optInt("restSeconds", 60),
                roundRestSeconds = obj.optInt("roundRestSeconds", 120),
                completedStepIndices = completed,
                skippedStepIndices = skipped,
                exerciseLogs = logs,
                completedRounds = rounds,
                historyRecorded = obj.optBoolean("historyRecorded", false)
            )
        }.getOrNull()
    }
}

object GymJsonImporter {
    data class ParsedDay(
        val name: String,
        val order: Int,
        val isRestDay: Boolean,
        val rounds: Int,
        val muscles: List<ParsedMuscle>
    )
    data class ParsedMuscle(val name: String, val order: Int, val exercises: List<ParsedExercise>)
    data class ParsedExercise(val name: String, val number: Int, val round: Int, val countdownTarget: Int)

    fun parseWorkoutJson(rawJson: String): Result<List<ParsedDay>> = runCatching {
        val root = JSONObject(rawJson)
        val daysArr = root.getJSONArray("days")
        val result = mutableListOf<ParsedDay>()
        for (i in 0 until daysArr.length()) {
            val dObj = daysArr.getJSONObject(i)
            val dayName = dObj.getString("name")
            require(dayName in ServeyCanonicalData.daysOfWeek) { "Invalid day: $dayName" }
            val musclesArr = dObj.optJSONArray("muscles")
            val muscles = mutableListOf<ParsedMuscle>()
            if (musclesArr != null) {
                for (mIdx in 0 until musclesArr.length()) {
                    val mObj = musclesArr.getJSONObject(mIdx)
                    val exArr = mObj.optJSONArray("exercises")
                    val exercises = mutableListOf<ParsedExercise>()
                    if (exArr != null) {
                        for (eIdx in 0 until exArr.length()) {
                            val eObj = exArr.getJSONObject(eIdx)
                            exercises.add(
                                ParsedExercise(
                                    name = eObj.getString("name"),
                                    number = eObj.optInt("number", eIdx + 1),
                                    round = eObj.optInt("round", 1),
                                    countdownTarget = eObj.optInt("countdownTarget", 20)
                                )
                            )
                        }
                    }
                    muscles.add(ParsedMuscle(mObj.getString("name"), mObj.optInt("order", mIdx), exercises))
                }
            }
            result.add(
                ParsedDay(
                    name = dayName,
                    order = dObj.optInt("order", i + 1),
                    isRestDay = dObj.optBoolean("isRestDay", false),
                    rounds = dObj.optInt("rounds", 3),
                    muscles = muscles
                )
            )
        }
        result
    }
}
