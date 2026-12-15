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
import com.yt.App.data.SavingsAlarmEntity
import com.yt.App.data.SavingsConfirmationEntity
import com.yt.App.data.SavingsPlanEntity
import com.yt.App.data.SavingsRecordEntity
import com.yt.App.data.YtDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object SavingsAlarmScheduler {
    const val CHANNEL_ID = "yt_savings_alarms"
    const val ACTION_TRIGGER = "com.yt.App.SAVINGS_TRIGGER"
    const val ACTION_YES = "com.yt.App.SAVINGS_ACTION_YES"
    const val ACTION_LATER = "com.yt.App.SAVINGS_ACTION_LATER"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "YT ቁጠባ Monthly Savings Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Personal monthly savings reminder prompts (tracking only)"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(context: Context, alarm: SavingsAlarmEntity) {
        if (!alarm.enabled) return
        val intent = Intent(context, SavingsAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("savings_alarm_id", alarm.id)
            putExtra("savings_plan_id", 0L)
            putExtra("title", alarm.title)
            putExtra("amount", alarm.amount)
        }
        val requestCode = (20000 + alarm.id).toInt()
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, alarm.dayOfMonth.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000L) {
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, alarm.dayOfMonth.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
        GlobalAlertManager.scheduleExactOrFallback(context, cal.timeInMillis, pi)
    }

    fun schedulePlan(context: Context, plan: SavingsPlanEntity) {
        if (plan.paused || plan.paidMonths >= plan.durationMonths) {
            cancelPlan(context, plan.id)
            return
        }
        val parts = plan.notificationTimeHHMM.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, plan.savingsDay.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000L) {
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, plan.savingsDay.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }

        val rc = (25000 + plan.id).toInt()
        val intent = Intent(context, SavingsAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("savings_alarm_id", 0L)
            putExtra("savings_plan_id", plan.id)
            putExtra("title", plan.title)
            putExtra("amount", plan.monthlyAmount)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            rc,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        GlobalAlertManager.scheduleExactOrFallback(context, cal.timeInMillis, pi)
    }

    fun cancel(context: Context, alarmId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            (20000 + alarmId).toInt(),
            Intent(context, SavingsAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun cancelPlan(context: Context, planId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            (25000 + planId).toInt(),
            Intent(context, SavingsAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }
}

class SavingsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SavingsAlarmScheduler.ensureChannel(context)
        val act = intent.action ?: SavingsAlarmScheduler.ACTION_TRIGGER
        val alarmId = intent.getLongExtra("savings_alarm_id", 0L)
        val planId = intent.getLongExtra("savings_plan_id", 0L)
        val title = intent.getStringExtra("title") ?: "ወርሃዊ ቁጠባ"
        val amount = intent.getDoubleExtra("amount", 0.0)
        val notifId = if (planId > 0L) (25000 + planId).toInt() else (20000 + alarmId.coerceAtLeast(1L)).toInt()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = YtDatabase.getInstance(context).ytDao()
                val now = Calendar.getInstance()
                val yr = now.get(Calendar.YEAR)
                val mo = now.get(Calendar.MONTH) + 1
                val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val monthKey = "%04d-%02d".format(yr, mo)

                when (act) {
                    SavingsAlarmScheduler.ACTION_YES -> {
                        manager.cancel(notifId)
                        if (planId > 0L) {
                            val plan = dao.getAllSavingsPlansSync().firstOrNull { it.id == planId }
                            if (plan != null && plan.lastTriggeredMonthKey != monthKey) {
                                val nextPaid = (plan.paidMonths + 1).coerceAtMost(plan.durationMonths)
                                val dates = runCatching { JSONArray(plan.completedDatesJson) }.getOrElse { JSONArray() }.apply { put(todayIso) }
                                val hist = runCatching { JSONArray(plan.historyJson) }.getOrElse { JSONArray() }.apply {
                                    put(JSONObject().apply {
                                        put("dateIso", todayIso)
                                        put("action", "SAVED")
                                        put("amount", plan.monthlyAmount)
                                    })
                                }
                                dao.upsertSavingsPlan(
                                    plan.copy(
                                        paidMonths = nextPaid,
                                        completedDatesJson = dates.toString(),
                                        historyJson = hist.toString(),
                                        lastTriggeredMonthKey = monthKey
                                    )
                                )
                                dao.insertSavingsRecord(
                                    SavingsRecordEntity(
                                        amount = plan.monthlyAmount,
                                        type = "deposit",
                                        dateIso = todayIso,
                                        description = "ቁጠባ Auto Plan Confirmed: ${plan.title}",
                                        notes = "Personal tracking entry only (no real bank transfer)",
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        } else if (alarmId > 0L) {
                            dao.insertSavingsConfirmation(
                                SavingsConfirmationEntity(
                                    scheduleId = alarmId,
                                    year = yr,
                                    month = mo,
                                    confirmedDateIso = todayIso,
                                    didSave = true,
                                    amount = amount
                                )
                            )
                            dao.insertSavingsRecord(
                                SavingsRecordEntity(
                                    amount = amount,
                                    type = "deposit",
                                    dateIso = todayIso,
                                    description = "ቁጠባ Confirmed: $title",
                                    notes = "Confirmed from notification action (tracking only)",
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                    SavingsAlarmScheduler.ACTION_LATER -> {
                        manager.cancel(notifId)
                        val laterPi = PendingIntent.getBroadcast(
                            context,
                            notifId + 2000,
                            Intent(context, SavingsAlarmReceiver::class.java).apply {
                                action = SavingsAlarmScheduler.ACTION_TRIGGER
                                putExtra("savings_alarm_id", alarmId)
                                putExtra("savings_plan_id", planId)
                                putExtra("title", title)
                                putExtra("amount", amount)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        GlobalAlertManager.scheduleExactOrFallback(context, System.currentTimeMillis() + 60 * 60_000L, laterPi)
                    }
                    else -> {
                        val openAppIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra("open_route", "SAVINGS")
                            putExtra("prompt_savings_alarm_id", alarmId)
                            putExtra("prompt_savings_plan_id", planId)
                        }
                        val contentPi = PendingIntent.getActivity(
                            context,
                            (30000 + alarmId + planId).toInt(),
                            openAppIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val yesPi = PendingIntent.getBroadcast(
                            context,
                            notifId + 100,
                            Intent(context, SavingsAlarmReceiver::class.java).apply {
                                action = SavingsAlarmScheduler.ACTION_YES
                                putExtra("savings_alarm_id", alarmId)
                                putExtra("savings_plan_id", planId)
                                putExtra("title", title)
                                putExtra("amount", amount)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val laterPi = PendingIntent.getBroadcast(
                            context,
                            notifId + 200,
                            Intent(context, SavingsAlarmReceiver::class.java).apply {
                                action = SavingsAlarmScheduler.ACTION_LATER
                                putExtra("savings_alarm_id", alarmId)
                                putExtra("savings_plan_id", planId)
                                putExtra("title", title)
                                putExtra("amount", amount)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val body = "$title · ${amount.toLong()} ብር — የግል ቁጠባ መዝገብ ብቻ (ባንክ አይልክም)"
                        val notification = NotificationCompat.Builder(context, SavingsAlarmScheduler.CHANNEL_ID)
                            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                            .setContentTitle("የወርሃዊ ቁጠባ ጊዜዎ ደርሷል!")
                            .setContentText(body)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setContentIntent(contentPi)
                            .addAction(0, "YES / አረጋግጥ", yesPi)
                            .addAction(0, "በኋላ / LATER", laterPi)
                            .setAutoCancel(true)
                            .build()

                        manager.notify(notifId, notification)

                        if (planId > 0L) {
                            dao.getAllSavingsPlansSync().firstOrNull { it.id == planId }?.let {
                                SavingsAlarmScheduler.schedulePlan(context, it)
                            }
                        } else if (alarmId > 0L) {
                            dao.getEnabledSavingsAlarms().firstOrNull { it.id == alarmId }?.let {
                                SavingsAlarmScheduler.schedule(context, it)
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class SavingsBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val act = intent.action
        if (act == Intent.ACTION_BOOT_COMPLETED ||
            act == Intent.ACTION_TIME_CHANGED ||
            act == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = YtDatabase.getInstance(context).ytDao()
                    dao.getEnabledSavingsAlarms().forEach { SavingsAlarmScheduler.schedule(context, it) }
                    dao.getAllSavingsPlansSync().forEach { SavingsAlarmScheduler.schedulePlan(context, it) }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
