package com.yt.App.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class YtPalette(
    val isDark: Boolean,
    val accentKey: String,
    val primary: Color,
    val primaryBright: Color,
    val primaryContainer: Color,
    val onPrimary: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val onBackground: Color,
    val onSurface: Color,
    val textMuted: Color,
    val border: Color,
    val borderStrong: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val selectedBg: Color,
    val themePreset: String = "PREMIUM_GOLD",
    val designPattern: String = "PREMIUM_LUXURY",
    val cornerRadiusDp: Int = 16
)

fun parseHexColorOrNull(raw: String): Color? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    val parsed = clean.toLongOrNull(16) ?: return null
    val argb = if (clean.length == 6) (0xFF000000L or parsed) else parsed
    return Color(argb.toInt())
}

private data class AccentSpec(
    val lightPrimary: Color,
    val lightBright: Color,
    val lightContainer: Color,
    val lightOnPrimary: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkBright: Color,
    val darkContainer: Color,
    val darkOnPrimary: Color,
    val darkOnContainer: Color
)

private fun accentSpecFor(key: String): AccentSpec = when (key.uppercase()) {
    "EMERALD" -> AccentSpec(
        lightPrimary = Color(0xFF047857),
        lightBright = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightOnContainer = Color(0xFF064E3B),
        darkPrimary = Color(0xFF10B981),
        darkBright = Color(0xFF34D399),
        darkContainer = Color(0xFF064E3B),
        darkOnPrimary = Color(0xFF022C22),
        darkOnContainer = Color(0xFFA7F3D0)
    )
    "SAPPHIRE" -> AccentSpec(
        lightPrimary = Color(0xFF1D4ED8),
        lightBright = Color(0xFF2563EB),
        lightContainer = Color(0xFFDBEAFE),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightOnContainer = Color(0xFF1E3A8A),
        darkPrimary = Color(0xFF3B82F6),
        darkBright = Color(0xFF60A5FA),
        darkContainer = Color(0xFF1E3A8A),
        darkOnPrimary = Color(0xFFFFFFFF),
        darkOnContainer = Color(0xFFBFDBFE)
    )
    "CRIMSON" -> AccentSpec(
        lightPrimary = Color(0xFFB91C1C),
        lightBright = Color(0xFFDC2626),
        lightContainer = Color(0xFFFEE2E2),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightOnContainer = Color(0xFF7F1D1D),
        darkPrimary = Color(0xFFEF4444),
        darkBright = Color(0xFFF87171),
        darkContainer = Color(0xFF7F1D1D),
        darkOnPrimary = Color(0xFFFFFFFF),
        darkOnContainer = Color(0xFFFECACA)
    )
    "GOLD" -> AccentSpec(
        lightPrimary = Color(0xFF9A6B16),
        lightBright = Color(0xFFB47E1E),
        lightContainer = Color(0xFFFEF3C7),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightOnContainer = Color(0xFF451A03),
        darkPrimary = Color(0xFFC8AA6E),
        darkBright = Color(0xFFF2E8D5),
        darkContainer = Color(0xFF2B2418),
        darkOnPrimary = Color(0xFF141414),
        darkOnContainer = Color(0xFFF2E8D5)
    )
    else -> AccentSpec( // "TEAL" default signature theme
        lightPrimary = Color(0xFF0F766E),
        lightBright = Color(0xFF0D9488),
        lightContainer = Color(0xFFCCFBF1),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightOnContainer = Color(0xFF134E4A),
        darkPrimary = Color(0xFF14B8A6),
        darkBright = Color(0xFF2DD4BF),
        darkContainer = Color(0xFF134E4A),
        darkOnPrimary = Color(0xFF042F2E),
        darkOnContainer = Color(0xFF99F6E4)
    )
}

