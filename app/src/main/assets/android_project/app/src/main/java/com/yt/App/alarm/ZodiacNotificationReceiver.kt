package com.yt.App.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yt.App.MainActivity
import com.yt.App.data.YtDatabase
import com.yt.App.data.ZodiacExtendedStateEntity
import com.yt.App.security.KeystoreCryptoManager
import com.yt.App.zodiac.ZodiacKnowledgeAndEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

object ZodiacAlarmScheduler {
    const val CHANNEL_ID = "yt_zodiac_alarms"
    private const val REQUEST_CODE_DAILY = 77001
    private const val REQUEST_CODE_SNOOZE = 77002
    const val NOTIF_ID = 77010

    const val ACTION_TRIGGER = "com.yt.App.ZODIAC_TRIGGER"
    const val ACTION_DONE = "com.yt.App.ZODIAC_DONE"
    const val ACTION_REMIND_LATER = "com.yt.App.ZODIAC_REMIND_LATER"
    const val ACTION_DISMISS = "com.yt.App.ZODIAC_DISMISS"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "YT / ኮከብ / Daytime Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Daily Zodiac insights restricted strictly between 07:00 and 21:00 Ethiopian Time"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleDaily(context: Context, rawHour24: Int) {
        val clamped = ZodiacKnowledgeAndEngine.clampHourToEthiopianWindow(rawHour24, 0)
        val safeHour = clamped.hour24.coerceIn(7, 21)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ZodiacNotificationReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("hour24", safeHour)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val etTz = TimeZone.getTimeZone("Africa/Addis_Ababa")
        val cal = Calendar.getInstance(etTz).apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        GlobalAlertManager.scheduleExactOrFallback(context, cal.timeInMillis, pi)
    }

