package com.yt.App.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.yt.App.YtApplication
import com.yt.App.alarm.SavingsAlarmScheduler
import com.yt.App.data.BackupHistoryEntry
import com.yt.App.data.BackupRestoreManager
import com.yt.App.data.StorageUsageOverview
import com.yt.App.gym.GymAlarmScheduler
import com.yt.App.security.BiometricAuthHelper
import com.yt.App.security.YtUserSettings
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsAndDataCenterScreen(
    app: YtApplication,
    activity: FragmentActivity,
    userSettings: YtUserSettings,
    onUpdateSettings: (YtUserSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = app.database.ytDao()

    var storageStats by remember { mutableStateOf<StorageUsageOverview?>(null) }
    var backupHistory by remember { mutableStateOf(BackupRestoreManager.getBackupHistory(context)) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var integrityResult by remember { mutableStateOf<String?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var appLockEnabled by remember { mutableStateOf(app.crypto.isAppLockEnabled()) }
    var biometricEnabled by remember { mutableStateOf(app.crypto.isBiometricEnabled()) }
    var autoLockMin by remember { mutableIntStateOf(app.crypto.getAutoLockMinutes()) }

    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var showEncryptPrompt by remember { mutableStateOf(false) }
    var backupPassphraseInput by remember { mutableStateOf("") }

    var pendingRestoreText by remember { mutableStateOf<String?>(null) }
    var restorePassphraseInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        storageStats = BackupRestoreManager.getStorageOverview(context, app.database)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (payload, entry) = BackupRestoreManager.exportFullBackupString(
                    context = context,
                    db = app.database,
                    crypto = app.crypto,
                    passphrase = pendingExportPassphrase
                )
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
                backupHistory = BackupRestoreManager.getBackupHistory(context)
                statusText = "Backup exported (${entry.recordCount} records across ${entry.tableCount} tables)"
                pendingExportPassphrase = null
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                }
                if (!text.isNullOrBlank()) {
                    pendingRestoreText = text
                } else {
                    statusText = "Selected backup file is empty."
                }
            }
        }
    }

    if (showEncryptPrompt) {
        AlertDialog(
            onDismissRequest = { showEncryptPrompt = false },
            title = { Text("Encrypted Backup Passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a strong passphrase to AES-256 encrypt your offline backup.")
                    OutlinedTextField(
                        value = backupPassphraseInput,
                        onValueChange = { backupPassphraseInput = it },
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (backupPassphraseInput.length >= 4) {
                        pendingExportPassphrase = backupPassphraseInput
                        backupPassphraseInput = ""
                        showEncryptPrompt = false
                        exportBackupLauncher.launch("YT_Backup_${System.currentTimeMillis()}.ytbak")
                    }
                }) { Text("Export Encrypted") }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptPrompt = false }) { Text("Cancel") }
            }
        )
    }

    pendingRestoreText?.let { raw ->
        val isEncrypted = raw.startsWith("YT_ENC_V1:")
        AlertDialog(
            onDismissRequest = { pendingRestoreText = null },
            title = { Text("Confirm Database Restore?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This will merge/update records across all 26 SQLite tables cleanly without deleting media files.")
                    if (isEncrypted) {
                        OutlinedTextField(
                            value = restorePassphraseInput,
                            onValueChange = { restorePassphraseInput = it },
                            label = { Text("Backup Passphrase") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val pass = if (isEncrypted) restorePassphraseInput else null
                    scope.launch {
                        val res = BackupRestoreManager.restoreFromBackupString(
                            context, app.database, app.crypto, raw, pass
                        )
                        res.onSuccess { rows ->
                            statusText = "Restored $rows records successfully!"
                            storageStats = BackupRestoreManager.getStorageOverview(context, app.database)
                        }.onFailure { err ->
                            statusText = "Restore failed: ${err.message}"
                        }
                        restorePassphraseInput = ""
                        pendingRestoreText = null
                    }
                }) { Text("Confirm Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreText = null }) { Text("Cancel") }
            }
        )
    }

    val colors = YtTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            YtSectionHeader(
                title = "Settings, Security & Data Center",
                subtitle = "Package com.yt.App · Version 1.0.0 · SQLite v7"
            )
            statusText?.let {
                Spacer(Modifier.height(8.dp))
                YtStatusBanner(message = it, onDismiss = { statusText = null })
            }
        }

        // Personalization & Theme
        item {
            YtCard {
                Text("Appearance & Personalization", fontWeight = FontWeight.Bold, color = colors.primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dark Theme", fontWeight = FontWeight.Medium, color = colors.onSurface)
                        Text(
                            if (userSettings.darkTheme) "Obsidian & Architectural Gold dark theme enabled" else "Clean white cards on light neutral slate",
                            fontSize = 11.sp,
                            color = colors.textMuted
                        )
                    }
                    Switch(checked = userSettings.darkTheme, onCheckedChange = {
                        onUpdateSettings(userSettings.copy(darkTheme = it))
                    })
                }
                Text("Accent Color", fontSize = 12.sp, color = colors.textMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val accents = listOf(
                        "GOLD" to Color(0xFFC8AA6E),
                        "TEAL" to Color(0xFF0D9488),
                        "EMERALD" to Color(0xFF059669),
                        "SAPPHIRE" to Color(0xFF2563EB),
                        "CRIMSON" to Color(0xFFDC2626)
                    )
                    accents.forEach { (key, swatch) ->
                        FilterChip(
                            selected = userSettings.accentKey.equals(key, ignoreCase = true),
                            onClick = { onUpdateSettings(userSettings.copy(accentKey = key)) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(swatch, CircleShape)
                                )
                            },
                            label = { Text(key, fontSize = 10.sp) }
                        )
                    }
                }
                Text("Font Size Scale: ${"%.2f".format(Locale.US, userSettings.fontScale)}x", fontSize = 12.sp, color = colors.onSurface)
                Slider(
                    value = userSettings.fontScale,
                    onValueChange = { onUpdateSettings(userSettings.copy(fontScale = it)) },
                    valueRange = 0.9f..1.25f
                )
                Text("Interface Density", fontSize = 12.sp, color = colors.textMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("COMFORTABLE" to "Comfortable", "COMPACT" to "Compact").forEach { (k, lbl) ->
                        FilterChip(
                            selected = userSettings.interfaceDensity == k,
                            onClick = { onUpdateSettings(userSettings.copy(interfaceDensity = k)) },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Language Mode (ቋንቋ)", fontSize = 12.sp, color = colors.textMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AM_EN" to "AM + EN", "AM" to "አማርኛ", "EN" to "English").forEach { (k, lbl) ->
                        FilterChip(
                            selected = userSettings.languageMode == k,
                            onClick = { onUpdateSettings(userSettings.copy(languageMode = k)) },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Default Section View Mode", fontSize = 12.sp, color = colors.textMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("GRID" to "Grid", "LIST" to "List", "DETAILED" to "Detailed", "SMALL_THUMB" to "Small Thumb", "LARGE_THUMB" to "Large Thumb").forEach { (k, lbl) ->
                        FilterChip(
                            selected = userSettings.defaultViewMode == k,
                            onClick = { onUpdateSettings(userSettings.copy(defaultViewMode = k)) },
                            label = { Text(lbl, fontSize = 10.sp) }
                        )
                    }
                }
                Text("Startup Workspace", fontSize = 12.sp, color = colors.textMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ROOT" to "Home", "SERVEY" to "Servey", "YIBE" to "Yibe", "YOUTUBE_HOME" to "YouTube").forEach { (k, lbl) ->
                        FilterChip(
                            selected = userSettings.defaultRouteName == k,
                            onClick = { onUpdateSettings(userSettings.copy(defaultRouteName = k)) },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Transitions & Animations", color = colors.onSurface)
                    Switch(checked = userSettings.animationsEnabled, onCheckedChange = {
                        onUpdateSettings(userSettings.copy(animationsEnabled = it))
                    })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Haptic Feedback", color = colors.onSurface)
                    Switch(checked = userSettings.hapticsEnabled, onCheckedChange = {
                        onUpdateSettings(userSettings.copy(hapticsEnabled = it))
                    })
                }
            }
        }

        // Global & Per-Module Customization Center (Excludes Protected Estimation & Scientific Calculator)
        item {
            var draftPreset by remember(userSettings.themePreset) { mutableStateOf(userSettings.themePreset) }
            var draftPattern by remember(userSettings.designPattern) { mutableStateOf(userSettings.designPattern) }
            var draftCols by remember(userSettings.gridColumns) { mutableIntStateOf(userSettings.gridColumns) }
            var draftRadius by remember(userSettings.cornerRadiusDp) { mutableIntStateOf(userSettings.cornerRadiusDp) }
            var draftPrimaryHex by remember(userSettings.customPrimaryHex) { mutableStateOf(userSettings.customPrimaryHex) }
            var draftBgHex by remember(userSettings.customBgHex) { mutableStateOf(userSettings.customBgHex) }
            var selectedModuleKey by remember { mutableStateOf("global") }
            var draftOverridesJson by remember(userSettings.moduleOverridesJson) { mutableStateOf(userSettings.moduleOverridesJson) }

            val presetList = listOf(
                "PREMIUM_GOLD" to "Gold Obsidian",
                "BLUE_PROFESSIONAL" to "Blue Pro",
                "EMERALD" to "Emerald",
                "ROYAL_PURPLE" to "Royal Purple",
                "AMHARIC_ETHIOPIAN" to "Ethiopian",
                "DARK_PRO" to "Dark Pro",
                "HIGH_CONTRAST" to "High Contrast",
                "MINIMAL_LIGHT" to "Minimal Light"
            )
            val patternList = listOf(
                "MINIMAL" to "Minimal",
                "MODERN_GRID" to "Modern Grid",
                "CARD_ELEVATED" to "Card Elevated",
                "ETHIOPIAN_HERITAGE" to "Ethiopian Heritage",
                "TECH_FUTURISTIC" to "Tech Futuristic",
                "PREMIUM_LUXURY" to "Premium Luxury"
            )
            val eligibleModules = listOf(
                "global" to "Global (All Eligible)",
                "home" to "Home Hub",
                "survey" to "Survey Hub",
                "yibe" to "Yibe Hub",
                "savings" to "Savings",
                "drawplan" to "DrawPlan Dashboard",
                "forms_pdf" to "PDF Studio (ቅፅ)",
                "youtube" to "YouTube Studio"
            )

            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Global & Per-Module Customization Center", fontWeight = FontWeight.Bold, color = colors.primary)
                    Text(
                        "Customize presets, layout density, grid columns, radius & per-module overrides. Protected Estimation (ግምት) & Scientific Calculator remain locked.",
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )

                    Text("Scope Module", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        eligibleModules.forEach { (k, lbl) ->
                            FilterChip(
                                selected = selectedModuleKey == k,
                                onClick = { selectedModuleKey = k },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Theme Presets", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presetList.forEach { (k, lbl) ->
                            FilterChip(
                                selected = draftPreset.equals(k, ignoreCase = true),
                                onClick = {
                                    draftPreset = k
                                    if (selectedModuleKey != "global") {
                                        val obj = runCatching { JSONObject(draftOverridesJson) }.getOrElse { JSONObject() }
                                        val modObj = obj.optJSONObject(selectedModuleKey) ?: JSONObject()
                                        modObj.put("preset", k)
                                        obj.put(selectedModuleKey, modObj)
                                        draftOverridesJson = obj.toString()
                                    }
                                },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Design Pattern", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        patternList.forEach { (k, lbl) ->
                            FilterChip(
                                selected = draftPattern.equals(k, ignoreCase = true),
                                onClick = { draftPattern = k },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Grid Columns: $draftCols · Corner Radius: ${draftRadius}dp", fontSize = 11.sp, color = colors.onSurface)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3, 4).forEach { cols ->
                            FilterChip(
                                selected = draftCols == cols,
                                onClick = { draftCols = cols },
                                label = { Text("$cols Cols", fontSize = 10.sp) }
                            )
                        }
                    }
                    Slider(
                        value = draftRadius.toFloat(),
                        onValueChange = { draftRadius = it.toInt().coerceIn(4, 24) },
                        valueRange = 4f..24f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draftPrimaryHex,
                            onValueChange = { draftPrimaryHex = it },
                            label = { Text("Primary HEX (#C8AA6E)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draftBgHex,
                            onValueChange = { draftBgHex = it },
                            label = { Text("Bg HEX (#141414)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val nextDark = draftPreset != "MINIMAL_LIGHT"
                                onUpdateSettings(
                                    userSettings.copy(
                                        darkTheme = nextDark,
                                        themePreset = draftPreset,
                                        designPattern = draftPattern,
                                        gridColumns = draftCols,
                                        cornerRadiusDp = draftRadius,
                                        customPrimaryHex = draftPrimaryHex.trim(),
                                        customBgHex = draftBgHex.trim(),
                                        moduleOverridesJson = draftOverridesJson
                                    )
                                )
                                statusText = "Applied customization theme ($draftPreset)."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Apply Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                        OutlinedButton(
                            onClick = {
                                draftPreset = "PREMIUM_GOLD"
                                draftPattern = "PREMIUM_LUXURY"
                                draftCols = 2
                                draftRadius = 16
                                draftPrimaryHex = ""
                                draftBgHex = ""
                                draftOverridesJson = "{}"
                                onUpdateSettings(
                                    userSettings.copy(
                                        darkTheme = true,
                                        accentKey = "GOLD",
                                        themePreset = "PREMIUM_GOLD",
                                        designPattern = "PREMIUM_LUXURY",
                                        gridColumns = 2,
                                        cornerRadiusDp = 16,
                                        customPrimaryHex = "",
                                        customBgHex = "",
                                        moduleOverridesJson = "{}"
                                    )
                                )
                                statusText = "Restored default YT Obsidian & Gold theme."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Defaults", fontSize = 12.sp) }
                    }
                }
            }
        }

        // Global & Per-Module Customization Center (Excludes Protected Estimation & Scientific Calculator)
        item {
            var draftPreset by remember(userSettings.themePreset) { mutableStateOf(userSettings.themePreset) }
            var draftPattern by remember(userSettings.designPattern) { mutableStateOf(userSettings.designPattern) }
            var draftCols by remember(userSettings.gridColumns) { mutableIntStateOf(userSettings.gridColumns) }
            var draftRadius by remember(userSettings.cornerRadiusDp) { mutableIntStateOf(userSettings.cornerRadiusDp) }
            var draftPrimaryHex by remember(userSettings.customPrimaryHex) { mutableStateOf(userSettings.customPrimaryHex) }
            var draftBgHex by remember(userSettings.customBgHex) { mutableStateOf(userSettings.customBgHex) }
            var selectedModuleKey by remember { mutableStateOf("global") }
            var draftOverridesJson by remember(userSettings.moduleOverridesJson) { mutableStateOf(userSettings.moduleOverridesJson) }

            val presetList = listOf(
                "PREMIUM_GOLD" to "Gold Obsidian",
                "BLUE_PROFESSIONAL" to "Blue Pro",
                "EMERALD" to "Emerald",
                "ROYAL_PURPLE" to "Royal Purple",
                "AMHARIC_ETHIOPIAN" to "Ethiopian",
                "DARK_PRO" to "Dark Pro",
                "HIGH_CONTRAST" to "High Contrast",
                "MINIMAL_LIGHT" to "Minimal Light"
            )
            val patternList = listOf(
                "MINIMAL" to "Minimal",
                "MODERN_GRID" to "Modern Grid",
                "CARD_ELEVATED" to "Card Elevated",
                "ETHIOPIAN_HERITAGE" to "Ethiopian Heritage",
                "TECH_FUTURISTIC" to "Tech Futuristic",
                "PREMIUM_LUXURY" to "Premium Luxury"
            )
            val eligibleModules = listOf(
                "global" to "Global (All Eligible)",
                "home" to "Home Hub",
                "survey" to "Survey Hub",
                "yibe" to "Yibe Hub",
                "savings" to "Savings",
                "drawplan" to "DrawPlan Dashboard",
                "forms_pdf" to "PDF Studio (ቅፅ)",
                "youtube" to "YouTube Studio"
            )

            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Global & Per-Module Customization Center", fontWeight = FontWeight.Bold, color = colors.primary)
                    Text(
                        "Customize presets, layout density, grid columns, radius & per-module overrides. Protected Estimation (ግምት) & Scientific Calculator remain locked.",
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )

                    Text("Scope Module", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        eligibleModules.forEach { (k, lbl) ->
                            FilterChip(
                                selected = selectedModuleKey == k,
                                onClick = { selectedModuleKey = k },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Theme Presets", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presetList.forEach { (k, lbl) ->
                            FilterChip(
                                selected = draftPreset.equals(k, ignoreCase = true),
                                onClick = {
                                    draftPreset = k
                                    if (selectedModuleKey != "global") {
                                        val obj = runCatching { JSONObject(draftOverridesJson) }.getOrElse { JSONObject() }
                                        val modObj = obj.optJSONObject(selectedModuleKey) ?: JSONObject()
                                        modObj.put("preset", k)
                                        obj.put(selectedModuleKey, modObj)
                                        draftOverridesJson = obj.toString()
                                    }
                                },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Design Pattern", fontSize = 11.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        patternList.forEach { (k, lbl) ->
                            FilterChip(
                                selected = draftPattern.equals(k, ignoreCase = true),
                                onClick = { draftPattern = k },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Grid Columns: $draftCols · Corner Radius: ${draftRadius}dp", fontSize = 11.sp, color = colors.onSurface)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3, 4).forEach { cols ->
                            FilterChip(
                                selected = draftCols == cols,
                                onClick = { draftCols = cols },
                                label = { Text("$cols Cols", fontSize = 10.sp) }
                            )
                        }
                    }
                    Slider(
                        value = draftRadius.toFloat(),
                        onValueChange = { draftRadius = it.toInt().coerceIn(4, 24) },
                        valueRange = 4f..24f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draftPrimaryHex,
                            onValueChange = { draftPrimaryHex = it },
                            label = { Text("Primary HEX (#C8AA6E)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draftBgHex,
                            onValueChange = { draftBgHex = it },
                            label = { Text("Bg HEX (#141414)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val nextDark = draftPreset != "MINIMAL_LIGHT"
                                onUpdateSettings(
                                    userSettings.copy(
                                        darkTheme = nextDark,
                                        themePreset = draftPreset,
                                        designPattern = draftPattern,
                                        gridColumns = draftCols,
                                        cornerRadiusDp = draftRadius,
                                        customPrimaryHex = draftPrimaryHex.trim(),
                                        customBgHex = draftBgHex.trim(),
                                        moduleOverridesJson = draftOverridesJson
                                    )
                                )
                                statusText = "Applied customization theme ($draftPreset)."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Apply Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                        OutlinedButton(
                            onClick = {
                                draftPreset = "PREMIUM_GOLD"
                                draftPattern = "PREMIUM_LUXURY"
                                draftCols = 2
                                draftRadius = 16
                                draftPrimaryHex = ""
                                draftBgHex = ""
                                draftOverridesJson = "{}"
                                onUpdateSettings(
                                    userSettings.copy(
                                        darkTheme = true,
                                        accentKey = "GOLD",
                                        themePreset = "PREMIUM_GOLD",
                                        designPattern = "PREMIUM_LUXURY",
                                        gridColumns = 2,
                                        cornerRadiusDp = 16,
                                        customPrimaryHex = "",
                                        customBgHex = "",
                                        moduleOverridesJson = "{}"
                                    )
                                )
                                statusText = "Restored default YT Obsidian & Gold theme."
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Defaults", fontSize = 12.sp) }
                    }
                }
            }
        }

        // Daily Schedule, Workspace Editing & YouTube Studio Defaults
        item {
            var dailyNameDraft by remember(userSettings.dailyUserName) { mutableStateOf(userSettings.dailyUserName) }
            var workspaceTitleDraft by remember(userSettings.workspaceTitle) { mutableStateOf(userSettings.workspaceTitle) }
            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Workspace Editing, Schedule & Studio Defaults", fontWeight = FontWeight.Bold, color = colors.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = workspaceTitleDraft,
                            onValueChange = { workspaceTitleDraft = it },
                            label = { Text("Workspace Title (የመነሻ ርዕስ)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val cleanTitle = workspaceTitleDraft.trim().ifBlank { "Survey, Yibe & YouTube" }
                            workspaceTitleDraft = cleanTitle
                            onUpdateSettings(userSettings.copy(workspaceTitle = cleanTitle))
                            statusText = "Workspace title updated."
                        }) { Text("Save") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = dailyNameDraft,
                            onValueChange = { dailyNameDraft = it },
                            label = { Text("Daily Greeting Name (የቀን ውሎ ስም)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            onUpdateSettings(userSettings.copy(dailyUserName = dailyNameDraft.trim()))
                            statusText = "Daily schedule greeting name saved."
                        }) { Text("Save") }
                    }
                    Text("Default Calendar Focus (ቀን መቁጠሪያ)", fontSize = 12.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ETHIOPIAN" to "Ethiopian (ዓ.ም)", "GREGORIAN" to "Gregorian").forEach { (k, lbl) ->
                            FilterChip(
                                selected = userSettings.defaultCalendarMode == k,
                                onClick = { onUpdateSettings(userSettings.copy(defaultCalendarMode = k)) },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Preferred Currency (መገበያያ ገንዘብ)", fontSize = 12.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ETB" to "ብር (ETB)", "USD" to "ዶላር (USD)", "EUR" to "ዩሮ (EUR)").forEach { (k, lbl) ->
                            FilterChip(
                                selected = userSettings.preferredCurrency == k,
                                onClick = { onUpdateSettings(userSettings.copy(preferredCurrency = k)) },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Alarm Snooze Duration (ማዘግያ)", fontSize = 12.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = userSettings.alarmSnoozeMinutes == mins,
                                onClick = { onUpdateSettings(userSettings.copy(alarmSnoozeMinutes = mins)) },
                                label = { Text("${mins}m", fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Teleprompter Default Speed: ${"%.2f".format(Locale.US, userSettings.teleprompterSpeed)}x", fontSize = 12.sp, color = colors.onSurface)
                    Slider(
                        value = userSettings.teleprompterSpeed,
                        onValueChange = { onUpdateSettings(userSettings.copy(teleprompterSpeed = it)) },
                        valueRange = 0.5f..2.5f
                    )
                    Text("Teleprompter Font Size: ${userSettings.teleprompterFontSp}sp", fontSize = 12.sp, color = colors.onSurface)
                    Slider(
                        value = userSettings.teleprompterFontSp.toFloat(),
                        onValueChange = { onUpdateSettings(userSettings.copy(teleprompterFontSp = it.toInt().coerceIn(18, 56))) },
                        valueRange = 18f..56f
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Teleprompter Auto-Pause", color = colors.onSurface)
                        Switch(checked = userSettings.teleprompterAutoPause, onCheckedChange = {
                            onUpdateSettings(userSettings.copy(teleprompterAutoPause = it))
                        })
                    }
                    Text("Audio Recording Quality", fontSize = 12.sp, color = colors.textMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("STUDIO_WAV" to "Studio WAV (48kHz)", "STANDARD_M4A" to "Standard M4A").forEach { (k, lbl) ->
                            FilterChip(
                                selected = userSettings.recordingQuality == k,
                                onClick = { onUpdateSettings(userSettings.copy(recordingQuality = k)) },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateSettings(YtUserSettings(dailyUserName = userSettings.dailyUserName))
                            workspaceTitleDraft = "Survey, Yibe & YouTube"
                            statusText = "UI & Studio settings reset to defaults."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Display & Studio Settings to Defaults")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Android System Notification Settings")
                    }
                }
            }
        }

        // Security & App Lock
        item {
            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Security, App Lock & Privacy", fontWeight = FontWeight.Bold, color = colors.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Require PIN / Biometric Lock")
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { want ->
                                if (want && !app.crypto.isMasterPasswordConfigured()) {
                                    statusText = "Set a PIN/Password below first before enabling App Lock."
                                } else {
                                    app.crypto.setAppLockEnabled(want)
                                    appLockEnabled = app.crypto.isAppLockEnabled()
                                }
                            }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric Fingerprint/Face Unlock")
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = {
                                app.crypto.setBiometricEnabled(it)
                                biometricEnabled = it
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it },
                            label = { Text("New PIN / Master Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (pinInput.length >= 4) {
                                app.crypto.setMasterPassword(pinInput)
                                appLockEnabled = app.crypto.isAppLockEnabled()
                                pinInput = ""
                                statusText = "Master PIN/Password saved with Keystore security."
                            } else {
                                statusText = "Enter at least 4 characters."
                            }
                        }) { Text("Save PIN") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-Lock:", fontSize = 12.sp)
                        listOf(1, 5, 15, 30).forEach { m ->
                            FilterChip(
                                selected = autoLockMin == m,
                                onClick = {
                                    autoLockMin = m
                                    app.crypto.setAutoLockMinutes(m)
                                },
                                label = { Text("${m}m") }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sensitive Clipboard Protection")
                        Switch(checked = userSettings.sensitiveClipboardGuard, onCheckedChange = {
                            onUpdateSettings(userSettings.copy(sensitiveClipboardGuard = it))
                        })
                    }
                    if (BiometricAuthHelper.isBiometricAvailable(activity)) {
                        OutlinedButton(onClick = {
                            BiometricAuthHelper.authenticate(
                                activity = activity,
                                onSuccess = { statusText = "Biometric verification succeeded!" },
                                onError = { msg -> statusText = "Biometric: $msg" }
                            )
                        }) { Text("Test Biometric Prompt") }
                    }
                }
            }
        }

        // Data Management Center: Backup, Restore, Storage & Integrity
        item {
            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data Management & Offline Backup", fontWeight = FontWeight.Bold, color = colors.primary)
                    storageStats?.let { st ->
                        Text(
                            "Database: ${st.dbSizeBytes / 1024} KB (${st.totalRecordsCount} records) · App Files: ${st.filesSizeBytes / 1024} KB · Cache: ${st.cacheSizeBytes / 1024} KB",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pendingExportPassphrase = null
                                exportBackupLauncher.launch("YT_Backup_${System.currentTimeMillis()}.json")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export JSON") }
                        Button(
                            onClick = { showEncryptPrompt = true },
                            modifier = Modifier.weight(1f)
                        ) { Text("Encrypted Backup") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Backup") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val cleared = BackupRestoreManager.clearCacheOnly(context)
                                    storageStats = BackupRestoreManager.getStorageOverview(context, app.database)
                                    statusText = "Cleared ${cleared / 1024} KB temporary cache (all SQLite data preserved)."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Clear Cache") }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val (_, msg) = dao.runIntegrityCheck()
                                integrityResult = msg
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Run Database Integrity Check") }
                    integrityResult?.let { Text(it, color = colors.success, fontSize = 12.sp) }
                }
            }
        }

        // Global View & Display Settings
        item {
            var configuredSections by remember(statusText) {
                mutableIntStateOf(GlobalDisplayStore.configuredSectionsCount(context))
            }
            YtCard(highlighted = true) {
                Text("Global View & Display Settings", fontWeight = FontWeight.Bold, color = colors.primary)
                Text(
                    "Independent per-section View Mode (List, Grid, Detailed List, Small/Large Thumbnail), Sort Order, and Show Hidden Files preferences saved across $configuredSections section(s).",
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
                OutlinedButton(
                    onClick = {
                        GlobalDisplayStore.resetAllSections(context)
                        configuredSections = GlobalDisplayStore.configuredSectionsCount(context)
                        statusText = "Reset all section view, sort, and hidden file preferences to defaults."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reset All Section View Preferences") }
            }
        }

        if (backupHistory.isNotEmpty()) {
            item {
                val backupConfig by rememberSectionDisplayConfig(sectionKey = "system_backup_history")
                val backupItems = remember(backupHistory) {
                    backupHistory.map { b ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(b.timestamp))
                        GlobalDisplayItem(
                            data = b,
                            id = "bak_${b.id}",
                            title = b.destinationLabel,
                            subtitle = "$fmt · ${b.recordCount} records",
                            typeLabel = "Backup",
                            sizeLabel = "${b.recordCount} rec",
                            sizeSortValue = b.recordCount.toDouble(),
                            dateLabel = fmt,
                            dateSortEpochMs = b.timestamp
                        )
                    }
                }
                val backupResult = remember(backupItems, backupConfig) {
                    applyDisplayFilterAndSort(backupItems, backupConfig)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup History (${backupHistory.size})", fontWeight = FontWeight.Bold)
                    GlobalSectionToolbar(
                        sectionKey = "system_backup_history",
                        sectionTitle = "System · Backup History",
                        config = backupConfig,
                        visibleCount = backupResult.visibleItems.size,
                        hiddenCount = backupResult.hiddenCount,
                        allowMultiSelect = false
                    )
                    GlobalCollectionContainer(
                        result = backupResult,
                        config = backupConfig,
                        scrollable = false,
                        emptyTitle = "No Backup Entries Visible",
                        onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "system_backup_history", it.id) },
                        onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "system_backup_history", true) }
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationCenterScreen(app: YtApplication) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = app.database.ytDao()
    val gymAlarms by dao.observeAlarms().collectAsState(initial = emptyList())
    val savingsAlarms by dao.observeSavingsAlarms().collectAsState(initial = emptyList())

    var alertSettings by remember { mutableStateOf(com.yt.App.alarm.GlobalAlertManager.loadSettings(context)) }
    val isAlertPlaying by com.yt.App.alarm.GlobalAlertManager.isAlertPlaying.collectAsState()
    val envStatus = remember(context, alertSettings) {
        com.yt.App.alarm.GlobalAlertManager.inspectEnvironment(context)
    }

    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val picked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            res.data?.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            res.data?.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        val next = alertSettings.copy(customToneUri = picked?.toString() ?: "")
        alertSettings = next
        com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
    }

    val exactAlarmAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    } else true

    val colors = YtTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            YtSectionHeader(
                title = "Smart Notification Center",
                subtitle = "Unified alerts, sound & vibration engine for Recipes, GYM & ቁጠባ."
            )
        }
        item {
            YtCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Permission & Environment Status", fontWeight = FontWeight.Bold, color = colors.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications: ${if (notifGranted) "Granted" else "Needs Permission"}", fontSize = 13.sp, color = colors.onSurface)
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Exact Alarms: ${if (exactAlarmAllowed) "Enabled" else "Restricted"}", fontSize = 13.sp, color = colors.onSurface)
                        if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            OutlinedButton(onClick = {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    })
                                } catch (_: Exception) {}
                            }) { Text("Enable") }
                        }
                    }
                    Text(
                        "Vibrator: ${if (envStatus.hasVibrator) "Available" else "Unavailable"} · Do Not Disturb: ${if (envStatus.isDndSilenced) "Total Silence" else "Normal"}",
                        fontSize = 12.sp,
                        color = colors.textMuted
                    )
                }
            }
        }
        item {
            YtCard(highlighted = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Global Sound & Vibration Settings", fontWeight = FontWeight.Bold, color = colors.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Timer & Step Alert Sound", fontSize = 13.sp)
                        Switch(checked = alertSettings.soundEnabled, onCheckedChange = {
                            val next = alertSettings.copy(soundEnabled = it)
                            alertSettings = next
                            com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALARM_TONE" to "Alarm", "NOTIFICATION_TONE" to "Chime", "BEEP" to "Beep").forEach { (k, lbl) ->
                            FilterChip(
                                selected = alertSettings.soundMode == k,
                                onClick = {
                                    val next = alertSettings.copy(soundMode = k)
                                    alertSettings = next
                                    com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
                                },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (alertSettings.customToneUri.isBlank()) "Tone: System Default" else "Tone: Custom Selected",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                val pickIntent = Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_ALARM or android.media.RingtoneManager.TYPE_NOTIFICATION)
                                    putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    if (alertSettings.customToneUri.isNotBlank()) {
                                        putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(alertSettings.customToneUri))
                                    }
                                }
                                runCatching { ringtonePickerLauncher.launch(pickIntent) }
                            }) { Text("Choose Sound", fontSize = 11.sp) }
                            if (alertSettings.customToneUri.isNotBlank()) {
                                TextButton(onClick = {
                                    val next = alertSettings.copy(customToneUri = "")
                                    alertSettings = next
                                    com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
                                }) { Text("Reset", fontSize = 11.sp) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Vibration Feedback", fontSize = 13.sp)
                        Switch(checked = alertSettings.vibrationEnabled, onCheckedChange = {
                            val next = alertSettings.copy(vibrationEnabled = it)
                            alertSettings = next
                            com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SHORT" to "Short", "DOUBLE_PULSE" to "Double", "LONG" to "Long", "OFF" to "Off").forEach { (k, lbl) ->
                            FilterChip(
                                selected = alertSettings.vibrationStyle == k,
                                onClick = {
                                    val next = alertSettings.copy(vibrationStyle = k)
                                    alertSettings = next
                                    com.yt.App.alarm.GlobalAlertManager.saveSettings(context, next)
                                },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                com.yt.App.alarm.GlobalAlertManager.triggerTimerFeedback(
                                    context = context,
                                    title = "YT Alert Test",
                                    message = "Timer sound, vibration, and Android notification verified.",
                                    channelId = com.yt.App.alarm.GlobalAlertManager.CHANNEL_GENERAL,
                                    notificationId = 49901,
                                    openRoute = "NOTIFICATION_CENTER",
                                    isCriticalAlarm = true,
                                    autoStopSoundMs = 3500L
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Test Sound & Alert") }
                        if (isAlertPlaying) {
                            OutlinedButton(onClick = { com.yt.App.alarm.GlobalAlertManager.stopActiveAlertSound() }) {
                                Text("Stop Ring", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item {
            val notifConfig by rememberSectionDisplayConfig(sectionKey = "system_notifications")
            val combinedAlarms = remember(savingsAlarms, gymAlarms) {
                val sav = savingsAlarms.map { al ->
                    GlobalDisplayItem<Any>(
                        data = al,
                        id = "sav_${al.id}",
                        title = al.title,
                        subtitle = "Day ${al.dayOfMonth} at ${"%02d:%02d".format(al.hour, al.minute)} · ${al.amount.toLong()} ብር",
                        typeLabel = "Savings Alarm",
                        sizeLabel = "${al.amount.toLong()} ብር",
                        sizeSortValue = al.amount,
                        dateLabel = "Day ${al.dayOfMonth}",
                        dateSortEpochMs = (al.dayOfMonth * 10000L) + (al.hour * 60L) + al.minute,
                        isHighlighted = al.enabled
                    )
                }
                val gym = gymAlarms.map { al ->
                    GlobalDisplayItem<Any>(
                        data = al,
                        id = "gym_${al.id}",
                        title = "${al.dayName} — ${al.label}",
                        subtitle = "${"%02d:%02d".format(al.hour, al.minute)} · GYM Reminder",
                        typeLabel = "Gym Alarm",
                        sizeLabel = "%02d:%02d".format(al.hour, al.minute),
                        sizeSortValue = (al.hour * 60 + al.minute).toDouble(),
                        dateLabel = al.dayName,
                        dateSortEpochMs = (al.hour * 60L) + al.minute,
                        isHighlighted = al.enabled
                    )
                }
                sav + gym
            }
            val notifResult = remember(combinedAlarms, notifConfig) {
                applyDisplayFilterAndSort(combinedAlarms, notifConfig)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Scheduled Alarms (${combinedAlarms.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                GlobalSectionToolbar(
                    sectionKey = "system_notifications",
                    sectionTitle = "Notifications · Alarms",
                    config = notifConfig,
                    visibleCount = notifResult.visibleItems.size,
                    hiddenCount = notifResult.hiddenCount,
                    allowMultiSelect = false
                )
                GlobalCollectionContainer(
                    result = notifResult,
                    config = notifConfig,
                    scrollable = false,
                    emptyTitle = "No Alarms Scheduled",
                    emptySubtitle = "Add reminders inside ቁጠባ or GYM.",
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "system_notifications", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "system_notifications", true) },
                    customRowActions = { d ->
                        when (val raw = d.data) {
                            is com.yt.App.data.SavingsAlarmEntity -> Switch(checked = raw.enabled, onCheckedChange = { on ->
                                scope.launch {
                                    val upd = raw.copy(enabled = on)
                                    dao.upsertSavingsAlarm(upd)
                                    if (on) SavingsAlarmScheduler.schedule(context, upd) else SavingsAlarmScheduler.cancel(context, upd.id)
                                }
                            })
                            is com.yt.App.data.GymAlarmEntity -> Switch(checked = raw.enabled, onCheckedChange = { on ->
                                scope.launch {
                                    val upd = raw.copy(enabled = on)
                                    dao.updateAlarm(upd)
                                    if (on) GymAlarmScheduler.schedule(context, upd) else GymAlarmScheduler.cancel(context, upd.id)
                                }
                            })
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun AppLockGateOverlay(
    app: YtApplication,
    activity: FragmentActivity,
    onUnlocked: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (app.crypto.isBiometricEnabled() && BiometricAuthHelper.isBiometricAvailable(activity)) {
            BiometricAuthHelper.authenticate(
                activity = activity,
                onSuccess = {
                    app.crypto.markUnlockedNow()
                    onUnlocked()
                },
                onError = { /* allow PIN fallback */ }
            )
        }
    }

    val colors = YtTheme.colors
    Surface(
        color = colors.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            YtCard(highlighted = true, modifier = Modifier.widthIn(max = 420.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = colors.primaryContainer,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = colors.primary,
                            modifier = Modifier.padding(14.dp).size(36.dp)
                        )
                    }
                    Text("YT Workspace Locked", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text("Enter your Master PIN or use Biometrics", fontSize = 13.sp, color = colors.textMuted)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it; errorMsg = null },
                        label = { Text("Master PIN / Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    errorMsg?.let {
                        Text(it, color = colors.error, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (app.crypto.verifyMasterPassword(pin)) {
                                    onUnlocked()
                                } else {
                                    errorMsg = "Incorrect PIN / Password"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Unlock") }

                        if (app.crypto.isBiometricEnabled() && BiometricAuthHelper.isBiometricAvailable(activity)) {
                            OutlinedButton(
                                onClick = {
                                    BiometricAuthHelper.authenticate(
                                        activity = activity,
                                        onSuccess = {
                                            app.crypto.markUnlockedNow()
                                            onUnlocked()
                                        },
                                        onError = { msg -> errorMsg = msg }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Biometric") }
                        }
                    }
                }
            }
        }
    }
}