fun buildYtPalette(
    darkTheme: Boolean,
    accentKey: String,
    themePreset: String = "PREMIUM_GOLD",
    designPattern: String = "PREMIUM_LUXURY",
    cornerRadiusDp: Int = 16,
    customPrimaryHex: String = "",
    customBgHex: String = ""
): YtPalette {
    val effectiveAccent = when (themePreset.uppercase()) {
        "BLUE_PROFESSIONAL" -> "SAPPHIRE"
        "EMERALD" -> "EMERALD"
        "ROYAL_PURPLE" -> "SAPPHIRE"
        "AMHARIC_ETHIOPIAN" -> "EMERALD"
        else -> accentKey
    }
    val spec = accentSpecFor(effectiveAccent)
    val parsedPrimary = parseHexColorOrNull(customPrimaryHex)
    val parsedBg = parseHexColorOrNull(customBgHex)
    val presetBgDark = when (themePreset.uppercase()) {
        "BLUE_PROFESSIONAL" -> Color(0xFF0B1528)
        "ROYAL_PURPLE" -> Color(0xFF140E24)
        "AMHARIC_ETHIOPIAN" -> Color(0xFF0D1B14)
        "HIGH_CONTRAST" -> Color(0xFF050505)
        "DARK_PRO" -> Color(0xFF0A0F1A)
        else -> null
    }
    val presetPrimaryDark = when (themePreset.uppercase()) {
        "ROYAL_PURPLE" -> Color(0xFF8B5CF6)
        "AMHARIC_ETHIOPIAN" -> Color(0xFF10B981)
        "HIGH_CONTRAST" -> Color(0xFFFACC15)
        else -> null
    }
    return if (darkTheme) {
        val pri = parsedPrimary ?: presetPrimaryDark ?: spec.darkPrimary
        val isObsidianGold = effectiveAccent.equals("GOLD", ignoreCase = true) && presetBgDark == null
        val baseBg = parsedBg ?: presetBgDark ?: if (isObsidianGold) Color(0xFF141414) else Color(0xFF0F1419)
        YtPalette(
            isDark = true,
            accentKey = effectiveAccent,
            primary = pri,
            primaryBright = parsedPrimary ?: spec.darkBright,
            primaryContainer = spec.darkContainer,
            onPrimary = spec.darkOnPrimary,
            onPrimaryContainer = spec.darkOnContainer,
            secondary = if (isObsidianGold) Color(0xFFF2E8D5) else Color(0xFFCBD5E1),
            onSecondary = if (isObsidianGold) Color(0xFF141414) else Color(0xFF0F172A),
            secondaryContainer = if (isObsidianGold) Color(0xFF262219) else Color(0xFF222C38),
            background = baseBg,
            surface = if (parsedBg != null) parsedBg.copy(alpha = 0.92f) else if (isObsidianGold) Color(0xFF181818) else Color(0xFF171D24),
            surfaceElevated = if (isObsidianGold) Color(0xFF221F18) else Color(0xFF1F2730),
            surfaceSubtle = baseBg,
            onBackground = if (isObsidianGold) Color(0xFFF4EDE1) else Color(0xFFF1F5F9),
            onSurface = if (isObsidianGold) Color(0xFFF4EDE1) else Color(0xFFF1F5F9),
            textMuted = if (isObsidianGold) Color(0xFFB5AB99) else Color(0xFF94A3B8),
            border = if (themePreset.equals("HIGH_CONTRAST", true)) Color(0xFFFACC15).copy(alpha = 0.45f) else if (isObsidianGold) Color(0xFF38332C) else Color(0xFF283340),
            borderStrong = if (isObsidianGold) Color(0x6BC8AA6E) else Color(0xFF3A4758),
            success = Color(0xFF34D399),
            successContainer = Color(0xFF064E3B),
            warning = Color(0xFFFBBF24),
            warningContainer = Color(0xFF451A03),
            error = Color(0xFFF87171),
            errorContainer = Color(0xFF450A0A),
            info = Color(0xFF38BDF8),
            selectedBg = if (isObsidianGold && parsedPrimary == null) Color(0xFF262219) else pri.copy(alpha = 0.16f),
            themePreset = themePreset,
            designPattern = designPattern,
            cornerRadiusDp = cornerRadiusDp
        )
    } else {
        val pri = parsedPrimary ?: when (themePreset.uppercase()) {
            "ROYAL_PURPLE" -> Color(0xFF7C3AED)
            "AMHARIC_ETHIOPIAN" -> Color(0xFF047857)
            else -> spec.lightPrimary
        }
        val baseBg = parsedBg ?: when (themePreset.uppercase()) {
            "BLUE_PROFESSIONAL" -> Color(0xFFEFF6FF)
            "MINIMAL_LIGHT" -> Color(0xFFFAFAFA)
            else -> Color(0xFFF4F7F9)
        }
        YtPalette(
            isDark = false,
            accentKey = effectiveAccent,
            primary = pri,
            primaryBright = parsedPrimary ?: spec.lightBright,
            primaryContainer = spec.lightContainer,
            onPrimary = spec.lightOnPrimary,
            onPrimaryContainer = spec.lightOnContainer,
            secondary = Color(0xFF1E293B),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE2E8F0),
            background = baseBg,
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEFF4F7),
            surfaceSubtle = Color(0xFFF8FAFC),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
            textMuted = Color(0xFF64748B),
            border = Color(0xFFDDE5ED),
            borderStrong = Color(0xFFCBD5E1),
            success = Color(0xFF059669),
            successContainer = Color(0xFFD1FAE5),
            warning = Color(0xFFD97706),
            warningContainer = Color(0xFFFEF3C7),
            error = Color(0xFFDC2626),
            errorContainer = Color(0xFFFEE2E2),
            info = Color(0xFF0284C7),
            selectedBg = pri.copy(alpha = 0.10f),
            themePreset = themePreset,
            designPattern = designPattern,
            cornerRadiusDp = cornerRadiusDp
        )
    }
}

