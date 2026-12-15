package com.yt.App.gym

import com.yt.App.data.GymDayEntity
import com.yt.App.data.GymExerciseEntity
import com.yt.App.data.GymMuscleGroupEntity
import com.yt.App.data.YtDao
import kotlin.math.roundToInt

data class GymFitnessGoal(
    val id: String,
    val english: String,
    val amharic: String,
    val focus: String
)

enum class GymWorkoutType {
    WORKOUT_A,
    WORKOUT_B,
    CARDIO_STRETCH,
    SPRINT_AGILITY,
    FULL_REST
}

data class GymDayScheduleSpec(
    val dayName: String,
    val amharicDay: String,
    val timeWindow: String,
    val workoutType: GymWorkoutType,
    val titleAmharic: String,
    val titleEnglish: String,
    val muscles: List<String>,
    val durationTargetMinutes: Int,
    val notesAmharic: String
)

data class CanonicalGymExercise(
    val slotNumber: Int,
    val week: Int,
    val roundNumber: Int,
    val muscleGroup: String,
    val name: String,
    val amharicCue: String,
    val setsLabel: String,
    val defaultSets: Int,
    val repsTarget: String,
    val isHeavyCompound: Boolean,
    val restBetweenSetsSeconds: Int,
    val restAfterExerciseSeconds: Int,
    val executionSecondsPerSet: Int
)

data class InterleavedCircuitRound(
    val roundNumber: Int,
    val week: Int,
    val exercises: List<CanonicalGymExercise>
)

data class GymTimeBudgetBreakdown(
    val warmUpMinutes: Int,
    val roundsMinutes: Int,
    val coolDownMinutes: Int,
    val totalMinutes: Int,
    val within90MinBudget: Boolean
)

data class CardioSprintDrill(
    val title: String,
    val durationOrReps: String,
    val restLabel: String,
    val instructionAmharic: String
)

data class AmharicPostWorkoutMeal(
    val dayName: String,
    val amharicDay: String,
    val workoutFocusAmharic: String,
    val mainMealAmharic: String,
    val snackAndDrinkAmharic: String,
    val hydrationReminderAmharic: String,
    val allowedFoodsUsed: List<String>,
    val timingNoteAmharic: String
)

data class GymMergePreviewItem(
    val dayName: String,
    val timeWindow: String,
    val exercisesToAddCount: Int,
    val existingPreservedCount: Int
)

object GymProgramUpgrade {

    val goals: List<GymFitnessGoal> = listOf(
        GymFitnessGoal("muscle", "Muscle Growth", "የጡንቻ እድገት", "Progressive 2-week hypertrophy & form control."),
        GymFitnessGoal("endurance", "Endurance", "ጽናት", "Interleaved circuit rounds & Wednesday cardio pacing."),
        GymFitnessGoal("speed", "Speed", "ፍጥነት", "Saturday Sprint acceleration & agility drills.")
    )

