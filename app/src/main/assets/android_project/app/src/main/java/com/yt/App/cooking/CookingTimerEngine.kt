package com.yt.App.cooking

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yt.App.alarm.GlobalAlertManager
import com.yt.App.data.CookingHistoryEntity
import com.yt.App.data.RecipeEntity
import com.yt.App.data.YtDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

enum class CookingPhase {
    IDLE,
    RUNNING,
    PAUSED,
    WAITING_STEP_CONFIRM,
    RECIPE_COMPLETED
}

data class CookingStepSpec(
    val stepNumber: Int,
    val title: String,
    val instruction: String,
    val durationSeconds: Int,
    val isTimed: Boolean
)

data class CookingSessionUiState(
    val recipeId: String = "",
    val recipeName: String = "",
    val recipeEnglishName: String = "",
    val servings: Int = 4,
    val phase: CookingPhase = CookingPhase.IDLE,
    val steps: List<CookingStepSpec> = emptyList(),
    val currentStepIndex: Int = 0,
    val secondsRemaining: Int = 0,
    val stepTotalSeconds: Int = 0,
    val stepEndsAtMs: Long = 0L,
    val startedAtMs: Long = 0L,
    val elapsedActiveSeconds: Int = 0,
    val autoAdvanceSteps: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val completedStepIndices: Set<Int> = emptySet(),
    val skippedStepIndices: Set<Int> = emptySet(),
    val alarmRinging: Boolean = false,
    val alertBanner: String = "",
    val historySaved: Boolean = false
)

/**
 * Automatic step-by-step Cooking Execution Engine with wall-clock deadline sync,
 * SharedPreferences state recovery, AlarmManager background scheduling, sound/vibration feedback,
 * and SQLite CookingHistory persistence.
 */
