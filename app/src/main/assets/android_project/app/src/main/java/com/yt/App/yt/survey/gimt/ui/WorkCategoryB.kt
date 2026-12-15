package com.yt.App.yt.survey.gimt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.calculation.EstimationMode
import com.yt.App.yt.survey.gimt.calculation.EstimationWorkItem

@Composable
fun WorkCategoryB(
    items: List<EstimationWorkItem>,
    displayAmounts: List<String>,
    subtotalFormatted: String,
    mode: EstimationMode,
    onTitleChange: (Int, String) -> Unit,
    onAmountChange: (Int, String) -> Unit
) {
    var focusedIdx by remember { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = "ለ/ከመሰረት መዋቅር በላይ",
            style = gimtOrangeGlowStyle(fontSize = 13.sp),
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )

        items.take(9).forEachIndexed { idx, item ->
            val raw = displayAmounts.getOrElse(idx) { item.displayAmount }
            val cents = EstimationCalculator.parseToCents(raw)
            val isFocused = focusedIdx == idx
            val shown = when {
                isFocused -> raw
                cents > java.math.BigInteger.ZERO -> EstimationCalculator.formatEtb(EstimationCalculator.parseDecimal(raw))
                mode == EstimationMode.MANUAL -> ""
                else -> raw
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .gimtOrangeUnderline(0.8f)
                        .padding(bottom = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${idx + 1}.",
                        style = gimtOrangeGlowStyle(fontSize = 11.5.sp)
                    )
                    BasicTextField(
                        value = item.title,
                        onValueChange = { onTitleChange(idx, it) },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = gimtOrangeGlowStyle(fontSize = 11.5.sp),
                        modifier = Modifier.weight(1f)
                    )
                }

                GimtStackedWhiteBoxInput(
                    value = shown,
                    onValueChange = {
                        onAmountChange(idx, EstimationCalculator.sanitizeNumericInput(it, 2))
                    },
                    onFocusChange = { foc ->
                        focusedIdx = if (foc) idx else if (focusedIdx == idx) null else focusedIdx
                    },
                    modifier = Modifier.width(128.dp)
                )
            }
        }

        // Subtotal row: ድምር
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .gimtOrangeUnderline(0.8f)
                    .padding(bottom = 2.dp)
            ) {
                Text(
                    text = "ድምር",
                    style = gimtOrangeGlowStyle(fontSize = 12.sp)
                )
            }
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .height(33.dp)
                    .background(GimtPalette.InputFill)
                    .border(1.5.dp, GimtPalette.InputBorderWhite)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = subtotalFormatted,
                    color = Color(0xFFFED7AA),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