    val weeklySchedule: List<GymDayScheduleSpec> = listOf(
        GymDayScheduleSpec(
            dayName = "Monday",
            amharicDay = "ሰኞ",
            timeWindow = "12:00 AM–1:30 AM",
            workoutType = GymWorkoutType.WORKOUT_A,
            titleAmharic = "Workout A – Biceps, Shoulder, Back, Calf",
            titleEnglish = "Workout A: Pull, Shoulders & Calves",
            muscles = listOf("Biceps", "Shoulder", "Back", "Calf"),
            durationTargetMinutes = 90,
            notesAmharic = "በእያንዳንዱ Round ከእያንዳንዱ Muscle Group 1 Exercise ብቻ (3 Rounds)"
        ),
        GymDayScheduleSpec(
            dayName = "Tuesday",
            amharicDay = "ማክሰኞ",
            timeWindow = "11:00 PM–12:30 AM",
            workoutType = GymWorkoutType.WORKOUT_B,
            titleAmharic = "Workout B – Triceps, Chest, Arm, Leg",
            titleEnglish = "Workout B: Push, Arms & Legs",
            muscles = listOf("Triceps", "Chest", "Arm", "Leg"),
            durationTargetMinutes = 90,
            notesAmharic = "በእያንዳንዱ Round ከእያንዳንዱ Muscle Group 1 Exercise ብቻ (3 Rounds)"
        ),
        GymDayScheduleSpec(
            dayName = "Wednesday",
            amharicDay = "ረቡዕ",
            timeWindow = "20–25 ደቂቃ",
            workoutType = GymWorkoutType.CARDIO_STRETCH,
            titleAmharic = "ቀላል ሩጫ ወይም መራመድ እና Stretching",
            titleEnglish = "Light Jog / Brisk Walk & Stretching",
            muscles = emptyList(),
            durationTargetMinutes = 35,
            notesAmharic = "20–25 ደቂቃ ቀላል ሩጫ ወይም መራመድ + 10 ደቂቃ ሙሉ የሰውነት Stretching"
        ),
        GymDayScheduleSpec(
            dayName = "Thursday",
            amharicDay = "ሐሙስ",
            timeWindow = "12:00 AM–1:30 AM",
            workoutType = GymWorkoutType.WORKOUT_A,
            titleAmharic = "Workout A – Biceps, Shoulder, Back, Calf",
            titleEnglish = "Workout A: Pull, Shoulders & Calves",
            muscles = listOf("Biceps", "Shoulder", "Back", "Calf"),
            durationTargetMinutes = 90,
            notesAmharic = "Biceps -> Shoulder -> Back -> Calf (3 Rounds)"
        ),
        GymDayScheduleSpec(
            dayName = "Friday",
            amharicDay = "ዓርብ",
            timeWindow = "11:00 PM–12:30 AM",
            workoutType = GymWorkoutType.WORKOUT_B,
            titleAmharic = "Workout B – Triceps, Chest, Arm, Leg",
            titleEnglish = "Workout B: Push, Arms & Legs",
            muscles = listOf("Triceps", "Chest", "Arm", "Leg"),
            durationTargetMinutes = 90,
            notesAmharic = "Triceps -> Chest -> Arm -> Leg (3 Rounds)"
        ),
        GymDayScheduleSpec(
            dayName = "Saturday",
            amharicDay = "ቅዳሜ",
            timeWindow = "Sprint & Agility",
            workoutType = GymWorkoutType.SPRINT_AGILITY,
            titleAmharic = "Sprint እና Agility Training",
            titleEnglish = "Speed Sprints & Cone Agility Drills",
            muscles = emptyList(),
            durationTargetMinutes = 50,
            notesAmharic = "10 ደቂቃ Warm-up + 5–6 Sprints + Agility Drills + Cool-down"
        ),
        GymDayScheduleSpec(
            dayName = "Sunday",
            amharicDay = "እሁድ",
            timeWindow = "ሙሉ ቀን እረፍት",
            workoutType = GymWorkoutType.FULL_REST,
            titleAmharic = "ሙሉ እረፍት (Full Rest Day)",
            titleEnglish = "Full Recovery & Rest Day",
            muscles = emptyList(),
            durationTargetMinutes = 0,
            notesAmharic = "ለጡንቻ እድገት እና ማገገም ሙሉ እረፍት እና በቂ ውሃ"
        )
    )

    private fun makeEx(
        muscle: String,
        slot: Int,
        name: String,
        cue: String,
        reps: String,
        heavy: Boolean,
        defaultSets: Int
    ): CanonicalGymExercise {
        val week = if (slot <= 3) 1 else 2
        val round = ((slot - 1) % 3) + 1
        return CanonicalGymExercise(
            slotNumber = slot,
            week = week,
            roundNumber = round,
            muscleGroup = muscle,
            name = name,
            amharicCue = cue,
            setsLabel = "2–3 Sets",
            defaultSets = defaultSets,
            repsTarget = reps,
            isHeavyCompound = heavy,
            restBetweenSetsSeconds = if (heavy) 120 else 75,
            restAfterExerciseSeconds = if (heavy) 120 else 60,
            executionSecondsPerSet = if (heavy) 45 else 35
        )
    }

