package com.yt.App.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class BankAccountEntity(
    val id: Long = 0,
    val sortOrder: Int,
    val bankName: String,
    val accountNumber: String,
    val encryptedAtmPin: String,
    val encryptedMobilePassword: String,
    val note: String,
    val accountLabel: String = "",
    val frontImageUri: String? = null,
    val backImageUri: String? = null
)

data class EmailAccountEntity(
    val id: Long = 0,
    val sortOrder: Int,
    val emailName: String,
    val emailAddress: String,
    val encryptedPassword: String,
    val note: String
)

data class SocialAccountEntity(
    val id: Long = 0,
    val linkedEmailId: Long?,
    val platform: String,
    val accountName: String,
    val usernameOrEmail: String,
    val encryptedPassword: String,
    val note: String
)

data class GymDayEntity(
    val dayName: String,
    val dayOrder: Int,
    val isRestDay: Boolean,
    val rounds: Int
)

data class GymMuscleGroupEntity(
    val id: Long = 0,
    val dayName: String,
    val name: String,
    val sortOrder: Int
)

data class GymExerciseEntity(
    val id: Long = 0,
    val muscleGroupId: Long,
    val name: String,
    val number: Int,
    val round: Int,
    val countdownTarget: Int,
    val mediaUri: String? = null,
    val mediaType: String? = null,
    val setsCount: Int = 3,
    val repsTarget: String = "",
    val weightTarget: String = "",
    val instructions: String = "",
    val restSeconds: Int = 60,
    val isTimed: Boolean = false
)

data class GymSessionEntity(
    val id: Long = 0,
    val dayName: String,
    val completedAt: Long,
    val durationSeconds: Int,
    val roundsCompleted: Int,
    val exercisesCompleted: Int,
    val setsCompleted: Int = 0,
    val repsSummary: String = "",
    val weightSummary: String = ""
)

data class GymAlarmEntity(
    val id: Long = 0,
    val dayName: String,
    val hour: Int,
    val minute: Int,
    val label: String,
    val enabled: Boolean
)

data class GymSettingsEntity(
    val id: Int = 1,
    val readySeconds: Int = 10,
    val defaultExerciseSeconds: Int = 20,
    val restSeconds: Int = 40,
    val defaultRounds: Int = 3
)

data class PurchaseItemEntity(
    val id: Long = 0,
    val domain: String,
    val name: String,
    val quantity: String,
    val note: String,
    val purchased: Boolean,
    val mediaUri: String? = null
)

data class AsbezaItemEntity(
    val id: Long = 0,
    val sortOrder: Int,
    val name: String,
    val quantity: String
)

data class DailyScheduleSlotEntity(
    val id: Long = 0,
    val dayName: String,
    val slotOrder: Int,
    val timeRange: String,
    val program: String,
    val completed: Boolean,
    val alarmEnabled: Boolean = false
)

data class DrawPlanProjectEntity(
    val id: Long = 0,
    val name: String,
    val category: String,
    val description: String,
    val locationText: String,
    val unit: String,
    val floorCount: Int,
    val updatedAt: Long,
    val documentJson: String
)

// --- New Upgrade Entities (v4) ---

data class BuildingEstimateEntity(
    val id: Long = 0,
    val ownerName: String,
    val houseAddress: String,
    val houseType: String,
    val documentNumber: String,
    val valuatorName: String,
    val estimateDate: String,
    val subtotalA: Double,
    val subtotalB: Double,
    val grandTotal: Double,
    val landValue: Double,
    val payloadJson: String,
    val updatedAt: Long
)

// --- Professional Property Valuation & Assessment Entity (v9) ---

