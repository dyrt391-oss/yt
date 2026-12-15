package com.yt.App.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class YtUserSettings(
    val darkTheme: Boolean = true,
    val accentKey: String = "GOLD", // GOLD | TEAL | EMERALD | SAPPHIRE | CRIMSON
    val fontScale: Float = 1.0f, // 0.9f .. 1.25f
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultRouteName: String = "ROOT",
    val languageMode: String = "AM_EN",
    val autoBackupEnabled: Boolean = false,
    val sensitiveClipboardGuard: Boolean = true,
    val defaultViewMode: String = "GRID", // GRID | LIST | DETAILED | SMALL_THUMB | LARGE_THUMB
    val interfaceDensity: String = "COMFORTABLE", // COMFORTABLE | COMPACT
    val teleprompterSpeed: Float = 1.0f,
    val teleprompterFontSp: Int = 30,
    val teleprompterAutoPause: Boolean = true,
    val recordingQuality: String = "STUDIO_WAV", // STUDIO_WAV | STANDARD_M4A
    val dailyUserName: String = "",
    val workspaceTitle: String = "Survey, Yibe & YouTube",
    val defaultCalendarMode: String = "ETHIOPIAN", // ETHIOPIAN | GREGORIAN
    val preferredCurrency: String = "ETB", // ETB | USD | EUR
    val alarmSnoozeMinutes: Int = 5, // 5 | 10 | 15
    val themePreset: String = "PREMIUM_GOLD",
    val designPattern: String = "PREMIUM_LUXURY",
    val gridColumns: Int = 2,
    val cornerRadiusDp: Int = 16,
    val customPrimaryHex: String = "",
    val customBgHex: String = "",
    val moduleOverridesJson: String = "{}"
)

class KeystoreCryptoManager(private val context: Context) {

    private val alias = "yt_vault_aes256_key"
    private val prefs = context.getSharedPreferences("yt_security_prefs", Context.MODE_PRIVATE)
    private val uiPrefs = context.getSharedPreferences("yt_user_settings_prefs", Context.MODE_PRIVATE)