    val muscleLibrary: Map<String, List<CanonicalGymExercise>> = mapOf(
        "Biceps" to listOf(
            makeEx("Biceps", 1, "Barbell / Dumbbell Biceps Curl (Ex 1)", "ቁጥጥር ያለው Curl", "10–12 Reps", false, 2),
            makeEx("Biceps", 2, "Hammer Curl (Ex 2)", "መዳፍ ወደ ውስጥ የክንድ ጥንካሬ", "10–12 Reps", false, 2),
            makeEx("Biceps", 3, "Incline / Concentration Curl (Ex 3)", "ዘገምተኛ ውጥረት", "10–12 Reps", false, 2),
            makeEx("Biceps", 4, "EZ-Bar Wide-Grip Curl (Ex 4)", "የውስጥ Biceps እድገት (Week 2)", "10–12 Reps", false, 2),
            makeEx("Biceps", 5, "Cross-Body Hammer Curl (Ex 5)", "Brachialis እና Forearm", "10–12 Reps", false, 2),
            makeEx("Biceps", 6, "Cable / Band Curl (Ex 6)", "ቀጣይነት ያለው Tension", "10–12 Reps", false, 2)
        ),
        "Shoulder" to listOf(
            makeEx("Shoulder", 1, "Overhead Dumbbell Shoulder Press (Ex 1)", "ዋና Heavy Compound ትከሻ", "10–12 Reps", true, 3),
            makeEx("Shoulder", 2, "Dumbbell Lateral Raise (Ex 2)", "የጎን ትከሻ ስፋት", "10–12 Reps", false, 2),
            makeEx("Shoulder", 3, "Rear Delt Reverse Fly (Ex 3)", "የኋላ ትከሻ ሚዛን", "10–12 Reps", false, 2),
            makeEx("Shoulder", 4, "Arnold Shoulder Press (Ex 4)", "ሙሉ ትከሻ ግፊት (Week 2)", "10–12 Reps", true, 3),
            makeEx("Shoulder", 5, "Front Dumbbell Raise (Ex 5)", "የፊት ትከሻ ጽናት", "10–12 Reps", false, 2),
            makeEx("Shoulder", 6, "Face Pull / External Rotation (Ex 6)", "መገጣጠሚያ ጤና እና የኋላ ትከሻ", "10–12 Reps", false, 2)
        ),
        "Back" to listOf(
            makeEx("Back", 1, "Lat Pulldown / Assisted Pull-Up (Ex 1)", "ዋና Compound የጀርባ ስፋት", "8–12 Reps", true, 3),
            makeEx("Back", 2, "Bent-Over Barbell / Dumbbell Row (Ex 2)", "Heavy Compound የጀርባ ውፍረት", "8–12 Reps", true, 3),
            makeEx("Back", 3, "Seated Cable Row (Ex 3)", "መካከለኛ ጀርባ መሳብ", "8–12 Reps", false, 2),
            makeEx("Back", 4, "Single-Arm Dumbbell Row (Ex 4)", "ሚዛናዊ ጀርባ (Week 2)", "8–12 Reps", true, 3),
            makeEx("Back", 5, "Wide-Grip Seated Row (Ex 5)", "የላይኛው ጀርባ ጥንካሬ", "8–12 Reps", false, 2),
            makeEx("Back", 6, "Straight-Arm Pulldown / Superman Hold (Ex 6)", "የጀርባ ጽናት", "8–12 Reps", false, 2)
        ),
        "Calf" to listOf(
            makeEx("Calf", 1, "Standing Calf Raise (Ex 1)", "በላይ 1 ሰከንድ ቆም ይበሉ", "12–15 Reps", false, 2),
            makeEx("Calf", 2, "Seated Calf Raise (Ex 2)", "ቁርጭምጭሚት እና Soleus ጽናት", "12–15 Reps", false, 2),
            makeEx("Calf", 3, "Single-Leg Step Calf Raise (Ex 3)", "ለፍጥነት እና ሚዛን", "12–15 Reps", false, 2),
            makeEx("Calf", 4, "Explosive Standing Calf Raise (Ex 4)", "ፈንጂ መነሳት (Week 2)", "12–15 Reps", false, 2),
            makeEx("Calf", 5, "Donkey / Angled Calf Press (Ex 5)", "ሙሉ ዝርጋታ", "12–15 Reps", false, 2),
            makeEx("Calf", 6, "Pogo Hops + Slow Calf Negative (Ex 6)", "ለSprint ፍጥነት", "12–15 Reps", false, 2)
        ),
        "Triceps" to listOf(
            makeEx("Triceps", 1, "Rope Triceps Pushdown (Ex 1)", "በታች ሙሉ መዘርጋት", "10–12 Reps", false, 2),
            makeEx("Triceps", 2, "Overhead Dumbbell Triceps Extension (Ex 2)", "ረጅሙን የTriceps ክፍል ያጠነክራል", "10–12 Reps", false, 2),
            makeEx("Triceps", 3, "Bench Dips / Close-Grip Push-Up (Ex 3)", "ጥንካሬ እና ጽናት", "10–12 Reps", false, 2),
            makeEx("Triceps", 4, "EZ-Bar Skull Crusher (Ex 4)", "ጥልቅ Triceps እድገት (Week 2)", "10–12 Reps", false, 2),
            makeEx("Triceps", 5, "Single-Arm Reverse Pushdown (Ex 5)", "ሚዛናዊ Triceps", "10–12 Reps", false, 2),
            makeEx("Triceps", 6, "Diamond Push-Up / Kickback (Ex 6)", "Triceps ጽናት Finish", "10–12 Reps", false, 2)
        ),
        "Chest" to listOf(
            makeEx("Chest", 1, "Barbell / Dumbbell Bench Press (Ex 1)", "ዋና Heavy Compound ደረት", "8–12 Reps", true, 3),
            makeEx("Chest", 2, "Incline Dumbbell Press (Ex 2)", "Heavy Compound የላይኛው ደረት", "8–12 Reps", true, 3),
            makeEx("Chest", 3, "Dumbbell Chest Fly / Push-Up (Ex 3)", "የደረት ስፋት", "8–12 Reps", false, 2),
            makeEx("Chest", 4, "Incline Barbell / Machine Press (Ex 4)", "የላይኛው ደረት (Week 2)", "8–12 Reps", true, 3),
            makeEx("Chest", 5, "Decline Push-Up / Chest Dip (Ex 5)", "የታችኛው ደረት Compound", "8–12 Reps", true, 2),
            makeEx("Chest", 6, "Cable Crossover / Tempo Push-Up (Ex 6)", "የውስጥ ደረት ውጥረት", "8–12 Reps", false, 2)
        ),
        "Arm" to listOf(
            makeEx("Arm", 1, "Dumbbell Zottman Curl (Ex 1)", "Biceps + Forearm አንድ ላይ", "10–12 Reps", false, 2),
            makeEx("Arm", 2, "Forearm Wrist & Reverse Curl (Ex 2)", "የእጅ መያዝ (Grip) ጥንካሬ", "10–12 Reps", false, 2),
            makeEx("Arm", 3, "Farmer Walk / Heavy Hold 30m (Ex 3)", "ሙሉ ክንድ ጽናት", "10–12 Reps", false, 2),
            makeEx("Arm", 4, "Preacher / Spider Arm Curl (Ex 4)", "የተነጠለ Arm Tension (Week 2)", "10–12 Reps", false, 2),
            makeEx("Arm", 5, "Reverse EZ-Bar Curl (Ex 5)", "Brachioradialis ጡንቻ", "10–12 Reps", false, 2),
            makeEx("Arm", 6, "Plate Pinch + Wrist Roller (Ex 6)", "የክንድ ጽናት Finish", "10–12 Reps", false, 2)
        ),
        "Leg" to listOf(
            makeEx("Leg", 1, "Barbell Back Squat / Goblet Squat (Ex 1)", "ዋና Heavy Compound እግር", "10–12 Reps", true, 3),
            makeEx("Leg", 2, "Romanian Deadlift (RDL) (Ex 2)", "Heavy Compound Hamstrings & Glutes", "10–12 Reps", true, 3),
            makeEx("Leg", 3, "Walking Lunges (Ex 3)", "ሚዛን እና Sprint ኃይል", "10–12 Reps", false, 2),
            makeEx("Leg", 4, "Front Squat / Leg Press (Ex 4)", "የፊት ጭን ጥንካሬ (Week 2)", "10–12 Reps", true, 3),
            makeEx("Leg", 5, "Bulgarian Split Squat (Ex 5)", "አንድ እግር ፍጥነት እና ኃይል", "10–12 Reps", true, 2),
            makeEx("Leg", 6, "Hip Thrust / Hamstring Curl (Ex 6)", "Sprint ፍንዳታ ኃይል", "10–12 Reps", false, 2)
        )
    )

