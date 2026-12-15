package com.yt.App.yt.survey.gimt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object GimtPalette {
    val GrainBgTop = Color(0xFF17191F)
    val GrainBgBottom = Color(0xFF0E1014)
    val PanelDark = Color(0xFF1D2027)
    val PanelDarkAlt = Color(0xFF242832)
    val SheetDark = Color(0xFF141519)
    val InputFill = Color(0xFF121419)
    val InputBorderWhite = Color(0xFFFFFFFF)
    val OrangeGlow = Color(0xFFFF9A2E)
    val OrangeLine = Color(0xFFFFB14A)
    val OrangeGlowShadow = Color(0xCCFF7A00)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFFB3BAC6)
    val ButtonDarkShadow = Color(0xFF000000)

    // Metallic Top Header Banner
    val MetallicTop = Color(0xFF646870)
    val MetallicMid = Color(0xFF8E939C)
    val MetallicBot = Color(0xFF555961)

    // Light Sage/Mint Green Calculation Result Card
    val GreenCardTop = Color(0xFFC1D4C9)
    val GreenCardMid = Color(0xFF9AB4A9)
    val GreenCardBot = Color(0xFF7D9F94)

    // Blue Action Capsule Bar
    val BlueBarStart = Color(0xFF1B7DB4)
    val BlueBarMid = Color(0xFF37A4DC)
    val BlueBarEnd = Color(0xFF1C7FB6)

    // Legacy accents kept for History / Status cards
    val CalcLightGreen = Color(0xFF6EE7B7)
    val CalcLightGreenBright = Color(0xFF34D399)
    val CalcSky = Color(0xFF7DD3FC)
}

fun gimtOrangeGlowStyle(
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold
): TextStyle = TextStyle(
    color = GimtPalette.OrangeLine,
    fontSize = fontSize,
    fontWeight = fontWeight,
    shadow = Shadow(
        color = GimtPalette.OrangeGlowShadow,
        offset = Offset(0f, 0f),
        blurRadius = 10f
    )
)

/**
 * Lightweight dark speckled grain canvas modifier optimized for Android 10 / 3GB RAM.
 */
fun Modifier.speckledDarkBackground(): Modifier = this
    .background(
        Brush.verticalGradient(
            listOf(GimtPalette.GrainBgTop, GimtPalette.GrainBgBottom)
        )
    )
    .drawBehind {
        val step = 22f
        val dotLight = Color.White.copy(alpha = 0.055f)
        val dotOrange = GimtPalette.OrangeGlow.copy(alpha = 0.045f)
        var y = 6f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 8f else 18f
            var col = 0
            while (x < size.width) {
                val color = if ((row + col) % 5 == 0) dotOrange else dotLight
                drawCircle(color = color, radius = 1.2f, center = Offset(x, y))
                x += step
                col++
            }
            y += step
            row++
        }
    }

fun Modifier.gimtOrangeUnderline(alpha: Float = 0.85f): Modifier = this.drawBehind {
    val y = size.height - 1.5f
    drawLine(
        color = GimtPalette.OrangeGlow.copy(alpha = alpha),
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 2.2f
    )
}

fun Modifier.gimtDashedUnderline(color: Color = Color(0xFF111827)): Modifier = this.drawBehind {
    val y = size.height - 2f
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 3f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
    )
}

@Composable
fun GimtPanelCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = GimtPalette.ButtonDarkShadow,
                spotColor = GimtPalette.ButtonDarkShadow
            ),
        shape = RoundedCornerShape(14.dp),
        color = GimtPalette.PanelDark,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Box { content() }
    }
}

@Composable
fun GimtInlineUnderlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false,
    textAlign: TextAlign = TextAlign.Start,
    textColor: Color = Color.White,
    fontSize: TextUnit = 12.sp
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        cursorBrush = SolidColor(GimtPalette.OrangeGlow),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isNumeric) KeyboardType.Decimal else KeyboardType.Text
        ),
        textStyle = TextStyle(
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            fontFamily = if (isNumeric) FontFamily.Monospace else FontFamily.Default,
            textAlign = textAlign
        ),
        modifier = modifier
            .gimtOrangeUnderline(0.85f)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        decorationBox = { inner ->
            Box(
                contentAlignment = when (textAlign) {
                    TextAlign.Center -> Alignment.Center
                    TextAlign.End -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFF6B7280),
                        fontSize = fontSize,
                        textAlign = textAlign
                    )
                }
                inner()
            }
        }
    )
}

@Composable
fun GimtStackedWhiteBoxInput(
    value: String,
    onValueChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "0.00",
    textColor: Color = Color.White
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        cursorBrush = SolidColor(GimtPalette.OrangeGlow),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = TextStyle(
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End
        ),
        modifier = modifier
            .height(33.dp)
            .background(GimtPalette.InputFill)
            .border(1.6.dp, GimtPalette.InputBorderWhite)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .padding(horizontal = 6.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterEnd) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFF52525B),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.End
                    )
                }
                inner()
            }
        }
    )
}

@Composable
fun GimtWhiteBorderField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false,
    suffix: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = GimtPalette.TextMuted, fontSize = 10.sp) },
        placeholder = {
            if (placeholder.isNotBlank()) {
                Text(placeholder, color = Color(0xFF6B7280), fontSize = 12.sp)
            }
        },
        suffix = suffix?.let { s ->
            { Text(s, color = GimtPalette.OrangeGlow, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        },
        singleLine = true,
        textStyle = TextStyle(
            color = GimtPalette.TextPrimary,
            fontSize = 13.sp,
            fontWeight = if (isNumeric) FontWeight.Bold else FontWeight.Medium,
            fontFamily = if (isNumeric) FontFamily.Monospace else FontFamily.Default,
            textAlign = if (isNumeric) TextAlign.End else TextAlign.Start
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isNumeric) KeyboardType.Decimal else KeyboardType.Text
        ),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GimtPalette.InputFill,
            unfocusedContainerColor = GimtPalette.InputFill,
            focusedBorderColor = GimtPalette.OrangeGlow,
            unfocusedBorderColor = GimtPalette.InputBorderWhite,
            focusedTextColor = GimtPalette.TextPrimary,
            unfocusedTextColor = GimtPalette.TextPrimary,
            cursorColor = GimtPalette.OrangeGlow
        ),
        modifier = modifier.fillMaxWidth()
    )
}
