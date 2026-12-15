package com.yt.App.youtube.videoedit

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yt.App.data.YouTubeTextTemplateEntity
import com.yt.App.data.YouTubeVideoProjectEntity
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import java.util.Locale

internal val VeBg: Color @Composable get() = YtTheme.colors.background
internal val VePanel: Color @Composable get() = YtTheme.colors.surface
internal val VeCard: Color @Composable get() = YtTheme.colors.surfaceElevated
internal val VeBorder: Color @Composable get() = YtTheme.colors.border
internal val VeWhite: Color @Composable get() = YtTheme.colors.onSurface
internal val VeMuted: Color @Composable get() = YtTheme.colors.textMuted
internal val VeBlue: Color @Composable get() = YtTheme.colors.info
internal val VePurple: Color @Composable get() = if (YtTheme.colors.isDark) Color(0xFFC084FC) else Color(0xFF7E22CE)
internal val VeGreen: Color @Composable get() = YtTheme.colors.success
internal val VeOrange: Color @Composable get() = if (YtTheme.colors.isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
internal val VeRed: Color @Composable get() = YtTheme.colors.error
internal val VeGold: Color @Composable get() = YtTheme.colors.primary

internal enum class StudioToolTab(val label: String) {
    NONE("None"),
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Text"),
    OVERLAY("Overlay"),
    COLOR("Color"),
    FILTERS("Filters"),
    EFFECTS("Effects"),
    SPEED("Speed"),
    ANIMATE("Animate"),
    BG_MATTE("Cutout"),
    MOTION_TRACK("Track"),
    KEYFRAMES("Keyframes"),
    SECTIONS("Sections")
}

@Composable
internal fun StudioSubToolDrawer(
    activeTool: StudioToolTab,
    state: TimelineState,
    selectedClip: TimelineClip?,
    activeSection: TimelineSection?,
    activeSectionIndex: Int,
    totalSections: Int,
    playheadMs: Long,
    onClose: () -> Unit,
    onSplitAtPlayhead: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReplaceMedia: (String) -> Unit,
    onFreezeFrame: (String) -> Unit,
    onExtractAudioFromVideo: (String) -> Unit,
    onUpdateClip: (String, String?, (TimelineClip) -> TimelineClip) -> Unit,
    onApplySpeedCurve: (String, SpeedCurvePreset) -> Unit,
    onRunMotionTrack: (TimelineClip) -> Unit,
    onBindMotionFollow: (String, String) -> Unit,
    onUpdateAudioMix: (String?, (AudioMixConfig) -> AudioMixConfig) -> Unit,
    onMoveLayerOrder: (String, Int) -> Unit,
    onAddKeyframe: (String, KeyframeProperty, Long, Float, KeyframeEasing) -> Unit,
    onRemoveKeyframe: (String, String) -> Unit,
    onOpenTemplateAdd: () -> Unit,
    onOpenTextAdd: () -> Unit,
    onImportSrt: () -> Unit,
    onExportSrt: () -> Unit = {},
    onOpenStickerAdd: () -> Unit,
    onOpenSectionOverlayPicker: (TimelineSection) -> Unit,
    onImportSectionMainVideo: (String) -> Unit,
    onResizeSection: (String, Long) -> Unit,
    onReorderSection: (String, Int) -> Unit,
    onUpdateSection: (String, String?, (TimelineSection) -> TimelineSection) -> Unit,
    onRenameSection: (String, String) -> Unit = { _, _ -> },
    onDeleteSection: (String) -> Unit = {},
    onMoveClipToSection: (String, String) -> Unit = { _, _ -> },
    onAddNewSection: () -> Unit,
    onStartVoiceover: () -> Unit,
    onOpenSfxDialog: () -> Unit,
    onImportBgMusic: () -> Unit,
    onSetAspectRatio: (AspectRatioOption) -> Unit
) {
    if (activeTool == StudioToolTab.NONE) return
    Surface(
        color = VePanel,
        border = BorderStroke(1.dp, VeGold.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp, max = 210.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activeTool.label.uppercase()} STUDIO" + (selectedClip?.let { " · ${it.name}" } ?: ""),
                    color = VeGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close Tool", tint = VeMuted, modifier = Modifier.size(15.dp))
                }
            }

            Box(Modifier.verticalScroll(rememberScrollState())) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (activeTool) {
                        StudioToolTab.EDIT -> {
                            if (selectedClip == null) {
                                Text("Select a clip on the timeline to Split, Trim, Flip, Crop, Replace, Reverse, or Extract Audio.", color = VeMuted, fontSize = 11.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AspectRatioOption.values().forEach { r ->
                                        FilterChip(selected = state.aspectRatio == r, onClick = { onSetAspectRatio(r) }, label = { Text(r.label, fontSize = 10.sp) })
                                    }
                                }
                            } else {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton(onClick = { onSplitAtPlayhead(selectedClip.id) }) { Text("Split", fontSize = 11.sp) }
                                    FilledTonalButton(onClick = { onDuplicate(selectedClip.id) }) { Text("Copy", fontSize = 11.sp) }
                                    FilledTonalButton(onClick = { onReplaceMedia(selectedClip.id) }) { Text("Replace", fontSize = 11.sp) }
                                    OutlinedButton(onClick = {
                                        onUpdateClip(selectedClip.id, "Rotate 90°") { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) }
                                    }) { Text("Rotate", fontSize = 11.sp) }
                                    FilterChip(
                                        selected = selectedClip.flipHorizontal,
                                        onClick = { onUpdateClip(selectedClip.id, "Flip H") { it.copy(flipHorizontal = !it.flipHorizontal) } },
                                        label = { Text("Mirror", fontSize = 10.sp) }
                                    )
                                    if (selectedClip.trackType == TrackType.VIDEO) {
                                        FilterChip(
                                            selected = selectedClip.reversed,
                                            onClick = { onUpdateClip(selectedClip.id, "Reverse") { it.copy(reversed = !it.reversed) } },
                                            label = { Text("Reverse", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = selectedClip.stabilizeEnabled,
                                            onClick = { onUpdateClip(selectedClip.id, "Stabilize") { it.copy(stabilizeEnabled = !it.stabilizeEnabled) } },
                                            label = { Text("Stabilize", fontSize = 10.sp) }
                                        )
                                        OutlinedButton(onClick = { onFreezeFrame(selectedClip.id) }) { Text("Freeze", fontSize = 10.sp) }
                                        OutlinedButton(onClick = { onExtractAudioFromVideo(selectedClip.id) }) { Text("Extract Audio", fontSize = 10.sp) }
                                    }
                                    Button(
                                        onClick = { onDelete(selectedClip.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VeRed)
                                    ) { Text("Delete", fontSize = 11.sp) }
                                }
                                Text("Crop Inset ${(selectedClip.cropLeft * 100).toInt()}% · Opacity ${(selectedClip.opacity * 100).toInt()}%", color = VeMuted, fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Slider(
                                        value = selectedClip.cropLeft,
                                        onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(cropLeft = v, cropTop = v, cropRight = 1f - v, cropBottom = 1f - v) } },
                                        valueRange = 0f..0.38f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                    Slider(
                                        value = selectedClip.opacity,
                                        onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(opacity = v) } },
                                        valueRange = 0f..1f,
                                        modifier = Modifier.weight(1f).height(24.dp)
                                    )
                                }
                            }
                        }

                        StudioToolTab.AUDIO -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = onImportBgMusic, colors = ButtonDefaults.buttonColors(containerColor = VeGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)) {
                                    Text("+ Music", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(onClick = onOpenSfxDialog, colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)) {
                                    Text("+ SFX", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(onClick = onStartVoiceover, colors = ButtonDefaults.buttonColors(containerColor = VeRed, contentColor = Color.White)) {
                                    Text("Record Mic", fontSize = 11.sp)
                                }
                                FilterChip(
                                    selected = state.audioMix.duckMusicOnVoice,
                                    onClick = {
                                        onUpdateAudioMix("Auto-Duck Music") { it.copy(duckMusicOnVoice = !it.duckMusicOnVoice) }
                                    },
                                    label = { Text("Auto-Duck BG", fontSize = 10.sp) }
                                )
                            }
                            Text(
                                "Mix Master ${(state.audioMix.masterVolume * 100).toInt()}% · Video ${(state.audioMix.videoTrackGain * 100).toInt()}% · BG ${(state.audioMix.bgMusicTrackGain * 100).toInt()}% · SFX ${(state.audioMix.sfxTrackGain * 100).toInt()}%",
                                color = VeMuted,
                                fontSize = 10.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Slider(
                                    value = state.audioMix.masterVolume,
                                    onValueChange = { v -> onUpdateAudioMix(null) { it.copy(masterVolume = v) } },
                                    valueRange = 0f..1.5f,
                                    modifier = Modifier.weight(1f).height(22.dp)
                                )
                                Slider(
                                    value = state.audioMix.bgMusicTrackGain,
                                    onValueChange = { v -> onUpdateAudioMix(null) { it.copy(bgMusicTrackGain = v) } },
                                    valueRange = 0f..1.5f,
                                    modifier = Modifier.weight(1f).height(22.dp)
                                )
                                Slider(
                                    value = state.audioMix.sfxTrackGain,
                                    onValueChange = { v -> onUpdateAudioMix(null) { it.copy(sfxTrackGain = v) } },
                                    valueRange = 0f..1.5f,
                                    modifier = Modifier.weight(1f).height(22.dp)
                                )
                            }
                            if (selectedClip != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FilterChip(
                                        selected = selectedClip.muted,
                                        onClick = { onUpdateClip(selectedClip.id, "Mute") { it.copy(muted = !it.muted) } },
                                        label = { Text(if (selectedClip.muted) "Clip Muted" else "Clip Audio ON", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = selectedClip.fadeInMs > 0L,
                                        onClick = { onUpdateClip(selectedClip.id, "Fade In") { it.copy(fadeInMs = if (it.fadeInMs > 0L) 0L else 1000L) } },
                                        label = { Text("Fade In", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = selectedClip.fadeOutMs > 0L,
                                        onClick = { onUpdateClip(selectedClip.id, "Fade Out") { it.copy(fadeOutMs = if (it.fadeOutMs > 0L) 0L else 1000L) } },
                                        label = { Text("Fade Out", fontSize = 10.sp) }
                                    )
                                    FilterChip(
                                        selected = selectedClip.noiseReductionEnabled,
                                        onClick = { onUpdateClip(selectedClip.id, "Denoise") { it.copy(noiseReductionEnabled = !it.noiseReductionEnabled) } },
                                        label = { Text(if (selectedClip.noiseReductionEnabled) "Denoise ON" else "Denoise", fontSize = 10.sp) }
                                    )
                                    Slider(
                                        value = selectedClip.volume,
                                        onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(volume = v) } },
                                        valueRange = 0f..2f,
                                        modifier = Modifier.weight(1f).height(22.dp)
                                    )
                                }
                            }
                        }

                        StudioToolTab.TEXT -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = onOpenTextAdd, colors = ButtonDefaults.buttonColors(containerColor = VeGold, contentColor = YtTheme.colors.onPrimary)) {
                                    Text("+ Add Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onImportSrt) { Text("Import .SRT", fontSize = 11.sp, color = VeGold) }
                                OutlinedButton(onClick = onExportSrt) { Text("Export .SRT", fontSize = 11.sp, color = VeBlue) }
                                Button(onClick = onOpenTemplateAdd, colors = ButtonDefaults.buttonColors(containerColor = VePurple, contentColor = Color.White)) {
                                    Text("Templates T1–T4", fontSize = 11.sp)
                                }
                            }
                            selectedClip?.textStyle?.let { ts ->
                                OutlinedTextField(
                                    value = ts.text,
                                    onValueChange = { txt -> onUpdateClip(selectedClip.id, null) { it.copy(textStyle = ts.copy(text = txt)) } },
                                    label = { Text("Edit Text / Amharic") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = ts.bold, onClick = { onUpdateClip(selectedClip.id, null) { it.copy(textStyle = ts.copy(bold = !ts.bold)) } }, label = { Text("Bold") })
                                    FilterChip(selected = ts.italic, onClick = { onUpdateClip(selectedClip.id, null) { it.copy(textStyle = ts.copy(italic = !ts.italic)) } }, label = { Text("Italic") })
                                    FilterChip(selected = ts.outlineEnabled, onClick = { onUpdateClip(selectedClip.id, null) { it.copy(textStyle = ts.copy(outlineEnabled = !ts.outlineEnabled)) } }, label = { Text("Outline") })
                                    listOf("#FFFFFF" to "White", "#FFD54F" to "Gold", "#38BDF8" to "Cyan", "#F97316" to "Orange").forEach { (hex, lbl) ->
                                        FilterChip(selected = ts.fontColorHex == hex, onClick = { onUpdateClip(selectedClip.id, null) { it.copy(textStyle = ts.copy(fontColorHex = hex)) } }, label = { Text(lbl, fontSize = 10.sp) })
                                    }
                                }
                            }
                        }

                        StudioToolTab.OVERLAY -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeSection?.let { sec ->
                                    Button(onClick = { onOpenSectionOverlayPicker(sec) }, colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)) {
                                        Text("+ PiP / Media in ${sec.code}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(onClick = onOpenStickerAdd) { Text("+ Stickers / Shapes", fontSize = 11.sp) }
                            }
                            if (selectedClip != null && (selectedClip.trackType == TrackType.OVERLAY || selectedClip.trackType == TrackType.STICKER)) {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("PiP Snap:", color = VeMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterVertically))
                                    listOf(
                                        Triple("Top-R", 0.78f, 0.22f),
                                        Triple("Top-L", 0.22f, 0.22f),
                                        Triple("Bot-R", 0.78f, 0.78f),
                                        Triple("Bot-L", 0.22f, 0.78f),
                                        Triple("Center", 0.50f, 0.50f)
                                    ).forEach { (lbl, px, py) ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                onUpdateClip(selectedClip.id, "PiP $lbl") { it.copy(posX = px, posY = py, scale = 0.65f) }
                                            },
                                            label = { Text(lbl, fontSize = 10.sp) }
                                        )
                                    }
                                    OutlinedButton(onClick = { onMoveLayerOrder(selectedClip.id, -1) }) { Text("Z-", fontSize = 10.sp) }
                                    OutlinedButton(onClick = { onMoveLayerOrder(selectedClip.id, 1) }) { Text("Z+", fontSize = 10.sp) }
                                }
                            }
                        }

                        StudioToolTab.COLOR -> {
                            if (selectedClip == null) {
                                Text("Select a Video or Overlay clip to color-grade Brightness, Contrast, Saturation, Exposure, Warmth, Tint, Sharpness, and Vignette.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                val ca = selectedClip.colorAdjust
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Brightness ${(ca.brightness * 100).toInt()}% · Contrast ${"%.2f".format(Locale.US, ca.contrast)} · Sat ${"%.2f".format(Locale.US, ca.saturation)}", color = VeWhite, fontSize = 10.sp)
                                    Text("Reset", color = VeOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                        onUpdateClip(selectedClip.id, "Reset Color") { it.copy(colorAdjust = ColorAdjustment()) }
                                    })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Slider(value = ca.brightness, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(brightness = v)) } }, valueRange = -0.8f..0.8f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = ca.contrast, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(contrast = v)) } }, valueRange = 0.4f..1.8f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = ca.saturation, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(saturation = v)) } }, valueRange = 0f..2.0f, modifier = Modifier.weight(1f).height(22.dp))
                                }
                                Text("Exposure ${"%.2f".format(Locale.US, ca.exposure)} · Warmth ${"%.2f".format(Locale.US, ca.warmth)} · Sharpness ${(ca.sharpness * 100).toInt()}% · Vignette ${(ca.vignette * 100).toInt()}%", color = VeMuted, fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Slider(value = ca.exposure, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(exposure = v)) } }, valueRange = -0.8f..0.8f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = ca.warmth, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(warmth = v)) } }, valueRange = -0.8f..0.8f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = ca.sharpness, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(sharpness = v)) } }, valueRange = 0f..1f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = ca.vignette, onValueChange = { v -> onUpdateClip(selectedClip.id, null) { it.copy(colorAdjust = ca.copy(vignette = v)) } }, valueRange = 0f..1f, modifier = Modifier.weight(1f).height(22.dp))
                                }
                            }
                        }

                        StudioToolTab.FILTERS -> {
                            if (selectedClip == null) {
                                Text("Select any Video, Template, or Overlay clip to apply Filters & Transitions.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterPreset.values().forEach { fp ->
                                        FilterChip(selected = selectedClip.filter == fp, onClick = { onUpdateClip(selectedClip.id, "Filter ${fp.label}") { it.copy(filter = fp) } }, label = { Text(fp.label, fontSize = 10.sp) })
                                    }
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Transition:", color = VeBlue, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterVertically))
                                    TransitionType.values().forEach { tr ->
                                        FilterChip(selected = selectedClip.transitionIn == tr, onClick = { onUpdateClip(selectedClip.id, "Transition ${tr.label}") { it.copy(transitionIn = tr) } }, label = { Text(tr.label, fontSize = 10.sp) })
                                    }
                                }
                            }
                        }

                        StudioToolTab.EFFECTS -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                EffectType.values().filter { it != EffectType.NONE }.forEach { ef ->
                                    FilterChip(
                                        selected = selectedClip?.effect == ef,
                                        onClick = {
                                            if (selectedClip != null) {
                                                onUpdateClip(selectedClip.id, "Effect ${ef.label}") { it.copy(effect = ef) }
                                            }
                                        },
                                        label = { Text(ef.label, fontSize = 10.sp) }
                                    )
                                }
                            }
                            selectedClip?.let { sc ->
                                Slider(
                                    value = sc.effectIntensity,
                                    onValueChange = { v -> onUpdateClip(sc.id, null) { it.copy(effectIntensity = v) } },
                                    valueRange = 0.1f..1.0f,
                                    modifier = Modifier.height(22.dp)
                                )
                            }
                        }

                        StudioToolTab.SPEED -> {
                            if (selectedClip == null) {
                                Text("Select a Video or Audio clip to apply uniform speed or Speed Curves.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SpeedCurvePreset.values().forEach { preset ->
                                        FilterChip(
                                            selected = selectedClip.speedCurvePreset == preset,
                                            onClick = { onApplySpeedCurve(selectedClip.id, preset) },
                                            label = { Text(preset.label, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                val pts = if (selectedClip.speedCurvePoints.size >= 2) selectedClip.speedCurvePoints
                                else TimelineEngine.defaultPointsForSpeedCurve(selectedClip.speedCurvePreset)
                                val speedDotColor = VeGold
                                val speedLineColor = VeBlue
                                Canvas(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .background(VeCard, RoundedCornerShape(8.dp))
                                ) {
                                    val path = Path()
                                    pts.sortedBy { it.normalizedTime }.forEachIndexed { idx, p ->
                                        val px = p.normalizedTime * size.width
                                        val normS = ((p.speedMult - 0.25f) / 2.75f).coerceIn(0f, 1f)
                                        val py = size.height * (1f - normS * 0.85f) - 4f
                                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                        drawCircle(speedDotColor, radius = 5f, center = Offset(px, py))
                                    }
                                    drawPath(path, color = speedLineColor, style = Stroke(width = 3f))
                                }
                                Text("Base Speed: ${"%.2f".format(Locale.US, selectedClip.speed)}x", color = VeMuted, fontSize = 10.sp)
                                Slider(
                                    value = selectedClip.speed,
                                    onValueChange = { sp -> onUpdateClip(selectedClip.id, null) { it.copy(speed = sp) } },
                                    valueRange = 0.25f..3.0f,
                                    modifier = Modifier.height(22.dp)
                                )
                            }
                        }

                        StudioToolTab.ANIMATE -> {
                            if (selectedClip == null) {
                                Text("Select any Video, Overlay, Sticker, or Text clip to apply In/Out/Combo Animation.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ClipAnimationPreset.values().forEach { anim ->
                                        FilterChip(
                                            selected = selectedClip.clipAnimation == anim,
                                            onClick = { onUpdateClip(selectedClip.id, "Anim ${anim.label}") { it.copy(clipAnimation = anim) } },
                                            label = { Text(anim.label, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                Text("Animation Duration: ${selectedClip.clipAnimDurationMs} ms", color = VeMuted, fontSize = 10.sp)
                                Slider(
                                    value = selectedClip.clipAnimDurationMs.toFloat(),
                                    onValueChange = { d -> onUpdateClip(selectedClip.id, null) { it.copy(clipAnimDurationMs = d.toLong()) } },
                                    valueRange = 150f..2000f,
                                    modifier = Modifier.height(22.dp)
                                )
                            }
                        }

                        StudioToolTab.BG_MATTE -> {
                            if (selectedClip == null) {
                                Text("Select a Video or Overlay clip for Background Removal, Chroma Key, or Masking.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BackgroundRemovalMode.values().forEach { mode ->
                                        FilterChip(
                                            selected = selectedClip.bgRemovalMode == mode,
                                            onClick = {
                                                onUpdateClip(selectedClip.id, "Cutout ${mode.label}") {
                                                    it.copy(
                                                        bgRemovalMode = mode,
                                                        chromaKeyEnabled = mode == BackgroundRemovalMode.CHROMA_KEY
                                                    )
                                                }
                                            },
                                            label = { Text(mode.label, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OverlayMaskShape.values().forEach { ms ->
                                        FilterChip(
                                            selected = selectedClip.maskShape == ms,
                                            onClick = { onUpdateClip(selectedClip.id, "Mask ${ms.label}") { it.copy(maskShape = ms) } },
                                            label = { Text(ms.label, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                if (selectedClip.bgRemovalMode != BackgroundRemovalMode.NONE) {
                                    Slider(
                                        value = selectedClip.bgRemovalStrength,
                                        onValueChange = { s -> onUpdateClip(selectedClip.id, null) { it.copy(bgRemovalStrength = s, chromaKeyTolerance = s) } },
                                        valueRange = 0.08f..0.90f,
                                        modifier = Modifier.height(22.dp)
                                    )
                                }
                            }
                        }

                        StudioToolTab.MOTION_TRACK -> {
                            if (selectedClip == null) {
                                Text("Select a Video clip to auto-track an object, or select Text/Overlay/Sticker to follow a tracked clip.", color = VeMuted, fontSize = 11.sp)
                            } else if (selectedClip.trackType == TrackType.VIDEO || selectedClip.trackType == TrackType.OVERLAY) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { onRunMotionTrack(selectedClip) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VeBlue)
                                    ) {
                                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Auto-Track Subject", fontSize = 11.sp)
                                    }
                                    Text(
                                        if (selectedClip.motionTrackEnabled) "Tracked (${selectedClip.motionTrackPoints.size} frames)" else "Not tracked yet",
                                        color = if (selectedClip.motionTrackEnabled) VeGreen else VeMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (selectedClip != null && (selectedClip.trackType == TrackType.TEXT || selectedClip.trackType == TrackType.STICKER || selectedClip.trackType == TrackType.OVERLAY)) {
                                val trackedSources = state.clips.filter { it.motionTrackEnabled && it.motionTrackPoints.isNotEmpty() && it.id != selectedClip.id }
                                if (trackedSources.isNotEmpty()) {
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = selectedClip.motionFollowClipId.isBlank(),
                                            onClick = { onBindMotionFollow(selectedClip.id, "") },
                                            label = { Text("No Follow", fontSize = 10.sp) }
                                        )
                                        trackedSources.forEach { src ->
                                            FilterChip(
                                                selected = selectedClip.motionFollowClipId == src.id,
                                                onClick = { onBindMotionFollow(selectedClip.id, src.id) },
                                                label = { Text("Follow ${src.name}", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        StudioToolTab.KEYFRAMES -> {
                            if (selectedClip == null) {
                                Text("Select a clip to add Position/Scale/Rotation/Opacity/Volume keyframes at the Playhead.", color = VeMuted, fontSize = 11.sp)
                            } else {
                                var kfEasing by remember { mutableStateOf(KeyframeEasing.SMOOTH) }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Easing:", color = VeMuted, fontSize = 10.sp)
                                    KeyframeEasing.values().forEach { es ->
                                        FilterChip(
                                            selected = kfEasing == es,
                                            onClick = { kfEasing = es },
                                            label = { Text(es.label, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    KeyframeProperty.values().forEach { prop ->
                                        OutlinedButton(onClick = {
                                            val curVal = when (prop) {
                                                KeyframeProperty.POSITION_X -> selectedClip.posX
                                                KeyframeProperty.POSITION_Y -> selectedClip.posY
                                                KeyframeProperty.SCALE -> selectedClip.scale
                                                KeyframeProperty.ROTATION -> selectedClip.rotationDeg
                                                KeyframeProperty.OPACITY -> selectedClip.opacity
                                                KeyframeProperty.VOLUME -> selectedClip.volume
                                                KeyframeProperty.TEXT_POSITION -> selectedClip.posY
                                                KeyframeProperty.TEXT_SIZE -> (selectedClip.textStyle?.fontSizeSp ?: 32).toFloat()
                                            }
                                            onAddKeyframe(selectedClip.id, prop, playheadMs, curVal, kfEasing)
                                        }) { Text("+ ${prop.label}", fontSize = 10.sp) }
                                    }
                                }
                                if (selectedClip.keyframes.isNotEmpty()) {
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        selectedClip.keyframes.forEach { kf ->
                                            FilterChip(
                                                selected = true,
                                                onClick = { onRemoveKeyframe(selectedClip.id, kf.id) },
                                                label = { Text("${kf.property.label} (${kf.easing.label}) @ ${kf.relativeTimeMs / 1000f}s ✕", fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        StudioToolTab.SECTIONS -> {
                            activeSection?.let { sec ->
                                var secNameDraft by remember(sec.id, sec.code) { mutableStateOf(sec.code) }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(onClick = { onImportSectionMainVideo(sec.id) }, colors = ButtonDefaults.buttonColors(containerColor = VeBlue)) {
                                        Text("+ Video (${sec.code})", fontSize = 11.sp)
                                    }
                                    Button(onClick = { onOpenSectionOverlayPicker(sec) }, colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)) {
                                        Text("+ Overlay (${sec.code})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(onClick = { onResizeSection(sec.id, sec.durationMs + 10_000L) }) { Text("+10s Ripple", fontSize = 10.sp) }
                                    OutlinedButton(enabled = sec.durationMs > 12_000L, onClick = { onResizeSection(sec.id, sec.durationMs - 10_000L) }) { Text("-10s Ripple", fontSize = 10.sp) }
                                    OutlinedButton(enabled = activeSectionIndex > 0, onClick = { onReorderSection(sec.id, activeSectionIndex - 1) }) { Text("◀ Move", fontSize = 10.sp) }
                                    OutlinedButton(enabled = activeSectionIndex < totalSections - 1, onClick = { onReorderSection(sec.id, activeSectionIndex + 1) }) { Text("Move ▶", fontSize = 10.sp) }
                                    OutlinedButton(onClick = onAddNewSection) { Text("+ SE${totalSections + 1}", fontSize = 10.sp, color = VeGold) }
                                    if (totalSections > 1) {
                                        Button(onClick = { onDeleteSection(sec.id) }, colors = ButtonDefaults.buttonColors(containerColor = VeRed)) {
                                            Text("Del ${sec.code}", fontSize = 10.sp)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = secNameDraft,
                                        onValueChange = { secNameDraft = it },
                                        label = { Text("Rename Section") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = { onRenameSection(sec.id, secNameDraft) }) { Text("Rename", fontSize = 10.sp, color = VeGold) }
                                }
                                if (selectedClip != null) {
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Move Clip To:", color = VeMuted, fontSize = 10.sp)
                                        state.sections.sortedBy { it.startMs }.forEach { targetS ->
                                            FilterChip(
                                                selected = selectedClip.sectionId == targetS.id,
                                                onClick = { onMoveClipToSection(selectedClip.id, targetS.id) },
                                                label = { Text(targetS.code, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                                Text("Base Zoom ${"%.2f".format(Locale.US, sec.baseVideoZoom)}x · Overlay Zoom ${"%.2f".format(Locale.US, sec.overlayZoom)}x", color = VeMuted, fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Slider(value = sec.baseVideoZoom, onValueChange = { z -> onUpdateSection(sec.id, null) { it.copy(baseVideoZoom = z) } }, valueRange = 0.5f..3.0f, modifier = Modifier.weight(1f).height(22.dp))
                                    Slider(value = sec.overlayZoom, onValueChange = { z -> onUpdateSection(sec.id, null) { it.copy(overlayZoom = z) } }, valueRange = 0.5f..3.0f, modifier = Modifier.weight(1f).height(22.dp))
                                }
                            }
                        }

                        StudioToolTab.NONE -> {}
                    }
                }
            }
        }
    }
}

@Composable
internal fun MediaAssetManagerDialog(
    state: TimelineState,
    onDismiss: () -> Unit,
    onRelinkAsset: (oldUri: String) -> Unit,
    onJumpToAsset: (uri: String) -> Unit
) {
    val context = LocalContext.current
    val mediaConfig by rememberSectionDisplayConfig(sectionKey = "youtube_video_media")
    val assets = remember(state.clips) { TimelineEngine.collectMediaAssets(state) }
    val assetItems = remember(assets) {
        assets.map { asset ->
            GlobalDisplayItem(
                data = asset,
                id = "vmedia_${asset.uri.hashCode()}",
                title = asset.displayName,
                subtitle = "${asset.clipCount} clip(s) · ${asset.trackLabels.joinToString(", ")}" +
                    if (!asset.existsLocallyOrAccessible) " · Missing file" else "",
                typeLabel = asset.trackLabels.firstOrNull() ?: "Media",
                sizeLabel = "${asset.clipCount} clip(s)",
                sizeSortValue = asset.clipCount.toDouble(),
                dateLabel = if (asset.existsLocallyOrAccessible) "Ready" else "Missing",
                dateSortEpochMs = asset.clipCount.toLong()
            )
        }
    }
    val mediaResult = remember(assetItems, mediaConfig) {
        applyDisplayFilterAndSort(assetItems, mediaConfig)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VePanel,
        title = { Text("YIBE TUBE · Media Manager (${assets.size})", color = VeWhite, fontWeight = FontWeight.Bold) },
        text = {
            if (assets.isEmpty()) {
                Text("No external media assets linked yet. Import video, music, SFX, or images from storage.", color = VeMuted, fontSize = 12.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlobalSectionToolbar(
                        sectionKey = "youtube_video_media",
                        sectionTitle = "Video · Media Manager",
                        config = mediaConfig,
                        visibleCount = mediaResult.visibleItems.size,
                        hiddenCount = mediaResult.hiddenCount,
                        allowMultiSelect = false
                    )
                    GlobalCollectionContainer(
                        result = mediaResult,
                        config = mediaConfig,
                        scrollable = true,
                        modifier = Modifier.heightIn(max = 280.dp),
                        emptyTitle = "No Media Assets Visible",
                        onItemClick = { onJumpToAsset(it.data.uri); onDismiss() },
                        onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "youtube_video_media", it.id) },
                        onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "youtube_video_media", true) },
                        customRowActions = { d ->
                            val asset = d.data
                            TextButton(onClick = { onJumpToAsset(asset.uri); onDismiss() }) { Text("Locate", fontSize = 10.sp, color = VeBlue) }
                            OutlinedButton(onClick = { onRelinkAsset(asset.uri) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                Text("Relink", fontSize = 10.sp, color = VeGold)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = { OutlinedButton(onClick = onDismiss) { Text("Close", color = VeWhite) } }
    )
}

@Composable
internal fun TemplateAddDialog(
    savedTemplates: List<YouTubeTextTemplateEntity>,
    initialKind: TemplateKind?,
    defaultInsertMs: Long,
    onDismiss: () -> Unit,
    onPickBackgroundVideo: (onPicked: (String) -> Unit) -> Unit,
    onPickEnglishFont: (onPicked: (String) -> Unit) -> Unit,
    onPickAmharicFont: (onPicked: (String) -> Unit) -> Unit,
    onSavePreset: (YouTubeTextTemplateEntity) -> Unit,
    onAddTemplateToTimeline: (name: String, insertMs: Long, durationMs: Long, config: TemplateConfig) -> Unit
) {
    var selectedKind by remember { mutableStateOf(initialKind) }
    var presetSlot by remember { mutableStateOf("T1") }
    var titleDraft by remember { mutableStateOf("Text Template T1") }
    var textInput by remember { mutableStateOf("ሰላም · YouTube Chapter") }
    var bgVideoUri by remember { mutableStateOf("") }
    var engFontPath by remember { mutableStateOf("") }
    var amhFontPath by remember { mutableStateOf("") }
    var fontSizeSp by remember { mutableIntStateOf(34) }
    var fontColorHex by remember { mutableStateOf("#FFFFFF") }
    var bgColorHex by remember { mutableStateOf("#CC0B1120") }
    var textPosition by remember { mutableStateOf("CENTER") }
    var textAlignment by remember { mutableStateOf("CENTER") }
    var shadowEnabled by remember { mutableStateOf(true) }
    var outlineEnabled by remember { mutableStateOf(true) }
    var animation by remember { mutableStateOf("FADE_IN") }
    var transition by remember { mutableStateOf(TransitionType.FADE) }
    var insertMinSec by remember { mutableStateOf(TimelineTimeUtil.formatMinSec(defaultInsertMs)) }
    var durationMinSec by remember { mutableStateOf("00:30") }
    var previewShowing by remember { mutableStateOf(false) }

    fun loadSlot(slot: String, kind: TemplateKind) {
        presetSlot = slot
        val found = savedTemplates.firstOrNull { it.presetSlot == slot && it.category == kind.name }
            ?: savedTemplates.firstOrNull { it.presetSlot == slot }
        if (found != null) {
            titleDraft = found.name
            textInput = found.text
            bgVideoUri = found.videoUri
            engFontPath = found.englishFontPath
            amhFontPath = found.amharicFontPath
            fontSizeSp = found.fontSizeSp
            fontColorHex = found.fontColorHex
            bgColorHex = found.backgroundColorHex
            textPosition = found.position
            textAlignment = found.alignment
            shadowEnabled = found.shadowEnabled
            outlineEnabled = found.outlineEnabled
            animation = found.animation
            transition = TransitionType.values().firstOrNull { it.name == found.transition } ?: TransitionType.FADE
            durationMinSec = TimelineTimeUtil.formatMinSec(found.durationMs)
        } else {
            titleDraft = "${kind.label} $slot"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VePanel,
        title = {
            Text(
                selectedKind?.let { "${it.label} Creator" } ?: "TEMPLATE ADD — Select Category",
                color = VeWhite,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (selectedKind == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Templates always live on the independent TEMPLATE track above VIDEO. Choose a category:",
                        color = VeMuted,
                        fontSize = 12.sp
                    )
                    TemplateKind.values().forEach { kind ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = VeCard),
                            border = BorderStroke(1.dp, VePurple)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(kind.label, color = VeWhite, fontWeight = FontWeight.Bold)
                                Button(
                                    onClick = {
                                        selectedKind = kind
                                        loadSlot("T1", kind)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VePurple)
                                ) {
                                    Text("ADD", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                val kind = selectedKind!!
                Column(
                    modifier = Modifier
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("T1", "T2", "T3", "T4").forEach { slot ->
                            FilterChip(
                                selected = presetSlot == slot,
                                onClick = { loadSlot(slot, kind) },
                                label = { Text(slot, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = insertMinSec,
                            onValueChange = { insertMinSec = it },
                            label = { Text("Insert MIN:SEC") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationMinSec,
                            onValueChange = { durationMinSec = it },
                            label = { Text("Duration MIN:SEC") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Template Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text("Text Input (Amharic Unicode / English)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onPickBackgroundVideo { bgVideoUri = it } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (bgVideoUri.isBlank()) "Video (Gallery)" else "Video ✓", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPickEnglishFont { engFontPath = it } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (engFontPath.isBlank()) "Eng Font" else "Eng ✓", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPickAmharicFont { amhFontPath = it } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (amhFontPath.isBlank()) "Amh Font" else "Amh ✓", fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    Text("Font Size: ${fontSizeSp}sp", color = VeMuted, fontSize = 11.sp)
                    Slider(
                        value = fontSizeSp.toFloat(),
                        onValueChange = { fontSizeSp = it.toInt() },
                        valueRange = 16f..64f
                    )

                    Text("Font Color & Background", color = VeMuted, fontSize = 11.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("#FFFFFF" to "White", "#FFD54F" to "Gold", "#38BDF8" to "Cyan", "#F97316" to "Orange", "#22C55E" to "Green").forEach { (hex, lbl) ->
                            FilterChip(selected = fontColorHex == hex, onClick = { fontColorHex = hex }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("#CC0B1120" to "Navy", "#E6141414" to "Black", "#CC311042" to "Purple", "#66000000" to "Tint", "#00000000" to "Clear").forEach { (hex, lbl) ->
                            FilterChip(selected = bgColorHex == hex, onClick = { bgColorHex = hex }, label = { Text(lbl, fontSize = 11.sp) })
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TOP", "CENTER", "BOTTOM").forEach { pos ->
                            FilterChip(selected = textPosition == pos, onClick = { textPosition = pos }, label = { Text(pos, fontSize = 10.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LEFT", "CENTER", "RIGHT").forEach { al ->
                            FilterChip(selected = textAlignment == al, onClick = { textAlignment = al }, label = { Text(al, fontSize = 10.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = shadowEnabled, onClick = { shadowEnabled = !shadowEnabled }, label = { Text("Shadow") })
                        FilterChip(selected = outlineEnabled, onClick = { outlineEnabled = !outlineEnabled }, label = { Text("Outline") })
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NONE", "FADE_IN", "SLIDE_UP", "TYPEWRITER", "POP").forEach { anim ->
                            FilterChip(selected = animation == anim, onClick = { animation = anim }, label = { Text(anim, fontSize = 10.sp) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransitionType.values().take(6).forEach { tr ->
                            FilterChip(selected = transition == tr, onClick = { transition = tr }, label = { Text(tr.label, fontSize = 10.sp) })
                        }
                    }

                    if (previewShowing) {
                        Surface(
                            color = Color(0xFF0E1629),
                            border = BorderStroke(1.dp, VePurple),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(90.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                Text(
                                    textInput.ifBlank { titleDraft },
                                    color = try { Color(android.graphics.Color.parseColor(fontColorHex)) } catch (_: Exception) { Color.White },
                                    fontSize = (fontSizeSp * 0.55f).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedKind != null) {
                val kind = selectedKind!!
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { previewShowing = !previewShowing }) { Text("Preview", color = VeBlue) }
                    OutlinedButton(onClick = {
                        val durMs = (TimelineTimeUtil.parseMinSecToMs(durationMinSec) ?: 5000L).coerceAtLeast(500L)
                        onSavePreset(
                            YouTubeTextTemplateEntity(
                                id = savedTemplates.firstOrNull { it.presetSlot == presetSlot && it.category == kind.name }?.id ?: 0L,
                                presetSlot = presetSlot,
                                name = titleDraft,
                                category = kind.name,
                                videoUri = bgVideoUri,
                                englishFontPath = engFontPath,
                                amharicFontPath = amhFontPath,
                                text = textInput,
                                fontSizeSp = fontSizeSp,
                                fontColorHex = fontColorHex,
                                backgroundColorHex = bgColorHex,
                                position = textPosition,
                                alignment = textAlignment,
                                shadowEnabled = shadowEnabled,
                                outlineEnabled = outlineEnabled,
                                animation = animation,
                                transition = transition.name,
                                durationMs = durMs
                            )
                        )
                    }) { Text("Save", color = VeGold) }
                    Button(
                        onClick = {
                            val insertMs = TimelineTimeUtil.parseMinSecToMs(insertMinSec) ?: defaultInsertMs
                            val durMs = (TimelineTimeUtil.parseMinSecToMs(durationMinSec) ?: 5000L).coerceAtLeast(500L)
                            onAddTemplateToTimeline(
                                titleDraft,
                                insertMs,
                                durMs,
                                TemplateConfig(
                                    templateKind = kind,
                                    presetSlot = presetSlot,
                                    backgroundVideoUri = bgVideoUri,
                                    englishFontPath = engFontPath,
                                    amharicFontPath = amhFontPath,
                                    text = textInput,
                                    fontSizeSp = fontSizeSp,
                                    fontColorHex = fontColorHex,
                                    backgroundColorHex = bgColorHex,
                                    textPosition = textPosition,
                                    textAlignment = textAlignment,
                                    shadowEnabled = shadowEnabled,
                                    outlineEnabled = outlineEnabled,
                                    animation = animation,
                                    transition = transition
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VePurple)
                    ) { Text("Add", fontWeight = FontWeight.Bold) }
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close", color = VeWhite) }
        }
    )
}

@Composable
internal fun SfxInsertDialog(
    defaultInsertMs: Long,
    onDismiss: () -> Unit,
    onPickAudioFile: (onPicked: (uri: String, name: String, durMs: Long) -> Unit) -> Unit,
    onAddSfx: (name: String, uri: String, insertMs: Long, durMs: Long) -> Unit
) {
    var name by remember { mutableStateOf("Whoosh / Impact SFX") }
    var uri by remember { mutableStateOf("") }
    var durMs by remember { mutableLongStateOf(2000L) }
    var insertMinSec by remember { mutableStateOf(TimelineTimeUtil.formatMinSec(defaultInsertMs)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VePanel,
        title = { Text("Add Independent SFX", color = VeOrange, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "SFX is placed at your exact MIN:SEC position and NEVER moves automatically when templates are added, extended, or removed.",
                    color = VeMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = {
                        onPickAudioFile { pickedUri, pickedName, pickedDur ->
                            uri = pickedUri
                            name = pickedName
                            durMs = pickedDur.coerceAtLeast(300L)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VeCard)
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null, tint = VeOrange)
                    Spacer(Modifier.width(6.dp))
                    Text(if (uri.isBlank()) "Import SFX from Storage" else "Loaded: $name (${durMs / 1000}s)", color = VeWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedTextField(
                    value = insertMinSec,
                    onValueChange = { insertMinSec = it },
                    label = { Text("Exact Time (MIN:SEC)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("SFX Clip Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ins = TimelineTimeUtil.parseMinSecToMs(insertMinSec) ?: defaultInsertMs
                    onAddSfx(name, uri, ins, durMs)
                },
                colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)
            ) { Text("ADD SFX", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = VeWhite) }
        }
    )
}

@Composable
internal fun SectionOverlayPickerDialog(
    section: TimelineSection,
    onDismiss: () -> Unit,
    onImportMainVideo: () -> Unit,
    onPickVideoOverlay: () -> Unit,
    onPickImageOverlay: () -> Unit,
    onPickGifOverlay: () -> Unit,
    onPickLogoOverlay: () -> Unit,
    onAddTextOverlay: (text: String) -> Unit
) {
    var quickText by remember { mutableStateOf("${section.code} Overlay Title") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VePanel,
        title = {
            Text(
                "${section.code} · Insert Media Overlay (+)",
                color = VeOrange,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Choose what to insert into ${section.label}. Overlays can be moved, resized, cropped, rotated, masked, and chroma-keyed independently.",
                    color = VeMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = { onDismiss(); onPickVideoOverlay() },
                    colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Video Overlay", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onDismiss(); onPickImageOverlay() },
                    colors = ButtonDefaults.buttonColors(containerColor = VeBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Image Overlay")
                }
                Button(
                    onClick = { onDismiss(); onPickGifOverlay() },
                    colors = ButtonDefaults.buttonColors(containerColor = VePurple, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.GifBox, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import GIF / Animation")
                }
                Button(
                    onClick = { onDismiss(); onPickLogoOverlay() },
                    colors = ButtonDefaults.buttonColors(containerColor = VeGold, contentColor = YtTheme.colors.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Logo / Watermark", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onDismiss(); onImportMainVideo() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import Section Main Video (${section.code})", color = VeGold, fontSize = 11.sp)
                }
                HorizontalDivider(color = VeBorder)
                OutlinedTextField(
                    value = quickText,
                    onValueChange = { quickText = it },
                    label = { Text("Or Quick Text Overlay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        if (quickText.isNotBlank()) {
                            onAddTextOverlay(quickText)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Text Overlay to ${section.code}")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close", color = VeWhite) }
        }
    )
}

@Composable
internal fun ClipPropertiesPanel(
    clip: TimelineClip?,
    activeSection: TimelineSection? = null,
    activeSectionIndex: Int = 0,
    totalSections: Int = 4,
    playheadMs: Long,
    aspectRatio: AspectRatioOption,
    onSetAspectRatio: (AspectRatioOption) -> Unit,
    onMoveClip: (String, Long) -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onResizeTemplate: (String, Long) -> Unit,
    onSplitAtPlayhead: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onReplaceMedia: (String) -> Unit,
    onDelete: (String) -> Unit,
    onFreezeFrame: (String) -> Unit,
    onExtractFramePng: () -> Unit,
    onExtractAudioFromVideo: (String) -> Unit,
    onUpdateClip: (String, String?, (TimelineClip) -> TimelineClip) -> Unit,
    onMoveLayerOrder: (String, Int) -> Unit = { _, _ -> },
    onAddKeyframe: (String, KeyframeProperty, Long, Float) -> Unit,
    onRemoveKeyframe: (String, String) -> Unit,
    onResizeSection: (String, Long) -> Unit = { _, _ -> },
    onMoveSection: (String, Long) -> Unit = { _, _ -> },
    onReorderSection: (String, Int) -> Unit = { _, _ -> },
    onUpdateSection: (String, String?, (TimelineSection) -> TimelineSection) -> Unit = { _, _, _ -> },
    onImportSectionMainVideo: (String) -> Unit = {},
    onOpenSectionOverlayPicker: (TimelineSection) -> Unit = {}
) {
    if (clip == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Section & Canvas Inspector", color = VeWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (activeSection != null) {
                var secDurSec by remember(activeSection.id, activeSection.durationMs) {
                    mutableStateOf((activeSection.durationMs / 1000L).toString())
                }
                var secStartInput by remember(activeSection.id, activeSection.startMs) {
                    mutableStateOf(TimelineTimeUtil.formatMinSec(activeSection.startMs))
                }
                Surface(
                    color = VeCard,
                    border = BorderStroke(1.dp, if (activeSection.kind == SectionKind.PLUS_INSERTION) VeOrange else VeBlue),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${activeSection.code} · ${activeSection.kind.label}",
                            color = if (activeSection.kind == SectionKind.PLUS_INSERTION) VeOrange else VeBlue,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Text(
                            "Range: ${TimelineTimeUtil.formatMinSec(activeSection.startMs)} – ${TimelineTimeUtil.formatMinSec(activeSection.endMs)} (Dur ${(activeSection.durationMs / 1000L)}s)",
                            color = VeMuted,
                            fontSize = 11.sp
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onImportSectionMainVideo(activeSection.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = VeBlue),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("+ Main Video", fontSize = 10.sp) }
                            Button(
                                onClick = { onOpenSectionOverlayPicker(activeSection) },
                                colors = ButtonDefaults.buttonColors(containerColor = VeOrange, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("+ Overlay", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = secDurSec,
                                onValueChange = { secDurSec = it },
                                label = { Text("Section Dur (s)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                val sec = secDurSec.toLongOrNull() ?: return@Button
                                onResizeSection(activeSection.id, (sec * 1000L).coerceAtLeast(1000L))
                            }) { Text("Ripple", fontSize = 10.sp) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = secStartInput,
                                onValueChange = { secStartInput = it },
                                label = { Text("Move Start") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = {
                                TimelineTimeUtil.parseMinSecToMs(secStartInput)?.let { onMoveSection(activeSection.id, it) }
                            }) { Text("Move", fontSize = 10.sp, color = VeWhite) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                enabled = activeSectionIndex > 0,
                                onClick = { onReorderSection(activeSection.id, activeSectionIndex - 1) },
                                modifier = Modifier.weight(1f)
                            ) { Text("◀ Reorder", fontSize = 10.sp) }
                            OutlinedButton(
                                enabled = activeSectionIndex < totalSections - 1,
                                onClick = { onReorderSection(activeSection.id, activeSectionIndex + 1) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Reorder ▶", fontSize = 10.sp) }
                        }

                        HorizontalDivider(color = VeBorder)
                        Text(
                            "Independent Zoom · Base Video: ${"%.2f".format(Locale.US, activeSection.baseVideoZoom)}x",
                            color = VeBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Slider(
                            value = activeSection.baseVideoZoom,
                            onValueChange = { z -> onUpdateSection(activeSection.id, null) { it.copy(baseVideoZoom = z) } },
                            valueRange = 0.5f..3.0f
                        )
                        Text(
                            "Independent Zoom · Overlays: ${"%.2f".format(Locale.US, activeSection.overlayZoom)}x",
                            color = VeOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Slider(
                            value = activeSection.overlayZoom,
                            onValueChange = { z -> onUpdateSection(activeSection.id, null) { it.copy(overlayZoom = z) } },
                            valueRange = 0.5f..3.0f
                        )

                        Text("Section Overlay Mask (${activeSection.overlayMaskShape.label}):", color = VePurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OverlayMaskShape.values().forEach { ms ->
                                FilterChip(
                                    selected = activeSection.overlayMaskShape == ms,
                                    onClick = { onUpdateSection(activeSection.id, "Mask ${ms.label}") { it.copy(overlayMaskShape = ms) } },
                                    label = { Text(ms.label, fontSize = 10.sp) }
                                )
                            }
                        }
                        if (activeSection.kind == SectionKind.PLUS_INSERTION) {
                            FilterChip(
                                selected = activeSection.showPlusGuideInEditor,
                                onClick = {
                                    onUpdateSection(activeSection.id, "Toggle + Guide") {
                                        it.copy(showPlusGuideInEditor = !it.showPlusGuideInEditor)
                                    }
                                },
                                label = { Text(if (activeSection.showPlusGuideInEditor) "+ Editor Box ON" else "+ Editor Box OFF", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
            Text("Aspect Ratio:", color = VeGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AspectRatioOption.values().forEach { r ->
                    FilterChip(selected = aspectRatio == r, onClick = { onSetAspectRatio(r) }, label = { Text(r.label) })
                }
            }
        }
        return
    }

    var startInput by remember(clip.id, clip.startMs) { mutableStateOf(TimelineTimeUtil.formatMinSec(clip.startMs)) }
    var durInput by remember(clip.id, clip.durationMs) { mutableStateOf((clip.durationMs / 1000L).toString()) }
    var activeKfProp by remember { mutableStateOf(KeyframeProperty.SCALE) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("${clip.trackType.label} · ${clip.name}", color = VeGold, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Start: ${TimelineTimeUtil.formatMinSecFrame(clip.startMs)} · End: ${TimelineTimeUtil.formatMinSecFrame(clip.endMs)}", color = VeMuted, fontSize = 11.sp)

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(onClick = { onSplitAtPlayhead(clip.id) }) { Text("Split", fontSize = 11.sp) }
            FilledTonalButton(onClick = { onDuplicate(clip.id) }) { Text("Duplicate", fontSize = 11.sp) }
            FilledTonalButton(onClick = { onReplaceMedia(clip.id) }) { Text("Replace", fontSize = 11.sp) }
            Button(
                onClick = { onDelete(clip.id) },
                colors = ButtonDefaults.buttonColors(containerColor = VeRed)
            ) { Text("Delete", fontSize = 11.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = startInput,
                onValueChange = { startInput = it },
                label = { Text("Start MIN:SEC") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                TimelineTimeUtil.parseMinSecToMs(startInput)?.let { onMoveClip(clip.id, it) }
            }) { Text("Move", fontSize = 11.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = durInput,
                onValueChange = { durInput = it },
                label = { Text("Duration (sec)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val sec = durInput.toLongOrNull() ?: return@Button
                val newDur = (sec * 1000L).coerceAtLeast(250L)
                if (clip.trackType == TrackType.TEMPLATE) {
                    onResizeTemplate(clip.id, newDur)
                } else {
                    onTrimClip(clip.id, clip.startMs, clip.startMs + newDur)
                }
            }) { Text("Apply Dur", fontSize = 11.sp) }
        }

        if (clip.trackType == TrackType.VIDEO || clip.trackType == TrackType.STICKER || clip.trackType == TrackType.OVERLAY) {
            HorizontalDivider(color = VeBorder)
            Text("Transform, Mask & Background Removal", color = VeBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (clip.trackType == TrackType.VIDEO) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f to "0.5x Slow", 1.0f to "1.0x", 1.5f to "1.5x", 2.0f to "2.0x Fast").forEach { (sp, lbl) ->
                        FilterChip(
                            selected = clip.speed == sp,
                            onClick = { onUpdateClip(clip.id, "Speed $lbl") { it.copy(speed = sp) } },
                            label = { Text(lbl, fontSize = 10.sp) }
                        )
                    }
                }
                Text("Base Video Zoom: ${"%.2f".format(Locale.US, clip.baseVideoZoom)}x", color = VeBlue, fontSize = 11.sp)
                Slider(
                    value = clip.baseVideoZoom,
                    onValueChange = { z -> onUpdateClip(clip.id, null) { it.copy(baseVideoZoom = z) } },
                    valueRange = 0.5f..3.0f
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = clip.reversed,
                        onClick = { onUpdateClip(clip.id, "Toggle Reverse") { it.copy(reversed = !it.reversed) } },
                        label = { Text("Reverse", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = clip.stabilizeEnabled,
                        onClick = { onUpdateClip(clip.id, "Toggle Stabilize") { it.copy(stabilizeEnabled = !it.stabilizeEnabled) } },
                        label = { Text("Stabilize", fontSize = 10.sp) }
                    )
                    OutlinedButton(onClick = { onFreezeFrame(clip.id) }) { Text("Freeze", fontSize = 10.sp) }
                    OutlinedButton(onClick = onExtractFramePng) { Text("Frame PNG", fontSize = 10.sp) }
                    OutlinedButton(onClick = { onExtractAudioFromVideo(clip.id) }) { Text("Extract Audio", fontSize = 10.sp) }
                }
            }

            if (clip.trackType == TrackType.OVERLAY || clip.trackType == TrackType.STICKER) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Z-Layer ${clip.zIndex}", color = VeOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    OutlinedButton(onClick = { onMoveLayerOrder(clip.id, -1) }) { Text("Back -", fontSize = 10.sp) }
                    OutlinedButton(onClick = { onMoveLayerOrder(clip.id, 1) }) { Text("Front +", fontSize = 10.sp) }
                    FilterChip(
                        selected = clip.clipToSectionRegion,
                        onClick = { onUpdateClip(clip.id, "Toggle Section Region Clip") { it.copy(clipToSectionRegion = !it.clipToSectionRegion) } },
                        label = { Text("Box Clip", fontSize = 10.sp) }
                    )
                }
                Text("Mask Shape (${clip.maskShape.label}):", color = VePurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OverlayMaskShape.values().forEach { ms ->
                        FilterChip(
                            selected = clip.maskShape == ms,
                            onClick = { onUpdateClip(clip.id, "Mask ${ms.label}") { it.copy(maskShape = ms) } },
                            label = { Text(ms.label, fontSize = 10.sp) }
                        )
                    }
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                BackgroundRemovalMode.values().forEach { mode ->
                    FilterChip(
                        selected = clip.bgRemovalMode == mode,
                        onClick = {
                            onUpdateClip(clip.id, "BG ${mode.label}") {
                                it.copy(bgRemovalMode = mode, chromaKeyEnabled = mode == BackgroundRemovalMode.CHROMA_KEY)
                            }
                        },
                        label = { Text(mode.label, fontSize = 10.sp) }
                    )
                }
            }
            if (clip.bgRemovalMode == BackgroundRemovalMode.CHROMA_KEY || clip.chromaKeyEnabled) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("#00FF00" to "Green", "#0000FF" to "Blue", "#FFFFFF" to "White", "#00FFFF" to "Cyan").forEach { (hex, lbl) ->
                        FilterChip(
                            selected = clip.chromaKeyColorHex.equals(hex, ignoreCase = true),
                            onClick = { onUpdateClip(clip.id, "Chroma $lbl") { it.copy(chromaKeyColorHex = hex) } },
                            label = { Text(lbl, fontSize = 10.sp) }
                        )
                    }
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onUpdateClip(clip.id, "Rotate 90") { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) } }) {
                    Text("Rot ${clip.rotationDeg.toInt()}°", fontSize = 10.sp)
                }
                FilterChip(
                    selected = clip.flipHorizontal,
                    onClick = { onUpdateClip(clip.id, "Flip H") { it.copy(flipHorizontal = !it.flipHorizontal) } },
                    label = { Text("Flip H", fontSize = 10.sp) }
                )
                FilterChip(
                    selected = clip.flipVertical,
                    onClick = { onUpdateClip(clip.id, "Flip V") { it.copy(flipVertical = !it.flipVertical) } },
                    label = { Text("Flip V", fontSize = 10.sp) }
                )
            }
            Text("Scale ${"%.2f".format(Locale.US, clip.scale)}x · Opacity ${(clip.opacity * 100).toInt()}%", color = VeMuted, fontSize = 11.sp)
            Slider(value = clip.scale, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(scale = v) } }, valueRange = 0.20f..3.0f)
            Slider(value = clip.opacity, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(opacity = v) } }, valueRange = 0f..1f)
            Text("Position X / Y", color = VeMuted, fontSize = 11.sp)
            Slider(value = clip.posX, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(posX = v) } }, valueRange = 0.05f..0.95f)
            Slider(value = clip.posY, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(posY = v) } }, valueRange = 0.05f..0.95f)

            Text("Crop Inset (${(clip.cropLeft * 100).toInt()}%)", color = VeMuted, fontSize = 11.sp)
            Slider(
                value = clip.cropLeft,
                onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(cropLeft = v, cropTop = v, cropRight = 1f - v, cropBottom = 1f - v) } },
                valueRange = 0f..0.38f
            )
        }

        if (clip.trackType == TrackType.VIDEO || clip.trackType == TrackType.BG_MUSIC || clip.trackType == TrackType.SFX || clip.trackType == TrackType.OVERLAY) {
            HorizontalDivider(color = VeBorder)
            Text("Audio · Vol ${(clip.volume * 100).toInt()}% · Balance ${"%.1f".format(Locale.US, clip.panBalance)}", color = VeGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = clip.muted,
                    onClick = { onUpdateClip(clip.id, "Mute clip") { it.copy(muted = !it.muted) } },
                    label = { Text(if (clip.muted) "Muted" else "Audio ON", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = clip.fadeInMs > 0,
                    onClick = { onUpdateClip(clip.id, "Fade In") { it.copy(fadeInMs = if (it.fadeInMs > 0) 0L else 1000L) } },
                    label = { Text("Fade In 1s", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = clip.fadeOutMs > 0,
                    onClick = { onUpdateClip(clip.id, "Fade Out") { it.copy(fadeOutMs = if (it.fadeOutMs > 0) 0L else 1000L) } },
                    label = { Text("Fade Out 1s", fontSize = 11.sp) }
                )
            }
            Slider(value = clip.volume, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(volume = v) } }, valueRange = 0f..2.0f)
            Slider(value = clip.panBalance, onValueChange = { v -> onUpdateClip(clip.id, null) { it.copy(panBalance = v) } }, valueRange = -1f..1f)
        }

        clip.textStyle?.let { ts ->
            HorizontalDivider(color = VeBorder)
            Text("Text & Caption Style", color = VeGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            OutlinedTextField(
                value = ts.text,
                onValueChange = { txt -> onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(text = txt)) } },
                label = { Text("Text (Amharic / English)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = ts.bold, onClick = { onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(bold = !ts.bold)) } }, label = { Text("B") })
                FilterChip(selected = ts.italic, onClick = { onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(italic = !ts.italic)) } }, label = { Text("I") })
                FilterChip(selected = ts.outlineEnabled, onClick = { onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(outlineEnabled = !ts.outlineEnabled)) } }, label = { Text("Outline") })
                FilterChip(selected = ts.shadowEnabled, onClick = { onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(shadowEnabled = !ts.shadowEnabled)) } }, label = { Text("Shadow") })
            }
            Slider(
                value = ts.fontSizeSp.toFloat(),
                onValueChange = { sz -> onUpdateClip(clip.id, null) { it.copy(textStyle = ts.copy(fontSizeSp = sz.toInt())) } },
                valueRange = 16f..64f
            )
        }

        if (clip.trackType == TrackType.VIDEO || clip.trackType == TrackType.TEMPLATE || clip.trackType == TrackType.EFFECT || clip.trackType == TrackType.OVERLAY) {
            HorizontalDivider(color = VeBorder)
            Text("Filters", color = VePurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPreset.values().forEach { fp ->
                    FilterChip(
                        selected = clip.filter == fp,
                        onClick = { onUpdateClip(clip.id, "Filter ${fp.label}") { it.copy(filter = fp) } },
                        label = { Text(fp.label, fontSize = 10.sp) }
                    )
                }
            }
            Text("Effects", color = VeOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EffectType.values().forEach { ef ->
                    FilterChip(
                        selected = clip.effect == ef,
                        onClick = { onUpdateClip(clip.id, "Effect ${ef.label}") { it.copy(effect = ef) } },
                        label = { Text(ef.label, fontSize = 10.sp) }
                    )
                }
            }
            Text("Transitions & Animations", color = VeBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TransitionType.values().forEach { tr ->
                    FilterChip(
                        selected = clip.transitionIn == tr,
                        onClick = { onUpdateClip(clip.id, "Transition ${tr.label}") { it.copy(transitionIn = tr) } },
                        label = { Text(tr.label, fontSize = 10.sp) }
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClipAnimationPreset.values().forEach { anim ->
                    FilterChip(
                        selected = clip.clipAnimation == anim,
                        onClick = { onUpdateClip(clip.id, "Anim ${anim.label}") { it.copy(clipAnimation = anim) } },
                        label = { Text(anim.label, fontSize = 10.sp) }
                    )
                }
            }
        }

        HorizontalDivider(color = VeBorder)
        Text("Keyframes (${clip.keyframes.size})", color = VeGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyframeProperty.values().forEach { prop ->
                FilterChip(
                    selected = activeKfProp == prop,
                    onClick = { activeKfProp = prop },
                    label = { Text(prop.label, fontSize = 10.sp) }
                )
            }
        }
        Button(
            onClick = {
                val curVal = when (activeKfProp) {
                    KeyframeProperty.POSITION_X -> clip.posX
                    KeyframeProperty.POSITION_Y -> clip.posY
                    KeyframeProperty.SCALE -> clip.scale
                    KeyframeProperty.ROTATION -> clip.rotationDeg
                    KeyframeProperty.OPACITY -> clip.opacity
                    KeyframeProperty.VOLUME -> clip.volume
                    KeyframeProperty.TEXT_POSITION -> clip.posY
                    KeyframeProperty.TEXT_SIZE -> (clip.textStyle?.fontSizeSp ?: 32).toFloat()
                }
                onAddKeyframe(clip.id, activeKfProp, playheadMs, curVal)
            },
            colors = ButtonDefaults.buttonColors(containerColor = VeGold, contentColor = YtTheme.colors.onPrimary)
        ) {
            Text("+ Add ${activeKfProp.label} Keyframe @ ${TimelineTimeUtil.formatMinSec(playheadMs)}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        clip.keyframes.forEach { kf ->
            Row(
                Modifier.fillMaxWidth().background(VeCard, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${kf.property.label} @ +${kf.relativeTimeMs / 1000f}s = ${"%.2f".format(Locale.US, kf.value)}", color = VeWhite, fontSize = 11.sp)
                IconButton(onClick = { onRemoveKeyframe(clip.id, kf.id) }, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Keyframe", tint = VeRed, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
internal fun VideoExportDialog(
    exporting: Boolean,
    progress: Float,
    statusText: String,
    exportedFilePath: String,
    aspectRatio: AspectRatioOption,
    activeContentDurationMs: Long = 0L,
    fullTimelineDurationMs: Long = 0L,
    onDismiss: () -> Unit,
    onStartExport: (VideoExportOptions) -> Unit,
    onExportAudioWav: (activeOnly: Boolean) -> Unit = {},
    onCancelExport: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShareVideo: () -> Unit
) {
    var selectedRes by remember { mutableStateOf("720p") }
    var selectedFps by remember { mutableIntStateOf(30) }
    var selectedQuality by remember { mutableStateOf("High (6 Mbps)") }
    var activeOnly by remember { mutableStateOf(true) }

    val (baseW, baseH) = when (selectedRes) {
        "480p" -> 854 to 480
        "1080p" -> 1920 to 1080
        "4K" -> 3840 to 2160
        else -> 1280 to 720
    }
    val (w, h) = when (aspectRatio) {
        AspectRatioOption.RATIO_9_16 -> baseH to baseW
        AspectRatioOption.RATIO_1_1 -> baseH to baseH
        AspectRatioOption.RATIO_4_5 -> ((baseH * 4) / 5) to baseH
        AspectRatioOption.RATIO_4_3 -> ((baseH * 4) / 3) to baseH
        AspectRatioOption.RATIO_16_9 -> baseW to baseH
    }
    val bitrate = when {
        selectedQuality.startsWith("Low") -> 2_200_000
        selectedQuality.startsWith("Ultra") -> 10_000_000
        else -> 5_000_000
    }
    val estDurationSec = ((if (activeOnly) activeContentDurationMs else fullTimelineDurationMs) / 1000.0).coerceAtLeast(1.0)
    val estSizeMb = ((bitrate + 160_000.0) * estDurationSec / 8.0 / (1024.0 * 1024.0)).coerceAtLeast(0.2)

    AlertDialog(
        onDismissRequest = { if (!exporting) onDismiss() },
        containerColor = VePanel,
        title = { Text("YIBE TUBE · Export MP4 (H.264 + AAC)", color = VeWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Clean MP4 export excludes all editor (+) guides, motion reticles & section outlines.", color = VeMuted, fontSize = 11.sp)
                Text("Resolution (${w}x$h · ${aspectRatio.label}) · Est. ${"%.1f".format(Locale.US, estSizeMb)} MB:", color = VeGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("480p", "720p", "1080p", "4K").forEach { res ->
                        FilterChip(selected = selectedRes == res, onClick = { selectedRes = res }, label = { Text(res, fontSize = 11.sp) })
                    }
                }
                Text("Frame Rate:", color = VeMuted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { fps ->
                        FilterChip(selected = selectedFps == fps, onClick = { selectedFps = fps }, label = { Text("${fps}fps", fontSize = 11.sp) })
                    }
                }
                Text("Quality / Bitrate:", color = VeMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Low (2.2 Mbps)", "High (6 Mbps)", "Ultra (10 Mbps)").forEach { q ->
                        FilterChip(selected = selectedQuality == q, onClick = { selectedQuality = q }, label = { Text(q.substringBefore(" "), fontSize = 11.sp) })
                    }
                }
                Text("Export Range:", color = VeMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = activeOnly,
                        onClick = { activeOnly = true },
                        label = { Text("Active (${TimelineTimeUtil.formatMinSec(activeContentDurationMs)})", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = !activeOnly,
                        onClick = { activeOnly = false },
                        label = { Text("Full (${TimelineTimeUtil.formatMinSec(fullTimelineDurationMs)})", fontSize = 10.sp) }
                    )
                }

                if (exporting || statusText.isNotBlank()) {
                    LinearProgressIndicator(progress = { progress }, color = VeGreen, modifier = Modifier.fillMaxWidth())
                    Text(statusText, color = VeGold, fontSize = 12.sp)
                }

                if (!exporting && exportedFilePath.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSaveToGallery,
                            colors = ButtonDefaults.buttonColors(containerColor = VeBlue),
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Gallery", fontSize = 11.sp) }
                        Button(
                            onClick = onShareVideo,
                            colors = ButtonDefaults.buttonColors(containerColor = VePurple),
                            modifier = Modifier.weight(1f)
                        ) { Text("Share MP4", fontSize = 11.sp) }
                    }
                }
            }
        },
        confirmButton = {
            if (exporting) {
                Button(onClick = onCancelExport, colors = ButtonDefaults.buttonColors(containerColor = VeRed)) {
                    Text("Cancel Export")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onExportAudioWav(activeOnly) }) {
                        Text("Audio WAV", color = VeBlue, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onStartExport(VideoExportOptions(w, h, selectedFps, bitrate, 160_000, activeOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = VeGreen, contentColor = if (YtTheme.colors.isDark) Color(0xFF0F172A) else Color.White)
                    ) { Text("Render MP4", fontWeight = FontWeight.Bold) }
                }
            }
        },
        dismissButton = {
            if (!exporting) {
                OutlinedButton(onClick = onDismiss) { Text("Close", color = VeWhite) }
            }
        }
    )
}

@Composable
internal fun VideoProjectManagerDialog(
    projects: List<YouTubeVideoProjectEntity>,
    currentProjectId: Long?,
    onDismiss: () -> Unit,
    onNewProject: () -> Unit,
    onOpenProject: (YouTubeVideoProjectEntity) -> Unit,
    onRenameProject: (YouTubeVideoProjectEntity, String) -> Unit = { _, _ -> },
    onDuplicateProject: (YouTubeVideoProjectEntity) -> Unit,
    onDeleteProject: (YouTubeVideoProjectEntity) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf<YouTubeVideoProjectEntity?>(null) }
    var renameTarget by remember { mutableStateOf<YouTubeVideoProjectEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = VeCard,
            title = { Text("Rename Project", color = VeWhite) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Project Title") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = renameInput.trim()
                    if (clean.isNotBlank()) onRenameProject(target, clean)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameTarget = null }) { Text("Cancel", color = VeWhite) }
            }
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = VeCard,
            title = { Text("Delete Video Project?", color = VeWhite) },
            text = { Text("Delete '${target.title}'? Original device videos/audio are never deleted.", color = VeMuted) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = VeRed),
                    onClick = { onDeleteProject(target); confirmDelete = null }
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmDelete = null }) { Text("Cancel", color = VeWhite) }
            }
        )
    }

    val context = LocalContext.current
    val projConfig by rememberSectionDisplayConfig(sectionKey = "youtube_video_projects")
    val projItems = remember(projects, currentProjectId) {
        projects.map { p ->
            GlobalDisplayItem(
                data = p,
                id = "vproj_${p.id}",
                title = p.title,
                subtitle = "${TimelineTimeUtil.formatMinSec(p.durationMs)} · ${p.fps}fps",
                typeLabel = "Video",
                sizeLabel = TimelineTimeUtil.formatMinSec(p.durationMs),
                sizeSortValue = p.durationMs.toDouble(),
                dateLabel = "${p.fps}fps",
                dateSortEpochMs = p.updatedAt,
                isHighlighted = p.id == currentProjectId
            )
        }
    }
    val projResult = remember(projItems, projConfig) {
        applyDisplayFilterAndSort(projItems, projConfig)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VePanel,
        title = { Text("YIBE TUBE · Projects (${projects.size})", color = VeWhite, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = onNewProject, modifier = Modifier.weight(1f)) { Text("New", fontSize = 11.sp) }
                    OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f)) { Text("Import JSON", fontSize = 11.sp) }
                    OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) { Text("Export JSON", fontSize = 11.sp) }
                }
                GlobalSectionToolbar(
                    sectionKey = "youtube_video_projects",
                    sectionTitle = "Video · Projects",
                    config = projConfig,
                    visibleCount = projResult.visibleItems.size,
                    hiddenCount = projResult.hiddenCount,
                    allowMultiSelect = false
                )
                GlobalCollectionContainer(
                    result = projResult,
                    config = projConfig,
                    scrollable = true,
                    modifier = Modifier.heightIn(max = 260.dp),
                    emptyTitle = "No Video Projects Visible",
                    onItemClick = { onOpenProject(it.data) },
                    onDelete = { confirmDelete = it.data },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "youtube_video_projects", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "youtube_video_projects", true) },
                    customRowActions = { d ->
                        IconButton(onClick = {
                            renameTarget = d.data
                            renameInput = d.data.title
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", tint = VeGold, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDuplicateProject(d.data) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = VeBlue, modifier = Modifier.size(16.dp))
                        }
                    }
                )
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text("Close", color = VeWhite) }
        }
    )
}
