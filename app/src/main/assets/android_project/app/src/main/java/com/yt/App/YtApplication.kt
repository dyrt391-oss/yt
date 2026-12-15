package com.yt.App

import android.app.Application
import com.yt.App.alarm.DailyScheduleAlarmScheduler
import com.yt.App.alarm.GlobalAlertManager
import com.yt.App.alarm.SavingsAlarmScheduler
import com.yt.App.alarm.ZodiacAlarmScheduler
import com.yt.App.cooking.CookingTimerEngine
import com.yt.App.data.*
import com.yt.App.gym.GymAlarmScheduler
import com.yt.App.gym.WorkoutEngine
import com.yt.App.security.KeystoreCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class YtApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: YtDatabase private set
    lateinit var crypto: KeystoreCryptoManager private set
    lateinit var workoutEngine: WorkoutEngine private set
    lateinit var cookingEngine: CookingTimerEngine private set

    override fun onCreate() {
        super.onCreate()
        database = YtDatabase.getInstance(this)
        crypto = KeystoreCryptoManager(this)
        workoutEngine = WorkoutEngine(database.ytDao(), this)
        cookingEngine = CookingTimerEngine(database.ytDao(), this)
        GlobalAlertManager.ensureChannels(this)
        GymAlarmScheduler.ensureChannel(this)
        SavingsAlarmScheduler.ensureChannel(this)
        ZodiacAlarmScheduler.ensureChannel(this)
        DailyScheduleAlarmScheduler.ensureChannel(this)

        appScope.launch {
            seedCanonicalDefaultsIfEmpty(database.ytDao())
        }
    }

    private suspend fun seedCanonicalDefaultsIfEmpty(dao: YtDao) {
        if (dao.countBanks() == 0) {
            ServeyCanonicalData.initialBanks.forEachIndexed { idx, name ->
                dao.insertBank(
                    BankAccountEntity(
                        sortOrder = idx + 1,
                        bankName = name,
                        accountNumber = "",
                        encryptedAtmPin = "",
                        encryptedMobilePassword = "",
                        note = ""
                    )
                )
            }
        }
        if (dao.countGymDays() == 0) {
            ServeyCanonicalData.daysOfWeek.forEachIndexed { idx, day ->
                dao.upsertGymDay(
                    GymDayEntity(
                        dayName = day,
                        dayOrder = idx + 1,
                        isRestDay = day == "Sunday",
                        rounds = 3
                    )
                )
            }
            val monMuscleId = dao.insertMuscle(
                GymMuscleGroupEntity(dayName = "Monday", name = "Biceps", sortOrder = 0)
            )
            dao.insertExercise(
                GymExerciseEntity(
                    muscleGroupId = monMuscleId,
                    name = "Biceps Exercise 1",
                    number = 1,
                    round = 1,
                    countdownTarget = 20
                )
            )
            dao.upsertSettings(GymSettingsEntity())
        }
        if (dao.countAsbeza() == 0) {
            ServeyCanonicalData.initialAsbeza.forEachIndexed { idx, (name, qty) ->
                dao.insertAsbeza(AsbezaItemEntity(sortOrder = idx + 1, name = name, quantity = qty))
            }
        }
        if (dao.countScheduleSlots() == 0) {
            ServeyCanonicalData.daysOfWeek.forEach { day ->
                ServeyCanonicalData.exactTimeRanges.forEachIndexed { idx, range ->
                    dao.insertScheduleSlot(
                        DailyScheduleSlotEntity(
                            dayName = day,
                            slotOrder = idx + 1,
                            timeRange = range,
                            program = "",
                            completed = false
                        )
                    )
                }
            }
        }
        if (dao.countDrawPlanProjects() == 0) {
            val starterDoc = com.yt.App.survey.one.drawplan.DrawPlanGeometry.createVillaTemplate()
            dao.upsertDrawPlanProject(
                DrawPlanProjectEntity(
                    name = "Modern 2-Bedroom Villa",
                    category = "Villa",
                    description = "Offline starter residential villa floor plan",
                    locationText = "",
                    unit = "m",
                    floorCount = 1,
                    updatedAt = System.currentTimeMillis(),
                    documentJson = com.yt.App.survey.one.drawplan.DrawPlanJsonCodec.encode(starterDoc)
                )
            )
        }
        if (dao.countSavingsMonths() == 0) {
            val ethLabels = listOf(
                "መስከረም", "ጥቅምት", "ኅዳር", "ታኅሣሥ", "ጥር", "የካቲት",
                "መጋቢት", "ሚያዝያ", "ግንቦት", "ሰኔ", "ሐምሌ", "ነሐሴ"
            )
            val gregLabels = listOf(
                "Sep/Oct", "Oct/Nov", "Nov/Dec", "Dec/Jan", "Jan/Feb", "Feb/Mar",
                "Mar/Apr", "Apr/May", "May/Jun", "Jun/Jul", "Jul/Aug", "Aug/Sep"
            )
            for (m in 1..12) {
                dao.upsertSavingsMonth(
                    SavingsMonthEntity(
                        monthNumber = m,
                        ethiopianLabel = ethLabels[m - 1],
                        gregorianLabel = gregLabels[m - 1],
                        monthlySavings = 3600.0,
                        annualSavings = 43200.0,
                        income = 8400.0,
                        expenses = 3000.0
                    )
                )
            }
        }
        if (dao.countRecipes() == 0) {
            DefaultRecipesSeed.recipes.forEach { dao.upsertRecipe(it) }
        }
    }
}
