package com.yt.App.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.yt.App.MainActivity
import com.yt.App.data.SmartDailyHistoryEntity
import com.yt.App.data.SmartDailyProgramEntity
import com.yt.App.data.YtDatabase
import com.yt.App.security.KeystoreCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DailyScheduleAlarmScheduler {
    const val CHANNEL_ID = "yt_daily_schedule_alarms"

    const val ACTION_START_TRIGGER = "com.yt.App.DAILY_START_TRIGGER"
    const val ACTION_END_TRIGGER = "com.yt.App.DAILY_END_TRIGGER"
    const val ACTION_USER_START = "com.yt.App.DAILY_USER_START"
    const val ACTION_USER_SNOOZE = "com.yt.App.DAILY_USER_SNOOZE"
    const val ACTION_USER_DISMISS = "com.yt.App.DAILY_USER_DISMISS"
    const val ACTION_USER_YES = "com.yt.App.DAILY_USER_YES"
    const val ACTION_USER_NO = "com.yt.App.DAILY_USER_NO"
    const val ACTION_USER_CONTINUE = "com.yt.App.DAILY_USER_CONTINUE"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "YT የቀን ውሎ Start & End Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Personalized start-time reminders and end-time program check-ins"
                enableVibration(true)
            }
            manager.createNotificationChannel(ch)
        }
    }

    fun parseScheduleTimeRange(raw: String): Pair<String, String>? {
        val normalized = raw.trim()
            .replace(Regex("\\s+to\\s+", RegexOption.IGNORE_CASE), "-")
            .replace('–', '-')
            .replace('—', '-')
            .replace('−', '-')
        val parts = normalized.split('-').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2) return null

        val regex = Regex("^(\\d{1,2})(?::(\\d{1,2}))?\\s*(AM|PM)?$", RegexOption.IGNORE_CASE)
        val m1 = regex.matchEntire(parts[0]) ?: return null
        val m2 = regex.matchEntire(parts[1]) ?: return null

        val h1 = m1.groupValues[1].toIntOrNull() ?: return null
        val min1 = m1.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        val ap1 = m1.groupValues[3].uppercase().takeIf { it == "AM" || it == "PM" }

        val h2 = m2.groupValues[1].toIntOrNull() ?: return null
        val min2 = m2.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        val ap2 = m2.groupValues[3].uppercase().takeIf { it == "AM" || it == "PM" }

        if (h1 !in 0..23 || h2 !in 0..23 || min1 !in 0..59 || min2 !in 0..59) return null
        if (ap1 != null && h1 !in 1..12) return null
        if (ap2 != null && h2 !in 1..12) return null

        fun to24(h: Int, m: Int, ap: String?): Int {
            if (ap == null) return h * 60 + m
            var hh = h % 12
            if (ap == "PM") hh += 12
            return hh * 60 + m
        }

        val startMin: Int
        val endMin: Int
        when {
            ap1 != null && ap2 != null -> {
                startMin = to24(h1, min1, ap1)
                endMin = to24(h2, min2, ap2)
            }
            ap1 == null && ap2 != null -> {
                endMin = to24(h2, min2, ap2)
                startMin = if (h1 >= 13 || h1 == 0) {
                    h1 * 60 + min1
                } else {
                    val same = to24(h1, min1, ap2)
                    val opp = to24(h1, min1, if (ap2 == "AM") "PM" else "AM")
                    if (same < endMin) same else opp
                }
            }
            ap1 != null && ap2 == null -> {
                startMin = to24(h1, min1, ap1)
                endMin = if (h2 >= 13 || h2 == 0) {
                    h2 * 60 + min2
                } else {
                    val same = to24(h2, min2, ap1)
                    val opp = to24(h2, min2, if (ap1 == "AM") "PM" else "AM")
                    if (same > startMin) same else opp
                }
            }
            else -> {
                val sRaw = h1 * 60 + min1
                val eRaw = h2 * 60 + min2
                if (h1 >= 13 || h1 == 0 || h2 >= 13 || h2 == 0) {
                    startMin = sRaw
                    endMin = eRaw
                } else if (sRaw >= eRaw) {
                    startMin = sRaw
                    endMin = if (h2 < 12) (h2 + 12) * 60 + min2 else eRaw
                } else {
                    startMin = sRaw
                    endMin = eRaw
                }
            }
        }

        fun fmt(totalMin: Int): String {
            val norm = ((totalMin % 1440) + 1440) % 1440
            return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
        }
        return fmt(startMin) to fmt(endMin)
    }

    private fun resolveCalendarDayOfWeek(dayKey: String): Int? {
        return when (dayKey.trim().uppercase(Locale.US)) {
            "MON", "MONDAY" -> Calendar.MONDAY
            "TUE", "TUESDAY" -> Calendar.TUESDAY
            "WED", "WEDNESDAY" -> Calendar.WEDNESDAY
            "THU", "THURSDAY" -> Calendar.THURSDAY
            "FRI", "FRIDAY" -> Calendar.FRIDAY
            "SAT", "SATURDAY" -> Calendar.SATURDAY
            "SUN", "SUNDAY" -> Calendar.SUNDAY
            else -> null
        }
    }

    fun scheduleProgram(context: Context, program: SmartDailyProgramEntity, fromTrigger: Boolean = false) {
        if (!program.reminderEnabled) {
            cancelProgram(context, program.id)
            return
        }
        scheduleBoundary(context, program, isEnd = false, fromTrigger = fromTrigger)
        scheduleBoundary(context, program, isEnd = true, fromTrigger = fromTrigger)
    }

    private fun scheduleBoundary(
        context: Context,
        program: SmartDailyProgramEntity,
        isEnd: Boolean,
        fromTrigger: Boolean = false
    ) {
        val hhmm = if (isEnd) program.endTimeHHMM else program.startTimeHHMM
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: return

        val targetDow = if (program.repeatMode.equals("WEEKLY", ignoreCase = true)) {
            resolveCalendarDayOfWeek(program.dayKey)
        } else {
            null
        }
        val minFutureMs = if (fromTrigger) 65_000L else 1_000L

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (isEnd && program.extendedMinutes > 0) {
                add(Calendar.MINUTE, program.extendedMinutes)
            }
            if (timeInMillis <= System.currentTimeMillis() + minFutureMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            if (program.repeatMode.equals("WEEKDAYS", ignoreCase = true)) {
                while (get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            } else if (targetDow != null) {
                var guard = 0
                while (get(Calendar.DAY_OF_WEEK) != targetDow && guard < 8) {
                    add(Calendar.DAY_OF_YEAR, 1)
                    guard++
                }
            }
        }

        val rc = requestCodeFor(program.id, isEnd)
        val intent = Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
            action = if (isEnd) ACTION_END_TRIGGER else ACTION_START_TRIGGER
            putExtra("program_id", program.id)
            putExtra("title", program.title)
            putExtra("hhmm", hhmm)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            rc,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        GlobalAlertManager.scheduleExactOrFallback(context, cal.timeInMillis, pi)
    }

    fun scheduleAll(context: Context, list: List<SmartDailyProgramEntity>) {
        list.forEach { scheduleProgram(context, it, fromTrigger = false) }
    }

    fun cancelProgram(context: Context, programId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(false, true).forEach { isEnd ->
            val pi = PendingIntent.getBroadcast(
                context,
                requestCodeFor(programId, isEnd),
                Intent(context, DailyScheduleAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    private fun requestCodeFor(programId: Long, isEnd: Boolean): Int {
        val base = ((programId % 10000L) * 2L).toInt()
        return 51000 + base + if (isEnd) 1 else 0
    }
}

class DailyScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: DailyScheduleAlarmScheduler.ACTION_START_TRIGGER
        val programId = intent.getLongExtra("program_id", 0L)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = YtDatabase.getInstance(context).ytDao()
                val program = dao.getAllSmartDailyProgramsSync().firstOrNull { it.id == programId }
                val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val crypto = KeystoreCryptoManager(context)
                val userName = crypto.getUserSettings().dailyUserName.ifBlank { "ወዳጄ" }

                when (action) {
                    DailyScheduleAlarmScheduler.ACTION_USER_START -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((51000 + programId).toInt())
                        if (program != null) {
                            dao.upsertSmartDailyProgram(program.copy(status = "ACTIVE_NOW", lastStartDateIso = todayIso))
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_USER_SNOOZE -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((51000 + programId).toInt())
                        if (program != null) {
                            val snoozeMin = intent.getIntExtra(
                                "snooze_minutes",
                                crypto.getUserSettings().alarmSnoozeMinutes
                            ).coerceIn(1, 60)
                            val snoozePi = PendingIntent.getBroadcast(
                                context,
                                (55000 + programId).toInt(),
                                Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                    this.action = DailyScheduleAlarmScheduler.ACTION_START_TRIGGER
                                    putExtra("program_id", program.id)
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            GlobalAlertManager.scheduleExactOrFallback(context, System.currentTimeMillis() + snoozeMin * 60_000L, snoozePi)
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_USER_DISMISS -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((51000 + programId).toInt())
                        manager.cancel((52000 + programId).toInt())
                    }
                    DailyScheduleAlarmScheduler.ACTION_USER_YES -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((52000 + programId).toInt())
                        if (program != null) {
                            dao.upsertSmartDailyProgram(program.copy(status = "COMPLETED", lastEndDateIso = todayIso, extendedMinutes = 0))
                            if (program.linkedSlotId > 0L) {
                                dao.getScheduleSlotById(program.linkedSlotId)?.let { slot ->
                                    dao.updateScheduleSlot(slot.copy(completed = true))
                                }
                            }
                            dao.insertSmartDailyHistory(
                                SmartDailyHistoryEntity(
                                    programId = program.id,
                                    title = program.title,
                                    dateIso = todayIso,
                                    startTimeHHMM = program.startTimeHHMM,
                                    endTimeHHMM = program.endTimeHHMM,
                                    status = "COMPLETED",
                                    extendedMinutes = program.extendedMinutes
                                )
                            )
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_USER_NO -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((52000 + programId).toInt())
                        if (program != null) {
                            dao.upsertSmartDailyProgram(program.copy(status = "NOT_COMPLETED", lastEndDateIso = todayIso))
                            dao.insertSmartDailyHistory(
                                SmartDailyHistoryEntity(
                                    programId = program.id,
                                    title = program.title,
                                    dateIso = todayIso,
                                    startTimeHHMM = program.startTimeHHMM,
                                    endTimeHHMM = program.endTimeHHMM,
                                    status = "NOT_COMPLETED",
                                    extendedMinutes = program.extendedMinutes
                                )
                            )
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_USER_CONTINUE -> {
                        GlobalAlertManager.stopActiveAlertSound()
                        manager.cancel((52000 + programId).toInt())
                        if (program != null) {
                            val updated = program.copy(status = "ACTIVE_NOW", extendedMinutes = program.extendedMinutes + 15)
                            dao.upsertSmartDailyProgram(updated)
                            val extPi = PendingIntent.getBroadcast(
                                context,
                                (56000 + program.id).toInt(),
                                Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                    this.action = DailyScheduleAlarmScheduler.ACTION_END_TRIGGER
                                    putExtra("program_id", program.id)
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            GlobalAlertManager.scheduleExactOrFallback(context, System.currentTimeMillis() + 15 * 60_000L, extPi)
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_START_TRIGGER -> {
                        if (program == null) return@launch
                        DailyScheduleAlarmScheduler.ensureChannel(context)
                        val env = GlobalAlertManager.inspectEnvironment(context)
                        if (GlobalAlertManager.loadSettings(context).soundEnabled && !env.isDndSilenced) {
                            GlobalAlertManager.playAlertSound(context, isCriticalAlarm = true, autoStopMs = 5000L)
                        }
                        if (GlobalAlertManager.loadSettings(context).vibrationEnabled && env.hasVibrator) {
                            GlobalAlertManager.triggerVibration(context)
                        }

                        val body = "ሰላም $userName! አሁን ${program.startTimeHHMM} ሰዓት ሆኗል። ${program.title}"
                        val openPi = PendingIntent.getActivity(
                            context,
                            (53000 + programId).toInt(),
                            Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra("open_route", "DAILY_SCHEDULE")
                                putExtra("daily_alarm_program_id", programId)
                                putExtra("daily_alarm_kind", "START")
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val startPi = PendingIntent.getBroadcast(
                            context, (53100 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_START
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val snoozePi = PendingIntent.getBroadcast(
                            context, (53200 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_SNOOZE
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val dismissPi = PendingIntent.getBroadcast(
                            context, (53300 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_DISMISS
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val notif = NotificationCompat.Builder(context, DailyScheduleAlarmScheduler.CHANNEL_ID)
                            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                            .setContentTitle("የቀን ውሎ · ${program.title}")
                            .setContentText(body)
                            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n${program.description}"))
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setCategory(NotificationCompat.CATEGORY_ALARM)
                            .setFullScreenIntent(openPi, true)
                            .setContentIntent(openPi)
                            .addAction(0, "እሺ / START", startPi)
                            .addAction(0, "በኋላ 5m", snoozePi)
                            .addAction(0, "ዝም አድርግ", dismissPi)
                            .setAutoCancel(true)
                            .build()
                        manager.notify((51000 + programId).toInt(), notif)
                        if (!program.repeatMode.equals("ONCE", ignoreCase = true)) {
                            DailyScheduleAlarmScheduler.scheduleProgram(context, program, fromTrigger = true)
                        }
                    }
                    DailyScheduleAlarmScheduler.ACTION_END_TRIGGER -> {
                        if (program == null) return@launch
                        DailyScheduleAlarmScheduler.ensureChannel(context)
                        val env = GlobalAlertManager.inspectEnvironment(context)
                        if (GlobalAlertManager.loadSettings(context).soundEnabled && !env.isDndSilenced) {
                            GlobalAlertManager.playAlertSound(context, isCriticalAlarm = false, autoStopMs = 3500L)
                        }
                        if (GlobalAlertManager.loadSettings(context).vibrationEnabled && env.hasVibrator) {
                            GlobalAlertManager.triggerVibration(context)
                        }

                        val body = "የ${program.title} ፕሮግራም ጊዜ ተጠናቋል። ተግባሩን ጨርሰሃል?"
                        val openPi = PendingIntent.getActivity(
                            context,
                            (54000 + programId).toInt(),
                            Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra("open_route", "DAILY_SCHEDULE")
                                putExtra("daily_alarm_program_id", programId)
                                putExtra("daily_alarm_kind", "END")
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val yesPi = PendingIntent.getBroadcast(
                            context, (54100 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_YES
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val noPi = PendingIntent.getBroadcast(
                            context, (54200 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_NO
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val contPi = PendingIntent.getBroadcast(
                            context, (54300 + programId).toInt(),
                            Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                                this.action = DailyScheduleAlarmScheduler.ACTION_USER_CONTINUE
                                putExtra("program_id", programId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val notif = NotificationCompat.Builder(context, DailyScheduleAlarmScheduler.CHANNEL_ID)
                            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                            .setContentTitle("የፕሮግራም መጠናቀቂያ ምርመራ")
                            .setContentText(body)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setCategory(NotificationCompat.CATEGORY_ALARM)
                            .setFullScreenIntent(openPi, true)
                            .setContentIntent(openPi)
                            .addAction(0, "YES / ጨርሻለሁ", yesPi)
                            .addAction(0, "NO / አልጨረስኩም", noPi)
                            .addAction(0, "+15m ቀጥል", contPi)
                            .setAutoCancel(true)
                            .build()
                        manager.notify((52000 + programId).toInt(), notif)
                        if (!program.repeatMode.equals("ONCE", ignoreCase = true)) {
                            DailyScheduleAlarmScheduler.scheduleProgram(context, program, fromTrigger = true)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class DailyScheduleBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val act = intent.action
        if (act == Intent.ACTION_BOOT_COMPLETED ||
            act == Intent.ACTION_TIME_CHANGED ||
            act == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val programs = YtDatabase.getInstance(context).ytDao().getAllSmartDailyProgramsSync()
                    DailyScheduleAlarmScheduler.scheduleAll(context, programs)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
