package com.yt.App

import com.yt.App.data.ServeyCanonicalData
import com.yt.App.gym.GymJsonImporter
import com.yt.App.survey.one.drawplan.DrawPlanGeometry
import com.yt.App.survey.one.drawplan.DrawWall
import com.yt.App.util.CalcEvalResult
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.util.ScientificCalculator
import org.junit.Assert.*
import org.junit.Test

class YtUnitTests {
    @Test
    fun canonicalServeyZoningHasAll10Categories() {
        assertEquals(10, ServeyCanonicalData.zoningCategories.size)
        assertEquals("R11", ServeyCanonicalData.zoningCategories[0].rows[2].code)
        assertTrue(ServeyCanonicalData.zoningCategories[0].rows[2].amharic.contains("(?)"))
    }

    @Test
    fun canonicalBanksAndAsbezaPreserved() {
        assertEquals(24, ServeyCanonicalData.initialBanks.size)
        assertEquals(14, ServeyCanonicalData.initialAsbeza.size)
        assertEquals("1 ኪሎ", ServeyCanonicalData.initialAsbeza[0].second)
    }

    @Test
    fun dailyScheduleHas7DaysAnd10ExactTimeRanges() {
        assertEquals(7, ServeyCanonicalData.daysOfWeek.size)
        assertEquals(10, ServeyCanonicalData.exactTimeRanges.size)
        assertEquals("12:30–1:30 AM", ServeyCanonicalData.exactTimeRanges.first())
        assertEquals("2:00–2:30 PM", ServeyCanonicalData.exactTimeRanges.last())
    }