    @Volatile
    private var lastUnlockEpochMs: Long = 0L

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            plaintext
        }
    }

    fun decrypt(ciphertextBase64: String): String {
        if (ciphertextBase64.isEmpty()) return ""
        return try {
            val combined = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            if (combined.size <= 12) return ciphertextBase64
            val iv = combined.copyOfRange(0, 12)
            val encrypted = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(encrypted)
            String(plain, Charsets.UTF_8)
        } catch (_: Exception) {
            ciphertextBase64
        }
    }

    fun encryptWithPassphrase(plaintext: String, passphrase: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val keyBytes = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val packet = ByteArray(salt.size + iv.size + cipherBytes.size)
        System.arraycopy(salt, 0, packet, 0, 16)
        System.arraycopy(iv, 0, packet, 16, 12)
        System.arraycopy(cipherBytes, 0, packet, 28, cipherBytes.size)
        return Base64.encodeToString(packet, Base64.NO_WRAP)
    }

    fun decryptWithPassphrase(encryptedBase64: String, passphrase: String): String {
        val packet = Base64.decode(encryptedBase64, Base64.NO_WRAP)
        require(packet.size > 28) { "Invalid encrypted backup format" }
        val salt = packet.copyOfRange(0, 16)
        val iv = packet.copyOfRange(16, 28)
        val cipherBytes = packet.copyOfRange(28, packet.size)
        val keyBytes = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(cipherBytes)
        return String(plain, Charsets.UTF_8)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): ByteArray {
        var acc = sha256(salt + passphrase.toByteArray(Charsets.UTF_8))
        repeat(1500) {
            acc = sha256(acc + salt)
        }
        return acc.copyOfRange(0, 32)
    }

    // --- App Lock, PIN & Biometrics ---
    fun isMasterPasswordConfigured(): Boolean = prefs.contains("master_hash")

    fun setMasterPassword(password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = sha256(salt + password.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("master_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("master_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .putBoolean("app_lock_enabled", true)
            .apply()
        markUnlockedNow()
    }

    fun verifyMasterPassword(password: String): Boolean {
        val saltB64 = prefs.getString("master_salt", null) ?: return false
        val hashB64 = prefs.getString("master_hash", null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val actual = sha256(salt + password.toByteArray(Charsets.UTF_8))
        val matched = MessageDigest.isEqual(expected, actual)
        if (matched) markUnlockedNow()
        return matched
    }

    fun isAppLockEnabled(): Boolean =
        prefs.getBoolean("app_lock_enabled", false) && isMasterPasswordConfigured()

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("app_lock_enabled", enabled).apply()
    }

    fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", true)

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("biometric_enabled", enabled).apply()
    }

    fun markUnlockedNow() {
        lastUnlockEpochMs = System.currentTimeMillis()
    }

    fun forceLockSession() {
        lastUnlockEpochMs = 0L
    }

    fun shouldRequireUnlock(): Boolean {
        if (!isAppLockEnabled()) return false
        if (lastUnlockEpochMs == 0L) return true
        val timeoutMs = getAutoLockMinutes().coerceAtLeast(1) * 60_000L
        return (System.currentTimeMillis() - lastUnlockEpochMs) > timeoutMs
    }

    fun getAutoLockMinutes(): Int = prefs.getInt("auto_lock_minutes", 5)

    fun setAutoLockMinutes(minutes: Int) {
        prefs.edit().putInt("auto_lock_minutes", minutes.coerceIn(1, 120)).apply()
    }

    fun clearAllSecurityPrefs() {
        prefs.edit().clear().apply()
        lastUnlockEpochMs = 0L
    }

    // --- Clipboard Guard ---
    fun copyToClipboard(label: String, text: String, isSensitive: Boolean = false) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
    }

    // --- User Settings & Personalization ---
    fun getUserSettings(): YtUserSettings = YtUserSettings(
        darkTheme = uiPrefs.getBoolean("dark_theme", true),
        accentKey = uiPrefs.getString("accent_key", "GOLD") ?: "GOLD",
        fontScale = uiPrefs.getFloat("font_scale", 1.0f).coerceIn(0.9f, 1.25f),
        animationsEnabled = uiPrefs.getBoolean("animations_enabled", true),
        hapticsEnabled = uiPrefs.getBoolean("haptics_enabled", true),
        defaultRouteName = uiPrefs.getString("default_route", "ROOT") ?: "ROOT",
        languageMode = uiPrefs.getString("language_mode", "AM_EN") ?: "AM_EN",
        autoBackupEnabled = uiPrefs.getBoolean("auto_backup", false),
        sensitiveClipboardGuard = uiPrefs.getBoolean("sensitive_clip", true),
        defaultViewMode = uiPrefs.getString("default_view_mode", "GRID") ?: "GRID",
        interfaceDensity = uiPrefs.getString("interface_density", "COMFORTABLE") ?: "COMFORTABLE",
        teleprompterSpeed = uiPrefs.getFloat("tp_speed", 1.0f).coerceIn(0.5f, 3.0f),
        teleprompterFontSp = uiPrefs.getInt("tp_font_sp", 30).coerceIn(18, 56),
        teleprompterAutoPause = uiPrefs.getBoolean("tp_autopause", true),
        recordingQuality = uiPrefs.getString("rec_quality", "STUDIO_WAV") ?: "STUDIO_WAV",
        dailyUserName = uiPrefs.getString("daily_user_name", "") ?: "",
        workspaceTitle = uiPrefs.getString("workspace_title", "Survey, Yibe & YouTube") ?: "Survey, Yibe & YouTube",
        defaultCalendarMode = uiPrefs.getString("default_calendar_mode", "ETHIOPIAN") ?: "ETHIOPIAN",
        preferredCurrency = uiPrefs.getString("preferred_currency", "ETB") ?: "ETB",
        alarmSnoozeMinutes = uiPrefs.getInt("alarm_snooze_min", 5).coerceIn(5, 15),
        themePreset = uiPrefs.getString("theme_preset", "PREMIUM_GOLD") ?: "PREMIUM_GOLD",
        designPattern = uiPrefs.getString("design_pattern", "PREMIUM_LUXURY") ?: "PREMIUM_LUXURY",
        gridColumns = uiPrefs.getInt("grid_columns", 2).coerceIn(1, 4),
        cornerRadiusDp = uiPrefs.getInt("corner_radius_dp", 16).coerceIn(4, 24),
        customPrimaryHex = uiPrefs.getString("custom_primary_hex", "") ?: "",
        customBgHex = uiPrefs.getString("custom_bg_hex", "") ?: "",
        moduleOverridesJson = uiPrefs.getString("module_overrides_json", "{}") ?: "{}"
    )

    fun saveUserSettings(settings: YtUserSettings) {
        uiPrefs.edit()
            .putBoolean("dark_theme", settings.darkTheme)
            .putString("accent_key", settings.accentKey)
            .putFloat("font_scale", settings.fontScale.coerceIn(0.9f, 1.25f))
            .putBoolean("animations_enabled", settings.animationsEnabled)
            .putBoolean("haptics_enabled", settings.hapticsEnabled)
            .putString("default_route", settings.defaultRouteName)
            .putString("language_mode", settings.languageMode)
            .putBoolean("auto_backup", settings.autoBackupEnabled)
            .putBoolean("sensitive_clip", settings.sensitiveClipboardGuard)
            .putString("default_view_mode", settings.defaultViewMode)
            .putString("interface_density", settings.interfaceDensity)
            .putFloat("tp_speed", settings.teleprompterSpeed.coerceIn(0.5f, 3.0f))
            .putInt("tp_font_sp", settings.teleprompterFontSp.coerceIn(18, 56))
            .putBoolean("tp_autopause", settings.teleprompterAutoPause)
            .putString("rec_quality", settings.recordingQuality)
            .putString("daily_user_name", settings.dailyUserName)
            .putString("workspace_title", settings.workspaceTitle.ifBlank { "Survey, Yibe & YouTube" })
            .putString("default_calendar_mode", settings.defaultCalendarMode)
            .putString("preferred_currency", settings.preferredCurrency)
            .putInt("alarm_snooze_min", settings.alarmSnoozeMinutes.coerceIn(5, 15))
            .putString("theme_preset", settings.themePreset.ifBlank { "PREMIUM_GOLD" })
            .putString("design_pattern", settings.designPattern.ifBlank { "PREMIUM_LUXURY" })
            .putInt("grid_columns", settings.gridColumns.coerceIn(1, 4))
            .putInt("corner_radius_dp", settings.cornerRadiusDp.coerceIn(4, 24))
            .putString("custom_primary_hex", settings.customPrimaryHex.trim())
            .putString("custom_bg_hex", settings.customBgHex.trim())
            .putString("module_overrides_json", settings.moduleOverridesJson.ifBlank { "{}" })
            .apply()
    }

    // --- Route Restoration & Recently Opened ---
    fun getLastRouteName(): String = uiPrefs.getString("last_route", "") ?: ""

    fun setLastRouteName(routeName: String) {
        uiPrefs.edit().putString("last_route", routeName).apply()
    }

    fun getRecentRoutes(): List<String> {
        val raw = uiPrefs.getString("recent_routes", "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(8)
    }

    fun recordRecentRoute(routeName: String) {
        if (routeName == "ROOT") return
        val updated = (listOf(routeName) + getRecentRoutes().filterNot { it == routeName }).take(8)
        uiPrefs.edit().putString("recent_routes", updated.joinToString(",")).apply()
    }

    // --- Search History ---
    fun getSearchHistory(): List<String> {
        return try {
            val arr = JSONArray(uiPrefs.getString("search_history_json", "[]") ?: "[]")
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + getSearchHistory().filterNot { it.equals(clean, ignoreCase = true) }).take(12)
        uiPrefs.edit().putString("search_history_json", JSONArray(updated).toString()).apply()
    }

    fun clearSearchHistory() {
        uiPrefs.edit().putString("search_history_json", "[]").apply()
    }

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)
}
