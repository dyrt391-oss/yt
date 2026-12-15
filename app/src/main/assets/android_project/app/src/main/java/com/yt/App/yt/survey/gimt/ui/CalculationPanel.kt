package com.yt.App.yt.survey.gimt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.yt.survey.gimt.calculation.ComputedEstimationResult
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.calculation.EstimationMode
import java.math.BigDecimal

@Composable
fun CalculationPanel(
    computed: ComputedEstimationResult,
    mode: EstimationMode,
    manualTotalInput: String,
    percentageText: String,
    onManualTotalInputChange: (String) -> Unit,
    onSelectPercentage: (Int) -> Unit,
    onPercentageInputChange: (String) -> Unit,
    onPrintPdf: () -> Unit,
    onExportPdf: () -> Unit,
    onSaveToPdfForms: () -> Unit,
    busyPdf: Boolean
) {
    var totalFocused by remember { mutableStateOf(false) }

    val totalDisplayVal = when {
        totalFocused -> if (mode == EstimationMode.MANUAL) {
            manualTotalInput
        } else if (computed.totalSum > BigDecimal.ZERO) {
            computed.totalSum.toPlainString()
        } else {
            ""
        }
        computed.totalSum > BigDecimal.ZERO -> computed.totalSumFormatted
        else -> ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Split Header: White Pill + Choose land value
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .weight(1.05f)
                    .padding(end = 8.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "ጠቅላላ ግምት × የመሬት ዋጋ%",
                        color = Color(0xFF09090B),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Total sum×land value%",
                        color = Color(0xFF18181B),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                }
            }

            PercentageSelector(
                selectedPercentage = percentageText,
                onSelectPercentage = onSelectPercentage,
                modifier = Modifier.weight(0.95f)
            )
        }

        // Light Sage-Green Result Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(
                                GimtPalette.GreenCardTop,
                                GimtPalette.GreenCardMid,
                                GimtPalette.GreenCardBot
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Line 1: ➤ [ Editable Total ] × [ Editable % ] %
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "➤",
                        color = GimtPalette.OrangeGlow,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    BasicTextField(
                        value = totalDisplayVal,
                        onValueChange = {
                            onManualTotalInputChange(EstimationCalculator.sanitizeNumericInput(it, 2))
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFF09090B)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(
                            color = Color(0xFF09090B),
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                            .gimtDashedUnderline()
                            .onFocusChanged { totalFocused = it.isFocused }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterEnd) {
                                if (totalDisplayVal.isEmpty()) {
                                    Text("0.00", color = Color(0xFF475569), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                }
                                inner()
                            }
                        }
                    )

                    Text(
                        text = "×",
                        color = GimtPalette.OrangeGlow,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )

                    BasicTextField(
                        value = percentageText,
                        onValueChange = {
                            onPercentageInputChange(EstimationCalculator.sanitizeNumericInput(it, 2))
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFF09090B)),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(
                            color = Color(0xFF09090B),
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier
                            .width(56.dp)
                            .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                            .gimtDashedUnderline()
                            .padding(horizontal = 5.dp, vertical = 3.dp)
                    )

                    Text(
                        text = "%",
                        color = GimtPalette.OrangeGlow,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }

                // Line 2: = [ Numeric Result ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "=",
                        color = GimtPalette.OrangeGlow,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .gimtDashedUnderline()
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = "${computed.finalResultFormatted} ብር",
                            color = Color(0xFF09090B),
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                }

                // Line 3: በፊደል= [ Amharic Words Result ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "በፊደል=",
                        color = GimtPalette.OrangeGlow,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .gimtDashedUnderline()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = computed.finalResultAmharicWords,
                            color = Color(0xFF09090B),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // Bottom Rounded Blue Capsule Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            GimtPalette.BlueBarStart,
                            GimtPalette.BlueBarMid,
                            GimtPalette.BlueBarEnd
                        )
                    ),
                    RoundedCornerShape(999.dp)
                )
                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Print pdf",
                style = gimtOrangeGlowStyle(fontSize = 14.sp),
                modifier = Modifier
                    .clickable(enabled = !busyPdf) { onPrintPdf() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = if (busyPdf) "export..." else "export pdf",
                style = gimtOrangeGlowStyle(fontSize = 14.sp),
                modifier = Modifier
                    .clickable(enabled = !busyPdf) { onExportPdf() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = "ወደ ቅፅ ላክ",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(enabled = !busyPdf) { onSaveToPdfForms() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