class CookingTimerEngine(
    private val dao: YtDao,
    private val context: Context? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    @Volatile
    private var lastSavedSessionStartGuard: Long = -1L

    private val _state = MutableStateFlow(loadSnapshot() ?: CookingSessionUiState())
    val state: StateFlow<CookingSessionUiState> = _state.asStateFlow()

    init {
        val initial = _state.value
        if (initial.phase == CookingPhase.RUNNING && initial.stepEndsAtMs > 0L) {
            syncClockNow()
            if (_state.value.phase == CookingPhase.RUNNING) {
                startTicker()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "yt_cooking_timer_snapshot_v1"
        private const val KEY_SNAPSHOT = "snapshot_json"
        private const val ALARM_REQ_CODE = 44091

        fun parseStepsFromJson(stepsJson: String): List<CookingStepSpec> {
            return runCatching {
                val arr = JSONArray(stepsJson)
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    val instruction = o.optString("instruction").trim()
                    val sec = o.optInt("timerSeconds", o.optInt("durationSeconds", 0)).coerceAtLeast(0)
                    val explicitTitle = o.optString("title").trim()
                    val stepTitle = if (explicitTitle.isNotBlank()) explicitTitle else "Step ${idx + 1}"
                    CookingStepSpec(
                        stepNumber = idx + 1,
                        title = stepTitle,
                        instruction = instruction,
                        durationSeconds = sec,
                        isTimed = sec > 0
                    )
                }
            }.getOrElse { emptyList() }
        }

        fun encodeStepsToJson(steps: List<CookingStepSpec>): String {
            val arr = JSONArray()
            steps.forEach { st ->
                arr.put(
                    JSONObject().apply {
                        put("title", st.title)
                        put("instruction", st.instruction)
                        put("timerSeconds", st.durationSeconds.coerceAtLeast(0))
                    }
                )
            }
            return arr.toString()
        }
    }

    fun startCooking(
        recipe: RecipeEntity,
        servings: Int,
        autoAdvance: Boolean = true,
        soundEnabled: Boolean = true,
        vibrationEnabled: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val steps = parseStepsFromJson(recipe.stepsJson)
        if (steps.isEmpty()) return

        stopAlarmFeedback()
        val first = steps.first()
        val initialState = CookingSessionUiState(
            recipeId = recipe.id,
            recipeName = recipe.name,
            recipeEnglishName = recipe.englishName,
            servings = servings.coerceAtLeast(1),
            phase = CookingPhase.RUNNING,
            steps = steps,
            currentStepIndex = 0,
            secondsRemaining = first.durationSeconds,
            stepTotalSeconds = first.durationSeconds,
            stepEndsAtMs = if (first.isTimed) nowMs + first.durationSeconds * 1000L else 0L,
            startedAtMs = nowMs,
            elapsedActiveSeconds = 0,
            autoAdvanceSteps = autoAdvance,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            completedStepIndices = emptySet(),
            skippedStepIndices = emptySet(),
            alarmRinging = false,
            alertBanner = "Cooking started: ${recipe.name}",
            historySaved = false
        )
        _state.value = initialState
        persistSnapshot(initialState)
        scheduleBackgroundAlarm(initialState)
        startTicker()
    }

    fun togglePause(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        when (curr.phase) {
            CookingPhase.RUNNING -> {
                val rem = if (curr.stepEndsAtMs > 0L) {
                    ceil((curr.stepEndsAtMs - nowMs).coerceAtLeast(0L) / 1000.0).toInt()
                } else curr.secondsRemaining
                val paused = curr.copy(
                    phase = CookingPhase.PAUSED,
                    secondsRemaining = rem,
                    stepEndsAtMs = 0L,
                    alertBanner = "Cooking timer paused"
                )
                _state.value = paused
                persistSnapshot(paused)
                cancelBackgroundAlarm()
                stopTicker()
            }
            CookingPhase.PAUSED -> {
                val step = curr.steps.getOrNull(curr.currentStepIndex)
                val endMs = if (step?.isTimed == true && curr.secondsRemaining > 0) {
                    nowMs + curr.secondsRemaining * 1000L
                } else 0L
                val resumed = curr.copy(
                    phase = CookingPhase.RUNNING,
                    stepEndsAtMs = endMs,
                    alertBanner = ""
                )
                _state.value = resumed
                persistSnapshot(resumed)
                scheduleBackgroundAlarm(resumed)
                startTicker()
            }
            else -> {}
        }
    }

    fun restartCurrentStep(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE) return
        val step = curr.steps.getOrNull(curr.currentStepIndex) ?: return
        stopAlarmFeedback()
        val dur = step.durationSeconds.coerceAtLeast(0)
        val updated = curr.copy(
            phase = CookingPhase.RUNNING,
            secondsRemaining = dur,
            stepTotalSeconds = dur,
            stepEndsAtMs = if (dur > 0) nowMs + dur * 1000L else 0L,
            alarmRinging = false,
            alertBanner = "Restarted Step ${step.stepNumber}"
        )
        _state.value = updated
        persistSnapshot(updated)
        scheduleBackgroundAlarm(updated)
        startTicker()
    }

    fun adjustCurrentStepSeconds(deltaSeconds: Int, nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase != CookingPhase.RUNNING && curr.phase != CookingPhase.PAUSED) return
        val step = curr.steps.getOrNull(curr.currentStepIndex) ?: return
        if (!step.isTimed && deltaSeconds <= 0) return

        val nextSec = (curr.secondsRemaining + deltaSeconds).coerceAtLeast(1)
        val nextTotal = maxOf(curr.stepTotalSeconds, nextSec)
        val nextEnd = if (curr.phase == CookingPhase.RUNNING) nowMs + nextSec * 1000L else 0L
        val updated = curr.copy(
            secondsRemaining = nextSec,
            stepTotalSeconds = nextTotal,
            stepEndsAtMs = nextEnd
        )
        _state.value = updated
        persistSnapshot(updated)
        if (curr.phase == CookingPhase.RUNNING) scheduleBackgroundAlarm(updated)
    }

    fun setAutoAdvance(enabled: Boolean) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE) return
        val updated = curr.copy(autoAdvanceSteps = enabled)
        _state.value = updated
        persistSnapshot(updated)
    }

    fun setSoundEnabled(enabled: Boolean) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE) return
        if (!enabled) stopAlarmFeedback()
        val updated = curr.copy(soundEnabled = enabled)
        _state.value = updated
        persistSnapshot(updated)
    }

    fun setVibrationEnabled(enabled: Boolean) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE) return
        val updated = curr.copy(vibrationEnabled = enabled)
        _state.value = updated
        persistSnapshot(updated)
    }

    fun acknowledgeAlarm() {
        stopAlarmFeedback()
        val curr = _state.value
        if (curr.alarmRinging) {
            val updated = curr.copy(alarmRinging = false)
            _state.value = updated
            persistSnapshot(updated)
        }
    }

    fun completeOrAdvanceStep(markSkipped: Boolean = false, nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE || curr.phase == CookingPhase.RECIPE_COMPLETED) return

        stopAlarmFeedback()
        val nextCompleted = if (!markSkipped) curr.completedStepIndices + curr.currentStepIndex else curr.completedStepIndices
        val nextSkipped = if (markSkipped) curr.skippedStepIndices + curr.currentStepIndex else curr.skippedStepIndices
        val nextIdx = curr.currentStepIndex + 1

        if (nextIdx >= curr.steps.size) {
            val doneState = curr.copy(
                phase = CookingPhase.RECIPE_COMPLETED,
                secondsRemaining = 0,
                stepEndsAtMs = 0L,
                completedStepIndices = nextCompleted,
                skippedStepIndices = nextSkipped,
                alarmRinging = curr.soundEnabled || curr.vibrationEnabled,
                alertBanner = "ምግቡ ተጠናቋል! (${curr.recipeName} Ready!)"
            )
            _state.value = doneState
            persistSnapshot(doneState)
            cancelBackgroundAlarm()
            stopTicker()
            fireAlert(doneState, isRecipeDone = true)
            scope.launch { recordHistoryInternal(doneState, status = "completed", nowMs = nowMs) }
            return
        }

        val nextStep = curr.steps[nextIdx]
        val nextState = curr.copy(
            phase = CookingPhase.RUNNING,
            currentStepIndex = nextIdx,
            secondsRemaining = nextStep.durationSeconds,
            stepTotalSeconds = nextStep.durationSeconds,
            stepEndsAtMs = if (nextStep.isTimed) nowMs + nextStep.durationSeconds * 1000L else 0L,
            completedStepIndices = nextCompleted,
            skippedStepIndices = nextSkipped,
            alarmRinging = false,
            alertBanner = if (markSkipped) "Skipped to Step ${nextStep.stepNumber}" else "Step ${nextStep.stepNumber} started"
        )
        _state.value = nextState
        persistSnapshot(nextState)
        scheduleBackgroundAlarm(nextState)
        startTicker()
    }

    fun previousStep(nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        if (curr.phase == CookingPhase.IDLE) return
        val prevIdx = (curr.currentStepIndex - 1).coerceAtLeast(0)
        if (prevIdx == curr.currentStepIndex && curr.phase != CookingPhase.WAITING_STEP_CONFIRM && curr.phase != CookingPhase.RECIPE_COMPLETED) {
            restartCurrentStep(nowMs)
            return
        }
        stopAlarmFeedback()
        val step = curr.steps[prevIdx]
        val nextState = curr.copy(
            phase = CookingPhase.RUNNING,
            currentStepIndex = prevIdx,
            secondsRemaining = step.durationSeconds,
            stepTotalSeconds = step.durationSeconds,
            stepEndsAtMs = if (step.isTimed) nowMs + step.durationSeconds * 1000L else 0L,
            completedStepIndices = curr.completedStepIndices - prevIdx,
            skippedStepIndices = curr.skippedStepIndices - prevIdx,
            alarmRinging = false,
            alertBanner = "Returned to Step ${step.stepNumber}"
        )
        _state.value = nextState
        persistSnapshot(nextState)
        scheduleBackgroundAlarm(nextState)
        startTicker()
    }

    fun stopCooking(saveStoppedHistory: Boolean = false, nowMs: Long = System.currentTimeMillis()) {
        val curr = _state.value
        stopAlarmFeedback()
        cancelBackgroundAlarm()
        stopTicker()
        if (saveStoppedHistory && curr.phase != CookingPhase.IDLE && !curr.historySaved) {
            scope.launch { recordHistoryInternal(curr, status = "stopped", nowMs = nowMs) }
        }
        _state.value = CookingSessionUiState()
        clearSnapshot()
    }

    fun dismissCompletedSession() {
        val curr = _state.value
        if (curr.phase == CookingPhase.RECIPE_COMPLETED && !curr.historySaved) {
            scope.launch { recordHistoryInternal(curr, status = "completed", nowMs = System.currentTimeMillis()) }
        }
        stopAlarmFeedback()
        cancelBackgroundAlarm()
        stopTicker()
        _state.value = CookingSessionUiState()
        clearSnapshot()
    }

    fun syncClockNow(nowMs: Long = System.currentTimeMillis()) {
        var curr = _state.value
        if (curr.phase != CookingPhase.RUNNING) return

        val step = curr.steps.getOrNull(curr.currentStepIndex) ?: return
        if (!step.isTimed || curr.stepEndsAtMs <= 0L) {
            // Untimed step: keep elapsed total ticking
            val next = curr.copy(elapsedActiveSeconds = curr.elapsedActiveSeconds + 1)
            _state.value = next
            return
        }

        val remainingMs = curr.stepEndsAtMs - nowMs
        if (remainingMs > 0L) {
            val sec = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
            val elapsed = ((nowMs - curr.startedAtMs) / 1000L).toInt().coerceAtLeast(curr.elapsedActiveSeconds)
            if (sec != curr.secondsRemaining || elapsed != curr.elapsedActiveSeconds) {
                val updated = curr.copy(secondsRemaining = sec, elapsedActiveSeconds = elapsed)
                _state.value = updated
                if (sec % 5 == 0) persistSnapshot(updated)
            }
            return
        }

        // Current timed step reached 00:00!
        if (!curr.autoAdvanceSteps) {
            val waiting = curr.copy(
                phase = CookingPhase.WAITING_STEP_CONFIRM,
                secondsRemaining = 0,
                stepEndsAtMs = 0L,
                alarmRinging = curr.soundEnabled || curr.vibrationEnabled,
                alertBanner = "Step ${step.stepNumber} finished! Tap Next Step to continue."
            )
            _state.value = waiting
            persistSnapshot(waiting)
            cancelBackgroundAlarm()
            stopTicker()
            fireAlert(waiting, isRecipeDone = false)
            return
        }

        // Auto-advance mode: fast-forward across any expired timed steps cleanly
        var safety = 0
        var lastTriggeredStep = step
        while (curr.phase == CookingPhase.RUNNING && safety < curr.steps.size + 2) {
            safety++
            val activeStep = curr.steps.getOrNull(curr.currentStepIndex) ?: break
            if (!activeStep.isTimed || curr.stepEndsAtMs <= 0L) break
            val overrunMs = nowMs - curr.stepEndsAtMs
            if (overrunMs < 0L) break

            lastTriggeredStep = activeStep
            val completed = curr.completedStepIndices + curr.currentStepIndex
            val nextIdx = curr.currentStepIndex + 1
            if (nextIdx >= curr.steps.size) {
                val done = curr.copy(
                    phase = CookingPhase.RECIPE_COMPLETED,
                    secondsRemaining = 0,
                    stepEndsAtMs = 0L,
                    completedStepIndices = completed,
                    elapsedActiveSeconds = ((nowMs - curr.startedAtMs) / 1000L).toInt().coerceAtLeast(0),
                    alarmRinging = curr.soundEnabled || curr.vibrationEnabled,
                    alertBanner = "ምግቡ ተጠናቋል! (${curr.recipeName} Completed!)"
                )
                _state.value = done
                persistSnapshot(done)
                cancelBackgroundAlarm()
                stopTicker()
                fireAlert(done, isRecipeDone = true)
                scope.launch { recordHistoryInternal(done, status = "completed", nowMs = nowMs) }
                return
            }

            val nextStep = curr.steps[nextIdx]
            val nextEndMs = if (nextStep.isTimed) {
                curr.stepEndsAtMs + nextStep.durationSeconds * 1000L
            } else 0L
            val nextSec = if (nextStep.isTimed) {
                ceil((nextEndMs - nowMs).coerceAtLeast(0L) / 1000.0).toInt()
            } else 0

            curr = curr.copy(
                phase = CookingPhase.RUNNING,
                currentStepIndex = nextIdx,
                secondsRemaining = nextSec,
                stepTotalSeconds = nextStep.durationSeconds,
                stepEndsAtMs = nextEndMs,
                completedStepIndices = completed,
                elapsedActiveSeconds = ((nowMs - curr.startedAtMs) / 1000L).toInt().coerceAtLeast(0),
                alarmRinging = curr.soundEnabled || curr.vibrationEnabled,
                alertBanner = "Step ${lastTriggeredStep.stepNumber} done · Auto-started Step ${nextStep.stepNumber}"
            )

            if (!nextStep.isTimed || nextEndMs > nowMs) {
                _state.value = curr
                persistSnapshot(curr)
                scheduleBackgroundAlarm(curr)
                fireAlert(curr, isRecipeDone = false)
                return
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val curr = _state.value
                if (curr.phase == CookingPhase.RUNNING) {
                    syncClockNow(System.currentTimeMillis())
                } else {
                    break
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun fireAlert(st: CookingSessionUiState, isRecipeDone: Boolean) {
        val ctx = context ?: return
        val baseSettings = GlobalAlertManager.loadSettings(ctx)
        if (st.soundEnabled && baseSettings.soundEnabled) {
            GlobalAlertManager.playAlertSound(
                ctx,
                baseSettings,
                isCriticalAlarm = isRecipeDone,
                autoStopMs = if (isRecipeDone) 6000L else 2800L
            )
        }
        if (st.vibrationEnabled && baseSettings.vibrationEnabled) {
            GlobalAlertManager.triggerVibration(ctx, if (isRecipeDone) "LONG" else baseSettings.vibrationStyle)
        }
        val title = if (isRecipeDone) "ምግብ ተጠናቋል · ${st.recipeName}" else "Cooking Timer · ${st.recipeName}"
        val body = st.alertBanner.ifBlank {
            if (isRecipeDone) "${st.recipeName} is ready to serve!" else "Step timer completed."
        }
        GlobalAlertManager.showNotification(
            context = ctx,
            channelId = GlobalAlertManager.CHANNEL_COOKING,
            notificationId = 41002,
            title = title,
            message = body,
            openRoute = "RECIPES"
        )
    }

    private fun stopAlarmFeedback() {
        if (context != null) {
            GlobalAlertManager.stopActiveAlertSound()
        }
    }

    private fun scheduleBackgroundAlarm(st: CookingSessionUiState) {
        val ctx = context ?: return
        if (st.phase != CookingPhase.RUNNING || st.stepEndsAtMs <= System.currentTimeMillis()) {
            cancelBackgroundAlarm()
            return
        }
        val step = st.steps.getOrNull(st.currentStepIndex) ?: return
        val intent = Intent(ctx, CookingAlarmReceiver::class.java).apply {
            putExtra("recipe_name", st.recipeName)
            putExtra("step_num", step.stepNumber)
            putExtra("total_steps", st.steps.size)
            putExtra("is_last_step", st.currentStepIndex == st.steps.lastIndex)
        }
        val pi = PendingIntent.getBroadcast(
            ctx,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        GlobalAlertManager.scheduleExactOrFallback(ctx, st.stepEndsAtMs, pi)
    }

    private fun cancelBackgroundAlarm() {
        val ctx = context ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            ALARM_REQ_CODE,
            Intent(ctx, CookingAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        GlobalAlertManager.cancelScheduledAlarm(ctx, pi)
    }

    private suspend fun recordHistoryInternal(st: CookingSessionUiState, status: String, nowMs: Long) {
        if (st.historySaved) return
        if (lastSavedSessionStartGuard == st.startedAtMs && st.startedAtMs > 0L) return
        lastSavedSessionStartGuard = st.startedAtMs
        runCatching {
            dao.insertCookingHistory(
                CookingHistoryEntity(
                    recipeId = st.recipeId,
                    recipeName = st.recipeName,
                    servingsUsed = st.servings,
                    startedAt = st.startedAtMs,
                    completedAt = nowMs,
                    totalDurationSeconds = st.elapsedActiveSeconds.coerceAtLeast(1),
                    stepsCompleted = st.completedStepIndices.size,
                    totalSteps = st.steps.size,
                    status = status
                )
            )
            _state.value = _state.value.copy(historySaved = true)
            persistSnapshot(_state.value)
        }
    }

    private fun persistSnapshot(st: CookingSessionUiState) {
        val ctx = context ?: return
        runCatching {
            val obj = JSONObject().apply {
                put("recipeId", st.recipeId)
                put("recipeName", st.recipeName)
                put("recipeEnglishName", st.recipeEnglishName)
                put("servings", st.servings)
                put("phase", st.phase.name)
                put("currentStepIndex", st.currentStepIndex)
                put("secondsRemaining", st.secondsRemaining)
                put("stepTotalSeconds", st.stepTotalSeconds)
                put("stepEndsAtMs", st.stepEndsAtMs)
                put("startedAtMs", st.startedAtMs)
                put("elapsedActiveSeconds", st.elapsedActiveSeconds)
                put("autoAdvanceSteps", st.autoAdvanceSteps)
                put("soundEnabled", st.soundEnabled)
                put("vibrationEnabled", st.vibrationEnabled)
                put("alertBanner", st.alertBanner)
                put("historySaved", st.historySaved)
                put("completed", JSONArray(st.completedStepIndices.toList()))
                put("skipped", JSONArray(st.skippedStepIndices.toList()))
                val arr = JSONArray()
                st.steps.forEach { sp ->
                    arr.put(
                        JSONObject().apply {
                            put("stepNumber", sp.stepNumber)
                            put("title", sp.title)
                            put("instruction", sp.instruction)
                            put("durationSeconds", sp.durationSeconds)
                            put("isTimed", sp.isTimed)
                        }
                    )
                }
                put("steps", arr)
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SNAPSHOT, obj.toString())
                .apply()
        }
    }

    private fun loadSnapshot(): CookingSessionUiState? {
        val ctx = context ?: return null
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SNAPSHOT, null)
            ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val phase = CookingPhase.valueOf(o.getString("phase"))
            if (phase == CookingPhase.IDLE) return null
            val stepsArr = o.getJSONArray("steps")
            val steps = (0 until stepsArr.length()).map { i ->
                val so = stepsArr.getJSONObject(i)
                CookingStepSpec(
                    stepNumber = so.getInt("stepNumber"),
                    title = so.optString("title", "Step ${i + 1}"),
                    instruction = so.optString("instruction"),
                    durationSeconds = so.optInt("durationSeconds", 0),
                    isTimed = so.optBoolean("isTimed", false)
                )
            }
            val comp = mutableSetOf<Int>()
            val cArr = o.optJSONArray("completed")
            if (cArr != null) for (i in 0 until cArr.length()) comp.add(cArr.getInt(i))
            val skip = mutableSetOf<Int>()
            val sArr = o.optJSONArray("skipped")
            if (sArr != null) for (i in 0 until sArr.length()) skip.add(sArr.getInt(i))

            CookingSessionUiState(
                recipeId = o.getString("recipeId"),
                recipeName = o.getString("recipeName"),
                recipeEnglishName = o.optString("recipeEnglishName"),
                servings = o.optInt("servings", 4),
                phase = phase,
                steps = steps,
                currentStepIndex = o.optInt("currentStepIndex", 0),
                secondsRemaining = o.optInt("secondsRemaining", 0),
                stepTotalSeconds = o.optInt("stepTotalSeconds", 0),
                stepEndsAtMs = o.optLong("stepEndsAtMs", 0L),
                startedAtMs = o.optLong("startedAtMs", System.currentTimeMillis()),
                elapsedActiveSeconds = o.optInt("elapsedActiveSeconds", 0),
                autoAdvanceSteps = o.optBoolean("autoAdvanceSteps", true),
                soundEnabled = o.optBoolean("soundEnabled", true),
                vibrationEnabled = o.optBoolean("vibrationEnabled", true),
                completedStepIndices = comp,
                skippedStepIndices = skip,
                alarmRinging = false,
                alertBanner = o.optString("alertBanner"),
                historySaved = o.optBoolean("historySaved", false)
            )
        }.getOrNull()
    }

    private fun clearSnapshot() {
        val ctx = context ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_SNAPSHOT).apply()
    }
}

class CookingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val recipeName = intent.getStringExtra("recipe_name") ?: "Cooking Timer"
        val stepNum = intent.getIntExtra("step_num", 1)
        val totalSteps = intent.getIntExtra("total_steps", 1)
        val isLast = intent.getBooleanExtra("is_last_step", false)
        val title = if (isLast) "ምግብ ተጠናቋል · $recipeName" else "$recipeName · Step $stepNum/$totalSteps Done"
        val msg = if (isLast) "Final cooking step completed! Tap to finish & save." else "Step $stepNum timer finished — tap to check next step."

        GlobalAlertManager.triggerTimerFeedback(
            context = context,
            title = title,
            message = msg,
            channelId = GlobalAlertManager.CHANNEL_COOKING,
            notificationId = 41003,
            openRoute = "RECIPES",
            isCriticalAlarm = isLast,
            autoStopSoundMs = if (isLast) 6000L else 3000L
        )
    }
}
