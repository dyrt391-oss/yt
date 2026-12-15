package com.yt.App.yt.survey.gimt.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.data.EstimationRecord

@Composable
fun EstimationForm(
    record: EstimationRecord,
    showExtra: Boolean,
    onChange: (EstimationRecord) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Line 1: አቶ/ወሮ ______________________
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "አቶ/ወሮ",
                style = gimtOrangeGlowStyle(fontSize = 13.sp)
            )
            GimtInlineUnderlineInput(
                value = record.ownerName,
                onValueChange = { onChange(record.copy(ownerName = it)) },
                placeholder = "ሙሉ ስም...",
                modifier = Modifier.weight(1f),
                fontSize = 13.sp
            )
        }

        // Line 2: የስፋት ________ ሜ²  ________ ሜ²
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "የስፋት",
                style = gimtOrangeGlowStyle(fontSize = 13.sp)
            )
            GimtInlineUnderlineInput(
                value = record.landAreaSqM,
                onValueChange = {
                    onChange(record.copy(landAreaSqM = EstimationCalculator.sanitizeNumericInput(it, 2)))
                },
                placeholder = "0",
                isNumeric = true,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(78.dp),
                fontSize = 12.sp
            )
            Text(
                text = "ሜ²",
                style = gimtOrangeGlowStyle(fontSize = 12.sp)
            )
            GimtInlineUnderlineInput(
                value = record.builtAreaSqM,
                onValueChange = {
                    onChange(record.copy(builtAreaSqM = EstimationCalculator.sanitizeNumericInput(it, 2)))
                },
                placeholder = "0",
                isNumeric = true,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(78.dp),
                fontSize = 12.sp
            )
            Text(
                text = "ሜ²",
                style = gimtOrangeGlowStyle(fontSize = 12.sp)
            )
        }

        // Line 3: የሆነ ________ ቤት ማጠቃለያ ዝርዝር ግምት።
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "የሆነ",
                style = gimtOrangeGlowStyle(fontSize = 13.sp)
            )
            GimtInlineUnderlineInput(
                value = record.houseType,
                onValueChange = { onChange(record.copy(houseType = it)) },
                placeholder = "መኖሪያ",
                textAlign = TextAlign.Center,
                modifier = Modifier.width(84.dp),
                fontSize = 12.sp
            )
            Text(
                text = "ቤት ማጠቃለያ ዝርዝር ግምት።",
                style = gimtOrangeGlowStyle(fontSize = 12.sp),
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(visible = showExtra) {
            Column(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GimtWhiteBorderField(
                        value = record.address,
                        onValueChange = { onChange(record.copy(address = it)) },
                        label = "አድራሻ (Address)",
                        placeholder = "ከተማ / ቀበሌ",
                        modifier = Modifier.weight(1f)
                    )
                    GimtWhiteBorderField(
                        value = record.valuatorName,
                        onValueChange = { onChange(record.copy(valuatorName = it)) },
                        label = "ገማች ስም",
                        placeholder = "ሙሉ ስም",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GimtWhiteBorderField(
                        value = record.documentNumber,
                        onValueChange = { onChange(record.copy(documentNumber = it)) },
                        label = "የሰነድ ቁጥር",
                        placeholder = "EST-2026-001",
                        modifier = Modifier.weight(1f)
                    )
                    GimtWhiteBorderField(
                        value = record.estimateDate,
                        onValueChange = { onChange(record.copy(estimateDate = it)) },
                        label = "ቀን (YYYY-MM-DD)",
                        placeholder = "2026-01-01",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