data class PropertyValuationEntity(
    val id: Long = 0,
    val propertyCode: String,
    val ownerFullName: String,
    val propertyLocation: String,
    val propertyType: String,
    val status: String, // "draft" | "completed" | "archived"
    val landValue: Double,
    val constructionValue: Double,
    val totalAssessedValue: Double,
    val assessmentDate: String,
    val payloadJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

// --- New Yt/survey/ግምት Estimation Entity (v12) ---

data class SurveyEstimationEntity(
    val id: Long = 0,
    val ownerName: String,
    val address: String,
    val houseType: String,
    val documentNumber: String,
    val valuatorName: String,
    val estimateDate: String,
    val mode: String, // "AUTO" | "MANUAL"
    val sectionATotal: Double,
    val sectionBTotal: Double,
    val totalSum: Double,
    val landValuePct: Double,
    val finalResult: Double,
    val amharicWords: String,
    val payloadJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class SavingsMonthEntity(
    val monthNumber: Int,
    val ethiopianLabel: String,
    val gregorianLabel: String,
    val monthlySavings: Double,
    val annualSavings: Double,
    val income: Double,
    val expenses: Double
)

data class SavingsRecordEntity(
    val id: Long = 0,
    val amount: Double,
    val type: String, // "deposit" | "withdrawal" | "income" | "expense"
    val dateIso: String,
    val description: String,
    val notes: String,
    val createdAt: Long
)

data class SavingsAlarmEntity(
    val id: Long = 0,
    val title: String,
    val dayOfMonth: Int,
    val hour: Int,
    val minute: Int,
    val amount: Double,
    val enabled: Boolean
)

data class SavingsConfirmationEntity(
    val id: Long = 0,
    val scheduleId: Long,
    val year: Int,
    val month: Int,
    val confirmedDateIso: String,
    val didSave: Boolean,
    val amount: Double
)

data class MonthlyDayRecordEntity(
    val dateIso: String,
    val tasksJson: String,
    val dailyGoals: String,
    val notes: String,
    val mood: String,
    val savingsAmount: Double
)

data class MonthlyGoalEntity(
    val id: Long = 0,
    val title: String,
    val category: String,
    val targetValue: Double,
    val currentValue: Double,
    val monthKey: String
)

data class PdfFormMetadataEntity(
    val id: Long = 0,
    val name: String,
    val category: String,
    val tag: String,
    val favorite: Boolean,
    val uriString: String,
    val pageCount: Int,
    val notes: String,
    val updatedAt: Long
)

data class ZodiacProfileEntity(
    val id: Int = 1,
    val fullName: String,
    val birthDateIso: String,
    val selectedSignId: String
)

data class RecipeEntity(
    val id: String,
    val name: String,
    val englishName: String,
    val servings: Int,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val ingredientsJson: String,
    val stepsJson: String,
    val favorite: Boolean,
    val notes: String,
    val rating: Int
)

data class CookingHistoryEntity(
    val id: Long = 0,
    val recipeId: String,
    val recipeName: String,
    val servingsUsed: Int,
    val startedAt: Long,
    val completedAt: Long,
    val totalDurationSeconds: Int,
    val stepsCompleted: Int,
    val totalSteps: Int,
    val status: String // "completed" | "stopped"
)

// --- YouTube Studio Entities (v5) ---

data class YouTubeRecordProjectEntity(
    val id: Long = 0,
    val title: String,
    val pdfUri: String,
    val pdfName: String,
    val pageCount: Int,
    val extractedText: String,
    val originalScriptJson: String,
    val recapScriptJson: String,
    val activeScriptMode: String = "RECAP",
    val audioRawPath: String = "",
    val audioEnhancedPath: String = "",
    val durationMs: Long = 0L,
    val lastSegmentIndex: Int = 0,
    val autoPauseEnabled: Boolean = true,
    val scrollSpeed: Float = 1.0f,
    val fontSizeSp: Int = 30,
    val textAlignment: String = "CENTER",
    val darkTheme: Boolean = true,
    val enhancementSettingsJson: String = "{}",
    val editHistoryJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class YouTubeVideoProjectEntity(
    val id: Long = 0,
    val title: String,
    val durationMs: Long = 0L,
    val fps: Int = 30,
    val width: Int = 1280,
    val height: Int = 720,
    val autoRipple: Boolean = true,
    val timelineJson: String = "{}",
    val editHistoryJson: String = "[]",
    val lastExportPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class YouTubeTextTemplateEntity(
    val id: Long = 0,
    val presetSlot: String,
    val name: String,
    val category: String,
    val videoUri: String = "",
    val englishFontPath: String = "",
    val amharicFontPath: String = "",
    val text: String = "",
    val fontSizeSp: Int = 34,
    val fontColorHex: String = "#FFFFFF",
    val backgroundColorHex: String = "#AA0B1020",
    val position: String = "CENTER",
    val alignment: String = "CENTER",
    val shadowEnabled: Boolean = true,
    val outlineEnabled: Boolean = true,
    val animation: String = "FADE_IN",
    val transition: String = "FADE",
    val durationMs: Long = 5000L,
    val updatedAt: Long = System.currentTimeMillis()
)

// --- v10 Upgrade Entities (ID Cards, Smart Daily Schedule, Auto Savings Plans, Zodiac Extended) ---

data class IdCardEntity(
    val id: Long = 0,
    val fullName: String,
    val idNumber: String,
    val issueDate: String = "",
    val expiryDate: String = "",
    val frontImageUri: String? = null,
    val backImageUri: String? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class SmartDailyProgramEntity(
    val id: Long = 0,
    val dayKey: String, // "MON".."SUN" or "DAILY"
    val title: String,
    val description: String = "",
    val startTimeHHMM: String,
    val endTimeHHMM: String,
    val repeatMode: String = "DAILY", // ONCE | DAILY | WEEKDAYS | WEEKLY
    val reminderEnabled: Boolean = true,
    val soundKey: String = "ALARM_TONE",
    val status: String = "UPCOMING", // UPCOMING | ACTIVE_NOW | COMPLETED | MISSED | NOT_COMPLETED
    val extendedMinutes: Int = 0,
    val lastStartDateIso: String = "",
    val lastEndDateIso: String = "",
    val linkedSlotId: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SmartDailyHistoryEntity(
    val id: Long = 0,
    val programId: Long,
    val title: String,
    val dateIso: String,
    val startTimeHHMM: String,
    val endTimeHHMM: String,
    val status: String,
    val extendedMinutes: Int = 0,
    val recordedAt: Long = System.currentTimeMillis()
)

data class SavingsPlanEntity(
    val id: Long = 0,
    val title: String,
    val durationMonths: Int = 12,
    val startYear: Int = 2026,
    val startMonth: Int = 1,
    val savingsDay: Int = 1,
    val monthlyAmount: Double = 0.0,
    val notificationTimeHHMM: String = "09:00",
    val paused: Boolean = false,
    val paidMonths: Int = 0,
    val completedDatesJson: String = "[]",
    val historyJson: String = "[]",
    val lastTriggeredMonthKey: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class ZodiacExtendedStateEntity(
    val id: Int = 1,
    val fullName: String = "",
    val birthDateIso: String = "",
    val birthTimeHHMM: String = "",
    val birthCity: String = "",
    val language: String = "AM",
    val manualSignId: String = "",
    val doneTaskIdsJson: String = "[]",
    val smartNotifEnabled: Boolean = true,
    val preferredHour24: Int = 9,
    val soundKey: String = "DEFAULT",
    val notifHistoryJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis()
)

interface YtDao {
    // Banks
    fun observeBanks(): Flow<List<BankAccountEntity>>
    suspend fun insertBank(item: BankAccountEntity): Long
    suspend fun updateBank(item: BankAccountEntity)
    suspend fun deleteBank(item: BankAccountEntity)
    suspend fun clearBanks()
    suspend fun countBanks(): Int

    // Emails
    fun observeEmails(): Flow<List<EmailAccountEntity>>
    suspend fun insertEmail(item: EmailAccountEntity): Long
    suspend fun updateEmail(item: EmailAccountEntity)
    suspend fun deleteEmail(item: EmailAccountEntity)
    suspend fun clearEmails()

    // Socials
    fun observeSocials(): Flow<List<SocialAccountEntity>>
    suspend fun insertSocial(item: SocialAccountEntity): Long
    suspend fun updateSocial(item: SocialAccountEntity)
    suspend fun deleteSocial(item: SocialAccountEntity)
    suspend fun clearSocials()

    // GYM
    fun observeGymDays(): Flow<List<GymDayEntity>>
    suspend fun upsertGymDay(day: GymDayEntity)
    suspend fun countGymDays(): Int

    fun observeMusclesForDay(dayName: String): Flow<List<GymMuscleGroupEntity>>
    suspend fun getAllMuscles(): List<GymMuscleGroupEntity>
    suspend fun insertMuscle(m: GymMuscleGroupEntity): Long
    suspend fun updateMuscle(m: GymMuscleGroupEntity)
    suspend fun deleteMuscle(m: GymMuscleGroupEntity)
    suspend fun clearMuscles()

    fun observeAllExercises(): Flow<List<GymExerciseEntity>>
    suspend fun getExercisesForMuscle(muscleId: Long): List<GymExerciseEntity>
    suspend fun insertExercise(e: GymExerciseEntity): Long
    suspend fun updateExercise(e: GymExerciseEntity)
    suspend fun deleteExercise(e: GymExerciseEntity)
    suspend fun clearExercises()

    fun observeSessions(): Flow<List<GymSessionEntity>>
    suspend fun insertSession(s: GymSessionEntity): Long
    suspend fun clearSessions()

    fun observeAlarms(): Flow<List<GymAlarmEntity>>
    suspend fun getEnabledAlarms(): List<GymAlarmEntity>
    suspend fun insertAlarm(a: GymAlarmEntity): Long
    suspend fun updateAlarm(a: GymAlarmEntity)
    suspend fun deleteAlarm(a: GymAlarmEntity)

    fun observeSettings(): Flow<GymSettingsEntity?>
    suspend fun upsertSettings(s: GymSettingsEntity)

    // Purchases
    fun observePurchases(domain: String): Flow<List<PurchaseItemEntity>>
    suspend fun insertPurchase(p: PurchaseItemEntity): Long
    suspend fun insertPurchases(items: List<PurchaseItemEntity>)
    suspend fun updatePurchase(p: PurchaseItemEntity)
    suspend fun deletePurchase(p: PurchaseItemEntity)
    suspend fun clearPurchases()

    // Asbeza
    fun observeAsbeza(): Flow<List<AsbezaItemEntity>>
    suspend fun insertAsbeza(a: AsbezaItemEntity): Long
    suspend fun insertAsbezaBatch(items: List<AsbezaItemEntity>)
    suspend fun updateAsbeza(a: AsbezaItemEntity)
    suspend fun deleteAsbeza(a: AsbezaItemEntity)
    suspend fun countAsbeza(): Int

    // Daily Schedule
    fun observeSchedule(): Flow<List<DailyScheduleSlotEntity>>
    suspend fun getScheduleSlotById(id: Long): DailyScheduleSlotEntity?
    suspend fun insertScheduleSlot(s: DailyScheduleSlotEntity): Long
    suspend fun updateScheduleSlot(s: DailyScheduleSlotEntity)
    suspend fun deleteScheduleSlot(s: DailyScheduleSlotEntity)
    suspend fun countScheduleSlots(): Int
    suspend fun clearSchedule()

    // DrawPlan
    fun observeDrawPlanProjects(): Flow<List<DrawPlanProjectEntity>>
    suspend fun upsertDrawPlanProject(p: DrawPlanProjectEntity): Long
    suspend fun deleteDrawPlanProject(p: DrawPlanProjectEntity)
    suspend fun countDrawPlanProjects(): Int

    // Building Estimates (v4)
    fun observeBuildingEstimates(): Flow<List<BuildingEstimateEntity>>
    suspend fun upsertBuildingEstimate(e: BuildingEstimateEntity): Long
    suspend fun deleteBuildingEstimate(e: BuildingEstimateEntity)

    // Property Valuations (v9)
    fun observePropertyValuations(): Flow<List<PropertyValuationEntity>>
    suspend fun upsertPropertyValuation(p: PropertyValuationEntity): Long
    suspend fun deletePropertyValuation(p: PropertyValuationEntity)

    // Yt/survey/ግምት Estimations (v12)
    fun observeSurveyEstimations(): Flow<List<SurveyEstimationEntity>>
    suspend fun upsertSurveyEstimation(e: SurveyEstimationEntity): Long
    suspend fun deleteSurveyEstimation(e: SurveyEstimationEntity)

    // Savings (v4)
    fun observeSavingsMonths(): Flow<List<SavingsMonthEntity>>
    suspend fun upsertSavingsMonth(m: SavingsMonthEntity)
    suspend fun countSavingsMonths(): Int

    fun observeSavingsRecords(): Flow<List<SavingsRecordEntity>>
    suspend fun insertSavingsRecord(r: SavingsRecordEntity): Long
    suspend fun deleteSavingsRecord(r: SavingsRecordEntity)

    fun observeSavingsAlarms(): Flow<List<SavingsAlarmEntity>>
    suspend fun getEnabledSavingsAlarms(): List<SavingsAlarmEntity>
    suspend fun upsertSavingsAlarm(a: SavingsAlarmEntity): Long
    suspend fun deleteSavingsAlarm(a: SavingsAlarmEntity)

    fun observeSavingsConfirmations(): Flow<List<SavingsConfirmationEntity>>
    suspend fun insertSavingsConfirmation(c: SavingsConfirmationEntity): Long

    // Monthly Tracker (v4)
    fun observeMonthlyDayRecords(): Flow<List<MonthlyDayRecordEntity>>
    suspend fun upsertMonthlyDayRecord(r: MonthlyDayRecordEntity)

    fun observeMonthlyGoals(): Flow<List<MonthlyGoalEntity>>
    suspend fun upsertMonthlyGoal(g: MonthlyGoalEntity): Long
    suspend fun deleteMonthlyGoal(g: MonthlyGoalEntity)

    // PDF Forms (v4)
    fun observePdfForms(): Flow<List<PdfFormMetadataEntity>>
    suspend fun upsertPdfForm(f: PdfFormMetadataEntity): Long
    suspend fun deletePdfForm(f: PdfFormMetadataEntity)

    // Zodiac (v4)
    fun observeZodiacProfile(): Flow<ZodiacProfileEntity?>
    suspend fun upsertZodiacProfile(p: ZodiacProfileEntity)

    // Recipes (v4 + v8)
    fun observeRecipes(): Flow<List<RecipeEntity>>
    suspend fun upsertRecipe(r: RecipeEntity)
    suspend fun deleteRecipe(r: RecipeEntity)
    suspend fun countRecipes(): Int
    fun observeCookingHistory(): Flow<List<CookingHistoryEntity>>
    suspend fun insertCookingHistory(h: CookingHistoryEntity): Long

    // YouTube Record Studio (v5)
    fun observeYouTubeRecordProjects(): Flow<List<YouTubeRecordProjectEntity>>
    suspend fun upsertYouTubeRecordProject(p: YouTubeRecordProjectEntity): Long
    suspend fun deleteYouTubeRecordProject(p: YouTubeRecordProjectEntity)

    // YouTube Video Editor (v5)
    fun observeYouTubeVideoProjects(): Flow<List<YouTubeVideoProjectEntity>>
    suspend fun upsertYouTubeVideoProject(p: YouTubeVideoProjectEntity): Long
    suspend fun deleteYouTubeVideoProject(p: YouTubeVideoProjectEntity)

    fun observeYouTubeTextTemplates(): Flow<List<YouTubeTextTemplateEntity>>
    suspend fun upsertYouTubeTextTemplate(t: YouTubeTextTemplateEntity): Long
    suspend fun deleteYouTubeTextTemplate(t: YouTubeTextTemplateEntity)

    // v10 ID Cards Vault
    fun observeIdCards(): Flow<List<IdCardEntity>>
    suspend fun upsertIdCard(card: IdCardEntity): Long
    suspend fun deleteIdCard(card: IdCardEntity)

    // v10 Smart Daily Schedule & History
    fun observeSmartDailyPrograms(): Flow<List<SmartDailyProgramEntity>>
    suspend fun getAllSmartDailyProgramsSync(): List<SmartDailyProgramEntity>
    suspend fun upsertSmartDailyProgram(p: SmartDailyProgramEntity): Long
    suspend fun deleteSmartDailyProgram(p: SmartDailyProgramEntity)
    fun observeSmartDailyHistory(): Flow<List<SmartDailyHistoryEntity>>
    suspend fun insertSmartDailyHistory(h: SmartDailyHistoryEntity): Long

    // v10 Monthly Auto Savings Plans
    fun observeSavingsPlans(): Flow<List<SavingsPlanEntity>>
    suspend fun getAllSavingsPlansSync(): List<SavingsPlanEntity>
    suspend fun upsertSavingsPlan(plan: SavingsPlanEntity): Long
    suspend fun deleteSavingsPlan(plan: SavingsPlanEntity)

    // v10 Zodiac Extended State
    fun observeZodiacExtendedState(): Flow<ZodiacExtendedStateEntity?>
    suspend fun getZodiacExtendedStateSync(): ZodiacExtendedStateEntity?
    suspend fun upsertZodiacExtendedState(state: ZodiacExtendedStateEntity)

    // Integrity & Refresh (v6)
    fun notifyAllTables()
    suspend fun runIntegrityCheck(): Pair<Boolean, String>
}

private class SqliteYtDao(private val dbHelper: YtDatabase) : YtDao {
    private val tableSignals = ConcurrentHashMap<String, MutableStateFlow<Long>>()

    private fun signalFor(table: String): MutableStateFlow<Long> =
        tableSignals.getOrPut(table) { MutableStateFlow(0L) }

    private fun notifyTable(table: String) {
        val signal = signalFor(table)
        signal.value = signal.value + 1L
    }

    private fun <T> observeTable(table: String, loader: () -> T): Flow<T> =
        signalFor(table)
            .map { loader() }
            .flowOn(Dispatchers.IO)

    private fun <T> queryList(sql: String, args: Array<String>? = null, mapper: (Cursor) -> T): List<T> {
        val list = mutableListOf<T>()
        dbHelper.readableDatabase.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(mapper(cursor))
            }
        }
        return list
    }

    private fun <T> querySingle(sql: String, args: Array<String>? = null, mapper: (Cursor) -> T): T? {
        var result: T? = null
        dbHelper.readableDatabase.rawQuery(sql, args).use { cursor ->
            if (cursor.moveToFirst()) {
                result = mapper(cursor)
            }
        }
        return result
    }

    private fun queryCount(table: String): Int {
        var count = 0
        dbHelper.readableDatabase.rawQuery("SELECT COUNT(*) FROM `$table`", null).use { cursor ->
            if (cursor.moveToFirst()) {
                count = cursor.getInt(0)
            }
        }
        return count
    }

    private fun Cursor.str(col: String): String = getString(getColumnIndexOrThrow(col))
    private fun Cursor.strOrNull(col: String): String? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getString(idx)
    }
    private fun Cursor.intVal(col: String): Int = getInt(getColumnIndexOrThrow(col))
    private fun Cursor.longVal(col: String): Long = getLong(getColumnIndexOrThrow(col))
    private fun Cursor.longOrNull(col: String): Long? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getLong(idx)
    }
    private fun Cursor.doubleVal(col: String): Double = getDouble(getColumnIndexOrThrow(col))
    private fun Cursor.boolVal(col: String): Boolean = getInt(getColumnIndexOrThrow(col)) != 0

    private fun Cursor.optStr(col: String, default: String = ""): String {
        val idx = getColumnIndex(col)
        return if (idx < 0 || isNull(idx)) default else getString(idx)
    }

    private fun Cursor.optStrOrNull(col: String): String? {
        val idx = getColumnIndex(col)
        return if (idx < 0 || isNull(idx)) null else getString(idx)
    }

    private fun Cursor.optBool(col: String, default: Boolean = false): Boolean {
        val idx = getColumnIndex(col)
        return if (idx < 0 || isNull(idx)) default else getInt(idx) != 0
    }

    private fun Cursor.optLong(col: String, default: Long = 0L): Long {
        val idx = getColumnIndex(col)
        return if (idx < 0 || isNull(idx)) default else getLong(idx)
    }

    // --- Banks ---
    override fun observeBanks(): Flow<List<BankAccountEntity>> = observeTable("bank_accounts") {
        queryList("SELECT * FROM bank_accounts ORDER BY sortOrder ASC, id ASC") { c ->
            BankAccountEntity(
                id = c.longVal("id"),
                sortOrder = c.intVal("sortOrder"),
                bankName = c.str("bankName"),
                accountNumber = c.str("accountNumber"),
                encryptedAtmPin = c.str("encryptedAtmPin"),
                encryptedMobilePassword = c.str("encryptedMobilePassword"),
                note = c.str("note"),
                accountLabel = c.optStr("accountLabel"),
                frontImageUri = c.optStrOrNull("frontImageUri"),
                backImageUri = c.optStrOrNull("backImageUri")
            )
        }
    }

    private fun bankValues(item: BankAccountEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && item.id > 0L) put("id", item.id)
        put("sortOrder", item.sortOrder)
        put("bankName", item.bankName)
        put("accountNumber", item.accountNumber)
        put("encryptedAtmPin", item.encryptedAtmPin)
        put("encryptedMobilePassword", item.encryptedMobilePassword)
        put("note", item.note)
        put("accountLabel", item.accountLabel)
        if (item.frontImageUri == null) putNull("frontImageUri") else put("frontImageUri", item.frontImageUri)
        if (item.backImageUri == null) putNull("backImageUri") else put("backImageUri", item.backImageUri)
    }

    override suspend fun insertBank(item: BankAccountEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("bank_accounts", null, bankValues(item, true))
        notifyTable("bank_accounts")
        rowId
    }

    override suspend fun updateBank(item: BankAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("bank_accounts", bankValues(item, false), "id = ?", arrayOf(item.id.toString()))
        notifyTable("bank_accounts")
    }

    override suspend fun deleteBank(item: BankAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("bank_accounts", "id = ?", arrayOf(item.id.toString()))
        notifyTable("bank_accounts")
    }

    override suspend fun clearBanks() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("bank_accounts", null, null)
        notifyTable("bank_accounts")
    }

    override suspend fun countBanks(): Int = withContext(Dispatchers.IO) { queryCount("bank_accounts") }

    // --- Emails ---
    override fun observeEmails(): Flow<List<EmailAccountEntity>> = observeTable("email_accounts") {
        queryList("SELECT * FROM email_accounts ORDER BY sortOrder ASC, id ASC") { c ->
            EmailAccountEntity(
                id = c.longVal("id"),
                sortOrder = c.intVal("sortOrder"),
                emailName = c.str("emailName"),
                emailAddress = c.str("emailAddress"),
                encryptedPassword = c.str("encryptedPassword"),
                note = c.str("note")
            )
        }
    }

    private fun emailValues(item: EmailAccountEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && item.id > 0L) put("id", item.id)
        put("sortOrder", item.sortOrder)
        put("emailName", item.emailName)
        put("emailAddress", item.emailAddress)
        put("encryptedPassword", item.encryptedPassword)
        put("note", item.note)
    }

    override suspend fun insertEmail(item: EmailAccountEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("email_accounts", null, emailValues(item, true))
        notifyTable("email_accounts")
        rowId
    }

    override suspend fun updateEmail(item: EmailAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("email_accounts", emailValues(item, false), "id = ?", arrayOf(item.id.toString()))
        notifyTable("email_accounts")
    }

    override suspend fun deleteEmail(item: EmailAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("email_accounts", "id = ?", arrayOf(item.id.toString()))
        notifyTable("email_accounts")
    }

    override suspend fun clearEmails() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("email_accounts", null, null)
        notifyTable("email_accounts")
    }

    // --- Socials ---
    override fun observeSocials(): Flow<List<SocialAccountEntity>> = observeTable("social_accounts") {
        queryList("SELECT * FROM social_accounts ORDER BY id ASC") { c ->
            SocialAccountEntity(
                id = c.longVal("id"),
                linkedEmailId = c.longOrNull("linkedEmailId"),
                platform = c.str("platform"),
                accountName = c.str("accountName"),
                usernameOrEmail = c.str("usernameOrEmail"),
                encryptedPassword = c.str("encryptedPassword"),
                note = c.str("note")
            )
        }
    }

    private fun socialValues(item: SocialAccountEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && item.id > 0L) put("id", item.id)
        if (item.linkedEmailId == null) putNull("linkedEmailId") else put("linkedEmailId", item.linkedEmailId)
        put("platform", item.platform)
        put("accountName", item.accountName)
        put("usernameOrEmail", item.usernameOrEmail)
        put("encryptedPassword", item.encryptedPassword)
        put("note", item.note)
    }

    override suspend fun insertSocial(item: SocialAccountEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("social_accounts", null, socialValues(item, true))
        notifyTable("social_accounts")
        rowId
    }

    override suspend fun updateSocial(item: SocialAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("social_accounts", socialValues(item, false), "id = ?", arrayOf(item.id.toString()))
        notifyTable("social_accounts")
    }

    override suspend fun deleteSocial(item: SocialAccountEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("social_accounts", "id = ?", arrayOf(item.id.toString()))
        notifyTable("social_accounts")
    }

    override suspend fun clearSocials() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("social_accounts", null, null)
        notifyTable("social_accounts")
    }

    // --- GYM ---
    override fun observeGymDays(): Flow<List<GymDayEntity>> = observeTable("gym_days") {
        queryList("SELECT * FROM gym_days ORDER BY dayOrder ASC") { c ->
            GymDayEntity(
                dayName = c.str("dayName"),
                dayOrder = c.intVal("dayOrder"),
                isRestDay = c.boolVal("isRestDay"),
                rounds = c.intVal("rounds")
            )
        }
    }

    override suspend fun upsertGymDay(day: GymDayEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("dayName", day.dayName)
            put("dayOrder", day.dayOrder)
            put("isRestDay", if (day.isRestDay) 1 else 0)
            put("rounds", day.rounds)
        }
        dbHelper.writableDatabase.insertWithOnConflict("gym_days", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("gym_days")
    }

    override suspend fun countGymDays(): Int = withContext(Dispatchers.IO) { queryCount("gym_days") }

    private fun readMuscle(c: Cursor) = GymMuscleGroupEntity(
        id = c.longVal("id"),
        dayName = c.str("dayName"),
        name = c.str("name"),
        sortOrder = c.intVal("sortOrder")
    )

    override fun observeMusclesForDay(dayName: String): Flow<List<GymMuscleGroupEntity>> =
        observeTable("gym_muscle_groups") {
            queryList(
                "SELECT * FROM gym_muscle_groups WHERE dayName = ? ORDER BY sortOrder ASC",
                arrayOf(dayName),
                ::readMuscle
            )
        }

    override suspend fun getAllMuscles(): List<GymMuscleGroupEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM gym_muscle_groups ORDER BY sortOrder ASC", mapper = ::readMuscle)
    }

    private fun muscleValues(m: GymMuscleGroupEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && m.id > 0L) put("id", m.id)
        put("dayName", m.dayName)
        put("name", m.name)
        put("sortOrder", m.sortOrder)
    }

    override suspend fun insertMuscle(m: GymMuscleGroupEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("gym_muscle_groups", null, muscleValues(m, true))
        notifyTable("gym_muscle_groups")
        rowId
    }

    override suspend fun updateMuscle(m: GymMuscleGroupEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("gym_muscle_groups", muscleValues(m, false), "id = ?", arrayOf(m.id.toString()))
        notifyTable("gym_muscle_groups")
    }

    override suspend fun deleteMuscle(m: GymMuscleGroupEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_muscle_groups", "id = ?", arrayOf(m.id.toString()))
        notifyTable("gym_muscle_groups")
    }

    override suspend fun clearMuscles() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_muscle_groups", null, null)
        notifyTable("gym_muscle_groups")
    }

    private fun readExercise(c: Cursor) = GymExerciseEntity(
        id = c.longVal("id"),
        muscleGroupId = c.longVal("muscleGroupId"),
        name = c.str("name"),
        number = c.intVal("number"),
        round = c.intVal("round"),
        countdownTarget = c.intVal("countdownTarget"),
        mediaUri = c.strOrNull("mediaUri"),
        mediaType = c.strOrNull("mediaType"),
        setsCount = if (c.getColumnIndex("setsCount") >= 0) c.intVal("setsCount").coerceAtLeast(1) else 3,
        repsTarget = if (c.getColumnIndex("repsTarget") >= 0) c.str("repsTarget") else "",
        weightTarget = if (c.getColumnIndex("weightTarget") >= 0) c.str("weightTarget") else "",
        instructions = if (c.getColumnIndex("instructions") >= 0) c.str("instructions") else "",
        restSeconds = if (c.getColumnIndex("restSeconds") >= 0) c.intVal("restSeconds").coerceAtLeast(5) else 60,
        isTimed = if (c.getColumnIndex("isTimed") >= 0) c.boolVal("isTimed") else false
    )

    override fun observeAllExercises(): Flow<List<GymExerciseEntity>> = observeTable("gym_exercises") {
        queryList("SELECT * FROM gym_exercises ORDER BY number ASC", mapper = ::readExercise)
    }

    override suspend fun getExercisesForMuscle(muscleId: Long): List<GymExerciseEntity> = withContext(Dispatchers.IO) {
        queryList(
            "SELECT * FROM gym_exercises WHERE muscleGroupId = ? ORDER BY number ASC",
            arrayOf(muscleId.toString()),
            ::readExercise
        )
    }

    private fun exerciseValues(e: GymExerciseEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && e.id > 0L) put("id", e.id)
        put("muscleGroupId", e.muscleGroupId)
        put("name", e.name)
        put("number", e.number)
        put("round", e.round)
        put("countdownTarget", e.countdownTarget)
        if (e.mediaUri == null) putNull("mediaUri") else put("mediaUri", e.mediaUri)
        if (e.mediaType == null) putNull("mediaType") else put("mediaType", e.mediaType)
        put("setsCount", e.setsCount)
        put("repsTarget", e.repsTarget)
        put("weightTarget", e.weightTarget)
        put("instructions", e.instructions)
        put("restSeconds", e.restSeconds)
        put("isTimed", if (e.isTimed) 1 else 0)
    }

    override suspend fun insertExercise(e: GymExerciseEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("gym_exercises", null, exerciseValues(e, true))
        notifyTable("gym_exercises")
        rowId
    }

    override suspend fun updateExercise(e: GymExerciseEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("gym_exercises", exerciseValues(e, false), "id = ?", arrayOf(e.id.toString()))
        notifyTable("gym_exercises")
    }

    override suspend fun deleteExercise(e: GymExerciseEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_exercises", "id = ?", arrayOf(e.id.toString()))
        notifyTable("gym_exercises")
    }

    override suspend fun clearExercises() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_exercises", null, null)
        notifyTable("gym_exercises")
    }

    override fun observeSessions(): Flow<List<GymSessionEntity>> = observeTable("gym_sessions") {
        queryList("SELECT * FROM gym_sessions ORDER BY completedAt DESC") { c ->
            GymSessionEntity(
                id = c.longVal("id"),
                dayName = c.str("dayName"),
                completedAt = c.longVal("completedAt"),
                durationSeconds = c.intVal("durationSeconds"),
                roundsCompleted = c.intVal("roundsCompleted"),
                exercisesCompleted = c.intVal("exercisesCompleted"),
                setsCompleted = if (c.getColumnIndex("setsCompleted") >= 0) c.intVal("setsCompleted") else 0,
                repsSummary = if (c.getColumnIndex("repsSummary") >= 0) c.str("repsSummary") else "",
                weightSummary = if (c.getColumnIndex("weightSummary") >= 0) c.str("weightSummary") else ""
            )
        }
    }

    override suspend fun insertSession(s: GymSessionEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (s.id > 0L) put("id", s.id)
            put("dayName", s.dayName)
            put("completedAt", s.completedAt)
            put("durationSeconds", s.durationSeconds)
            put("roundsCompleted", s.roundsCompleted)
            put("exercisesCompleted", s.exercisesCompleted)
            put("setsCompleted", s.setsCompleted)
            put("repsSummary", s.repsSummary)
            put("weightSummary", s.weightSummary)
        }
        val rowId = dbHelper.writableDatabase.insertOrThrow("gym_sessions", null, values)
        notifyTable("gym_sessions")
        rowId
    }

    override suspend fun clearSessions() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_sessions", null, null)
        notifyTable("gym_sessions")
    }

    private fun readAlarm(c: Cursor) = GymAlarmEntity(
        id = c.longVal("id"),
        dayName = c.str("dayName"),
        hour = c.intVal("hour"),
        minute = c.intVal("minute"),
        label = c.str("label"),
        enabled = c.boolVal("enabled")
    )

    override fun observeAlarms(): Flow<List<GymAlarmEntity>> = observeTable("gym_alarms") {
        queryList("SELECT * FROM gym_alarms ORDER BY id ASC", mapper = ::readAlarm)
    }

    override suspend fun getEnabledAlarms(): List<GymAlarmEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM gym_alarms WHERE enabled = 1", mapper = ::readAlarm)
    }

    private fun alarmValues(a: GymAlarmEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && a.id > 0L) put("id", a.id)
        put("dayName", a.dayName)
        put("hour", a.hour)
        put("minute", a.minute)
        put("label", a.label)
        put("enabled", if (a.enabled) 1 else 0)
    }

    override suspend fun insertAlarm(a: GymAlarmEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("gym_alarms", null, alarmValues(a, true))
        notifyTable("gym_alarms")
        rowId
    }

    override suspend fun updateAlarm(a: GymAlarmEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("gym_alarms", alarmValues(a, false), "id = ?", arrayOf(a.id.toString()))
        notifyTable("gym_alarms")
    }

    override suspend fun deleteAlarm(a: GymAlarmEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("gym_alarms", "id = ?", arrayOf(a.id.toString()))
        notifyTable("gym_alarms")
    }

    override fun observeSettings(): Flow<GymSettingsEntity?> = observeTable("gym_settings") {
        querySingle("SELECT * FROM gym_settings WHERE id = 1") { c ->
            GymSettingsEntity(
                id = c.intVal("id"),
                readySeconds = c.intVal("readySeconds"),
                defaultExerciseSeconds = c.intVal("defaultExerciseSeconds"),
                restSeconds = c.intVal("restSeconds"),
                defaultRounds = c.intVal("defaultRounds")
            )
        }
    }

    override suspend fun upsertSettings(s: GymSettingsEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("id", s.id)
            put("readySeconds", s.readySeconds)
            put("defaultExerciseSeconds", s.defaultExerciseSeconds)
            put("restSeconds", s.restSeconds)
            put("defaultRounds", s.defaultRounds)
        }
        dbHelper.writableDatabase.insertWithOnConflict("gym_settings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("gym_settings")
    }

    // --- Purchases ---
    override fun observePurchases(domain: String): Flow<List<PurchaseItemEntity>> =
        observeTable("purchase_items") {
            queryList(
                "SELECT * FROM purchase_items WHERE domain = ? ORDER BY id ASC",
                arrayOf(domain)
            ) { c ->
                PurchaseItemEntity(
                    id = c.longVal("id"),
                    domain = c.str("domain"),
                    name = c.str("name"),
                    quantity = c.str("quantity"),
                    note = c.str("note"),
                    purchased = c.boolVal("purchased"),
                    mediaUri = c.strOrNull("mediaUri")
                )
            }
        }

    private fun purchaseValues(p: PurchaseItemEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && p.id > 0L) put("id", p.id)
        put("domain", p.domain)
        put("name", p.name)
        put("quantity", p.quantity)
        put("note", p.note)
        put("purchased", if (p.purchased) 1 else 0)
        if (p.mediaUri == null) putNull("mediaUri") else put("mediaUri", p.mediaUri)
    }

    override suspend fun insertPurchase(p: PurchaseItemEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("purchase_items", null, purchaseValues(p, true))
        notifyTable("purchase_items")
        rowId
    }

    override suspend fun insertPurchases(items: List<PurchaseItemEntity>) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            items.forEach { db.insertOrThrow("purchase_items", null, purchaseValues(it, true)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyTable("purchase_items")
    }

    override suspend fun updatePurchase(p: PurchaseItemEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("purchase_items", purchaseValues(p, false), "id = ?", arrayOf(p.id.toString()))
        notifyTable("purchase_items")
    }

    override suspend fun deletePurchase(p: PurchaseItemEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("purchase_items", "id = ?", arrayOf(p.id.toString()))
        notifyTable("purchase_items")
    }

    override suspend fun clearPurchases() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("purchase_items", null, null)
        notifyTable("purchase_items")
    }

    // --- Asbeza ---
    override fun observeAsbeza(): Flow<List<AsbezaItemEntity>> = observeTable("asbeza_items") {
        queryList("SELECT * FROM asbeza_items ORDER BY sortOrder ASC, id ASC") { c ->
            AsbezaItemEntity(
                id = c.longVal("id"),
                sortOrder = c.intVal("sortOrder"),
                name = c.str("name"),
                quantity = c.str("quantity")
            )
        }
    }

    private fun asbezaValues(a: AsbezaItemEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && a.id > 0L) put("id", a.id)
        put("sortOrder", a.sortOrder)
        put("name", a.name)
        put("quantity", a.quantity)
    }

    override suspend fun insertAsbeza(a: AsbezaItemEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("asbeza_items", null, asbezaValues(a, true))
        notifyTable("asbeza_items")
        rowId
    }

    override suspend fun insertAsbezaBatch(items: List<AsbezaItemEntity>) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            items.forEach { db.insertOrThrow("asbeza_items", null, asbezaValues(it, true)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyTable("asbeza_items")
    }

    override suspend fun updateAsbeza(a: AsbezaItemEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("asbeza_items", asbezaValues(a, false), "id = ?", arrayOf(a.id.toString()))
        notifyTable("asbeza_items")
    }

    override suspend fun deleteAsbeza(a: AsbezaItemEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("asbeza_items", "id = ?", arrayOf(a.id.toString()))
        notifyTable("asbeza_items")
    }

    override suspend fun countAsbeza(): Int = withContext(Dispatchers.IO) { queryCount("asbeza_items") }

    // --- Daily Schedule ---
    private fun mapScheduleSlot(c: Cursor): DailyScheduleSlotEntity = DailyScheduleSlotEntity(
        id = c.longVal("id"),
        dayName = c.str("dayName"),
        slotOrder = c.intVal("slotOrder"),
        timeRange = c.str("timeRange"),
        program = c.str("program"),
        completed = c.boolVal("completed"),
        alarmEnabled = c.optBool("alarmEnabled", false)
    )

    override fun observeSchedule(): Flow<List<DailyScheduleSlotEntity>> = observeTable("daily_schedule_slots") {
        queryList("SELECT * FROM daily_schedule_slots ORDER BY slotOrder ASC, id ASC", mapper = ::mapScheduleSlot)
    }

    override suspend fun getScheduleSlotById(id: Long): DailyScheduleSlotEntity? = withContext(Dispatchers.IO) {
        querySingle("SELECT * FROM daily_schedule_slots WHERE id = ? LIMIT 1", arrayOf(id.toString()), mapper = ::mapScheduleSlot)
    }

    private fun scheduleValues(s: DailyScheduleSlotEntity, includeId: Boolean): ContentValues = ContentValues().apply {
        if (includeId && s.id > 0L) put("id", s.id)
        put("dayName", s.dayName)
        put("slotOrder", s.slotOrder)
        put("timeRange", s.timeRange)
        put("program", s.program)
        put("completed", if (s.completed) 1 else 0)
        put("alarmEnabled", if (s.alarmEnabled) 1 else 0)
    }

    override suspend fun insertScheduleSlot(s: DailyScheduleSlotEntity): Long = withContext(Dispatchers.IO) {
        val rowId = dbHelper.writableDatabase.insertOrThrow("daily_schedule_slots", null, scheduleValues(s, true))
        notifyTable("daily_schedule_slots")
        rowId
    }

    override suspend fun updateScheduleSlot(s: DailyScheduleSlotEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.update("daily_schedule_slots", scheduleValues(s, false), "id = ?", arrayOf(s.id.toString()))
        notifyTable("daily_schedule_slots")
    }

    override suspend fun deleteScheduleSlot(s: DailyScheduleSlotEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("daily_schedule_slots", "id = ?", arrayOf(s.id.toString()))
        notifyTable("daily_schedule_slots")
    }

    override suspend fun countScheduleSlots(): Int = withContext(Dispatchers.IO) { queryCount("daily_schedule_slots") }

    override suspend fun clearSchedule() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("daily_schedule_slots", null, null)
        notifyTable("daily_schedule_slots")
    }

    // --- DrawPlan ---
    override fun observeDrawPlanProjects(): Flow<List<DrawPlanProjectEntity>> = observeTable("drawplan_projects") {
        queryList("SELECT * FROM drawplan_projects ORDER BY updatedAt DESC") { c ->
            DrawPlanProjectEntity(
                id = c.longVal("id"),
                name = c.str("name"),
                category = c.str("category"),
                description = c.str("description"),
                locationText = c.str("locationText"),
                unit = c.str("unit"),
                floorCount = c.intVal("floorCount"),
                updatedAt = c.longVal("updatedAt"),
                documentJson = c.str("documentJson")
            )
        }
    }

    override suspend fun upsertDrawPlanProject(p: DrawPlanProjectEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (p.id > 0L) put("id", p.id)
            put("name", p.name)
            put("category", p.category)
            put("description", p.description)
            put("locationText", p.locationText)
            put("unit", p.unit)
            put("floorCount", p.floorCount)
            put("updatedAt", p.updatedAt)
            put("documentJson", p.documentJson)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("drawplan_projects", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("drawplan_projects")
        if (p.id > 0L) p.id else rowId
    }

    override suspend fun deleteDrawPlanProject(p: DrawPlanProjectEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("drawplan_projects", "id = ?", arrayOf(p.id.toString()))
        notifyTable("drawplan_projects")
    }

    override suspend fun countDrawPlanProjects(): Int = withContext(Dispatchers.IO) { queryCount("drawplan_projects") }

    // --- Building Estimates (v4) ---
    override fun observeBuildingEstimates(): Flow<List<BuildingEstimateEntity>> = observeTable("building_estimates") {
        queryList("SELECT * FROM building_estimates ORDER BY updatedAt DESC") { c ->
            BuildingEstimateEntity(
                id = c.longVal("id"),
                ownerName = c.str("ownerName"),
                houseAddress = c.str("houseAddress"),
                houseType = c.str("houseType"),
                documentNumber = c.str("documentNumber"),
                valuatorName = c.str("valuatorName"),
                estimateDate = c.str("estimateDate"),
                subtotalA = c.doubleVal("subtotalA"),
                subtotalB = c.doubleVal("subtotalB"),
                grandTotal = c.doubleVal("grandTotal"),
                landValue = c.doubleVal("landValue"),
                payloadJson = c.str("payloadJson"),
                updatedAt = c.longVal("updatedAt")
            )
        }
    }

    override suspend fun upsertBuildingEstimate(e: BuildingEstimateEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (e.id > 0L) put("id", e.id)
            put("ownerName", e.ownerName)
            put("houseAddress", e.houseAddress)
            put("houseType", e.houseType)
            put("documentNumber", e.documentNumber)
            put("valuatorName", e.valuatorName)
            put("estimateDate", e.estimateDate)
            put("subtotalA", e.subtotalA)
            put("subtotalB", e.subtotalB)
            put("grandTotal", e.grandTotal)
            put("landValue", e.landValue)
            put("payloadJson", e.payloadJson)
            put("updatedAt", e.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("building_estimates", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("building_estimates")
        if (e.id > 0L) e.id else rowId
    }

    override suspend fun deleteBuildingEstimate(e: BuildingEstimateEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("building_estimates", "id = ?", arrayOf(e.id.toString()))
        notifyTable("building_estimates")
    }

    // --- Property Valuations (v9) ---
    override fun observePropertyValuations(): Flow<List<PropertyValuationEntity>> = observeTable("property_valuations") {
        queryList("SELECT * FROM property_valuations ORDER BY updatedAt DESC") { c ->
            PropertyValuationEntity(
                id = c.longVal("id"),
                propertyCode = c.str("propertyCode"),
                ownerFullName = c.str("ownerFullName"),
                propertyLocation = c.str("propertyLocation"),
                propertyType = c.str("propertyType"),
                status = c.str("status").ifBlank { "draft" },
                landValue = c.doubleVal("landValue"),
                constructionValue = c.doubleVal("constructionValue"),
                totalAssessedValue = c.doubleVal("totalAssessedValue"),
                assessmentDate = c.str("assessmentDate"),
                payloadJson = c.str("payloadJson"),
                createdAt = c.longVal("createdAt"),
                updatedAt = c.longVal("updatedAt")
            )
        }
    }

    override suspend fun upsertPropertyValuation(p: PropertyValuationEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (p.id > 0L) put("id", p.id)
            put("propertyCode", p.propertyCode)
            put("ownerFullName", p.ownerFullName)
            put("propertyLocation", p.propertyLocation)
            put("propertyType", p.propertyType)
            put("status", p.status)
            put("landValue", p.landValue)
            put("constructionValue", p.constructionValue)
            put("totalAssessedValue", p.totalAssessedValue)
            put("assessmentDate", p.assessmentDate)
            put("payloadJson", p.payloadJson)
            put("createdAt", p.createdAt)
            put("updatedAt", p.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("property_valuations", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("property_valuations")
        if (p.id > 0L) p.id else rowId
    }

    override suspend fun deletePropertyValuation(p: PropertyValuationEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("property_valuations", "id = ?", arrayOf(p.id.toString()))
        notifyTable("property_valuations")
    }

    // --- Yt/survey/ግምት Estimations (v12) ---
    override fun observeSurveyEstimations(): Flow<List<SurveyEstimationEntity>> = observeTable("survey_estimations") {
        queryList("SELECT * FROM survey_estimations ORDER BY updatedAt DESC, id DESC") { c ->
            SurveyEstimationEntity(
                id = c.longVal("id"),
                ownerName = c.str("ownerName"),
                address = c.str("address"),
                houseType = c.str("houseType"),
                documentNumber = c.str("documentNumber"),
                valuatorName = c.str("valuatorName"),
                estimateDate = c.str("estimateDate"),
                mode = c.str("mode").ifBlank { "AUTO" },
                sectionATotal = c.doubleVal("sectionATotal"),
                sectionBTotal = c.doubleVal("sectionBTotal"),
                totalSum = c.doubleVal("totalSum"),
                landValuePct = c.doubleVal("landValuePct"),
                finalResult = c.doubleVal("finalResult"),
                amharicWords = c.str("amharicWords"),
                payloadJson = c.str("payloadJson"),
                createdAt = c.longVal("createdAt"),
                updatedAt = c.longVal("updatedAt")
            )
        }
    }

    override suspend fun upsertSurveyEstimation(e: SurveyEstimationEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (e.id > 0L) put("id", e.id)
            put("ownerName", e.ownerName)
            put("address", e.address)
            put("houseType", e.houseType)
            put("documentNumber", e.documentNumber)
            put("valuatorName", e.valuatorName)
            put("estimateDate", e.estimateDate)
            put("mode", e.mode)
            put("sectionATotal", e.sectionATotal)
            put("sectionBTotal", e.sectionBTotal)
            put("totalSum", e.totalSum)
            put("landValuePct", e.landValuePct)
            put("finalResult", e.finalResult)
            put("amharicWords", e.amharicWords)
            put("payloadJson", e.payloadJson)
            put("createdAt", e.createdAt)
            put("updatedAt", e.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("survey_estimations", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("survey_estimations")
        if (e.id > 0L) e.id else rowId
    }

    override suspend fun deleteSurveyEstimation(e: SurveyEstimationEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("survey_estimations", "id = ?", arrayOf(e.id.toString()))
        notifyTable("survey_estimations")
    }

    // --- Savings (v4) ---
    override fun observeSavingsMonths(): Flow<List<SavingsMonthEntity>> = observeTable("savings_months") {
        queryList("SELECT * FROM savings_months ORDER BY monthNumber ASC") { c ->
            SavingsMonthEntity(
                monthNumber = c.intVal("monthNumber"),
                ethiopianLabel = c.str("ethiopianLabel"),
                gregorianLabel = c.str("gregorianLabel"),
                monthlySavings = c.doubleVal("monthlySavings"),
                annualSavings = c.doubleVal("annualSavings"),
                income = c.doubleVal("income"),
                expenses = c.doubleVal("expenses")
            )
        }
    }

    override suspend fun upsertSavingsMonth(m: SavingsMonthEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("monthNumber", m.monthNumber)
            put("ethiopianLabel", m.ethiopianLabel)
            put("gregorianLabel", m.gregorianLabel)
            put("monthlySavings", m.monthlySavings)
            put("annualSavings", m.annualSavings)
            put("income", m.income)
            put("expenses", m.expenses)
        }
        dbHelper.writableDatabase.insertWithOnConflict("savings_months", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("savings_months")
    }

    override suspend fun countSavingsMonths(): Int = withContext(Dispatchers.IO) { queryCount("savings_months") }

    override fun observeSavingsRecords(): Flow<List<SavingsRecordEntity>> = observeTable("savings_records") {
        queryList("SELECT * FROM savings_records ORDER BY createdAt DESC") { c ->
            SavingsRecordEntity(
                id = c.longVal("id"),
                amount = c.doubleVal("amount"),
                type = c.str("type"),
                dateIso = c.str("dateIso"),
                description = c.str("description"),
                notes = c.str("notes"),
                createdAt = c.longVal("createdAt")
            )
        }
    }

    override suspend fun insertSavingsRecord(r: SavingsRecordEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (r.id > 0L) put("id", r.id)
            put("amount", r.amount)
            put("type", r.type)
            put("dateIso", r.dateIso)
            put("description", r.description)
            put("notes", r.notes)
            put("createdAt", r.createdAt)
        }
        val rowId = dbHelper.writableDatabase.insertOrThrow("savings_records", null, values)
        notifyTable("savings_records")
        rowId
    }

    override suspend fun deleteSavingsRecord(r: SavingsRecordEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("savings_records", "id = ?", arrayOf(r.id.toString()))
        notifyTable("savings_records")
    }

    private fun readSavingsAlarm(c: Cursor) = SavingsAlarmEntity(
        id = c.longVal("id"),
        title = c.str("title"),
        dayOfMonth = c.intVal("dayOfMonth"),
        hour = c.intVal("hour"),
        minute = c.intVal("minute"),
        amount = c.doubleVal("amount"),
        enabled = c.boolVal("enabled")
    )

    override fun observeSavingsAlarms(): Flow<List<SavingsAlarmEntity>> = observeTable("savings_alarms") {
        queryList("SELECT * FROM savings_alarms ORDER BY id ASC", mapper = ::readSavingsAlarm)
    }

    override suspend fun getEnabledSavingsAlarms(): List<SavingsAlarmEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM savings_alarms WHERE enabled = 1", mapper = ::readSavingsAlarm)
    }

    override suspend fun upsertSavingsAlarm(a: SavingsAlarmEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (a.id > 0L) put("id", a.id)
            put("title", a.title)
            put("dayOfMonth", a.dayOfMonth)
            put("hour", a.hour)
            put("minute", a.minute)
            put("amount", a.amount)
            put("enabled", if (a.enabled) 1 else 0)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("savings_alarms", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("savings_alarms")
        if (a.id > 0L) a.id else rowId
    }

    override suspend fun deleteSavingsAlarm(a: SavingsAlarmEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("savings_alarms", "id = ?", arrayOf(a.id.toString()))
        notifyTable("savings_alarms")
    }

    override fun observeSavingsConfirmations(): Flow<List<SavingsConfirmationEntity>> =
        observeTable("savings_confirmations") {
            queryList("SELECT * FROM savings_confirmations ORDER BY id DESC") { c ->
                SavingsConfirmationEntity(
                    id = c.longVal("id"),
                    scheduleId = c.longVal("scheduleId"),
                    year = c.intVal("year"),
                    month = c.intVal("month"),
                    confirmedDateIso = c.str("confirmedDateIso"),
                    didSave = c.boolVal("didSave"),
                    amount = c.doubleVal("amount")
                )
            }
        }

    override suspend fun insertSavingsConfirmation(c: SavingsConfirmationEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (c.id > 0L) put("id", c.id)
            put("scheduleId", c.scheduleId)
            put("year", c.year)
            put("month", c.month)
            put("confirmedDateIso", c.confirmedDateIso)
            put("didSave", if (c.didSave) 1 else 0)
            put("amount", c.amount)
        }
        val rowId = dbHelper.writableDatabase.insertOrThrow("savings_confirmations", null, values)
        notifyTable("savings_confirmations")
        rowId
    }

    // --- Monthly Tracker (v4) ---
    override fun observeMonthlyDayRecords(): Flow<List<MonthlyDayRecordEntity>> =
        observeTable("monthly_day_records") {
            queryList("SELECT * FROM monthly_day_records ORDER BY dateIso DESC") { c ->
                MonthlyDayRecordEntity(
                    dateIso = c.str("dateIso"),
                    tasksJson = c.str("tasksJson"),
                    dailyGoals = c.str("dailyGoals"),
                    notes = c.str("notes"),
                    mood = c.str("mood"),
                    savingsAmount = c.doubleVal("savingsAmount")
                )
            }
        }

    override suspend fun upsertMonthlyDayRecord(r: MonthlyDayRecordEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("dateIso", r.dateIso)
            put("tasksJson", r.tasksJson)
            put("dailyGoals", r.dailyGoals)
            put("notes", r.notes)
            put("mood", r.mood)
            put("savingsAmount", r.savingsAmount)
        }
        dbHelper.writableDatabase.insertWithOnConflict("monthly_day_records", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("monthly_day_records")
    }

    override fun observeMonthlyGoals(): Flow<List<MonthlyGoalEntity>> = observeTable("monthly_goals") {
        queryList("SELECT * FROM monthly_goals ORDER BY id DESC") { c ->
            MonthlyGoalEntity(
                id = c.longVal("id"),
                title = c.str("title"),
                category = c.str("category"),
                targetValue = c.doubleVal("targetValue"),
                currentValue = c.doubleVal("currentValue"),
                monthKey = c.str("monthKey")
            )
        }
    }

    override suspend fun upsertMonthlyGoal(g: MonthlyGoalEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (g.id > 0L) put("id", g.id)
            put("title", g.title)
            put("category", g.category)
            put("targetValue", g.targetValue)
            put("currentValue", g.currentValue)
            put("monthKey", g.monthKey)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("monthly_goals", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("monthly_goals")
        if (g.id > 0L) g.id else rowId
    }

    override suspend fun deleteMonthlyGoal(g: MonthlyGoalEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("monthly_goals", "id = ?", arrayOf(g.id.toString()))
        notifyTable("monthly_goals")
    }

    // --- PDF Forms (v4) ---
    override fun observePdfForms(): Flow<List<PdfFormMetadataEntity>> = observeTable("pdf_forms_meta") {
        queryList("SELECT * FROM pdf_forms_meta ORDER BY updatedAt DESC") { c ->
            PdfFormMetadataEntity(
                id = c.longVal("id"),
                name = c.str("name"),
                category = c.str("category"),
                tag = c.str("tag"),
                favorite = c.boolVal("favorite"),
                uriString = c.str("uriString"),
                pageCount = c.intVal("pageCount"),
                notes = c.str("notes"),
                updatedAt = c.longVal("updatedAt")
            )
        }
    }

    override suspend fun upsertPdfForm(f: PdfFormMetadataEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (f.id > 0L) put("id", f.id)
            put("name", f.name)
            put("category", f.category)
            put("tag", f.tag)
            put("favorite", if (f.favorite) 1 else 0)
            put("uriString", f.uriString)
            put("pageCount", f.pageCount)
            put("notes", f.notes)
            put("updatedAt", f.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("pdf_forms_meta", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("pdf_forms_meta")
        if (f.id > 0L) f.id else rowId
    }

    override suspend fun deletePdfForm(f: PdfFormMetadataEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("pdf_forms_meta", "id = ?", arrayOf(f.id.toString()))
        notifyTable("pdf_forms_meta")
    }

    // --- Zodiac (v4) ---
    override fun observeZodiacProfile(): Flow<ZodiacProfileEntity?> = observeTable("zodiac_profile") {
        querySingle("SELECT * FROM zodiac_profile WHERE id = 1") { c ->
            ZodiacProfileEntity(
                id = c.intVal("id"),
                fullName = c.str("fullName"),
                birthDateIso = c.str("birthDateIso"),
                selectedSignId = c.str("selectedSignId")
            )
        }
    }

    override suspend fun upsertZodiacProfile(p: ZodiacProfileEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("id", p.id)
            put("fullName", p.fullName)
            put("birthDateIso", p.birthDateIso)
            put("selectedSignId", p.selectedSignId)
        }
        dbHelper.writableDatabase.insertWithOnConflict("zodiac_profile", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("zodiac_profile")
    }

    // --- Recipes (v4) ---
    override fun observeRecipes(): Flow<List<RecipeEntity>> = observeTable("ethiopian_recipes") {
        queryList("SELECT * FROM ethiopian_recipes ORDER BY favorite DESC, name ASC") { c ->
            RecipeEntity(
                id = c.str("id"),
                name = c.str("name"),
                englishName = c.str("englishName"),
                servings = c.intVal("servings"),
                prepMinutes = c.intVal("prepMinutes"),
                cookMinutes = c.intVal("cookMinutes"),
                ingredientsJson = c.str("ingredientsJson"),
                stepsJson = c.str("stepsJson"),
                favorite = c.boolVal("favorite"),
                notes = c.str("notes"),
                rating = c.intVal("rating")
            )
        }
    }

    override suspend fun upsertRecipe(r: RecipeEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("id", r.id)
            put("name", r.name)
            put("englishName", r.englishName)
            put("servings", r.servings)
            put("prepMinutes", r.prepMinutes)
            put("cookMinutes", r.cookMinutes)
            put("ingredientsJson", r.ingredientsJson)
            put("stepsJson", r.stepsJson)
            put("favorite", if (r.favorite) 1 else 0)
            put("notes", r.notes)
            put("rating", r.rating)
        }
        dbHelper.writableDatabase.insertWithOnConflict("ethiopian_recipes", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("ethiopian_recipes")
    }

    override suspend fun deleteRecipe(r: RecipeEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("ethiopian_recipes", "id = ?", arrayOf(r.id))
        notifyTable("ethiopian_recipes")
    }

    override suspend fun countRecipes(): Int = withContext(Dispatchers.IO) { queryCount("ethiopian_recipes") }

    override fun observeCookingHistory(): Flow<List<CookingHistoryEntity>> = observeTable("cooking_history") {
        queryList("SELECT * FROM cooking_history ORDER BY completedAt DESC") { c ->
            CookingHistoryEntity(
                id = c.longVal("id"),
                recipeId = c.str("recipeId"),
                recipeName = c.str("recipeName"),
                servingsUsed = c.intVal("servingsUsed"),
                startedAt = c.longVal("startedAt"),
                completedAt = c.longVal("completedAt"),
                totalDurationSeconds = c.intVal("totalDurationSeconds"),
                stepsCompleted = c.intVal("stepsCompleted"),
                totalSteps = c.intVal("totalSteps"),
                status = c.str("status")
            )
        }
    }

    override suspend fun insertCookingHistory(h: CookingHistoryEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (h.id > 0L) put("id", h.id)
            put("recipeId", h.recipeId)
            put("recipeName", h.recipeName)
            put("servingsUsed", h.servingsUsed)
            put("startedAt", h.startedAt)
            put("completedAt", h.completedAt)
            put("totalDurationSeconds", h.totalDurationSeconds)
            put("stepsCompleted", h.stepsCompleted)
            put("totalSteps", h.totalSteps)
            put("status", h.status)
        }
        val rowId = dbHelper.writableDatabase.insertOrThrow("cooking_history", null, values)
        notifyTable("cooking_history")
        rowId
    }

    // --- YouTube Record Studio (v5) ---
    override fun observeYouTubeRecordProjects(): Flow<List<YouTubeRecordProjectEntity>> =
        observeTable("youtube_record_projects") {
            queryList("SELECT * FROM youtube_record_projects ORDER BY updatedAt DESC") { c ->
                YouTubeRecordProjectEntity(
                    id = c.longVal("id"),
                    title = c.str("title"),
                    pdfUri = c.str("pdfUri"),
                    pdfName = c.str("pdfName"),
                    pageCount = c.intVal("pageCount"),
                    extractedText = c.str("extractedText"),
                    originalScriptJson = c.str("originalScriptJson"),
                    recapScriptJson = c.str("recapScriptJson"),
                    activeScriptMode = c.str("activeScriptMode"),
                    audioRawPath = c.str("audioRawPath"),
                    audioEnhancedPath = c.str("audioEnhancedPath"),
                    durationMs = c.longVal("durationMs"),
                    lastSegmentIndex = c.intVal("lastSegmentIndex"),
                    autoPauseEnabled = c.boolVal("autoPauseEnabled"),
                    scrollSpeed = c.doubleVal("scrollSpeed").toFloat(),
                    fontSizeSp = c.intVal("fontSizeSp"),
                    textAlignment = c.str("textAlignment"),
                    darkTheme = c.boolVal("darkTheme"),
                    enhancementSettingsJson = c.str("enhancementSettingsJson"),
                    editHistoryJson = c.str("editHistoryJson"),
                    createdAt = c.longVal("createdAt"),
                    updatedAt = c.longVal("updatedAt")
                )
            }
        }

    override suspend fun upsertYouTubeRecordProject(p: YouTubeRecordProjectEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (p.id > 0L) put("id", p.id)
            put("title", p.title)
            put("pdfUri", p.pdfUri)
            put("pdfName", p.pdfName)
            put("pageCount", p.pageCount)
            put("extractedText", p.extractedText)
            put("originalScriptJson", p.originalScriptJson)
            put("recapScriptJson", p.recapScriptJson)
            put("activeScriptMode", p.activeScriptMode)
            put("audioRawPath", p.audioRawPath)
            put("audioEnhancedPath", p.audioEnhancedPath)
            put("durationMs", p.durationMs)
            put("lastSegmentIndex", p.lastSegmentIndex)
            put("autoPauseEnabled", if (p.autoPauseEnabled) 1 else 0)
            put("scrollSpeed", p.scrollSpeed.toDouble())
            put("fontSizeSp", p.fontSizeSp)
            put("textAlignment", p.textAlignment)
            put("darkTheme", if (p.darkTheme) 1 else 0)
            put("enhancementSettingsJson", p.enhancementSettingsJson)
            put("editHistoryJson", p.editHistoryJson)
            put("createdAt", p.createdAt)
            put("updatedAt", p.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict(
            "youtube_record_projects", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyTable("youtube_record_projects")
        if (p.id > 0L) p.id else rowId
    }

    override suspend fun deleteYouTubeRecordProject(p: YouTubeRecordProjectEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("youtube_record_projects", "id = ?", arrayOf(p.id.toString()))
        notifyTable("youtube_record_projects")
    }

    // --- YouTube Video Editor (v5) ---
    override fun observeYouTubeVideoProjects(): Flow<List<YouTubeVideoProjectEntity>> =
        observeTable("youtube_video_projects") {
            queryList("SELECT * FROM youtube_video_projects ORDER BY updatedAt DESC") { c ->
                YouTubeVideoProjectEntity(
                    id = c.longVal("id"),
                    title = c.str("title"),
                    durationMs = c.longVal("durationMs"),
                    fps = c.intVal("fps"),
                    width = c.intVal("width"),
                    height = c.intVal("height"),
                    autoRipple = c.boolVal("autoRipple"),
                    timelineJson = c.str("timelineJson"),
                    editHistoryJson = c.str("editHistoryJson"),
                    lastExportPath = c.str("lastExportPath"),
                    createdAt = c.longVal("createdAt"),
                    updatedAt = c.longVal("updatedAt")
                )
            }
        }

    override suspend fun upsertYouTubeVideoProject(p: YouTubeVideoProjectEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (p.id > 0L) put("id", p.id)
            put("title", p.title)
            put("durationMs", p.durationMs)
            put("fps", p.fps)
            put("width", p.width)
            put("height", p.height)
            put("autoRipple", if (p.autoRipple) 1 else 0)
            put("timelineJson", p.timelineJson)
            put("editHistoryJson", p.editHistoryJson)
            put("lastExportPath", p.lastExportPath)
            put("createdAt", p.createdAt)
            put("updatedAt", p.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict(
            "youtube_video_projects", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyTable("youtube_video_projects")
        if (p.id > 0L) p.id else rowId
    }

    override suspend fun deleteYouTubeVideoProject(p: YouTubeVideoProjectEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("youtube_video_projects", "id = ?", arrayOf(p.id.toString()))
        notifyTable("youtube_video_projects")
    }

    override fun observeYouTubeTextTemplates(): Flow<List<YouTubeTextTemplateEntity>> =
        observeTable("youtube_text_templates") {
            queryList("SELECT * FROM youtube_text_templates ORDER BY presetSlot ASC, updatedAt DESC") { c ->
                YouTubeTextTemplateEntity(
                    id = c.longVal("id"),
                    presetSlot = c.str("presetSlot"),
                    name = c.str("name"),
                    category = c.str("category"),
                    videoUri = c.str("videoUri"),
                    englishFontPath = c.str("englishFontPath"),
                    amharicFontPath = c.str("amharicFontPath"),
                    text = c.str("text"),
                    fontSizeSp = c.intVal("fontSizeSp"),
                    fontColorHex = c.str("fontColorHex"),
                    backgroundColorHex = c.str("backgroundColorHex"),
                    position = c.str("position"),
                    alignment = c.str("alignment"),
                    shadowEnabled = c.boolVal("shadowEnabled"),
                    outlineEnabled = c.boolVal("outlineEnabled"),
                    animation = c.str("animation"),
                    transition = c.str("transition"),
                    durationMs = c.longVal("durationMs"),
                    updatedAt = c.longVal("updatedAt")
                )
            }
        }

    override suspend fun upsertYouTubeTextTemplate(t: YouTubeTextTemplateEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (t.id > 0L) put("id", t.id)
            put("presetSlot", t.presetSlot)
            put("name", t.name)
            put("category", t.category)
            put("videoUri", t.videoUri)
            put("englishFontPath", t.englishFontPath)
            put("amharicFontPath", t.amharicFontPath)
            put("text", t.text)
            put("fontSizeSp", t.fontSizeSp)
            put("fontColorHex", t.fontColorHex)
            put("backgroundColorHex", t.backgroundColorHex)
            put("position", t.position)
            put("alignment", t.alignment)
            put("shadowEnabled", if (t.shadowEnabled) 1 else 0)
            put("outlineEnabled", if (t.outlineEnabled) 1 else 0)
            put("animation", t.animation)
            put("transition", t.transition)
            put("durationMs", t.durationMs)
            put("updatedAt", t.updatedAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict(
            "youtube_text_templates", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyTable("youtube_text_templates")
        if (t.id > 0L) t.id else rowId
    }

    override suspend fun deleteYouTubeTextTemplate(t: YouTubeTextTemplateEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("youtube_text_templates", "id = ?", arrayOf(t.id.toString()))
        notifyTable("youtube_text_templates")
    }

    // --- v10 ID Cards ---
    override fun observeIdCards(): Flow<List<IdCardEntity>> = observeTable("id_cards") {
        queryList("SELECT * FROM id_cards ORDER BY updatedAt DESC, id DESC") { c ->
            IdCardEntity(
                id = c.longVal("id"),
                fullName = c.str("fullName"),
                idNumber = c.str("idNumber"),
                issueDate = c.optStr("issueDate"),
                expiryDate = c.optStr("expiryDate"),
                frontImageUri = c.strOrNull("frontImageUri"),
                backImageUri = c.strOrNull("backImageUri"),
                notes = c.optStr("notes"),
                updatedAt = c.longVal("updatedAt")
            )
        }
    }

    override suspend fun upsertIdCard(card: IdCardEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (card.id > 0L) put("id", card.id)
            put("fullName", card.fullName)
            put("idNumber", card.idNumber)
            put("issueDate", card.issueDate)
            put("expiryDate", card.expiryDate)
            if (card.frontImageUri == null) putNull("frontImageUri") else put("frontImageUri", card.frontImageUri)
            if (card.backImageUri == null) putNull("backImageUri") else put("backImageUri", card.backImageUri)
            put("notes", card.notes)
            put("updatedAt", System.currentTimeMillis())
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("id_cards", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("id_cards")
        if (card.id > 0L) card.id else rowId
    }

    override suspend fun deleteIdCard(card: IdCardEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("id_cards", "id = ?", arrayOf(card.id.toString()))
        notifyTable("id_cards")
    }

    // --- v10 Smart Daily Programs & History ---
    private fun mapSmartDailyProgram(c: Cursor): SmartDailyProgramEntity = SmartDailyProgramEntity(
        id = c.longVal("id"),
        dayKey = c.str("dayKey"),
        title = c.str("title"),
        description = c.optStr("description"),
        startTimeHHMM = c.str("startTimeHHMM"),
        endTimeHHMM = c.str("endTimeHHMM"),
        repeatMode = c.optStr("repeatMode", "DAILY"),
        reminderEnabled = c.boolVal("reminderEnabled"),
        soundKey = c.optStr("soundKey", "ALARM_TONE"),
        status = c.optStr("status", "UPCOMING"),
        extendedMinutes = c.intVal("extendedMinutes"),
        lastStartDateIso = c.optStr("lastStartDateIso"),
        lastEndDateIso = c.optStr("lastEndDateIso"),
        linkedSlotId = c.optLong("linkedSlotId", 0L),
        updatedAt = c.longVal("updatedAt")
    )

    override fun observeSmartDailyPrograms(): Flow<List<SmartDailyProgramEntity>> = observeTable("smart_daily_programs") {
        queryList("SELECT * FROM smart_daily_programs ORDER BY startTimeHHMM ASC, id ASC", mapper = ::mapSmartDailyProgram)
    }

    override suspend fun getAllSmartDailyProgramsSync(): List<SmartDailyProgramEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM smart_daily_programs ORDER BY startTimeHHMM ASC, id ASC", mapper = ::mapSmartDailyProgram)
    }

    override suspend fun upsertSmartDailyProgram(p: SmartDailyProgramEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (p.id > 0L) put("id", p.id)
            put("dayKey", p.dayKey)
            put("title", p.title)
            put("description", p.description)
            put("startTimeHHMM", p.startTimeHHMM)
            put("endTimeHHMM", p.endTimeHHMM)
            put("repeatMode", p.repeatMode)
            put("reminderEnabled", if (p.reminderEnabled) 1 else 0)
            put("soundKey", p.soundKey)
            put("status", p.status)
            put("extendedMinutes", p.extendedMinutes)
            put("lastStartDateIso", p.lastStartDateIso)
            put("lastEndDateIso", p.lastEndDateIso)
            put("linkedSlotId", p.linkedSlotId)
            put("updatedAt", System.currentTimeMillis())
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict(
            "smart_daily_programs", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyTable("smart_daily_programs")
        if (p.id > 0L) p.id else rowId
    }

    override suspend fun deleteSmartDailyProgram(p: SmartDailyProgramEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("smart_daily_programs", "id = ?", arrayOf(p.id.toString()))
        notifyTable("smart_daily_programs")
    }

    override fun observeSmartDailyHistory(): Flow<List<SmartDailyHistoryEntity>> = observeTable("smart_daily_history") {
        queryList("SELECT * FROM smart_daily_history ORDER BY recordedAt DESC LIMIT 120") { c ->
            SmartDailyHistoryEntity(
                id = c.longVal("id"),
                programId = c.longVal("programId"),
                title = c.str("title"),
                dateIso = c.str("dateIso"),
                startTimeHHMM = c.str("startTimeHHMM"),
                endTimeHHMM = c.str("endTimeHHMM"),
                status = c.str("status"),
                extendedMinutes = c.intVal("extendedMinutes"),
                recordedAt = c.longVal("recordedAt")
            )
        }
    }

    override suspend fun insertSmartDailyHistory(h: SmartDailyHistoryEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (h.id > 0L) put("id", h.id)
            put("programId", h.programId)
            put("title", h.title)
            put("dateIso", h.dateIso)
            put("startTimeHHMM", h.startTimeHHMM)
            put("endTimeHHMM", h.endTimeHHMM)
            put("status", h.status)
            put("extendedMinutes", h.extendedMinutes)
            put("recordedAt", h.recordedAt)
        }
        val rowId = dbHelper.writableDatabase.insertOrThrow("smart_daily_history", null, values)
        notifyTable("smart_daily_history")
        rowId
    }

    // --- v10 Savings Plans ---
    private fun mapSavingsPlan(c: Cursor): SavingsPlanEntity = SavingsPlanEntity(
        id = c.longVal("id"),
        title = c.str("title"),
        durationMonths = c.intVal("durationMonths"),
        startYear = c.intVal("startYear"),
        startMonth = c.intVal("startMonth"),
        savingsDay = c.intVal("savingsDay"),
        monthlyAmount = c.doubleVal("monthlyAmount"),
        notificationTimeHHMM = c.str("notificationTimeHHMM"),
        paused = c.boolVal("paused"),
        paidMonths = c.intVal("paidMonths"),
        completedDatesJson = c.optStr("completedDatesJson", "[]"),
        historyJson = c.optStr("historyJson", "[]"),
        lastTriggeredMonthKey = c.optStr("lastTriggeredMonthKey"),
        createdAt = c.longVal("createdAt")
    )

    override fun observeSavingsPlans(): Flow<List<SavingsPlanEntity>> = observeTable("savings_plans") {
        queryList("SELECT * FROM savings_plans ORDER BY createdAt DESC, id DESC", mapper = ::mapSavingsPlan)
    }

    override suspend fun getAllSavingsPlansSync(): List<SavingsPlanEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM savings_plans ORDER BY createdAt DESC, id DESC", mapper = ::mapSavingsPlan)
    }

    override suspend fun upsertSavingsPlan(plan: SavingsPlanEntity): Long = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            if (plan.id > 0L) put("id", plan.id)
            put("title", plan.title)
            put("durationMonths", plan.durationMonths)
            put("startYear", plan.startYear)
            put("startMonth", plan.startMonth)
            put("savingsDay", plan.savingsDay)
            put("monthlyAmount", plan.monthlyAmount)
            put("notificationTimeHHMM", plan.notificationTimeHHMM)
            put("paused", if (plan.paused) 1 else 0)
            put("paidMonths", plan.paidMonths)
            put("completedDatesJson", plan.completedDatesJson)
            put("historyJson", plan.historyJson)
            put("lastTriggeredMonthKey", plan.lastTriggeredMonthKey)
            put("createdAt", plan.createdAt)
        }
        val rowId = dbHelper.writableDatabase.insertWithOnConflict("savings_plans", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("savings_plans")
        if (plan.id > 0L) plan.id else rowId
    }

    override suspend fun deleteSavingsPlan(plan: SavingsPlanEntity) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("savings_plans", "id = ?", arrayOf(plan.id.toString()))
        notifyTable("savings_plans")
    }

    // --- v10 Zodiac Extended State ---
    private fun mapZodiacExtended(c: Cursor): ZodiacExtendedStateEntity = ZodiacExtendedStateEntity(
        id = c.intVal("id"),
        fullName = c.optStr("fullName"),
        birthDateIso = c.optStr("birthDateIso"),
        birthTimeHHMM = c.optStr("birthTimeHHMM"),
        birthCity = c.optStr("birthCity"),
        language = c.optStr("language", "AM"),
        manualSignId = c.optStr("manualSignId"),
        doneTaskIdsJson = c.optStr("doneTaskIdsJson", "[]"),
        smartNotifEnabled = c.boolVal("smartNotifEnabled"),
        preferredHour24 = c.intVal("preferredHour24"),
        soundKey = c.optStr("soundKey", "DEFAULT"),
        notifHistoryJson = c.optStr("notifHistoryJson", "[]"),
        updatedAt = c.longVal("updatedAt")
    )

    override fun observeZodiacExtendedState(): Flow<ZodiacExtendedStateEntity?> = observeTable("zodiac_extended_state") {
        querySingle("SELECT * FROM zodiac_extended_state WHERE id = 1 LIMIT 1", mapper = ::mapZodiacExtended)
    }

    override suspend fun getZodiacExtendedStateSync(): ZodiacExtendedStateEntity? = withContext(Dispatchers.IO) {
        querySingle("SELECT * FROM zodiac_extended_state WHERE id = 1 LIMIT 1", mapper = ::mapZodiacExtended)
    }

    override suspend fun upsertZodiacExtendedState(state: ZodiacExtendedStateEntity) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("id", 1)
            put("fullName", state.fullName)
            put("birthDateIso", state.birthDateIso)
            put("birthTimeHHMM", state.birthTimeHHMM)
            put("birthCity", state.birthCity)
            put("language", state.language)
            put("manualSignId", state.manualSignId)
            put("doneTaskIdsJson", state.doneTaskIdsJson)
            put("smartNotifEnabled", if (state.smartNotifEnabled) 1 else 0)
            put("preferredHour24", state.preferredHour24.coerceIn(7, 21))
            put("soundKey", state.soundKey)
            put("notifHistoryJson", state.notifHistoryJson)
            put("updatedAt", System.currentTimeMillis())
        }
        dbHelper.writableDatabase.insertWithOnConflict("zodiac_extended_state", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyTable("zodiac_extended_state")
    }

    override fun notifyAllTables() {
        listOf(
            "bank_accounts", "email_accounts", "social_accounts", "gym_days",
            "gym_muscle_groups", "gym_exercises", "gym_sessions", "gym_alarms",
            "gym_settings", "purchase_items", "asbeza_items", "daily_schedule_slots",
            "drawplan_projects", "building_estimates", "property_valuations", "survey_estimations", "savings_months", "savings_records",
            "savings_alarms", "savings_confirmations", "monthly_day_records",
            "monthly_goals", "pdf_forms_meta", "zodiac_profile", "ethiopian_recipes", "cooking_history",
            "youtube_record_projects", "youtube_video_projects", "youtube_text_templates",
            "id_cards", "smart_daily_programs", "smart_daily_history", "savings_plans", "zodiac_extended_state"
        ).forEach { notifyTable(it) }
    }

    override suspend fun runIntegrityCheck(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            var status = "ok"
            dbHelper.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { c ->
                if (c.moveToFirst()) status = c.getString(0) ?: "unknown"
            }
            val ok = status.equals("ok", ignoreCase = true)
            ok to "SQLite integrity_check: $status"
        } catch (e: Exception) {
            false to "Integrity check failed: ${e.message ?: "error"}"
        }
    }
}

class YtDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    private val dao: YtDao = SqliteYtDao(this)

    fun ytDao(): YtDao = dao

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        createCoreTablesV1(db)
        createDrawPlanTableV2(db)
        createV4Tables(db)
        createV5YouTubeTables(db)
        createV6Indexes(db)
        createV8CookingHistoryTable(db)
        createV9PropertyValuationsTable(db)
        createV10Tables(db)
        createV11SlotAlarmColumns(db)
        createV12SurveyEstimationsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createDrawPlanTableV2(db)
        }
        if (oldVersion < 3) {
            var hasRestSeconds = false
            db.rawQuery("PRAGMA table_info(`gym_settings`)", null).use { c ->
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) {
                    if (nameIdx >= 0 && c.getString(nameIdx) == "restSeconds") {
                        hasRestSeconds = true
                        break
                    }
                }
            }
            if (!hasRestSeconds) {
                db.execSQL("ALTER TABLE `gym_settings` ADD COLUMN `restSeconds` INTEGER NOT NULL DEFAULT 40")
            }
        }
        if (oldVersion < 4) {
            createV4Tables(db)
        }
        if (oldVersion < 5) {
            createV5YouTubeTables(db)
        }
        if (oldVersion < 6) {
            createV6Indexes(db)
        }
        if (oldVersion < 7) {
            applyV7GymExecutionColumns(db)
        }
        if (oldVersion < 8) {
            createV8CookingHistoryTable(db)
        }
        if (oldVersion < 9) {
            createV9PropertyValuationsTable(db)
        }
        if (oldVersion < 10) {
            createV10Tables(db)
        }
        if (oldVersion < 11) {
            createV11SlotAlarmColumns(db)
        }
        if (oldVersion < 12) {
            createV12SurveyEstimationsTable(db)
        }
    }

    private fun createV12SurveyEstimationsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `survey_estimations` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `ownerName` TEXT NOT NULL,
                `address` TEXT NOT NULL,
                `houseType` TEXT NOT NULL,
                `documentNumber` TEXT NOT NULL,
                `valuatorName` TEXT NOT NULL,
                `estimateDate` TEXT NOT NULL,
                `mode` TEXT NOT NULL DEFAULT 'AUTO',
                `sectionATotal` REAL NOT NULL,
                `sectionBTotal` REAL NOT NULL,
                `totalSum` REAL NOT NULL,
                `landValuePct` REAL NOT NULL,
                `finalResult` REAL NOT NULL,
                `amharicWords` TEXT NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_survey_est_upd` ON `survey_estimations`(`updatedAt`)")
    }

    private fun createV11SlotAlarmColumns(db: SQLiteDatabase) {
        ensureColumn(db, "daily_schedule_slots", "alarmEnabled", "`alarmEnabled` INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, "smart_daily_programs", "linkedSlotId", "`linkedSlotId` INTEGER NOT NULL DEFAULT 0")
    }

    private fun createV10Tables(db: SQLiteDatabase) {
        ensureColumn(db, "bank_accounts", "accountLabel", "`accountLabel` TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "bank_accounts", "frontImageUri", "`frontImageUri` TEXT")
        ensureColumn(db, "bank_accounts", "backImageUri", "`backImageUri` TEXT")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `id_cards` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fullName` TEXT NOT NULL,
                `idNumber` TEXT NOT NULL,
                `issueDate` TEXT NOT NULL DEFAULT '',
                `expiryDate` TEXT NOT NULL DEFAULT '',
                `frontImageUri` TEXT,
                `backImageUri` TEXT,
                `notes` TEXT NOT NULL DEFAULT '',
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `smart_daily_programs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `dayKey` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `startTimeHHMM` TEXT NOT NULL,
                `endTimeHHMM` TEXT NOT NULL,
                `repeatMode` TEXT NOT NULL DEFAULT 'DAILY',
                `reminderEnabled` INTEGER NOT NULL DEFAULT 1,
                `soundKey` TEXT NOT NULL DEFAULT 'ALARM_TONE',
                `status` TEXT NOT NULL DEFAULT 'UPCOMING',
                `extendedMinutes` INTEGER NOT NULL DEFAULT 0,
                `lastStartDateIso` TEXT NOT NULL DEFAULT '',
                `lastEndDateIso` TEXT NOT NULL DEFAULT '',
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `smart_daily_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `programId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `dateIso` TEXT NOT NULL,
                `startTimeHHMM` TEXT NOT NULL,
                `endTimeHHMM` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `extendedMinutes` INTEGER NOT NULL DEFAULT 0,
                `recordedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `savings_plans` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `durationMonths` INTEGER NOT NULL,
                `startYear` INTEGER NOT NULL,
                `startMonth` INTEGER NOT NULL,
                `savingsDay` INTEGER NOT NULL,
                `monthlyAmount` REAL NOT NULL,
                `notificationTimeHHMM` TEXT NOT NULL,
                `paused` INTEGER NOT NULL DEFAULT 0,
                `paidMonths` INTEGER NOT NULL DEFAULT 0,
                `completedDatesJson` TEXT NOT NULL DEFAULT '[]',
                `historyJson` TEXT NOT NULL DEFAULT '[]',
                `lastTriggeredMonthKey` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `zodiac_extended_state` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `fullName` TEXT NOT NULL DEFAULT '',
                `birthDateIso` TEXT NOT NULL DEFAULT '',
                `birthTimeHHMM` TEXT NOT NULL DEFAULT '',
                `birthCity` TEXT NOT NULL DEFAULT '',
                `language` TEXT NOT NULL DEFAULT 'AM',
                `manualSignId` TEXT NOT NULL DEFAULT '',
                `doneTaskIdsJson` TEXT NOT NULL DEFAULT '[]',
                `smartNotifEnabled` INTEGER NOT NULL DEFAULT 1,
                `preferredHour24` INTEGER NOT NULL DEFAULT 9,
                `soundKey` TEXT NOT NULL DEFAULT 'DEFAULT',
                `notifHistoryJson` TEXT NOT NULL DEFAULT '[]',
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_id_cards_upd` ON `id_cards`(`updatedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_smart_daily_start` ON `smart_daily_programs`(`startTimeHHMM`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_smart_hist_time` ON `smart_daily_history`(`recordedAt`)")
    }

    private fun createV9PropertyValuationsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `property_valuations` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `propertyCode` TEXT NOT NULL,
                `ownerFullName` TEXT NOT NULL,
                `propertyLocation` TEXT NOT NULL,
                `propertyType` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `landValue` REAL NOT NULL,
                `constructionValue` REAL NOT NULL,
                `totalAssessedValue` REAL NOT NULL,
                `assessmentDate` TEXT NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_prop_val_upd` ON `property_valuations`(`updatedAt`)")
    }

    private fun createV8CookingHistoryTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cooking_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `recipeId` TEXT NOT NULL,
                `recipeName` TEXT NOT NULL,
                `servingsUsed` INTEGER NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `completedAt` INTEGER NOT NULL,
                `totalDurationSeconds` INTEGER NOT NULL,
                `stepsCompleted` INTEGER NOT NULL,
                `totalSteps` INTEGER NOT NULL,
                `status` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_cooking_hist_time` ON `cooking_history`(`completedAt`)")
    }

    private fun ensureColumn(db: SQLiteDatabase, table: String, col: String, ddl: String) {
        var found = false
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (idx >= 0 && c.getString(idx) == col) {
                    found = true
                    break
                }
            }
        }
        if (!found) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN $ddl")
        }
    }

    private fun applyV7GymExecutionColumns(db: SQLiteDatabase) {
        ensureColumn(db, "gym_exercises", "setsCount", "`setsCount` INTEGER NOT NULL DEFAULT 3")
        ensureColumn(db, "gym_exercises", "repsTarget", "`repsTarget` TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "gym_exercises", "weightTarget", "`weightTarget` TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "gym_exercises", "instructions", "`instructions` TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "gym_exercises", "restSeconds", "`restSeconds` INTEGER NOT NULL DEFAULT 60")
        ensureColumn(db, "gym_exercises", "isTimed", "`isTimed` INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, "gym_sessions", "setsCompleted", "`setsCompleted` INTEGER NOT NULL DEFAULT 0")
        ensureColumn(db, "gym_sessions", "repsSummary", "`repsSummary` TEXT NOT NULL DEFAULT ''")
        ensureColumn(db, "gym_sessions", "weightSummary", "`weightSummary` TEXT NOT NULL DEFAULT ''")
    }

    private fun createCoreTablesV1(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bank_accounts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `bankName` TEXT NOT NULL,
                `accountNumber` TEXT NOT NULL,
                `encryptedAtmPin` TEXT NOT NULL,
                `encryptedMobilePassword` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `accountLabel` TEXT NOT NULL DEFAULT '',
                `frontImageUri` TEXT,
                `backImageUri` TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `email_accounts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `emailName` TEXT NOT NULL,
                `emailAddress` TEXT NOT NULL,
                `encryptedPassword` TEXT NOT NULL,
                `note` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `social_accounts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `linkedEmailId` INTEGER,
                `platform` TEXT NOT NULL,
                `accountName` TEXT NOT NULL,
                `usernameOrEmail` TEXT NOT NULL,
                `encryptedPassword` TEXT NOT NULL,
                `note` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_days` (
                `dayName` TEXT PRIMARY KEY NOT NULL,
                `dayOrder` INTEGER NOT NULL,
                `isRestDay` INTEGER NOT NULL,
                `rounds` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_muscle_groups` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `dayName` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `sortOrder` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_exercises` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `muscleGroupId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `number` INTEGER NOT NULL,
                `round` INTEGER NOT NULL,
                `countdownTarget` INTEGER NOT NULL,
                `mediaUri` TEXT,
                `mediaType` TEXT,
                `setsCount` INTEGER NOT NULL DEFAULT 3,
                `repsTarget` TEXT NOT NULL DEFAULT '',
                `weightTarget` TEXT NOT NULL DEFAULT '',
                `instructions` TEXT NOT NULL DEFAULT '',
                `restSeconds` INTEGER NOT NULL DEFAULT 60,
                `isTimed` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `dayName` TEXT NOT NULL,
                `completedAt` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `roundsCompleted` INTEGER NOT NULL,
                `exercisesCompleted` INTEGER NOT NULL,
                `setsCompleted` INTEGER NOT NULL DEFAULT 0,
                `repsSummary` TEXT NOT NULL DEFAULT '',
                `weightSummary` TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_alarms` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `dayName` TEXT NOT NULL,
                `hour` INTEGER NOT NULL,
                `minute` INTEGER NOT NULL,
                `label` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `gym_settings` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `readySeconds` INTEGER NOT NULL,
                `defaultExerciseSeconds` INTEGER NOT NULL,
                `restSeconds` INTEGER NOT NULL DEFAULT 40,
                `defaultRounds` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `purchase_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `domain` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `quantity` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `purchased` INTEGER NOT NULL,
                `mediaUri` TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `asbeza_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `quantity` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `daily_schedule_slots` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `dayName` TEXT NOT NULL,
                `slotOrder` INTEGER NOT NULL,
                `timeRange` TEXT NOT NULL,
                `program` TEXT NOT NULL,
                `completed` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createDrawPlanTableV2(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `drawplan_projects` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `locationText` TEXT NOT NULL,
                `unit` TEXT NOT NULL,
                `floorCount` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `documentJson` TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV4Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `building_estimates` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `ownerName` TEXT NOT NULL,
                `houseAddress` TEXT NOT NULL,
                `houseType` TEXT NOT NULL,
                `documentNumber` TEXT NOT NULL,
                `valuatorName` TEXT NOT NULL,
                `estimateDate` TEXT NOT NULL,
                `subtotalA` REAL NOT NULL,
                `subtotalB` REAL NOT NULL,
                `grandTotal` REAL NOT NULL,
                `landValue` REAL NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `savings_months` (
                `monthNumber` INTEGER PRIMARY KEY NOT NULL,
                `ethiopianLabel` TEXT NOT NULL,
                `gregorianLabel` TEXT NOT NULL,
                `monthlySavings` REAL NOT NULL,
                `annualSavings` REAL NOT NULL,
                `income` REAL NOT NULL,
                `expenses` REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `savings_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `amount` REAL NOT NULL,
                `type` TEXT NOT NULL,
                `dateIso` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `savings_alarms` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `dayOfMonth` INTEGER NOT NULL,
                `hour` INTEGER NOT NULL,
                `minute` INTEGER NOT NULL,
                `amount` REAL NOT NULL,
                `enabled` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `savings_confirmations` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `scheduleId` INTEGER NOT NULL,
                `year` INTEGER NOT NULL,
                `month` INTEGER NOT NULL,
                `confirmedDateIso` TEXT NOT NULL,
                `didSave` INTEGER NOT NULL,
                `amount` REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `monthly_day_records` (
                `dateIso` TEXT PRIMARY KEY NOT NULL,
                `tasksJson` TEXT NOT NULL,
                `dailyGoals` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `mood` TEXT NOT NULL,
                `savingsAmount` REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `monthly_goals` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `targetValue` REAL NOT NULL,
                `currentValue` REAL NOT NULL,
                `monthKey` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `pdf_forms_meta` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `tag` TEXT NOT NULL,
                `favorite` INTEGER NOT NULL,
                `uriString` TEXT NOT NULL,
                `pageCount` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `zodiac_profile` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `fullName` TEXT NOT NULL,
                `birthDateIso` TEXT NOT NULL,
                `selectedSignId` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ethiopian_recipes` (
                `id` TEXT PRIMARY KEY NOT NULL,
                `name` TEXT NOT NULL,
                `englishName` TEXT NOT NULL,
                `servings` INTEGER NOT NULL,
                `prepMinutes` INTEGER NOT NULL,
                `cookMinutes` INTEGER NOT NULL,
                `ingredientsJson` TEXT NOT NULL,
                `stepsJson` TEXT NOT NULL,
                `favorite` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `rating` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV5YouTubeTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `youtube_record_projects` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `pdfUri` TEXT NOT NULL,
                `pdfName` TEXT NOT NULL,
                `pageCount` INTEGER NOT NULL,
                `extractedText` TEXT NOT NULL,
                `originalScriptJson` TEXT NOT NULL,
                `recapScriptJson` TEXT NOT NULL,
                `activeScriptMode` TEXT NOT NULL,
                `audioRawPath` TEXT NOT NULL,
                `audioEnhancedPath` TEXT NOT NULL,
                `durationMs` INTEGER NOT NULL,
                `lastSegmentIndex` INTEGER NOT NULL,
                `autoPauseEnabled` INTEGER NOT NULL,
                `scrollSpeed` REAL NOT NULL,
                `fontSizeSp` INTEGER NOT NULL,
                `textAlignment` TEXT NOT NULL,
                `darkTheme` INTEGER NOT NULL,
                `enhancementSettingsJson` TEXT NOT NULL,
                `editHistoryJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `youtube_video_projects` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `durationMs` INTEGER NOT NULL,
                `fps` INTEGER NOT NULL,
                `width` INTEGER NOT NULL,
                `height` INTEGER NOT NULL,
                `autoRipple` INTEGER NOT NULL,
                `timelineJson` TEXT NOT NULL,
                `editHistoryJson` TEXT NOT NULL,
                `lastExportPath` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `youtube_text_templates` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `presetSlot` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `videoUri` TEXT NOT NULL,
                `englishFontPath` TEXT NOT NULL,
                `amharicFontPath` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `fontSizeSp` INTEGER NOT NULL,
                `fontColorHex` TEXT NOT NULL,
                `backgroundColorHex` TEXT NOT NULL,
                `position` TEXT NOT NULL,
                `alignment` TEXT NOT NULL,
                `shadowEnabled` INTEGER NOT NULL,
                `outlineEnabled` INTEGER NOT NULL,
                `animation` TEXT NOT NULL,
                `transition` TEXT NOT NULL,
                `durationMs` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV6Indexes(db: SQLiteDatabase) {
        val stmts = listOf(
            "CREATE INDEX IF NOT EXISTS `idx_purchase_domain` ON `purchase_items`(`domain`)",
            "CREATE INDEX IF NOT EXISTS `idx_schedule_day` ON `daily_schedule_slots`(`dayName`, `slotOrder`)",
            "CREATE INDEX IF NOT EXISTS `idx_savings_date` ON `savings_records`(`dateIso`)",
            "CREATE INDEX IF NOT EXISTS `idx_drawplan_upd` ON `drawplan_projects`(`updatedAt`)",
            "CREATE INDEX IF NOT EXISTS `idx_estimates_upd` ON `building_estimates`(`updatedAt`)",
            "CREATE INDEX IF NOT EXISTS `idx_pdf_upd` ON `pdf_forms_meta`(`updatedAt`)",
            "CREATE INDEX IF NOT EXISTS `idx_yt_rec_upd` ON `youtube_record_projects`(`updatedAt`)",
            "CREATE INDEX IF NOT EXISTS `idx_yt_vid_upd` ON `youtube_video_projects`(`updatedAt`)"
        )
        stmts.forEach { db.execSQL(it) }
    }

    companion object {
        const val DATABASE_NAME = "yt_management_room.db"
        private const val DATABASE_VERSION = 12

        @Volatile
        private var INSTANCE: YtDatabase? = null

        fun getInstance(context: Context): YtDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: YtDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
