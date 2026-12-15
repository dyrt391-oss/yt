package com.yt.App.yt.survey.gimt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun PercentageSelector(
    selectedPercentage: String,
    onSelectPercentage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeNum = selectedPercentage.replace(",", "").trim().toDoubleOrNull()

    @Composable
    fun PctChip(pct: Int, label: String = "$pct%") {
        val isActive = activeNum != null && abs(activeNum - pct) < 0.0001
        Box(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(6.dp))
                .background(
                    color = if (isActive) GimtPalette.OrangeGlow else Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp)
                )
                .border(
                    BorderStroke(1.dp, if (isActive) Color.White else Color.White.copy(alpha = 0.25f)),
                    RoundedCornerShape(6.dp)
                )
                .clickable { onSelectPercentage(pct) }
                .padding(horizontal = 7.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (isActive) Color.Black else GimtPalette.OrangeLine,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp
            )
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Choose land value",
            style = gimtOrangeGlowStyle(fontSize = 11.5.sp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (1..4).forEach { PctChip(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (5..8).forEach { PctChip(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            PctChip(9)
            PctChip(10, "10%...")
        }
    }
}