    fun getCircuitRounds(workoutType: GymWorkoutType, week: Int): List<InterleavedCircuitRound> {
        val muscles = when (workoutType) {
            GymWorkoutType.WORKOUT_A -> listOf("Biceps", "Shoulder", "Back", "Calf")
            GymWorkoutType.WORKOUT_B -> listOf("Triceps", "Chest", "Arm", "Leg")
            else -> return emptyList()
        }
        val safeWeek = if (week == 2) 2 else 1
        return (1..3).map { r ->
            val slot = if (safeWeek == 1) r else r + 3
            val exs = muscles.map { mg ->
                val list = muscleLibrary[mg].orEmpty()
                list.firstOrNull { it.slotNumber == slot } ?: list.first()
            }
            InterleavedCircuitRound(roundNumber = r, week = safeWeek, exercises = exs)
        }
    }

    fun calculateTimeBudget(
        rounds: List<InterleavedCircuitRound>,
        setsMode: String = "balanced_90",
        betweenRoundsSeconds: Int = 120,
        warmUpMinutes: Int = 10,
        coolDownMinutes: Int = 8
    ): GymTimeBudgetBreakdown {
        var activeSeconds = 0
        rounds.forEachIndexed { rIdx, round ->
            round.exercises.forEachIndexed { exIdx, ex ->
                val sets = when (setsMode) {
                    "2_sets" -> 2
                    "3_sets" -> 3
                    else -> ex.defaultSets
                }
                activeSeconds += sets * ex.executionSecondsPerSet
                if (sets > 1) {
                    activeSeconds += (sets - 1) * ex.restBetweenSetsSeconds
                }
                if (exIdx < round.exercises.size - 1) {
                    activeSeconds += ex.restAfterExerciseSeconds
                }
            }
            if (rIdx < rounds.size - 1) {
                activeSeconds += betweenRoundsSeconds
            }
        }
        val roundsMin = (activeSeconds / 60.0).roundToInt()
        val total = warmUpMinutes + roundsMin + coolDownMinutes
        return GymTimeBudgetBreakdown(
            warmUpMinutes = warmUpMinutes,
            roundsMinutes = roundsMin,
            coolDownMinutes = coolDownMinutes,
            totalMinutes = total,
            within90MinBudget = total <= 90
        )
    }