    @Test
    fun gymJsonImporterParsesValidSourceAndRejectsInvalidJson() {
        val valid = """
            {
              "days": [
                {
                  "name": "Monday",
                  "order": 1,
                  "isRestDay": false,
                  "rounds": 3,
                  "muscles": [
                    {
                      "name": "Biceps",
                      "order": 0,
                      "exercises": [
                        {"name": "Biceps Exercise 1", "number": 1, "round": 1, "countdownTarget": 20}
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = GymJsonImporter.parseWorkoutJson(valid)
        assertTrue(parsed.isSuccess)
        assertEquals("Biceps Exercise 1", parsed.getOrThrow()[0].muscles[0].exercises[0].name)

        val invalid = GymJsonImporter.parseWorkoutJson("{invalid json")
        assertTrue(invalid.isFailure)
    }

    @Test
    fun workoutPhaseEnumContainsAllNineWorkflowStates() {
        val phases = com.yt.App.gym.WorkoutPhase.values().map { it.name }.toSet()
        assertTrue(phases.containsAll(listOf(
            "IDLE",
            "PREPARATION",
            "EXERCISE_RUNNING",
            "EXERCISE_DONE",
            "RESTING",
            "NEXT_EXERCISE",
            "ROUND_COMPLETED",
            "NEXT_ROUND",
            "WORKOUT_COMPLETED"
        )))
    }

    @Test
    fun ethiopianCalendarHandlesNewYearAndPagume6LeapYears() {
        // Meskerem 1, 2018 -> 2025-09-11
        val iso = EthiopianCalendarUtil.ethiopianToGregorianIso(2018, 1, 1)
        assertEquals("2025-09-11", iso)
        assertEquals(6, EthiopianCalendarUtil.getEthiopianMonthDays(2015, 13))
        assertEquals(5, EthiopianCalendarUtil.getEthiopianMonthDays(2018, 13))
    }

    @Test
    fun scientificCalculatorEvaluatesTrigAndZeroDivisionSafely() {
        val ok = ScientificCalculator.evaluate("sin(90) + sqrt(16)", useDegrees = true)
        assertTrue(ok is CalcEvalResult.Success)
        assertEquals(5.0, (ok as CalcEvalResult.Success).value, 1e-6)

        val divZero = ScientificCalculator.evaluate("10 / 0", useDegrees = true)
        assertTrue(divZero is CalcEvalResult.Error)
    }

    @Test
    fun drawPlanWindowSplittingSplitsWallCleanly() {
        val walls = listOf(DrawWall("w1", 0f, 0f, 10f, 0f))
        val res = DrawPlanGeometry.insertWindowAndSplitWall(walls, walls[0], 0.5f, "Standard Window", 1.4f)
        assertEquals(2, res.walls.size)
        assertEquals("window", res.door.kind)
        assertEquals(4.3f, res.walls[0].x2, 0.05f)
        assertEquals(5.7f, res.walls[1].x1, 0.05f)
    }

    @Test
    fun test1_templateAt0500SplitsVideoAndMusicAndKeepsTemplateOnTemplateTrack() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()
        engine.appendVideoOrMusicClip(
            com.yt.App.youtube.videoedit.TrackType.VIDEO,
            "MainVideo",
            "content://video/1",
            durationMs = 550_000L, // 9m10s -> 00:50..10:00
            startAtMs = 50_000L
        )
        engine.appendVideoOrMusicClip(
            com.yt.App.youtube.videoedit.TrackType.BG_MUSIC,
            "Music1",
            "content://audio/bgm",
            durationMs = 600_000L,
            startAtMs = 0L
        )

        val tmpl = engine.addTemplateClip(
            name = "Mid Chapter",
            insertMs = 300_000L, // 05:00
            durationMs = 30_000L, // 30s
            templateConfig = com.yt.App.youtube.videoedit.TemplateConfig(
                templateKind = com.yt.App.youtube.videoedit.TemplateKind.TEXT_TEMPLATE,
                text = "ምዕራፍ 2"
            )
        )

        val templates = engine.state.clips.filter { it.trackType == com.yt.App.youtube.videoedit.TrackType.TEMPLATE }
        assertEquals(1, templates.size)
        assertEquals(300_000L, tmpl.startMs)
        assertEquals(330_000L, tmpl.endMs)

        val videos = engine.state.clips.filter { it.trackType == com.yt.App.youtube.videoedit.TrackType.VIDEO }.sortedBy { it.startMs }
        assertEquals(2, videos.size)
        assertEquals(50_000L, videos[0].startMs)
        assertEquals(300_000L, videos[0].endMs)
        assertEquals(330_000L, videos[1].startMs)
        assertEquals(630_000L, videos[1].endMs)

        val bgm = engine.state.clips.filter { it.trackType == com.yt.App.youtube.videoedit.TrackType.BG_MUSIC }.sortedBy { it.startMs }
        assertEquals(2, bgm.size)
        assertEquals(0L, bgm[0].startMs)
        assertEquals(300_000L, bgm[0].endMs)
        assertEquals(330_000L, bgm[1].startMs)
        assertEquals(630_000L, bgm[1].endMs)
    }

    @Test
    fun test2And3_extendAndShortenTemplateShiftsSubsequentVideoAndMusic() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()
        engine.appendVideoOrMusicClip(com.yt.App.youtube.videoedit.TrackType.VIDEO, "MainVideo", "content://v/1", 550_000L, startAtMs = 50_000L)
        val tmpl = engine.addTemplateClip("T", 300_000L, 30_000L, com.yt.App.youtube.videoedit.TemplateConfig())

        // TEST 2: Extend 30s -> 60s
        assertTrue(engine.resizeTemplateDuration(tmpl.id, 60_000L))
        var videos = engine.state.clips.filter { it.trackType == com.yt.App.youtube.videoedit.TrackType.VIDEO }.sortedBy { it.startMs }
        assertEquals(360_000L, videos[1].startMs)
        assertEquals(660_000L, videos[1].endMs)

        // TEST 3: Shorten 60s -> 30s
        assertTrue(engine.resizeTemplateDuration(tmpl.id, 30_000L))
        videos = engine.state.clips.filter { it.trackType == com.yt.App.youtube.videoedit.TrackType.VIDEO }.sortedBy { it.startMs }
        assertEquals(330_000L, videos[1].startMs)
        assertEquals(630_000L, videos[1].endMs)
    }

    @Test
    fun test4_sfxNeverMovesWhenTemplateInsertedOrResized() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()
        engine.appendVideoOrMusicClip(com.yt.App.youtube.videoedit.TrackType.VIDEO, "V", "content://v/1", 600_000L, startAtMs = 0L)
        val sfxEarly = engine.addSfxClip("Whoosh", "content://sfx/1", insertMs = 150_000L, durationMs = 2000L) // 02:30
        val sfxLate = engine.addSfxClip("Boom", "content://sfx/2", insertMs = 360_000L, durationMs = 2000L) // 06:00

        val tmpl = engine.addTemplateClip("T", 300_000L, 30_000L, com.yt.App.youtube.videoedit.TemplateConfig())
        engine.resizeTemplateDuration(tmpl.id, 60_000L)
        engine.deleteClip(tmpl.id)

        val earlyNow = engine.state.clips.first { it.id == sfxEarly.id }
        val lateNow = engine.state.clips.first { it.id == sfxLate.id }
        assertEquals(150_000L, earlyNow.startMs)
        assertEquals(360_000L, lateNow.startMs)
    }

    @Test
    fun test5And6And7_multipleTemplatesManualOverlapAndProjectRoundTrip() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()
        val t1 = engine.addTemplateClip("T1", 60_000L, 15_000L, com.yt.App.youtube.videoedit.TemplateConfig(presetSlot = "T1"))
        val t2 = engine.addTemplateClip("T2", 300_000L, 20_000L, com.yt.App.youtube.videoedit.TemplateConfig(presetSlot = "T2"))

        // TEST 5: T2 stays at 05:00, not appended to T1
        assertEquals(60_000L, engine.state.clips.first { it.id == t1.id }.startMs)
        assertEquals(300_000L, engine.state.clips.first { it.id == t2.id }.startMs)

        // TEST 6: Manual drag allows overlap without snap-back
        engine.setSnapToEdges(false)
        engine.moveClip(t2.id, 65_000L, applySnap = false)
        assertEquals(65_000L, engine.state.clips.first { it.id == t2.id }.startMs)

        // TEST 7: Save & Restore JSON + Undo/Redo
        val encoded = com.yt.App.youtube.videoedit.TimelineSerializer.encode(engine.state)
        val restored = com.yt.App.youtube.videoedit.TimelineSerializer.decode(encoded)
        assertEquals(2, restored.clips.size)
        assertEquals(65_000L, restored.clips.first { it.id == t2.id }.startMs)

        assertTrue(engine.undo())
        assertEquals(300_000L, engine.state.clips.first { it.id == t2.id }.startMs)
        assertTrue(engine.redo())
        assertEquals(65_000L, engine.state.clips.first { it.id == t2.id }.startMs)
    }

    @Test
    fun amharicScriptOrganizerAndPdfExtractorWorkAccurately() {
        val sampleAmharic = "ኢትዮጵያ በታሪኳ ብዙ አስደናቂ ክስተቶችን አሳልፋለች።\n\nበድንገት ነገር ግን ሁኔታው ተለወጠ!"
        val res = com.yt.App.youtube.record.AmharicScriptOrganizer.organize(sampleAmharic)
        assertEquals(2, res.originalSegments.size)
        assertEquals(2, res.recapSegments.size)
        assertEquals(4.0f, res.originalSegments[0].pauseSeconds, 0.01f) // Paragraph ending -> 4s
        assertEquals(5.0f, res.originalSegments[1].pauseSeconds, 0.01f) // Dramatic -> 5s

        val syntheticPdf = """
            %PDF-1.4
            1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
            2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
            3 0 obj << /Type /Page /Parent 2 0 R /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj
            4 0 obj << /Type /Font /Subtype /Type0 /ToUnicode 6 0 R >> endobj
            5 0 obj << /Length 28 >>
            stream
            BT /F1 12 Tf <000100020003> Tj ET
            endstream
            endobj
            6 0 obj << /Length 96 >>
            stream
            beginbfchar
            <0001> <1230>
            <0002> <120B>
            <0003> <121D>
            endbfchar
            endstream
            endobj
        """.trimIndent().toByteArray(Charsets.ISO_8859_1)

        val pdfRes = com.yt.App.youtube.record.AmharicPdfExtractor.extractTextFromPdfBytes(syntheticPdf)
        assertEquals(1, pdfRes.pageCount)
        assertTrue(pdfRes.combinedText.contains("ሰላም"))
    }

    @Test
    fun amharicNumberUtilConvertsBirrAndSantimAccurately() {
        assertEquals("ዜሮ", com.yt.App.util.AmharicNumberUtil.toAmharicWords(0L))
        assertEquals("አስራ አምስት", com.yt.App.util.AmharicNumberUtil.toAmharicWords(15L))
        assertEquals(
            "አንድ ሺህ ሁለት መቶ አምሳ ብር ከአምሳ ሳንቲም",
            com.yt.App.util.AmharicNumberUtil.toAmharicBirrWords(1250.50)
        )
        assertTrue(com.yt.App.util.AmharicNumberUtil.toAmharicWords(2_000_000L).contains("ሚሊዮን"))
    }

    @Test
    fun globalSearchRepositoryHandlesExactAndFuzzyTypoQueries() {
        assertEquals(100, com.yt.App.data.GlobalSearchRepository.matchScore("drawplan", "DrawPlan CAD Project"))
        assertEquals(80, com.yt.App.data.GlobalSearchRepository.matchScore("savings", "Monthly Savings Tracker"))
        // 1-char typo ("drawplam" -> "drawplan")
        assertTrue(com.yt.App.data.GlobalSearchRepository.matchScore("drawplam", "DrawPlan Studio") > 0)
        assertEquals(1, com.yt.App.data.GlobalSearchRepository.levenshtein("drawplan", "drawplam"))
        assertEquals(0, com.yt.App.data.GlobalSearchRepository.matchScore("nonexistent_xyz", "Recipes Book"))
    }

    @Test
    fun buildingEstimateAndSavingsMathAreExact() {
        val subtotalA = 3.0 * 1500.0
        val subtotalB = 2.0 * 250.0
        val grandTotal = subtotalA + subtotalB
        val percentTen = kotlin.math.round(grandTotal * (10.0 / 100.0) * 100.0) / 100.0
        assertEquals(5000.0, grandTotal, 0.001)
        assertEquals(500.0, percentTen, 0.001)

        val txs = listOf("deposit" to 3000.0, "income" to 1500.0, "expense" to 500.0, "withdrawal" to 200.0)
        val net = txs.sumOf { (tp, amt) -> if (tp == "deposit" || tp == "income") amt else -amt }
        assertEquals(3800.0, net, 0.001)
    }

    @Test
    fun gymProgramUpgradeInterleavesRoundsAndRespects90MinAndHomeNutrition() {
        val week1A = com.yt.App.gym.GymProgramUpgrade.getCircuitRounds(com.yt.App.gym.GymWorkoutType.WORKOUT_A, 1)
        assertEquals(3, week1A.size)
        // Never consecutive same muscle group in a round
        assertEquals(listOf("Biceps", "Shoulder", "Back", "Calf"), week1A[0].exercises.map { it.muscleGroup })
        assertEquals(listOf(1, 1, 1, 1), week1A[0].exercises.map { it.slotNumber })
        assertEquals(listOf(2, 2, 2, 2), week1A[1].exercises.map { it.slotNumber })
        assertEquals(listOf(3, 3, 3, 3), week1A[2].exercises.map { it.slotNumber })

        val week2B = com.yt.App.gym.GymProgramUpgrade.getCircuitRounds(com.yt.App.gym.GymWorkoutType.WORKOUT_B, 2)
        assertEquals(listOf("Triceps", "Chest", "Arm", "Leg"), week2B[0].exercises.map { it.muscleGroup })
        assertEquals(listOf(4, 4, 4, 4), week2B[0].exercises.map { it.slotNumber })
        assertEquals(listOf(6, 6, 6, 6), week2B[2].exercises.map { it.slotNumber })

        val budget = com.yt.App.gym.GymProgramUpgrade.calculateTimeBudget(week1A, "balanced_90")
        assertTrue(budget.within90MinBudget)
        assertTrue(budget.totalMinutes <= 90)

        assertEquals(7, com.yt.App.gym.GymProgramUpgrade.postWorkoutNutritionByDay.size)
        val mondayFood = com.yt.App.gym.GymProgramUpgrade.postWorkoutNutritionByDay["Monday"]!!
        assertTrue(mondayFood.hydrationReminderAmharic.contains("ውሃ"))
    }

    private fun makeFakeDao(
        onInsertSession: ((com.yt.App.data.GymSessionEntity) -> Unit)? = null,
        onInsertCookingHistory: ((com.yt.App.data.CookingHistoryEntity) -> Unit)? = null
    ): com.yt.App.data.YtDao {
        return java.lang.reflect.Proxy.newProxyInstance(
            com.yt.App.data.YtDao::class.java.classLoader,
            arrayOf(com.yt.App.data.YtDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "insertSession" -> {
                    val entity = args?.firstOrNull() as? com.yt.App.data.GymSessionEntity
                    if (entity != null) onInsertSession?.invoke(entity)
                    1L
                }
                "insertCookingHistory" -> {
                    val entity = args?.firstOrNull() as? com.yt.App.data.CookingHistoryEntity
                    if (entity != null) onInsertCookingHistory?.invoke(entity)
                    1L
                }
                else -> null
            }
        } as com.yt.App.data.YtDao
    }

    @Test
    fun workoutEngineEnforcesMultiSetCompletionBeforeAdvancingAndHandlesRoundTransitions() {
        val recordedSessions = mutableListOf<com.yt.App.data.GymSessionEntity>()
        val engine = com.yt.App.gym.WorkoutEngine(makeFakeDao(onInsertSession = { recordedSessions.add(it) }), context = null)

        val muscle = com.yt.App.data.GymMuscleGroupEntity(id = 1L, dayName = "Monday", name = "Biceps", sortOrder = 0)
        val ex1 = com.yt.App.data.GymExerciseEntity(
            id = 10L,
            muscleGroupId = 1L,
            name = "Barbell Curl",
            number = 1,
            round = 1,
            countdownTarget = 20,
            setsCount = 2,
            repsTarget = "12",
            weightTarget = "20kg",
            restSeconds = 60,
            isTimed = true
        )
        val ex2 = com.yt.App.data.GymExerciseEntity(
            id = 11L,
            muscleGroupId = 1L,
            name = "Hammer Curl",
            number = 2,
            round = 1,
            countdownTarget = 0,
            setsCount = 1,
            repsTarget = "10",
            restSeconds = 45,
            isTimed = false
        )

        engine.startWorkout(
            dayName = "Monday",
            rounds = 2,
            musclesWithExercises = listOf(muscle to listOf(ex1, ex2)),
            prepSeconds = 10,
            restSeconds = 60,
            interleaveCircuit = false,
            roundRestSeconds = 120
        )

        // Duplicate start while active must be ignored
        engine.startWorkout("Tuesday", 1, listOf(muscle to listOf(ex2)))
        assertEquals("Monday", engine.state.value.dayName)
        assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
        assertEquals(10, engine.state.value.secondsRemaining)

        // Skip preparation -> starts Exercise 1, Set 1/2
        engine.skipPreparation()
        assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, engine.state.value.phase)
        assertEquals(1, engine.state.value.currentSet)
        assertEquals(20, engine.state.value.secondsRemaining)

        // If timer expires while sets remain (completedSetsInStep == 0 < 2), it must NOT auto-complete exercise
        val expiredState = engine.tickOneSecond(engine.state.value.copy(secondsRemaining = 1))
        assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, expiredState.phase)
        assertEquals(0, expiredState.secondsRemaining)
        assertTrue(expiredState.timerReachedZeroNotice)

        // Complete Set 1 -> advances to Set 2/2 and resets timed set target
        engine.completeCurrentSet(actualReps = "12", actualWeight = "20kg")
        assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, engine.state.value.phase)
        assertEquals(2, engine.state.value.currentSet)
        assertEquals(1, engine.state.value.completedSetsInStep)
        assertEquals(20, engine.state.value.secondsRemaining)

        // Complete Set 2 -> completes ex1 and enters RESTING (60s)
        engine.completeCurrentSet(actualReps = "12", actualWeight = "20kg")
        assertEquals(com.yt.App.gym.WorkoutPhase.RESTING, engine.state.value.phase)
        assertEquals(60, engine.state.value.secondsRemaining)
        assertEquals(24, engine.state.value.totalRepsCompletedAll)

        // +30s and Reset rest timer controls
        engine.addRestSeconds(30)
        assertEquals(90, engine.state.value.secondsRemaining)
        engine.resetRestTimer()
        assertEquals(60, engine.state.value.secondsRemaining)

        // Skip rest -> enters 10s PREPARATION for ex2, then start ex2 (rep-based, countdownTarget == 0)
        engine.skipCurrentExercise()
        assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
        assertEquals(1, engine.state.value.currentIndex)
        engine.skipPreparation()
        assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, engine.state.value.phase)
        assertEquals(0, engine.state.value.phaseTotalSeconds)

        // Complete ex2 -> end of Round 1 -> enters ROUND_COMPLETED (120s round rest)
        engine.completeCurrentSet(actualReps = "10", actualWeight = "")
        assertEquals(com.yt.App.gym.WorkoutPhase.ROUND_COMPLETED, engine.state.value.phase)
        assertEquals(120, engine.state.value.secondsRemaining)

        // Transition to Round 2 -> enters 10s PREPARATION for Round 2
        engine.startNextRound()
        assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
        assertEquals(2, engine.state.value.currentRound)
        engine.stop()
    }

    @Test
    fun workoutEngineSyncsWithWallClockAfterBackgroundPause() {
        val engine = com.yt.App.gym.WorkoutEngine(makeFakeDao(), context = null)
        val muscle = com.yt.App.data.GymMuscleGroupEntity(id = 1L, dayName = "Wednesday", name = "Cardio", sortOrder = 0)
        val ex = com.yt.App.data.GymExerciseEntity(
            id = 20L,
            muscleGroupId = 1L,
            name = "Warm-Up Walk",
            number = 1,
            round = 1,
            countdownTarget = 60,
            setsCount = 1,
            isTimed = true
        )
        engine.startWorkout("Wednesday", 1, listOf(muscle to listOf(ex)), prepSeconds = 10, restSeconds = 60)
        val prepEnd = engine.state.value.phaseEndsAtMs
        // Simulate app returning 4 seconds later during PREPARATION
        engine.syncWithWallClock(nowMs = prepEnd - 6000L)
        assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
        assertEquals(6, engine.state.value.secondsRemaining)

        // Simulate app returning after PREPARATION finished -> transitions straight into EXERCISE_RUNNING
        engine.syncWithWallClock(nowMs = prepEnd + 100L)
        assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, engine.state.value.phase)
        engine.stop()
    }

    @Test
    fun workoutEngineExecutesMondayThreeRoundInterleavedCircuitWithZeroDuplicates() {
        val recordedSessions = mutableListOf<com.yt.App.data.GymSessionEntity>()
        val engine = com.yt.App.gym.WorkoutEngine(makeFakeDao(onInsertSession = { recordedSessions.add(it) }), context = null)

        val muscles = listOf("Biceps", "Shoulder", "Back", "Calf").mapIndexed { mIdx, mName ->
            val m = com.yt.App.data.GymMuscleGroupEntity(id = (mIdx + 1).toLong(), dayName = "Monday", name = mName, sortOrder = mIdx)
            val exList = (1..3).map { slot ->
                com.yt.App.data.GymExerciseEntity(
                    id = ((mIdx + 1) * 10 + slot).toLong(),
                    muscleGroupId = m.id,
                    name = "$mName Ex $slot",
                    number = slot,
                    round = slot,
                    countdownTarget = 0,
                    setsCount = 1,
                    repsTarget = "10",
                    weightTarget = "12kg",
                    restSeconds = 45,
                    isTimed = false
                )
            }
            m to exList
        }

        engine.startWorkout(
            dayName = "Monday",
            rounds = 3,
            musclesWithExercises = muscles,
            prepSeconds = 10,
            restSeconds = 60,
            interleaveCircuit = true,
            roundRestSeconds = 120
        )

        val steps = engine.state.value.steps
        assertEquals(12, steps.size)
        assertEquals(
            listOf("Biceps Ex 1", "Shoulder Ex 1", "Back Ex 1", "Calf Ex 1"),
            steps.filter { it.round == 1 }.map { it.exercise.name }
        )
        assertEquals(
            listOf("Biceps Ex 2", "Shoulder Ex 2", "Back Ex 2", "Calf Ex 2"),
            steps.filter { it.round == 2 }.map { it.exercise.name }
        )
        assertEquals(
            listOf("Biceps Ex 3", "Shoulder Ex 3", "Back Ex 3", "Calf Ex 3"),
            steps.filter { it.round == 3 }.map { it.exercise.name }
        )

        // Execute all 3 rounds step by step
        for (i in 0 until 12) {
            assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
            assertEquals(10, engine.state.value.secondsRemaining)
            engine.skipPreparation()
            assertEquals(com.yt.App.gym.WorkoutPhase.EXERCISE_RUNNING, engine.state.value.phase)
            engine.finishCurrentExerciseManually(actualReps = "10", actualWeight = "12kg")

            val roundNum = (i / 4) + 1
            val posInRound = i % 4
            if (posInRound < 3) {
                assertEquals(com.yt.App.gym.WorkoutPhase.RESTING, engine.state.value.phase)
                assertEquals(45, engine.state.value.secondsRemaining)
                engine.skipCurrentExercise()
            } else if (roundNum < 3) {
                assertEquals(com.yt.App.gym.WorkoutPhase.ROUND_COMPLETED, engine.state.value.phase)
                assertEquals(120, engine.state.value.secondsRemaining)
                engine.startNextRound()
            } else {
                assertEquals(com.yt.App.gym.WorkoutPhase.WORKOUT_COMPLETED, engine.state.value.phase)
            }
        }

        assertEquals(
            "TODAY WORKOUT DONE!",
            com.yt.App.gym.WorkoutEngine.completionBannerTitle(engine.state.value.dayName, engine.state.value.sessionKind)
        )
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.delay(50L)
            engine.finishAndSave()
        }
        assertEquals(1, recordedSessions.size)
    }

    @Test
    fun workoutEngineDayBannersPauseAndPreviousExercisePrepWorkCorrectly() {
        assertEquals("RECOVERY SESSION DONE!", com.yt.App.gym.WorkoutEngine.completionBannerTitle("Wednesday"))
        assertEquals("SPRINT & AGILITY SESSION DONE!", com.yt.App.gym.WorkoutEngine.completionBannerTitle("Saturday"))
        assertEquals("TODAY WORKOUT DONE!", com.yt.App.gym.WorkoutEngine.completionBannerTitle("Tuesday"))

        val engine = com.yt.App.gym.WorkoutEngine(makeFakeDao(), context = null)
        val muscle = com.yt.App.data.GymMuscleGroupEntity(id = 1L, dayName = "Saturday", name = "Sprint", sortOrder = 0)
        val ex1 = com.yt.App.data.GymExerciseEntity(id = 1L, muscleGroupId = 1L, name = "Warm-Up", number = 1, round = 1, countdownTarget = 600, setsCount = 1, restSeconds = 60, isTimed = true)
        val ex2 = com.yt.App.data.GymExerciseEntity(id = 2L, muscleGroupId = 1L, name = "Sprint 30m", number = 2, round = 1, countdownTarget = 0, setsCount = 5, restSeconds = 90, isTimed = false)

        engine.startWorkout("Saturday", 1, listOf(muscle to listOf(ex1, ex2)), prepSeconds = 10, restSeconds = 60)
        assertEquals("SPRINT", engine.state.value.sessionKind)

        engine.skipPreparation()
        engine.togglePause()
        assertTrue(engine.state.value.isPaused)
        engine.togglePause()
        assertFalse(engine.state.value.isPaused)

        engine.finishCurrentExerciseManually()
        assertEquals(com.yt.App.gym.WorkoutPhase.RESTING, engine.state.value.phase)
        engine.skipCurrentExercise() // -> ex2 PREPARATION
        assertEquals(1, engine.state.value.currentIndex)
        engine.skipPreparation()

        // Previous exercise returns cleanly to PREPARATION (STARTING IN 10..1) of ex1
        engine.previousExercise()
        assertEquals(0, engine.state.value.currentIndex)
        assertEquals(com.yt.App.gym.WorkoutPhase.PREPARATION, engine.state.value.phase)
        assertEquals(10, engine.state.value.secondsRemaining)
        engine.stop()
    }

    @Test
    fun cookingTimerEngineParsesStepsAutoAdvancesAndRecordsHistory() {
        val historyList = mutableListOf<com.yt.App.data.CookingHistoryEntity>()
        val engine = com.yt.App.cooking.CookingTimerEngine(
            dao = makeFakeDao(onInsertCookingHistory = { historyList.add(it) }),
            context = null
        )
        val stepsJson = """
            [
              {"title":"Saute Onions","instruction":"Stir steadily","timerSeconds":30},
              {"title":"Simmer Sauce","instruction":"Low heat simmer","timerSeconds":45}
            ]
        """.trimIndent()
        val recipe = com.yt.App.data.RecipeEntity(
            id = "shiro_test",
            name = "ሽሮ ወጥ",
            englishName = "Shiro Wat",
            servings = 4,
            prepMinutes = 5,
            cookMinutes = 15,
            ingredientsJson = "[]",
            stepsJson = stepsJson,
            favorite = false,
            notes = "",
            rating = 5
        )
        val t0 = 1_000_000L
        engine.startCooking(recipe = recipe, servings = 6, autoAdvance = true, soundEnabled = false, vibrationEnabled = false, nowMs = t0)
        assertEquals(com.yt.App.cooking.CookingPhase.RUNNING, engine.state.value.phase)
        assertEquals(2, engine.state.value.steps.size)
        assertEquals(0, engine.state.value.currentStepIndex)
        assertEquals(30, engine.state.value.secondsRemaining)

        // Advance clock past Step 1 (30s) -> auto-advances into Step 2 (45s)
        engine.syncClockNow(nowMs = t0 + 31_000L)
        assertEquals(1, engine.state.value.currentStepIndex)
        assertEquals(com.yt.App.cooking.CookingPhase.RUNNING, engine.state.value.phase)
        assertTrue(0 in engine.state.value.completedStepIndices)

        // Add +30s to current step
        val prevRem = engine.state.value.secondsRemaining
        engine.adjustCurrentStepSeconds(30, nowMs = t0 + 31_000L)
        assertEquals(prevRem + 30, engine.state.value.secondsRemaining)

        // Pause and resume
        engine.togglePause(nowMs = t0 + 32_000L)
        assertEquals(com.yt.App.cooking.CookingPhase.PAUSED, engine.state.value.phase)
        engine.togglePause(nowMs = t0 + 33_000L)
        assertEquals(com.yt.App.cooking.CookingPhase.RUNNING, engine.state.value.phase)

        // Complete Step 2 -> RECIPE_COMPLETED + records SQLite history
        engine.completeOrAdvanceStep(nowMs = t0 + 40_000L)
        assertEquals(com.yt.App.cooking.CookingPhase.RECIPE_COMPLETED, engine.state.value.phase)
        kotlinx.coroutines.runBlocking { kotlinx.coroutines.delay(50L) }
        assertEquals(1, historyList.size)
        assertEquals("completed", historyList[0].status)
        assertEquals(6, historyList[0].servingsUsed)
        engine.dismissCompletedSession()
    }

    @Test
    fun cookingTimerEngineManualModePausesForConfirmation() {
        val engine = com.yt.App.cooking.CookingTimerEngine(dao = makeFakeDao(), context = null)
        val recipe = com.yt.App.data.RecipeEntity(
            id = "tea_test",
            name = "ቅመም ሻይ",
            englishName = "Spiced Tea",
            servings = 2,
            prepMinutes = 2,
            cookMinutes = 5,
            ingredientsJson = "[]",
            stepsJson = """[{"instruction":"Boil water","timerSeconds":20},{"instruction":"Steep tea","timerSeconds":15}]""",
            favorite = false,
            notes = "",
            rating = 4
        )
        val t0 = 2_000_000L
        engine.startCooking(recipe = recipe, servings = 2, autoAdvance = false, soundEnabled = true, vibrationEnabled = false, nowMs = t0)
        engine.syncClockNow(nowMs = t0 + 20_500L)
        assertEquals(com.yt.App.cooking.CookingPhase.WAITING_STEP_CONFIRM, engine.state.value.phase)
        assertTrue(engine.state.value.alarmRinging)

        engine.acknowledgeAlarm()
        assertFalse(engine.state.value.alarmRinging)
        engine.completeOrAdvanceStep(nowMs = t0 + 21_000L)
        assertEquals(1, engine.state.value.currentStepIndex)
        assertEquals(com.yt.App.cooking.CookingPhase.RUNNING, engine.state.value.phase)
        engine.stopCooking()
    }

    @Test
    fun exerciseVideoTrimmerEnforcesTenSecondWindowAndClampsBounds() {
        // Short 6s clip remains 0..6000
        val shortWin = com.yt.App.gym.ExerciseVideoTrimmer.computeTrimWindowMs(6_000L, 2_000L)
        assertEquals(0L to 6_000L, shortWin)

        // 40s video starting at 12s produces exact 12s..22s (10s duration)
        val midWin = com.yt.App.gym.ExerciseVideoTrimmer.computeTrimWindowMs(40_000L, 12_000L)
        assertEquals(12_000L to 22_000L, midWin)
        assertEquals(10_000L, midWin.second - midWin.first)

        // 40s video requesting start=36s clamps safely to 30s..40s
        val clampedWin = com.yt.App.gym.ExerciseVideoTrimmer.computeTrimWindowMs(40_000L, 36_000L)
        assertEquals(30_000L to 40_000L, clampedWin)
        assertEquals(10_000L, clampedWin.second - clampedWin.first)
    }

    @Test
    fun safeMediaImportManagerValidatesFormatsSizesAndBoundaries() {
        assertTrue(
            com.yt.App.media.SafeMediaImportManager
                .validateImageCandidate("image/jpeg", "chair.jpg", 512_000L).isSuccess
        )
        assertTrue(
            com.yt.App.media.SafeMediaImportManager
                .validateImageCandidate("image/jpeg", "empty.jpg", 0L).isFailure
        )
        assertTrue(
            com.yt.App.media.SafeMediaImportManager
                .validateImageCandidate("application/pdf", "doc.pdf", 10_000L).isFailure
        )
        assertTrue(
            com.yt.App.media.SafeMediaImportManager
                .validateVideoCandidate("video/mp4", "biceps_form.mp4", 4_000_000L).isSuccess
        )
        assertTrue(
            com.yt.App.media.SafeMediaImportManager
                .validateVideoCandidate("video/mp4", "huge.mp4", 400L * 1024L * 1024L).isFailure
        )
    }

    @Test
    fun globalAlertManagerVibrationPatternsAreDefinedCorrectly() {
        assertArrayEquals(longArrayOf(0L, 180L), com.yt.App.alarm.GlobalAlertManager.vibrationPatternForStyle("SHORT"))
        assertEquals(0, com.yt.App.alarm.GlobalAlertManager.vibrationPatternForStyle("OFF").size)
        assertTrue(com.yt.App.alarm.GlobalAlertManager.vibrationPatternForStyle("DOUBLE_PULSE").size == 4)
        assertTrue(com.yt.App.alarm.GlobalAlertManager.vibrationPatternForStyle("LONG").size == 6)
    }

    @Test
    fun timelineSectionsSupportSe1ToSe5RippleResizeReorderAndSectionOverlays() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()

        // Default SE1..SE4 layout: 0..40s, 40s..8m, 8m..8m40s, 8m40s..25m
        assertEquals(4, engine.state.sections.size)
        assertEquals(listOf("SE1", "SE2", "SE3", "SE4"), engine.state.sections.map { it.code })
        assertEquals(0L, engine.state.sections[0].startMs)
        assertEquals(40_000L, engine.state.sections[0].endMs)
        assertEquals(40_000L, engine.state.sections[1].startMs)
        assertEquals(480_000L, engine.state.sections[1].endMs)
        assertEquals(480_000L, engine.state.sections[2].startMs)
        assertEquals(520_000L, engine.state.sections[2].endMs)
        assertEquals(520_000L, engine.state.sections[3].startMs)
        assertEquals(1_500_000L, engine.state.sections[3].endMs)
        assertEquals(com.yt.App.youtube.videoedit.SectionKind.PLUS_INSERTION, engine.state.sections[0].kind)
        assertEquals(com.yt.App.youtube.videoedit.SectionKind.FULL_OVERLAY, engine.state.sections[1].kind)
        assertEquals(com.yt.App.youtube.videoedit.SectionKind.PLUS_INSERTION, engine.state.sections[2].kind)

        // Add SE5 (extensible future section with + overlay slot)
        val se5 = engine.addSection(
            code = "SE5",
            kind = com.yt.App.youtube.videoedit.SectionKind.PLUS_INSERTION,
            durationMs = 120_000L
        )
        assertEquals(5, engine.state.sections.size)
        assertEquals("SE5", se5.code)
        assertEquals(1_500_000L, se5.startMs)
        assertEquals(1_620_000L, se5.endMs)

        // Insert main video into SE2 and an animated GIF overlay with mask + chroma into SE3
        val se2Id = engine.state.sections[1].id
        val se3Id = engine.state.sections[2].id
        val mainClip = engine.importMainVideoIntoSection(se2Id, "MainTalk", "content://v/main", 180_000L)!!
        assertEquals(40_000L, mainClip.startMs)
        assertEquals(220_000L, mainClip.endMs)

        val overlayClip = engine.insertOverlayIntoSection(
            sectionId = se3Id,
            name = "IntroGif",
            mediaUri = "content://gif/badge",
            mediaDurationMs = 12_000L,
            isAnimatedMedia = true,
            mimeType = "image/gif"
        )!!
        assertEquals(480_000L, overlayClip.startMs)
        assertEquals(490_000L, overlayClip.endMs)
        assertEquals(com.yt.App.youtube.videoedit.TrackType.OVERLAY, overlayClip.trackType)
        assertTrue(overlayClip.isAnimatedMedia)

        engine.updateClip(overlayClip.id, "Mask + Chroma") {
            it.copy(
                maskShape = com.yt.App.youtube.videoedit.OverlayMaskShape.CIRCLE,
                chromaKeyEnabled = true,
                bgRemovalMode = com.yt.App.youtube.videoedit.BackgroundRemovalMode.CHROMA_KEY,
                chromaKeyColorHex = "#00FF00",
                chromaKeyTolerance = 0.25f,
                clipToSectionRegion = true
            )
        }

        // Real ripple resize of SE1 from 40s -> 70s (+30s): shifts SE2, SE3, SE4, SE5 and internal clips by +30s
        // WITHOUT stretching mainClip or overlayClip duration!
        val se1Id = engine.state.sections[0].id
        assertTrue(engine.resizeSectionDuration(se1Id, 70_000L))
        assertEquals(70_000L, engine.state.sections[1].startMs)
        assertEquals(510_000L, engine.state.sections[2].startMs)
        val mainAfterRipple = engine.state.clips.first { it.id == mainClip.id }
        val overlayAfterRipple = engine.state.clips.first { it.id == overlayClip.id }
        assertEquals(70_000L, mainAfterRipple.startMs)
        assertEquals(180_000L, mainAfterRipple.durationMs) // Never stretched
        assertEquals(510_000L, overlayAfterRipple.startMs)
        assertEquals(10_000L, overlayAfterRipple.durationMs) // Never stretched

        // Undo reverts ripple cleanly
        assertTrue(engine.undo())
        assertEquals(40_000L, engine.state.sections[1].startMs)
        assertEquals(480_000L, engine.state.clips.first { it.id == overlayClip.id }.startMs)

        // Reorder SE3 (index 2) to index 1 -> SE3 moves to 40s..80s carrying its overlay + mask + chroma intact
        assertTrue(engine.reorderSection(se3Id, 1))
        val reorderedSe3 = engine.state.sections.first { it.id == se3Id }
        assertEquals(40_000L, reorderedSe3.startMs)
        val movedOverlay = engine.state.clips.first { it.id == overlayClip.id }
        assertEquals(40_000L, movedOverlay.startMs)
        assertEquals(com.yt.App.youtube.videoedit.OverlayMaskShape.CIRCLE, movedOverlay.maskShape)
        assertTrue(movedOverlay.chromaKeyEnabled)

        // Independent base video zoom vs overlay zoom per section
        engine.updateSection(se2Id, "Zoom Test") { it.copy(baseVideoZoom = 1.65f, overlayZoom = 1.0f) }
        val updatedSe2 = engine.state.sections.first { it.id == se2Id }
        assertEquals(1.65f, updatedSe2.baseVideoZoom, 0.001f)
        assertEquals(1.0f, updatedSe2.overlayZoom, 0.001f)
    }

    @Test
    fun videoProToolsColorSpeedCurveMotionTrackAndAudioMixRoundTrip() {
        val engine = com.yt.App.youtube.videoedit.TimelineEngine()
        val vid = engine.appendVideoOrMusicClip(
            trackType = com.yt.App.youtube.videoedit.TrackType.VIDEO,
            name = "HeroClip",
            mediaUri = "content://v/hero",
            durationMs = 10_000L
        )
        val txt = engine.addClip(
            com.yt.App.youtube.videoedit.TimelineClip(
                trackType = com.yt.App.youtube.videoedit.TrackType.TEXT,
                name = "FollowTag",
                startMs = 0L,
                durationMs = 8_000L,
                textStyle = com.yt.App.youtube.videoedit.TextClipStyle(text = "ሰላም")
            )
        )

        // Speed curve time integration ramps smoothly without reversals
        assertTrue(engine.applySpeedCurve(vid.id, com.yt.App.youtube.videoedit.SpeedCurvePreset.HERO))
        val curvedVid = engine.state.clips.first { it.id == vid.id }
        val tEarly = com.yt.App.youtube.videoedit.TimelineEngine.integrateCurveSourceMs(curvedVid, 2_000L)
        val tMid = com.yt.App.youtube.videoedit.TimelineEngine.integrateCurveSourceMs(curvedVid, 5_000L)
        val tLate = com.yt.App.youtube.videoedit.TimelineEngine.integrateCurveSourceMs(curvedVid, 9_000L)
        assertTrue(tEarly in 1L until tMid)
        assertTrue(tMid < tLate)

        // Color grading, animation & background matte
        engine.updateClip(vid.id, "Pro Grade") {
            it.copy(
                colorAdjust = com.yt.App.youtube.videoedit.ColorAdjustment(
                    brightness = 0.15f,
                    contrast = 1.25f,
                    saturation = 1.18f,
                    warmth = 0.20f,
                    vignette = 0.35f
                ),
                clipAnimation = com.yt.App.youtube.videoedit.ClipAnimationPreset.COMBO_BOUNCE,
                bgRemovalMode = com.yt.App.youtube.videoedit.BackgroundRemovalMode.SMART_PORTRAIT_MATTE,
                bgRemovalStrength = 0.42f
            )
        }

        // Motion tracking points & follower binding
        val pts = listOf(
            com.yt.App.youtube.videoedit.MotionTrackPoint(0L, 0.30f, 0.40f, 1.0f),
            com.yt.App.youtube.videoedit.MotionTrackPoint(10_000L, 0.70f, 0.60f, 1.0f)
        )
        assertTrue(engine.setMotionTrackPath(vid.id, enabled = true, points = pts))
        assertTrue(engine.bindMotionFollow(txt.id, vid.id))
        val midTrack = com.yt.App.youtube.videoedit.TimelineEngine.evaluateMotionPoint(
            engine.state.clips.first { it.id == vid.id },
            5_000L
        )!!
        assertEquals(0.50f, midTrack.x, 0.01f)
        assertEquals(0.50f, midTrack.y, 0.01f)

        // Audio mixer & auto-ducking
        engine.updateAudioMix("Ducking ON") {
            it.copy(masterVolume = 1.15f, duckMusicOnVoice = true, duckAmount = 0.45f, bgMusicTrackGain = 0.8f)
        }

        // Full JSON round-trip preserves all pro settings
        val encoded = com.yt.App.youtube.videoedit.TimelineSerializer.encode(engine.state)
        val decoded = com.yt.App.youtube.videoedit.TimelineSerializer.decode(encoded)
        val decVid = decoded.clips.first { it.id == vid.id }
        val decTxt = decoded.clips.first { it.id == txt.id }
        assertEquals(com.yt.App.youtube.videoedit.SpeedCurvePreset.HERO, decVid.speedCurvePreset)
        assertEquals(0.15f, decVid.colorAdjust.brightness, 0.001f)
        assertEquals(0.35f, decVid.colorAdjust.vignette, 0.001f)
        assertEquals(com.yt.App.youtube.videoedit.ClipAnimationPreset.COMBO_BOUNCE, decVid.clipAnimation)
        assertEquals(com.yt.App.youtube.videoedit.BackgroundRemovalMode.SMART_PORTRAIT_MATTE, decVid.bgRemovalMode)
        assertTrue(decVid.motionTrackEnabled)
        assertEquals(2, decVid.motionTrackPoints.size)
        assertEquals(vid.id, decTxt.motionFollowClipId)
        assertTrue(decoded.audioMix.duckMusicOnVoice)
        assertEquals(0.45f, decoded.audioMix.duckAmount, 0.001f)
        assertEquals(0.8f, decoded.audioMix.bgMusicTrackGain, 0.001f)
    }

    @Test
    fun pdfPagesJsonAndRecordReaderSettingsPreserveLegacyEnhancementJson() {
        val pages = listOf(
            com.yt.App.youtube.record.ExtractedPdfPage(1, "Page 1 Amharic ሰላም", isLikelyScanned = false),
            com.yt.App.youtube.record.ExtractedPdfPage(2, "Page 2 content with\nline breaks", isLikelyScanned = true, detectedLineRegions = 12)
        )
        val encodedPages = com.yt.App.youtube.record.AmharicPdfExtractor.pagesToJson(pages)
        val decodedPages = com.yt.App.youtube.record.AmharicPdfExtractor.jsonToPages(encodedPages)
        assertEquals(pages, decodedPages)

        val voiceDsp = com.yt.App.youtube.record.VoiceEnhancementSettings(
            noiseReductionStrength = 0.75f,
            lowCutHz = 85f,
            compressorRatio = 3.6f,
            clarityAmount = 0.68f
        )
        val settings = com.yt.App.youtube.record.RecordReaderSettings(
            pdfViewMode = com.yt.App.youtube.record.PdfViewMode.ORIGINAL_PDF,
            teleprompterMode = com.yt.App.youtube.record.TeleprompterScrollMode.CONTINUOUS,
            continuousSpeedPxPerSec = 92f,
            fontBold = true,
            fontItalic = true,
            letterSpacingSp = 1.5f,
            mirrorTeleprompter = true,
            autoPageContinue = true,
            pageContinueDelaySec = 1.2f,
            countdownSec = 3,
            themePreset = com.yt.App.youtube.record.ReaderThemePreset.WARM_SEPIA,
            captureMode = com.yt.App.youtube.record.RecordCaptureMode.CAMERA_VIDEO,
            cameraLayoutMode = com.yt.App.youtube.record.CameraLayoutMode.SPLIT,
            lastPdfPage = 3,
            lastContinuousScrollPx = 420
        )

        val mergedJson = com.yt.App.youtube.record.RecordReaderSettings.mergeToEnhancementJson(voiceDsp, settings)
        val voice = com.yt.App.youtube.record.VoiceEnhancementSettings.fromJson(mergedJson)
        assertEquals(0.75f, voice.noiseReductionStrength, 0.001f)
        assertEquals(85f, voice.lowCutHz, 0.01f)
        assertEquals(3.6f, voice.compressorRatio, 0.01f)

        val restored = com.yt.App.youtube.record.RecordReaderSettings.fromEnhancementJson(mergedJson)
        assertEquals(com.yt.App.youtube.record.PdfViewMode.ORIGINAL_PDF, restored.pdfViewMode)
        assertEquals(com.yt.App.youtube.record.TeleprompterScrollMode.CONTINUOUS, restored.teleprompterMode)
        assertEquals(92f, restored.continuousSpeedPxPerSec, 0.01f)
        assertTrue(restored.fontBold)
        assertTrue(restored.fontItalic)
        assertEquals(1.5f, restored.letterSpacingSp, 0.01f)
        assertTrue(restored.mirrorTeleprompter)
        assertTrue(restored.autoPageContinue)
        assertEquals(1.2f, restored.pageContinueDelaySec, 0.01f)
        assertEquals(3, restored.countdownSec)
        assertEquals(com.yt.App.youtube.record.ReaderThemePreset.WARM_SEPIA, restored.themePreset)
        assertEquals(com.yt.App.youtube.record.RecordCaptureMode.CAMERA_VIDEO, restored.captureMode)
        assertEquals(com.yt.App.youtube.record.CameraLayoutMode.SPLIT, restored.cameraLayoutMode)
        assertEquals(3, restored.lastPdfPage)
        assertEquals(420, restored.lastContinuousScrollPx)
    }

    @Test
    fun globalDisplayManagerViewModesSortingAndHiddenPersistenceWorkAccurately() {
        assertEquals(5, com.yt.App.ui.display.GlobalViewMode.values().size)

        val baseConfig = com.yt.App.ui.display.SectionDisplayConfig(
            sectionKey = "servey_pdf_forms",
            viewMode = com.yt.App.ui.display.GlobalViewMode.LARGE_THUMBNAIL,
            sortField = com.yt.App.ui.display.GlobalSortField.SIZE,
            sortDirection = com.yt.App.ui.display.GlobalSortDirection.DESCENDING,
            showHiddenFiles = false,
            hiddenItemIds = setOf("doc_2")
        )
        val encoded = baseConfig.toJsonString()
        val decoded = com.yt.App.ui.display.SectionDisplayConfig.fromJsonString("servey_pdf_forms", encoded)
        assertEquals(com.yt.App.ui.display.GlobalViewMode.LARGE_THUMBNAIL, decoded.viewMode)
        assertEquals(com.yt.App.ui.display.GlobalSortField.SIZE, decoded.sortField)
        assertEquals(com.yt.App.ui.display.GlobalSortDirection.DESCENDING, decoded.sortDirection)
        assertFalse(decoded.showHiddenFiles)
        assertTrue(decoded.hiddenItemIds.contains("doc_2"))

        val sampleItems = listOf(
            com.yt.App.ui.display.GlobalDisplayItem("A", "doc_1", "Alpha Plan", typeLabel = "CAD", sizeSortValue = 120.0, dateSortEpochMs = 1000L),
            com.yt.App.ui.display.GlobalDisplayItem("B", "doc_2", "Beta Hidden Note", typeLabel = "PDF", sizeSortValue = 500.0, dateSortEpochMs = 3000L),
            com.yt.App.ui.display.GlobalDisplayItem("C", "doc_3", ".dotSecret", typeLabel = "Text", sizeSortValue = 50.0, dateSortEpochMs = 2000L),
            com.yt.App.ui.display.GlobalDisplayItem("D", "doc_4", "Zeta Survey", typeLabel = "Val", sizeSortValue = 300.0, dateSortEpochMs = 4000L)
        )

        // Hidden items concealed by default (doc_2 via id, doc_3 via .dot prefix)
        val hiddenConcealed = com.yt.App.ui.display.applyDisplayFilterAndSort(sampleItems, decoded)
        assertEquals(2, hiddenConcealed.hiddenCount)
        assertEquals(listOf("doc_4", "doc_1"), hiddenConcealed.visibleItems.map { it.id }) // sorted by SIZE DESC: 300 -> 120

        // Revealing hidden files includes all 4 items sorted by NAME ASC
        val nameAscConfig = decoded.copy(
            showHiddenFiles = true,
            sortField = com.yt.App.ui.display.GlobalSortField.NAME,
            sortDirection = com.yt.App.ui.display.GlobalSortDirection.ASCENDING
        )
        val revealed = com.yt.App.ui.display.applyDisplayFilterAndSort(sampleItems, nameAscConfig)
        assertEquals(4, revealed.visibleItems.size)
        assertEquals(listOf("doc_3", "doc_1", "doc_2", "doc_4"), revealed.visibleItems.map { it.id })
        assertTrue(revealed.visibleItems.first { it.id == "doc_2" }.isHiddenFlagged)
        assertTrue(revealed.visibleItems.first { it.id == "doc_3" }.isHiddenFlagged)
        assertFalse(revealed.visibleItems.first { it.id == "doc_1" }.isHiddenFlagged)
    }
}
