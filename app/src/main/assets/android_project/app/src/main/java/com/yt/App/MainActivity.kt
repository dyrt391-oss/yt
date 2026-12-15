package com.yt.App

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import com.yt.App.ui.YtAppRoot
import com.yt.App.ui.theme.YtAppTheme

class MainActivity : FragmentActivity() {

    private var pendingOpenRoute by mutableStateOf<String?>(null)
    private var pendingDailyProgramId by mutableStateOf(0L)
    private var pendingDailyAlarmKind by mutableStateOf("")
    private var pendingSavingsPlanId by mutableStateOf(0L)

    fun setSensitiveScreenProtection(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun extractIntentExtras(intent: Intent?) {
        if (intent == null) return
        val r = intent.getStringExtra("open_route")
        if (!r.isNullOrBlank()) {
            pendingOpenRoute = r
            intent.removeExtra("open_route")
        }
        val pid = intent.getLongExtra("daily_alarm_program_id", 0L)
        if (pid > 0L) {
            pendingDailyProgramId = pid
            pendingDailyAlarmKind = intent.getStringExtra("daily_alarm_kind") ?: "START"
            intent.removeExtra("daily_alarm_program_id")
            intent.removeExtra("daily_alarm_kind")
        }
        val spId = intent.getLongExtra("prompt_savings_plan_id", 0L)
        if (spId > 0L) {
            pendingSavingsPlanId = spId
            intent.removeExtra("prompt_savings_plan_id")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIntentExtras(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        extractIntentExtras(intent)

        val app = application as YtApplication
        setContent {
            var userSettings by remember { mutableStateOf(app.crypto.getUserSettings()) }

            LaunchedEffect(userSettings.darkTheme, userSettings.accentKey) {
                val bgHex = if (userSettings.darkTheme) {
                    if (userSettings.accentKey.equals("GOLD", ignoreCase = true)) 0xFF141414.toInt() else 0xFF0F1419.toInt()
                } else {
                    0xFFF4F7F9.toInt()
                }
                window.decorView.setBackgroundColor(bgHex)
                val barStyle = if (userSettings.darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * userSettings.fontScale
                )
            ) {
                YtAppTheme(
                    darkTheme = userSettings.darkTheme,
                    accentKey = userSettings.accentKey,
                    animationsEnabled = userSettings.animationsEnabled,
                    themePreset = userSettings.themePreset,
                    designPattern = userSettings.designPattern,
                    cornerRadiusDp = userSettings.cornerRadiusDp,
                    customPrimaryHex = userSettings.customPrimaryHex,
                    customBgHex = userSettings.customBgHex
                ) {
                    YtAppRoot(
                        app = app,
                        activity = this@MainActivity,
                        userSettings = userSettings,
                        onUpdateSettings = { next ->
                            userSettings = next
                            app.crypto.saveUserSettings(next)
                        },
                        pendingOpenRoute = pendingOpenRoute,
                        onConsumeOpenRoute = { pendingOpenRoute = null },
                        pendingDailyProgramId = pendingDailyProgramId,
                        pendingDailyAlarmKind = pendingDailyAlarmKind,
                        onConsumeDailyAlarm = {
                            pendingDailyProgramId = 0L
                            pendingDailyAlarmKind = ""
                        },
                        pendingSavingsPlanId = pendingSavingsPlanId,
                        onConsumeSavingsPlanPrompt = { pendingSavingsPlanId = 0L }
                    )
                }
            }
        }

        val rootView: View = findViewById<View>(android.R.id.content) ?: window.decorView
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, windowInsets ->
            val systemInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                systemInsets.left,
                systemInsets.top,
                systemInsets.right,
                systemInsets.bottom
            )
            val adjustedImeBottom = (imeInsets.bottom - systemInsets.bottom).coerceAtLeast(0)
            WindowInsetsCompat.Builder(windowInsets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.NONE)
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.NONE)
                .setInsets(
                    WindowInsetsCompat.Type.ime(),
                    Insets.of(imeInsets.left, imeInsets.top, imeInsets.right, adjustedImeBottom)
                )
                .build()
        }
        ViewCompat.requestApplyInsets(rootView)
    }
}
