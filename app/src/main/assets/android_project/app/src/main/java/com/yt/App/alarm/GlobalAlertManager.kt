package com.yt.App.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yt.App.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GlobalAlertSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val soundMode: String = "ALARM_TONE",       // NOTIFICATION_TONE | ALARM_TONE | BEEP
    val customToneUri: String = "",
    val vibrationStyle: String = "DOUBLE_PULSE" // SHORT | DOUBLE_PULSE | LONG | OFF
)

data class AlertEnvironmentStatus(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val hasVibrator: Boolean,
    val isDndSilenced: Boolean
)

/**
 * Unified Sound, Vibration, NotificationChannel, DND-aware playback, and AlarmManager helper
 * used by Recipes Cooking Timer, GYM Workout Engine, Savings Reminders, and Notification Center.
 */
object GlobalAlertManager {

    const val CHANNEL_COOKING = "yt_cooking_timer"
    const val CHANNEL_GYM = "yt_gym_alarms"
    const val CHANNEL_SAVINGS = "yt_savings_alarms"
    const val CHANNEL_GENERAL = "yt_general_alerts"

    private const val PREFS_NAME = "yt_global_alert_prefs"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var activeRingtone: Ringtone? = null
    private var activeToneGenerator: ToneGenerator? = null
    private var stopRunnable: Runnable? = null

    private val _isAlertPlaying = MutableStateFlow(false)
    val isAlertPlaying: StateFlow<Boolean> = _isAlertPlaying.asStateFlow()