    val wednesdayCardioPlan: List<CardioSprintDrill> = listOf(
        CardioSprintDrill("1. Warm-Up Walk (ማሞቂያ)", "3 ደቂቃ", "ያለ እረፍት", "በዝግታ መራመድ እና መገጣጠሚያ ማንቀሳቀስ"),
        CardioSprintDrill("2. Light Jog / Brisk Walk", "20–25 ደቂቃ", "ምቹ አተነፋፈስ", "ንግግር መናገር በሚያስችል ፍጥነት የጽናት ሩጫ"),
        CardioSprintDrill("3. Full-Body Stretching", "10 ደቂቃ", "20–30s በእያንዳንዱ", "Calf, Hamstring, Quad, Hip & Shoulder Stretch")
    )

    val saturdaySprintPlan: List<CardioSprintDrill> = listOf(
        CardioSprintDrill("1. Dynamic Warm-Up & A-Skips", "10 ደቂቃ", "ቀጣይነት ያለው", "Leg swings, High knees, Butt kicks"),
        CardioSprintDrill("2. Acceleration Sprints (30–40m)", "5–6 Sprints", "90s ሙሉ እረፍት", "ፈንጂ መነሳት እና ትክክለኛ የእጅ ውዝዋዜ"),
        CardioSprintDrill("3. Agility Cone Shuttle (5-10-5)", "4 Rounds × 20m", "60–75s እረፍት", "ፈጣን አቅጣጫ መቀየር እና የእግር ቅልጥፍና"),
        CardioSprintDrill("4. Cool-Down & Stretching", "8 ደቂቃ", "ረጋ ያለ አተነፋፈስ", "የልብ ምትን ማረጋጋት")
    )