val LocalYtPalette = staticCompositionLocalOf { buildYtPalette(darkTheme = true, accentKey = "GOLD") }

object YtTheme {
    val colors: YtPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalYtPalette.current
}

val YtTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 26.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 21.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium
    )
)

val YtShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun YtAppTheme(
    darkTheme: Boolean,
    accentKey: String,
    animationsEnabled: Boolean = true,
    themePreset: String = "PREMIUM_GOLD",
    designPattern: String = "PREMIUM_LUXURY",
    cornerRadiusDp: Int = 16,
    customPrimaryHex: String = "",
    customBgHex: String = "",
    content: @Composable () -> Unit
) {
    val target = buildYtPalette(
        darkTheme = darkTheme,
        accentKey = accentKey,
        themePreset = themePreset,
        designPattern = designPattern,
        cornerRadiusDp = cornerRadiusDp,
        customPrimaryHex = customPrimaryHex,
        customBgHex = customBgHex
    )
    val dur = if (animationsEnabled) 220 else 0
    val animSpec = tween<Color>(durationMillis = dur)

    val primary by animateColorAsState(target.primary, animSpec, label = "yt_primary")
    val primaryBright by animateColorAsState(target.primaryBright, animSpec, label = "yt_primary_bright")
    val primaryContainer by animateColorAsState(target.primaryContainer, animSpec, label = "yt_primary_cont")
    val onPrimary by animateColorAsState(target.onPrimary, animSpec, label = "yt_on_primary")
    val background by animateColorAsState(target.background, animSpec, label = "yt_bg")
    val surface by animateColorAsState(target.surface, animSpec, label = "yt_surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "yt_surface_elev")
    val surfaceSubtle by animateColorAsState(target.surfaceSubtle, animSpec, label = "yt_surface_sub")
    val onBackground by animateColorAsState(target.onBackground, animSpec, label = "yt_on_bg")
    val onSurface by animateColorAsState(target.onSurface, animSpec, label = "yt_on_surf")
    val textMuted by animateColorAsState(target.textMuted, animSpec, label = "yt_muted")
    val border by animateColorAsState(target.border, animSpec, label = "yt_border")

    val animatedPalette = target.copy(
        primary = primary,
        primaryBright = primaryBright,
        primaryContainer = primaryContainer,
        onPrimary = onPrimary,
        background = background,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceSubtle = surfaceSubtle,
        onBackground = onBackground,
        onSurface = onSurface,
        textMuted = textMuted,
        border = border,
        selectedBg = primary.copy(alpha = if (darkTheme) 0.16f else 0.10f)
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = animatedPalette.primary,
            onPrimary = animatedPalette.onPrimary,
            primaryContainer = animatedPalette.primaryContainer,
            onPrimaryContainer = animatedPalette.onPrimaryContainer,
            secondary = animatedPalette.secondary,
            onSecondary = animatedPalette.onSecondary,
            secondaryContainer = animatedPalette.secondaryContainer,
            background = animatedPalette.background,
            onBackground = animatedPalette.onBackground,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.onSurface,
            surfaceVariant = animatedPalette.surfaceElevated,
            onSurfaceVariant = animatedPalette.textMuted,
            outline = animatedPalette.border,
            outlineVariant = animatedPalette.borderStrong,
            error = animatedPalette.error,
            errorContainer = animatedPalette.errorContainer
        )
    } else {
        lightColorScheme(
            primary = animatedPalette.primary,
            onPrimary = animatedPalette.onPrimary,
            primaryContainer = animatedPalette.primaryContainer,
            onPrimaryContainer = animatedPalette.onPrimaryContainer,
            secondary = animatedPalette.secondary,
            onSecondary = animatedPalette.onSecondary,
            secondaryContainer = animatedPalette.secondaryContainer,
            background = animatedPalette.background,
            onBackground = animatedPalette.onBackground,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.onSurface,
            surfaceVariant = animatedPalette.surfaceElevated,
            onSurfaceVariant = animatedPalette.textMuted,
            outline = animatedPalette.border,
            outlineVariant = animatedPalette.borderStrong,
            error = animatedPalette.error,
            errorContainer = animatedPalette.errorContainer
        )
    }

    val dynamicShapes = Shapes(
        extraSmall = RoundedCornerShape((cornerRadiusDp / 3).coerceIn(2, 10).dp),
        small = RoundedCornerShape((cornerRadiusDp * 2 / 3).coerceIn(4, 16).dp),
        medium = RoundedCornerShape(cornerRadiusDp.coerceIn(4, 22).dp),
        large = RoundedCornerShape(cornerRadiusDp.coerceIn(4, 24).dp),
        extraLarge = RoundedCornerShape((cornerRadiusDp + 4).coerceIn(6, 28).dp)
    )

    CompositionLocalProvider(LocalYtPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = YtTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