    fun scheduleSnoozeWithinEthiopianWindow(context: Context, delayMinutes: Int = 45) {
        val etTz = TimeZone.getTimeZone("Africa/Addis_Ababa")
        val nowCal = Calendar.getInstance(etTz)
        val candidate = (nowCal.clone() as Calendar).apply {
            add(Calendar.MINUTE, delayMinutes.coerceIn(5, 180))
        }
        val h = candidate.get(Calendar.HOUR_OF_DAY)
        val m = candidate.get(Calendar.MINUTE)
        val clamped = ZodiacKnowledgeAndEngine.clampHourToEthiopianWindow(h, m)
        val targetCal = (candidate.clone() as Calendar).apply {
            if (clamped.postponedToTomorrow) {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 7)
                set(Calendar.MINUTE, 0)
            } else {
                set(Calendar.HOUR_OF_DAY, clamped.hour24.coerceIn(7, 21))
                set(Calendar.MINUTE, clamped.minute.coerceIn(0, 59))
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val intent = Intent(context, ZodiacNotificationReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("hour24", targetCal.get(Calendar.HOUR_OF_DAY))
            putExtra("is_snoozed", true)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        GlobalAlertManager.scheduleExactOrFallback(context, targetCal.timeInMillis, pi)
    }

    fun triggerImmediateSample(context: Context, hour24: Int = 9) {
        val intent = Intent(context, ZodiacNotificationReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("hour24", hour24.coerceIn(7, 21))
            putExtra("manual_sample", true)
        }
        context.sendBroadcast(intent)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(REQUEST_CODE_DAILY, REQUEST_CODE_SNOOZE).forEach { rc ->
            val pi = PendingIntent.getBroadcast(
                context,
                rc,
                Intent(context, ZodiacNotificationReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }
}

class ZodiacNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val incomingAction = intent.action ?: ZodiacAlarmScheduler.ACTION_TRIGGER
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = YtDatabase.getInstance(context)
                val dao = db.ytDao()
                val state = dao.getZodiacExtendedStateSync() ?: ZodiacExtendedStateEntity()
                val crypto = KeystoreCryptoManager(context)
                val userName = state.fullName.ifBlank { crypto.getUserSettings().dailyUserName }

                when (incomingAction) {
                    ZodiacAlarmScheduler.ACTION_DONE -> {
                        manager.cancel(ZodiacAlarmScheduler.NOTIF_ID)
                        appendHistory(dao, state, "DONE")
                    }
                    ZodiacAlarmScheduler.ACTION_REMIND_LATER -> {
                        manager.cancel(ZodiacAlarmScheduler.NOTIF_ID)
                        ZodiacAlarmScheduler.scheduleSnoozeWithinEthiopianWindow(context, 45)
                        appendHistory(dao, state, "REMIND_LATER_ET")
                    }
                    ZodiacAlarmScheduler.ACTION_DISMISS -> {
                        manager.cancel(ZodiacAlarmScheduler.NOTIF_ID)
                        appendHistory(dao, state, "DISMISSED")
                    }
                    else -> {
                        val isManualSample = intent.getBooleanExtra("manual_sample", false)
                        val etNow = Calendar.getInstance(TimeZone.getTimeZone("Africa/Addis_Ababa"))
                        val curHour = etNow.get(Calendar.HOUR_OF_DAY)
                        val curMin = etNow.get(Calendar.MINUTE)
                        if (!isManualSample && !ZodiacKnowledgeAndEngine.isWithinEthiopianDaytimeWindow(curHour, curMin)) {
                            ZodiacAlarmScheduler.scheduleDaily(context, state.preferredHour24.coerceIn(7, 21))
                            return@launch
                        }

                        val signId = ZodiacKnowledgeAndEngine.resolveActiveSignId(
                            manualSignId = state.manualSignId,
                            birthDateIso = state.birthDateIso
                        )
                        val dossier = ZodiacKnowledgeAndEngine.getDossier(signId)
                        val isAm = state.language != "EN"
                        val summary = ZodiacKnowledgeAndEngine.buildExpandedNotificationSummary(
                            signId = signId,
                            userName = userName,
                            isAm = isAm
                        )
                        val collapsedTitle = if (isAm) {
                            "${dossier.symbol} YT / ኮከብ / · ${dossier.nameAm}"
                        } else {
                            "${dossier.symbol} YT / Zodiac / · ${dossier.nameEn}"
                        }
                        val collapsedBody = if (isAm) {
                            "የዛሬው የዕለት መመሪያ፣ ቁጥር እና የዕድል ሰዓት ዝግጁ ነው (ይዘርጉ)"
                        } else {
                            "Today's Zodiac summary, lucky number & daytime hour ready (Expand)"
                        }

                        ZodiacAlarmScheduler.ensureChannel(context)
                        val env = GlobalAlertManager.inspectEnvironment(context)
                        if (env.notificationsGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            val openPi = PendingIntent.getActivity(
                                context,
                                77100,
                                Intent(context, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    putExtra("open_route", "ASTROLOGY")
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val donePi = PendingIntent.getBroadcast(
                                context,
                                77101,
                                Intent(context, ZodiacNotificationReceiver::class.java).apply { setAction(ZodiacAlarmScheduler.ACTION_DONE) },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val laterPi = PendingIntent.getBroadcast(
                                context,
                                77102,
                                Intent(context, ZodiacNotificationReceiver::class.java).apply { setAction(ZodiacAlarmScheduler.ACTION_REMIND_LATER) },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val dismissPi = PendingIntent.getBroadcast(
                                context,
                                77103,
                                Intent(context, ZodiacNotificationReceiver::class.java).apply { setAction(ZodiacAlarmScheduler.ACTION_DISMISS) },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )

                            val notif = NotificationCompat.Builder(context, ZodiacAlarmScheduler.CHANNEL_ID)
                                .setSmallIcon(android.R.drawable.btn_star_big_on)
                                .setContentTitle(collapsedTitle)
                                .setContentText(collapsedBody)
                                .setStyle(NotificationCompat.BigTextStyle().bigText(summary).setBigContentTitle(collapsedTitle))
                                .setPriority(NotificationCompat.PRIORITY_HIGH)
                                .setContentIntent(openPi)
                                .addAction(0, if (isAm) "ተከናውኗል" else "DONE", donePi)
                                .addAction(0, if (isAm) "በኋላ" else "LATER", laterPi)
                                .addAction(0, if (isAm) "ዝጋ" else "DISMISS", dismissPi)
                                .setAutoCancel(true)
                                .build()

                            manager.notify(ZodiacAlarmScheduler.NOTIF_ID, notif)
                            if (GlobalAlertManager.loadSettings(context).soundEnabled && !env.isDndSilenced) {
                                GlobalAlertManager.playAlertSound(context, isCriticalAlarm = false, autoStopMs = 2500L)
                            }
                        }

                        appendHistory(dao, state, "DELIVERED")
                        if (!isManualSample && state.smartNotifEnabled) {
                            ZodiacAlarmScheduler.scheduleDaily(context, state.preferredHour24.coerceIn(7, 21))
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun appendHistory(dao: com.yt.App.data.YtDao, state: ZodiacExtendedStateEntity, status: String) {
        val arr = runCatching { JSONArray(state.notifHistoryJson) }.getOrElse { JSONArray() }
        val entry = JSONObject().apply {
            put("id", "zh_${System.currentTimeMillis()}")
            put("timestamp", System.currentTimeMillis())
            put("dateIso", ZodiacKnowledgeAndEngine.todayIsoAddis())
            put("status", status)
        }
        val next = JSONArray()
        next.put(entry)
        for (i in 0 until minOf(arr.length(), 49)) {
            next.put(arr.get(i))
        }
        dao.upsertZodiacExtendedState(state.copy(notifHistoryJson = next.toString()))
    }
}

class ZodiacBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val act = intent.action
        if (act == Intent.ACTION_BOOT_COMPLETED ||
            act == Intent.ACTION_TIME_CHANGED ||
            act == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val state = YtDatabase.getInstance(context).ytDao().getZodiacExtendedStateSync()
                    if (state == null || state.smartNotifEnabled) {
                        ZodiacAlarmScheduler.scheduleDaily(context, (state?.preferredHour24 ?: 9).coerceIn(7, 21))
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
