package com.yt.App.yt.survey.gimt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.data.EstimationRecord

@Composable
fun EstimationHistory(
    records: List<EstimationRecord>,
    activeId: Long,
    onOpen: (EstimationRecord) -> Unit,
    onDuplicate: (EstimationRecord) -> Unit,
    onDelete: (EstimationRecord) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<EstimationRecord?>(null) }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = GimtPalette.PanelDark,
            title = { Text("መዝገቡ ይሰረዝ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "\"${item.ownerName.ifBlank { item.documentNumber }}\" በቋሚነት ይሰረዛል።",
                    color = GimtPalette.TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(item)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = Color.White) }
            }
        )
    }

    val filtered = remember(records, search) {
        val q = search.trim()
        if (q.isBlank()) records
        else records.filter { r ->
            r.ownerName.contains(q, ignoreCase = true) ||
                r.address.contains(q, ignoreCase = true) ||
                r.documentNumber.contains(q, ignoreCase = true) ||
                r.houseType.contains(q, ignoreCase = true)
        }
    }

    GimtPanelCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "የተቀመጡ ግምቶች መዝገብ (${records.size})",
                style = gimtOrangeGlowStyle(fontSize = 15.sp)
            )

            GimtWhiteBorderField(
                value = search,
                onValueChange = { search = it },
                label = "በስም / በሰነድ ፈልግ",
                placeholder = "Search..."
            )

            if (filtered.isEmpty()) {
                Text(
                    text = "ምንም የተቀመጠ መዝገብ የለም።",
                    color = GimtPalette.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                filtered.forEach { rec ->
                    val comp = EstimationCalculator.computeEstimation(
                        sectionA = rec.sectionA,
                        sectionB = rec.sectionB,
                        mode = rec.mode,
                        manualTotalInput = rec.manualTotalInput,
                        percentageText = rec.percentageText
                    )
                    val isActive = activeId > 0L && rec.id == activeId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isActive) Color(0x33FF9A2E) else Color.Black.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) GimtPalette.OrangeGlow else Color.White.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.ownerName.ifBlank { "ያልተሰየመ ባለቤት" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${rec.mode.name} · ${comp.percentageFormatted}%",
                                color = GimtPalette.OrangeGlow,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "Total: ${comp.totalSumFormatted} ETB  |  Final: ${comp.finalResultFormatted} ETB",
                            color = GimtPalette.CalcLightGreen,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = comp.finalResultAmharicWords,
                            color = GimtPalette.TextMuted,
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onOpen(rec) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GimtPalette.OrangeGlow,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ክፈት", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onDuplicate(rec) },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text("Copy", color = Color.White, fontSize = 12.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { pendingDelete = rec }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                            }
                        }
                    }
                }
            }
        }
    }
}