    fun loadSettings(context: Context): GlobalAlertSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return GlobalAlertSettings(
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            soundMode = prefs.getString("sound_mode", "ALARM_TONE") ?: "ALARM_TONE",
            customToneUri = prefs.getString("custom_tone_uri", "") ?: "",
            vibrationStyle = prefs.getString("vibration_style", "DOUBLE_PULSE") ?: "DOUBLE_PULSE"
        )
    }

    fun saveSettings(context: Context, settings: GlobalAlertSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("sound_enabled", settings.soundEnabled)
            .putBoolean("vibration_enabled", settings.vibrationEnabled)
            .putString("sound_mode", settings.soundMode)
            .putString("custom_tone_uri", settings.customToneUri)
            .putString("vibration_style", settings.vibrationStyle)
            .apply()
    }

    fun vibrationPatternForStyle(style: String): LongArray = when (style.uppercase()) {
        "SHORT" -> longArrayOf(0L, 180L)
        "LONG" -> longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
        "OFF" -> longArrayOf()
        else -> longArrayOf(0L, 260L, 140L, 320L)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmAudioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val cookingChannel = NotificationChannel(
            CHANNEL_COOKING,
            "Cooking Step Timers",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Step countdown completion and recipe done alerts"
            enableVibration(true)
            vibrationPattern = vibrationPatternForStyle("DOUBLE_PULSE")
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), alarmAudioAttr)
        }

        val gymChannel = NotificationChannel(
            CHANNEL_GYM,
            "YT GYM Alarms & Workout Timers",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled GYM alarms and workout transitions"
            enableVibration(true)
        }

        val savingsChannel = NotificationChannel(
            CHANNEL_SAVINGS,
            "YT ቁጠባ Monthly Savings Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Monthly savings target confirmation reminders"
            enableVibration(true)
        }

        val generalChannel = NotificationChannel(
            CHANNEL_GENERAL,
            "YT General & Test Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        )

        manager.createNotificationChannels(
            listOf(cookingChannel, gymChannel, savingsChannel, generalChannel)
        )
    }

    fun inspectEnvironment(context: Context): AlertEnvironmentStatus {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager != null) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        val vib = obtainVibrator(context)
        val hasVib = runCatching { vib?.hasVibrator() == true }.getOrDefault(false)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndFilter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && nm != null) {
            nm.currentInterruptionFilter
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        val dndSilenced = dndFilter == NotificationManager.INTERRUPTION_FILTER_NONE

        return AlertEnvironmentStatus(
            notificationsGranted = notifGranted,
            exactAlarmGranted = exactGranted,
            hasVibrator = hasVib,
            isDndSilenced = dndSilenced
        )
    }

    fun triggerTimerFeedback(
        context: Context,
        title: String,
        message: String,
        channelId: String = CHANNEL_COOKING,
        notificationId: Int = 41001,
        openRoute: String = "RECIPES",
        isCriticalAlarm: Boolean = true,
        autoStopSoundMs: Long = 4000L
    ) {
        val settings = loadSettings(context)
        val env = inspectEnvironment(context)

        if (settings.soundEnabled && !env.isDndSilenced) {
            playAlertSound(context, settings, isCriticalAlarm, autoStopSoundMs)
        }
        if (settings.vibrationEnabled && settings.vibrationStyle != "OFF" && env.hasVibrator) {
            triggerVibration(context, settings.vibrationStyle)
        }
        showNotification(
            context = context,
            channelId = channelId,
            notificationId = notificationId,
            title = title,
            message = message,
            openRoute = openRoute
        )
    }

    fun playAlertSound(
        context: Context,
        settings: GlobalAlertSettings = loadSettings(context),
        isCriticalAlarm: Boolean = true,
        autoStopMs: Long = 4000L
    ) {
        if (!settings.soundEnabled) return
        stopActiveAlertSound()

        if (settings.soundMode == "BEEP") {
            playBeepFallback(if (isCriticalAlarm) 850 else 380)
            return
        }

        val uri: Uri? = when {
            settings.customToneUri.isNotBlank() -> runCatching { Uri.parse(settings.customToneUri) }.getOrNull()
            settings.soundMode == "NOTIFICATION_TONE" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        val playedRingtone = runCatching {
            if (uri != null) {
                val r = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (r != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        r.audioAttributes = AudioAttributes.Builder()
                            .setUsage(
                                if (isCriticalAlarm) AudioAttributes.USAGE_ALARM
                                else AudioAttributes.USAGE_NOTIFICATION
                            )
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    }
                    r.play()
                    synchronized(lock) {
                        activeRingtone = r
                        _isAlertPlaying.value = true
                    }
                    val runnable = Runnable { stopActiveAlertSound() }
                    stopRunnable = runnable
                    mainHandler.postDelayed(runnable, autoStopMs.coerceIn(1000L, 15000L))
                    true
                } else {
                    false
                }
            } else {
                false
            }
        }.getOrDefault(false)

        if (!playedRingtone) {
            playBeepFallback(if (isCriticalAlarm) 850 else 380)
        }
    }

    private fun playBeepFallback(durationMs: Int) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 90)
            synchronized(lock) {
                activeToneGenerator = tg
                _isAlertPlaying.value = true
            }
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, durationMs)
            val runnable = Runnable { stopActiveAlertSound() }
            stopRunnable = runnable
            mainHandler.postDelayed(runnable, durationMs.toLong() + 120L)
        }
    }

    fun stopActiveAlertSound() {
        stopRunnable?.let { mainHandler.removeCallbacks(it) }
        stopRunnable = null
        synchronized(lock) {
            runCatching { activeRingtone?.stop() }
            activeRingtone = null
            runCatching {
                activeToneGenerator?.stopTone()
                activeToneGenerator?.release()
            }
            activeToneGenerator = null
            _isAlertPlaying.value = false
        }
    }

    fun triggerVibration(context: Context, styleOverride: String? = null) {
        val style = styleOverride ?: loadSettings(context).vibrationStyle
        val pattern = vibrationPatternForStyle(style)
        if (pattern.isEmpty()) return
        val vib = obtainVibrator(context) ?: return
        runCatching {
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, -1)
            }
        }
    }

    private fun obtainVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        message: String,
        openRoute: String
    ) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_route", openRoute)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun scheduleExactOrFallback(context: Context, triggerAtMs: Long, pi: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val safeTrigger = triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 500L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
        } else {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
            }
        }
    }

    fun cancelScheduledAlarm(context: Context, pi: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmManager.cancel(pi) }
    }
}