    val postWorkoutNutritionByDay: Map<String, AmharicPostWorkoutMeal> = mapOf(
        "Monday" to AmharicPostWorkoutMeal(
            dayName = "Monday",
            amharicDay = "ሰኞ (ከWorkout A በኋላ)",
            workoutFocusAmharic = "Biceps, Shoulder, Back, Calf ማገገም",
            mainMealAmharic = "2–3 እንቁላል ከ2 ቁራጭ ዳቦ፣ አቮካዶ እና ትኩስ አትክልት ጋር (ወይም እንጀራ በምስር ወጥ)",
            snackAndDrinkAmharic = "1 ሙዝ ከ1 ብርጭቆ ወተት ጋር + 1 tbsp የለውዝ ቅቤ ወይም 1 ትንሽ እፍኝ ለውዝ",
            hydrationReminderAmharic = "ከስፖርት በኋላ ወዲያው 500–750ml ውሃ ይጠጡ",
            allowedFoodsUsed = listOf("እንቁላል", "ዳቦ", "አቮካዶ", "አትክልት", "ሙዝ", "ወተት", "የለውዝ ቅቤ", "ውሃ"),
            timingNoteAmharic = "ለሊት (1:30 AM) ስለሆነ በቀላሉ የሚፈጭ የቤት ምግብ ይምረጡ።"
        ),
        "Tuesday" to AmharicPostWorkoutMeal(
            dayName = "Tuesday",
            amharicDay = "ማክሰኞ (ከWorkout B በኋላ)",
            workoutFocusAmharic = "Triceps, Chest, Arm, Leg የጡንቻ እድገት",
            mainMealAmharic = "የተቀቀለ ድንች ወይም ሩዝ ከ2–3 እንቁላል፣ አትክልት እና ግማሽ አቮካዶ ጋር",
            snackAndDrinkAmharic = "1 ሙዝ ከወተት እና 1 ትንሽ እፍኝ ለውዝ ጋር",
            hydrationReminderAmharic = "ውሃ በቂ መጠን ይጠጡ (2–3 ብርጭቆ)",
            allowedFoodsUsed = listOf("ድንች", "ሩዝ", "እንቁላል", "አትክልት", "አቮካዶ", "ሙዝ", "ወተት", "ለውዝ", "ውሃ"),
            timingNoteAmharic = "ከ12:30 AM በኋላ ጡንቻን ለመገንባት ተመራጭ ነው።"
        ),
        "Wednesday" to AmharicPostWorkoutMeal(
            dayName = "Wednesday",
            amharicDay = "ረቡዕ (ከCardio እና Stretching በኋላ)",
            workoutFocusAmharic = "ጽናት እና ማገገም",
            mainMealAmharic = "እንጀራ በሽሮ ወይም በምስር ወጥ + አትክልት እና 1 የተቀቀለ እንቁላል",
            snackAndDrinkAmharic = "1 ሙዝ + 1 ትንሽ እፍኝ ለውዝ + ወተት",
            hydrationReminderAmharic = "በላብ የጠፋውን ውሃ ለመተካት 600ml+ ውሃ ይጠጡ",
            allowedFoodsUsed = listOf("እንጀራ", "ሽሮ", "ምስር", "አትክልት", "እንቁላል", "ሙዝ", "ለውዝ", "ወተት", "ውሃ"),
            timingNoteAmharic = "የብረት እና የፕሮቲን ሚዛንን ለጽናት ይጠብቃል።"
        ),
        "Thursday" to AmharicPostWorkoutMeal(
            dayName = "Thursday",
            amharicDay = "ሐሙስ (ከWorkout A በኋላ)",
            workoutFocusAmharic = "Biceps, Shoulder, Back, Calf ጥንካሬ",
            mainMealAmharic = "ሩዝ ወይም እንጀራ በምስር/ሽሮ + 2 እንቁላል + አቮካዶ እና አትክልት",
            snackAndDrinkAmharic = "ዳቦ በ1 tbsp የለውዝ ቅቤ + 1 ሙዝ + 1 ብርጭቆ ወተት",
            hydrationReminderAmharic = "ውሃ በቂ ይጠጡ — 500–750ml",
            allowedFoodsUsed = listOf("ሩዝ", "እንጀራ", "ምስር", "ሽሮ", "እንቁላል", "አቮካዶ", "አትክልት", "ዳቦ", "የለውዝ ቅቤ", "ሙዝ", "ወተት", "ውሃ"),
            timingNoteAmharic = "የሳምንቱ ሁለተኛ ዙር Workout A ስለሆነ የጡንቻ ድካምን ይመልሳል።"
        ),
        "Friday" to AmharicPostWorkoutMeal(
            dayName = "Friday",
            amharicDay = "ዓርብ (ከWorkout B በኋላ)",
            workoutFocusAmharic = "Triceps, Chest, Arm, Leg ኃይል መመለስ",
            mainMealAmharic = "2–3 እንቁላል ከድንች፣ አቮካዶ እና አትክልት ጋር (ወይም እንጀራ በሽሮ)",
            snackAndDrinkAmharic = "1 ብርጭቆ ወተት ከ1 ሙዝ እና 1 tbsp የለውዝ ቅቤ ጋር",
            hydrationReminderAmharic = "ውሃ በበቂ ሁኔታ ይጠጡ",
            allowedFoodsUsed = listOf("እንቁላል", "ድንች", "አቮካዶ", "አትክልት", "እንጀራ", "ሽሮ", "ወተት", "ሙዝ", "የለውዝ ቅቤ", "ውሃ"),
            timingNoteAmharic = "ለቅዳሜ Sprint ስልጠና እግርና ሰውነትን ያዘጋጃል።"
        ),
        "Saturday" to AmharicPostWorkoutMeal(
            dayName = "Saturday",
            amharicDay = "ቅዳሜ (ከSprint እና Agility በኋላ)",
            workoutFocusAmharic = "ፍጥነት እና ፈንጂ ኃይል (Glycogen Refill)",
            mainMealAmharic = "ሩዝ እና ምስር (ወይም እንጀራ በሽሮ) + 2 እንቁላል + አትክልት እና አቮካዶ",
            snackAndDrinkAmharic = "2 ቁራጭ ዳቦ በ1 tbsp የለውዝ ቅቤ + 1 ሙዝ + 1 ብርጭቆ ወተት",
            hydrationReminderAmharic = "ከSprint ላብ በኋላ 750ml–1L ውሃ ቀስ በቀስ ይጠጡ",
            allowedFoodsUsed = listOf("ሩዝ", "ምስር", "እንጀራ", "ሽሮ", "እንቁላል", "አትክልት", "አቮካዶ", "ዳቦ", "የለውዝ ቅቤ", "ሙዝ", "ወተት", "ውሃ"),
            timingNoteAmharic = "ከSprint በኋላ በ30–45 ደቂቃ ውስጥ ይመገቡ።"
        ),
        "Sunday" to AmharicPostWorkoutMeal(
            dayName = "Sunday",
            amharicDay = "እሁድ (ሙሉ እረፍት ቀን)",
            workoutFocusAmharic = "የጡንቻ ጥገና እና እረፍት",
            mainMealAmharic = "እንጀራ በሽሮ ወይም በምስር + ትኩስ አትክልት + አቮካዶ እና 2 እንቁላል",
            snackAndDrinkAmharic = "1 ሙዝ + 1 ብርጭቆ ወተት + 1 ትንሽ እፍኝ ለውዝ",
            hydrationReminderAmharic = "ቀኑን ሙሉ በቂ ውሃ ይጠጡ",
            allowedFoodsUsed = listOf("እንጀራ", "ሽሮ", "ምስር", "አትክልት", "አቮካዶ", "እንቁላል", "ሙዝ", "ወተት", "ለውዝ", "ውሃ"),
            timingNoteAmharic = "በእረፍት ቀን የተመጣጠነ የቤት ምግብ ጡንቻን ያሳድጋል።"
        )
    )

    suspend fun previewMissingMerge(dao: YtDao, existingDays: List<GymDayEntity>): List<GymMergePreviewItem> {
        val allMuscles = dao.getAllMuscles()
        val result = mutableListOf<GymMergePreviewItem>()
        for (spec in weeklySchedule) {
            if (spec.muscles.isEmpty()) continue
            val dayMuscles = allMuscles.filter { it.dayName == spec.dayName }
            var existingCount = 0
            var toAddCount = 0
            for (m in dayMuscles) {
                existingCount += dao.getExercisesForMuscle(m.id).size
            }
            for (mg in spec.muscles) {
                val found = dayMuscles.firstOrNull { it.name.trim().equals(mg, ignoreCase = true) }
                if (found == null) {
                    toAddCount += 6
                } else {
                    val existingNames = dao.getExercisesForMuscle(found.id).map { it.name.trim().lowercase() }.toSet()
                    val missing = muscleLibrary[mg].orEmpty().count { it.name.trim().lowercase() !in existingNames }
                    toAddCount += missing
                }
            }
            if (toAddCount > 0) {
                result.add(
                    GymMergePreviewItem(
                        dayName = spec.dayName,
                        timeWindow = spec.timeWindow,
                        exercisesToAddCount = toAddCount,
                        existingPreservedCount = existingCount
                    )
                )
            }
        }
        return result
    }

    suspend fun applyAdditiveMerge(dao: YtDao, existingDays: List<GymDayEntity>): Int {
        var addedTotal = 0
        val allMuscles = dao.getAllMuscles().toMutableList()

        for (spec in weeklySchedule) {
            if (spec.muscles.isEmpty()) continue
            val dayEntity = existingDays.firstOrNull { it.dayName == spec.dayName }
            if (dayEntity != null) {
                dao.upsertGymDay(
                    dayEntity.copy(
                        isRestDay = false,
                        rounds = maxOf(3, dayEntity.rounds)
                    )
                )
            }
            val dayMuscles = allMuscles.filter { it.dayName == spec.dayName }.toMutableList()
            for (mg in spec.muscles) {
                var muscleEntity = dayMuscles.firstOrNull { it.name.trim().equals(mg, ignoreCase = true) }
                if (muscleEntity == null) {
                    val newId = dao.insertMuscle(
                        GymMuscleGroupEntity(
                            dayName = spec.dayName,
                            name = mg,
                            sortOrder = dayMuscles.size
                        )
                    )
                    muscleEntity = GymMuscleGroupEntity(id = newId, dayName = spec.dayName, name = mg, sortOrder = dayMuscles.size)
                    dayMuscles.add(muscleEntity)
                    allMuscles.add(muscleEntity)
                }
                val existingExercises = dao.getExercisesForMuscle(muscleEntity.id)
                val existingNames = existingExercises.map { it.name.trim().lowercase() }.toSet()
                var nextNum = (existingExercises.maxOfOrNull { it.number } ?: 0) + 1
                for (libEx in muscleLibrary[mg].orEmpty()) {
                    if (libEx.name.trim().lowercase() !in existingNames) {
                        dao.insertExercise(
                            GymExerciseEntity(
                                muscleGroupId = muscleEntity.id,
                                name = libEx.name,
                                number = nextNum++,
                                round = libEx.roundNumber,
                                countdownTarget = libEx.executionSecondsPerSet,
                                setsCount = libEx.defaultSets,
                                repsTarget = libEx.repsTarget,
                                instructions = libEx.amharicCue,
                                restSeconds = libEx.restAfterExerciseSeconds,
                                isTimed = false
                            )
                        )
                        addedTotal++
                    }
                }
            }
        }
        return addedTotal
    }
}
