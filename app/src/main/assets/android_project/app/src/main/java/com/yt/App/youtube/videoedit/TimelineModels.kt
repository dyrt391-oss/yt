package com.yt.App.youtube.videoedit

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * Exact 8 tracks in exact specification order.
 */
enum class TrackType(val order: Int, val label: String) {
    TEMPLATE(0, "TEMPLATE"),
    VIDEO(1, "VIDEO"),
    BG_MUSIC(2, "BG MUSIC"),
    SFX(3, "SFX"),
    TEXT(4, "TEXT"),
    STICKER(5, "STICKER"),
    OVERLAY(6, "OVERLAY"),
    EFFECT(7, "EFFECT")
}

/**
 * Horizontal timeline section modes:
 * - PLUS_INSERTION: SE1, SE3, SE5 — displays an orange overlay insertion guide (+) in editor UI only.
 * - FULL_OVERLAY: SE2, SE4 — full multi-overlay compositor with masks, chroma key, and layered media.
 */
enum class SectionKind(val label: String) {
    PLUS_INSERTION("Plus (+) Overlay"),
    FULL_OVERLAY("Full Overlay")
}

/**
 * Clipping mask shapes for overlays and section overlay regions.
 */
enum class OverlayMaskShape(val label: String) {
    NONE("Full Frame"),
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle"),
    ELLIPSE("Ellipse"),
    DIAMOND("Diamond")
}

enum class TemplateKind(val label: String) {
    TEXT_TEMPLATE("Text Template"),
    OPENING_TEMPLATE("Opening Template"),
    HALF_TEMPLATE("Half Template"),
    END_TEMPLATE("End Template")
}

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    CINEMATIC("Cinematic"),
    VINTAGE("Vintage"),
    BLACK_AND_WHITE("B&W"),
    WARM("Warm"),
    COOL("Cool"),
    CONTRAST("Contrast"),
    BRIGHTNESS("Brightness"),
    SATURATION("Saturation"),
    EXPOSURE("Exposure"),
    SHARPNESS("Sharpness")
}

enum class EffectType(val label: String) {
    NONE("None"),
    GLITCH("Glitch"),
    BLUR("Blur"),
    MOTION_BLUR("Motion Blur"),
    SHAKE("Shake"),
    FLASH("Flash"),
    GLOW("Glow"),
    RGB_SPLIT("RGB Split"),
    FILM_GRAIN("Film Grain"),
    VIGNETTE("Vignette"),
    LIGHT_LEAK("Light Leak"),
    NOISE("Noise")
}

enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    ZOOM("Zoom"),
    SLIDE("Slide"),
    WIPE("Wipe"),
    FLASH("Flash"),
    BLUR("Blur"),
    ROTATE("Rotate"),
    GLITCH("Glitch")
}

enum class ClipAnimationPreset(val label: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    POP_IN("Pop In"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    SPIN_IN("Spin In"),
    SHAKE_IN("Shake In"),
    FADE_OUT("Fade Out"),
    SLIDE_OUT_LEFT("Slide Out"),
    ZOOM_OUT_EXIT("Zoom Exit"),
    COMBO_BOUNCE("Combo Bounce")
}

enum class SpeedCurvePreset(val label: String) {
    UNIFORM("Uniform"),
    MONTAGE("Montage"),
    HERO("Hero Time"),
    BULLET("Bullet"),
    JUMP_CUT("Jump Cut"),
    FLASH_IN("Flash In"),
    FLASH_OUT("Flash Out"),
    CUSTOM("Custom Curve")
}

enum class BackgroundRemovalMode(val label: String) {
    NONE("Off"),
    CHROMA_KEY("Chroma Key"),
    SMART_PORTRAIT_MATTE("Smart Cutout"),
    LUMA_DARK_CUT("Remove Dark"),
    LUMA_BRIGHT_CUT("Remove White")
}

enum class KeyframeProperty(val label: String) {
    POSITION_X("Position X"),
    POSITION_Y("Position Y"),
    SCALE("Scale"),
    ROTATION("Rotation"),
    OPACITY("Opacity"),
    VOLUME("Volume"),
    TEXT_POSITION("Text Y"),
    TEXT_SIZE("Text Size")
}

enum class KeyframeEasing(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    SMOOTH("Smooth")
}

enum class AspectRatioOption(val label: String, val wRatio: Int, val hRatio: Int) {
    RATIO_16_9("16:9", 16, 9),
    RATIO_9_16("9:16", 9, 16),
    RATIO_1_1("1:1", 1, 1),
    RATIO_4_5("4:5", 4, 5),
    RATIO_4_3("4:3", 4, 3)
}

data class ColorAdjustment(
    val brightness: Float = 0f,   // -1.0 .. +1.0
    val contrast: Float = 1f,     // 0.3 .. 2.0
    val saturation: Float = 1f,   // 0.0 .. 2.2
    val exposure: Float = 0f,     // -1.0 .. +1.0
    val warmth: Float = 0f,       // -1.0 .. +1.0
    val tint: Float = 0f,         // -1.0 .. +1.0
    val sharpness: Float = 0f,    // 0.0 .. 1.0
    val vignette: Float = 0f      // 0.0 .. 1.0
) {
    fun isIdentity(): Boolean =
        brightness == 0f && contrast == 1f && saturation == 1f &&
            exposure == 0f && warmth == 0f && tint == 0f &&
            sharpness == 0f && vignette == 0f
}

data class SpeedCurvePoint(
    val normalizedTime: Float, // 0f..1f across clip
    val speedMult: Float       // 0.25f..4.0f
)

data class MotionTrackPoint(
    val relativeTimeMs: Long,
    val x: Float,
    val y: Float,
    val scale: Float = 1f
)

data class AudioMixConfig(
    val masterVolume: Float = 1.0f,
    val duckMusicOnVoice: Boolean = false,
    val duckAmount: Float = 0.35f,
    val videoTrackGain: Float = 1.0f,
    val bgMusicTrackGain: Float = 1.0f,
    val sfxTrackGain: Float = 1.0f,
    val overlayTrackGain: Float = 1.0f
) {
    fun gainForTrack(trackType: TrackType): Float = when (trackType) {
        TrackType.VIDEO -> videoTrackGain
        TrackType.BG_MUSIC -> bgMusicTrackGain
        TrackType.SFX -> sfxTrackGain
        TrackType.OVERLAY -> overlayTrackGain
        else -> 1.0f
    }
}

data class KeyframePoint(
    val id: String = UUID.randomUUID().toString(),
    val property: KeyframeProperty,
    val relativeTimeMs: Long, // relative to clip startMs
    val value: Float,
    val easing: KeyframeEasing = KeyframeEasing.SMOOTH
)

data class TemplateConfig(
    val templateKind: TemplateKind = TemplateKind.TEXT_TEMPLATE,
    val presetSlot: String = "T1",
    val backgroundVideoUri: String = "",
    val englishFontPath: String = "",
    val amharicFontPath: String = "",
    val text: String = "",
    val fontSizeSp: Int = 34,
    val fontColorHex: String = "#FFFFFF",
    val backgroundColorHex: String = "#AA0B1020",
    val textPosition: String = "CENTER",
    val textAlignment: String = "CENTER",
    val shadowEnabled: Boolean = true,
    val outlineEnabled: Boolean = true,
    val animation: String = "FADE_IN",
    val transition: TransitionType = TransitionType.NONE
)

data class TextClipStyle(
    val text: String = "",
    val englishFontPath: String = "",
    val amharicFontPath: String = "",
    val fontSizeSp: Int = 32,
    val fontColorHex: String = "#FFFFFF",
    val backgroundColorHex: String = "#66000000",
    val bold: Boolean = true,
    val italic: Boolean = false,
    val alignment: String = "CENTER",
    val outlineEnabled: Boolean = true,
    val shadowEnabled: Boolean = true,
    val animation: String = "NONE",
    val transition: TransitionType = TransitionType.NONE,
    val isSubtitle: Boolean = false
)

data class TrackSettings(
    val trackType: TrackType,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val muted: Boolean = false
)

/**
 * Continuous horizontal timeline section (SE1, SE2, SE3, SE4, extensible to SE5+).
 */
data class TimelineSection(
    val id: String = UUID.randomUUID().toString(),
    val code: String,
    val label: String,
    val kind: SectionKind,
    val startMs: Long,
    val durationMs: Long,
    // Clipping overlay region in normalized [0..1] viewport coordinates
    val overlayRegionLeft: Float = 0.0f,
    val overlayRegionTop: Float = 0.0f,
    val overlayRegionRight: Float = 1.0f,
    val overlayRegionBottom: Float = 1.0f,
    val overlayMaskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    // Independent zooms: Base Video Zoom never scales overlays; Overlay Zoom never scales base video
    val baseVideoZoom: Float = 1.0f,
    val baseVideoPanX: Float = 0.5f,
    val baseVideoPanY: Float = 0.5f,
    val overlayZoom: Float = 1.0f,
    val showPlusGuideInEditor: Boolean = true
) {
    val endMs: Long get() = startMs + durationMs
}

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val trackType: TrackType,
    val name: String,
    val startMs: Long,
    val durationMs: Long,
    val mediaUri: String = "",
    val mediaDurationMs: Long = durationMs,
    val sourceStartMs: Long = 0L,
    val sourceEndMs: Long = durationMs,
    // Section membership (optional, keeps SE1..SE4+ ripple/move/reorder accurate)
    val sectionId: String = "",
    // Layer ordering & media kind
    val zIndex: Int = 0,
    val isAnimatedMedia: Boolean = false,
    val mimeType: String = "",
    // Video/Visual transforms & Speed Curves
    val speed: Float = 1.0f,
    val speedCurvePreset: SpeedCurvePreset = SpeedCurvePreset.UNIFORM,
    val speedCurvePoints: List<SpeedCurvePoint> = emptyList(),
    val reversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val freezeAtSourceMs: Long = 0L,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val baseVideoZoom: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val opacity: Float = 1.0f,
    val stabilizeEnabled: Boolean = false,
    // Chroma Key & Smart Background Removal
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: String = "#00FF00",
    val chromaKeyTolerance: Float = 0.25f,
    val bgRemovalMode: BackgroundRemovalMode = BackgroundRemovalMode.NONE,
    val bgRemovalStrength: Float = 0.45f,
    // Motion Tracking
    val motionTrackEnabled: Boolean = false,
    val motionTrackPoints: List<MotionTrackPoint> = emptyList(),
    val motionFollowClipId: String = "",
    // Overlay Mask & Clipping
    val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    val maskFeather: Float = 0f,
    val clipToSectionRegion: Boolean = true,
    // Audio properties
    val volume: Float = 1.0f,
    val muted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val panBalance: Float = 0f, // -1 Left .. +1 Right
    val noiseReductionEnabled: Boolean = false,
    val waveformPeaks: List<Float> = emptyList(),
    // Visual look, Color Correction, Effects & Animations
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 1.0f,
    val colorAdjust: ColorAdjustment = ColorAdjustment(),
    val effect: EffectType = EffectType.NONE,
    val effectIntensity: Float = 0.65f,
    val transitionIn: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 500L,
    val clipAnimation: ClipAnimationPreset = ClipAnimationPreset.NONE,
    val clipAnimDurationMs: Long = 500L,
    // Stickers / Shapes / Overlays
    val stickerGlyph: String = "",
    // Optional sub-configs
    val templateConfig: TemplateConfig? = null,
    val textStyle: TextClipStyle? = null,
    val keyframes: List<KeyframePoint> = emptyList()
) {
    val endMs: Long get() = startMs + durationMs
}

data class TimelineState(
    val projectName: String = "Untitled Video Project",
    val fps: Int = 30,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_16_9,
    val autoRipple: Boolean = true,
    val snapToEdges: Boolean = true,
    val showEditorGuides: Boolean = true,
    val playheadMs: Long = 0L,
    val tracks: List<TrackSettings> = TrackType.values().sortedBy { it.order }.map { TrackSettings(it) },
    val sections: List<TimelineSection> = defaultInitialSections(),
    val selectedSectionId: String? = sections.firstOrNull()?.id,
    val clips: List<TimelineClip> = emptyList(),
    val selectedClipIds: Set<String> = emptySet(),
    val audioMix: AudioMixConfig = AudioMixConfig(),
    val editLog: List<String> = emptyList()
) {
    val totalDurationMs: Long
        get() = max(
            clips.maxOfOrNull { it.endMs } ?: 0L,
            sections.maxOfOrNull { it.endMs } ?: 0L
        )

    /**
     * Active clip duration (useful for exporting only edited media range instead of trailing empty sections).
     */
    val activeContentDurationMs: Long
        get() = clips.maxOfOrNull { it.endMs } ?: totalDurationMs

    fun isTrackLocked(type: TrackType): Boolean = tracks.firstOrNull { it.trackType == type }?.locked ?: false
    fun isTrackMuted(type: TrackType): Boolean = tracks.firstOrNull { it.trackType == type }?.muted ?: false
    fun isTrackVisible(type: TrackType): Boolean = tracks.firstOrNull { it.trackType == type }?.visible ?: true

    fun sectionAt(timelineMs: Long): TimelineSection? =
        sections.firstOrNull { timelineMs >= it.startMs && timelineMs < it.endMs }
            ?: sections.lastOrNull { timelineMs == it.endMs }

    fun sectionById(sectionId: String?): TimelineSection? =
        sectionId?.let { id -> sections.firstOrNull { it.id == id } }

    companion object {
        fun defaultInitialSections(): List<TimelineSection> = listOf(
            TimelineSection(
                id = "sec_se1",
                code = "SE1",
                label = "SE1 (00:00–00:40)",
                kind = SectionKind.PLUS_INSERTION,
                startMs = 0L,
                durationMs = 40_000L, // 00:00..00:40
                overlayRegionLeft = 0.08f,
                overlayRegionTop = 0.08f,
                overlayRegionRight = 0.92f,
                overlayRegionBottom = 0.92f
            ),
            TimelineSection(
                id = "sec_se2",
                code = "SE2",
                label = "SE2 (00:40–08:00)",
                kind = SectionKind.FULL_OVERLAY,
                startMs = 40_000L,
                durationMs = 440_000L // 00:40..08:00
            ),
            TimelineSection(
                id = "sec_se3",
                code = "SE3",
                label = "SE3 (08:00–08:40)",
                kind = SectionKind.PLUS_INSERTION,
                startMs = 480_000L,
                durationMs = 40_000L, // 08:00..08:40
                overlayRegionLeft = 0.08f,
                overlayRegionTop = 0.08f,
                overlayRegionRight = 0.92f,
                overlayRegionBottom = 0.92f
            ),
            TimelineSection(
                id = "sec_se4",
                code = "SE4",
                label = "SE4 (08:40–25:00)",
                kind = SectionKind.FULL_OVERLAY,
                startMs = 520_000L,
                durationMs = 980_000L // 08:40..25:00
            )
        )
    }
}

object TimelineTimeUtil {
    fun formatMinSec(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun formatMinSecFrame(ms: Long, fps: Int = 30): String {
        val safeFps = fps.coerceIn(1, 60)
        val safeMs = ms.coerceAtLeast(0L)
        val totalSec = safeMs / 1000L
        val remMs = safeMs % 1000L
        val frame = ((remMs * safeFps) / 1000L).toInt().coerceIn(0, safeFps - 1)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", m, s, frame)
    }

    fun parseMinSecToMs(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(":")
        return when (parts.size) {
            1 -> {
                val sec = parts[0].toDoubleOrNull() ?: return null
                (sec * 1000.0).toLong().coerceAtLeast(0L)
            }
            2 -> {
                val min = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                ((min * 60.0 + sec) * 1000.0).toLong().coerceAtLeast(0L)
            }
            3 -> {
                val min = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toLongOrNull() ?: return null
                val frame = parts[2].toLongOrNull() ?: return null
                (min * 60_000L + sec * 1000L + (frame * 1000L / 30L)).coerceAtLeast(0L)
            }
            else -> null
        }
    }
}

object TimelineSerializer {
    fun encode(state: TimelineState): String {
        val root = JSONObject()
        root.put("projectName", state.projectName)
        root.put("fps", state.fps)
        root.put("aspectRatio", state.aspectRatio.name)
        root.put("autoRipple", state.autoRipple)
        root.put("snapToEdges", state.snapToEdges)
        root.put("showEditorGuides", state.showEditorGuides)
        root.put("playheadMs", state.playheadMs)
        root.put("selectedSectionId", state.selectedSectionId ?: "")

        root.put("audioMix", JSONObject().apply {
            put("masterVolume", state.audioMix.masterVolume.toDouble())
            put("duckMusicOnVoice", state.audioMix.duckMusicOnVoice)
            put("duckAmount", state.audioMix.duckAmount.toDouble())
            put("videoTrackGain", state.audioMix.videoTrackGain.toDouble())
            put("bgMusicTrackGain", state.audioMix.bgMusicTrackGain.toDouble())
            put("sfxTrackGain", state.audioMix.sfxTrackGain.toDouble())
            put("overlayTrackGain", state.audioMix.overlayTrackGain.toDouble())
        })

        val tracksArr = JSONArray()
        state.tracks.forEach { t ->
            tracksArr.put(
                JSONObject().apply {
                    put("trackType", t.trackType.name)
                    put("visible", t.visible)
                    put("locked", t.locked)
                    put("muted", t.muted)
                }
            )
        }
        root.put("tracks", tracksArr)

        val secArr = JSONArray()
        state.sections.forEach { s -> secArr.put(encodeSection(s)) }
        root.put("sections", secArr)

        val clipsArr = JSONArray()
        state.clips.forEach { c -> clipsArr.put(encodeClip(c)) }
        root.put("clips", clipsArr)

        val logArr = JSONArray()
        state.editLog.take(40).forEach { logArr.put(it) }
        root.put("editLog", logArr)

        return root.toString()
    }

    fun decode(json: String): TimelineState {
        if (json.isBlank() || json == "{}") return TimelineState()
        return try {
            val root = JSONObject(json)
            val aspect = AspectRatioOption.values().firstOrNull {
                it.name == root.optString("aspectRatio")
            } ?: AspectRatioOption.RATIO_16_9

            val tracks = mutableListOf<TrackSettings>()
            val tArr = root.optJSONArray("tracks")
            if (tArr != null) {
                for (i in 0 until tArr.length()) {
                    val o = tArr.getJSONObject(i)
                    val tt = TrackType.values().firstOrNull { it.name == o.optString("trackType") } ?: continue
                    tracks.add(
                        TrackSettings(
                            trackType = tt,
                            visible = o.optBoolean("visible", true),
                            locked = o.optBoolean("locked", false),
                            muted = o.optBoolean("muted", false)
                        )
                    )
                }
            }
            val finalTracks = TrackType.values().sortedBy { it.order }.map { tt ->
                tracks.firstOrNull { it.trackType == tt } ?: TrackSettings(tt)
            }

            val sections = if (root.has("sections")) {
                val sArr = root.optJSONArray("sections")
                val parsedSecs = mutableListOf<TimelineSection>()
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        decodeSection(sArr.getJSONObject(i))?.let { parsedSecs.add(it) }
                    }
                }
                if (parsedSecs.isEmpty()) TimelineState.defaultInitialSections() else parsedSecs
            } else {
                TimelineState.defaultInitialSections()
            }

            val clips = mutableListOf<TimelineClip>()
            val cArr = root.optJSONArray("clips")
            if (cArr != null) {
                for (i in 0 until cArr.length()) {
                    decodeClip(cArr.getJSONObject(i))?.let { clips.add(it) }
                }
            }

            val logs = mutableListOf<String>()
            val lArr = root.optJSONArray("editLog")
            if (lArr != null) {
                for (i in 0 until lArr.length()) logs.add(lArr.getString(i))
            }

            val mixObj = root.optJSONObject("audioMix")
            val audioMix = if (mixObj != null) {
                AudioMixConfig(
                    masterVolume = mixObj.optDouble("masterVolume", 1.0).toFloat().coerceIn(0f, 2f),
                    duckMusicOnVoice = mixObj.optBoolean("duckMusicOnVoice", false),
                    duckAmount = mixObj.optDouble("duckAmount", 0.35).toFloat().coerceIn(0.1f, 1f),
                    videoTrackGain = mixObj.optDouble("videoTrackGain", 1.0).toFloat().coerceIn(0f, 2f),
                    bgMusicTrackGain = mixObj.optDouble("bgMusicTrackGain", 1.0).toFloat().coerceIn(0f, 2f),
                    sfxTrackGain = mixObj.optDouble("sfxTrackGain", 1.0).toFloat().coerceIn(0f, 2f),
                    overlayTrackGain = mixObj.optDouble("overlayTrackGain", 1.0).toFloat().coerceIn(0f, 2f)
                )
            } else AudioMixConfig()

            val selSecId = root.optString("selectedSectionId", "").takeIf { id ->
                id.isNotBlank() && sections.any { it.id == id }
            } ?: sections.firstOrNull()?.id

            TimelineState(
                projectName = root.optString("projectName", "Untitled Video Project"),
                fps = root.optInt("fps", 30).coerceIn(24, 60),
                aspectRatio = aspect,
                autoRipple = root.optBoolean("autoRipple", true),
                snapToEdges = root.optBoolean("snapToEdges", true),
                showEditorGuides = root.optBoolean("showEditorGuides", true),
                playheadMs = root.optLong("playheadMs", 0L),
                tracks = finalTracks,
                sections = sections,
                selectedSectionId = selSecId,
                clips = clips,
                audioMix = audioMix,
                editLog = logs
            )
        } catch (_: Exception) {
            TimelineState()
        }
    }

    private fun encodeSection(s: TimelineSection): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("code", s.code)
        put("label", s.label)
        put("kind", s.kind.name)
        put("startMs", s.startMs)
        put("durationMs", s.durationMs)
        put("overlayRegionLeft", s.overlayRegionLeft.toDouble())
        put("overlayRegionTop", s.overlayRegionTop.toDouble())
        put("overlayRegionRight", s.overlayRegionRight.toDouble())
        put("overlayRegionBottom", s.overlayRegionBottom.toDouble())
        put("overlayMaskShape", s.overlayMaskShape.name)
        put("baseVideoZoom", s.baseVideoZoom.toDouble())
        put("baseVideoPanX", s.baseVideoPanX.toDouble())
        put("baseVideoPanY", s.baseVideoPanY.toDouble())
        put("overlayZoom", s.overlayZoom.toDouble())
        put("showPlusGuideInEditor", s.showPlusGuideInEditor)
    }

    private fun decodeSection(o: JSONObject): TimelineSection? {
        val code = o.optString("code", "").ifBlank { return null }
        val kind = SectionKind.values().firstOrNull { it.name == o.optString("kind") }
            ?: if (code == "SE1" || code == "SE3" || code == "SE5") SectionKind.PLUS_INSERTION else SectionKind.FULL_OVERLAY
        val mask = OverlayMaskShape.values().firstOrNull { it.name == o.optString("overlayMaskShape") }
            ?: OverlayMaskShape.NONE
        return TimelineSection(
            id = o.optString("id", UUID.randomUUID().toString()),
            code = code,
            label = o.optString("label", code),
            kind = kind,
            startMs = o.optLong("startMs", 0L).coerceAtLeast(0L),
            durationMs = o.optLong("durationMs", 40_000L).coerceAtLeast(1000L),
            overlayRegionLeft = o.optDouble("overlayRegionLeft", 0.0).toFloat().coerceIn(0f, 0.9f),
            overlayRegionTop = o.optDouble("overlayRegionTop", 0.0).toFloat().coerceIn(0f, 0.9f),
            overlayRegionRight = o.optDouble("overlayRegionRight", 1.0).toFloat().coerceIn(0.1f, 1f),
            overlayRegionBottom = o.optDouble("overlayRegionBottom", 1.0).toFloat().coerceIn(0.1f, 1f),
            overlayMaskShape = mask,
            baseVideoZoom = o.optDouble("baseVideoZoom", 1.0).toFloat().coerceIn(0.25f, 4.0f),
            baseVideoPanX = o.optDouble("baseVideoPanX", 0.5).toFloat().coerceIn(0f, 1f),
            baseVideoPanY = o.optDouble("baseVideoPanY", 0.5).toFloat().coerceIn(0f, 1f),
            overlayZoom = o.optDouble("overlayZoom", 1.0).toFloat().coerceIn(0.25f, 4.0f),
            showPlusGuideInEditor = o.optBoolean("showPlusGuideInEditor", true)
        )
    }

    private fun encodeClip(c: TimelineClip): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("trackType", c.trackType.name)
        put("name", c.name)
        put("startMs", c.startMs)
        put("durationMs", c.durationMs)
        put("mediaUri", c.mediaUri)
        put("mediaDurationMs", c.mediaDurationMs)
        put("sourceStartMs", c.sourceStartMs)
        put("sourceEndMs", c.sourceEndMs)
        put("sectionId", c.sectionId)
        put("zIndex", c.zIndex)
        put("isAnimatedMedia", c.isAnimatedMedia)
        put("mimeType", c.mimeType)
        put("speed", c.speed.toDouble())
        put("speedCurvePreset", c.speedCurvePreset.name)
        put("speedCurvePoints", JSONArray().apply {
            c.speedCurvePoints.forEach { pt ->
                put(JSONObject().apply {
                    put("t", pt.normalizedTime.toDouble())
                    put("s", pt.speedMult.toDouble())
                })
            }
        })
        put("reversed", c.reversed)
        put("isFreezeFrame", c.isFreezeFrame)
        put("freezeAtSourceMs", c.freezeAtSourceMs)
        put("cropLeft", c.cropLeft.toDouble())
        put("cropTop", c.cropTop.toDouble())
        put("cropRight", c.cropRight.toDouble())
        put("cropBottom", c.cropBottom.toDouble())
        put("posX", c.posX.toDouble())
        put("posY", c.posY.toDouble())
        put("scale", c.scale.toDouble())
        put("baseVideoZoom", c.baseVideoZoom.toDouble())
        put("rotationDeg", c.rotationDeg.toDouble())
        put("flipHorizontal", c.flipHorizontal)
        put("flipVertical", c.flipVertical)
        put("opacity", c.opacity.toDouble())
        put("stabilizeEnabled", c.stabilizeEnabled)
        put("chromaKeyEnabled", c.chromaKeyEnabled)
        put("chromaKeyColorHex", c.chromaKeyColorHex)
        put("chromaKeyTolerance", c.chromaKeyTolerance.toDouble())
        put("bgRemovalMode", c.bgRemovalMode.name)
        put("bgRemovalStrength", c.bgRemovalStrength.toDouble())
        put("motionTrackEnabled", c.motionTrackEnabled)
        put("motionFollowClipId", c.motionFollowClipId)
        put("motionTrackPoints", JSONArray().apply {
            c.motionTrackPoints.forEach { mp ->
                put(JSONObject().apply {
                    put("t", mp.relativeTimeMs)
                    put("x", mp.x.toDouble())
                    put("y", mp.y.toDouble())
                    put("sc", mp.scale.toDouble())
                })
            }
        })
        put("maskShape", c.maskShape.name)
        put("maskFeather", c.maskFeather.toDouble())
        put("clipToSectionRegion", c.clipToSectionRegion)
        put("volume", c.volume.toDouble())
        put("muted", c.muted)
        put("fadeInMs", c.fadeInMs)
        put("fadeOutMs", c.fadeOutMs)
        put("panBalance", c.panBalance.toDouble())
        put("noiseReductionEnabled", c.noiseReductionEnabled)
        put("waveformPeaks", JSONArray(c.waveformPeaks.map { it.toDouble() }))
        put("filter", c.filter.name)
        put("filterIntensity", c.filterIntensity.toDouble())
        put("colorAdjust", JSONObject().apply {
            put("brightness", c.colorAdjust.brightness.toDouble())
            put("contrast", c.colorAdjust.contrast.toDouble())
            put("saturation", c.colorAdjust.saturation.toDouble())
            put("exposure", c.colorAdjust.exposure.toDouble())
            put("warmth", c.colorAdjust.warmth.toDouble())
            put("tint", c.colorAdjust.tint.toDouble())
            put("sharpness", c.colorAdjust.sharpness.toDouble())
            put("vignette", c.colorAdjust.vignette.toDouble())
        })
        put("effect", c.effect.name)
        put("effectIntensity", c.effectIntensity.toDouble())
        put("transitionIn", c.transitionIn.name)
        put("transitionDurationMs", c.transitionDurationMs)
        put("clipAnimation", c.clipAnimation.name)
        put("clipAnimDurationMs", c.clipAnimDurationMs)
        put("stickerGlyph", c.stickerGlyph)
        c.templateConfig?.let { tc ->
            put("templateConfig", JSONObject().apply {
                put("templateKind", tc.templateKind.name)
                put("presetSlot", tc.presetSlot)
                put("backgroundVideoUri", tc.backgroundVideoUri)
                put("englishFontPath", tc.englishFontPath)
                put("amharicFontPath", tc.amharicFontPath)
                put("text", tc.text)
                put("fontSizeSp", tc.fontSizeSp)
                put("fontColorHex", tc.fontColorHex)
                put("backgroundColorHex", tc.backgroundColorHex)
                put("textPosition", tc.textPosition)
                put("textAlignment", tc.textAlignment)
                put("shadowEnabled", tc.shadowEnabled)
                put("outlineEnabled", tc.outlineEnabled)
                put("animation", tc.animation)
                put("transition", tc.transition.name)
            })
        }
        c.textStyle?.let { ts ->
            put("textStyle", JSONObject().apply {
                put("text", ts.text)
                put("englishFontPath", ts.englishFontPath)
                put("amharicFontPath", ts.amharicFontPath)
                put("fontSizeSp", ts.fontSizeSp)
                put("fontColorHex", ts.fontColorHex)
                put("backgroundColorHex", ts.backgroundColorHex)
                put("bold", ts.bold)
                put("italic", ts.italic)
                put("alignment", ts.alignment)
                put("outlineEnabled", ts.outlineEnabled)
                put("shadowEnabled", ts.shadowEnabled)
                put("animation", ts.animation)
                put("transition", ts.transition.name)
                put("isSubtitle", ts.isSubtitle)
            })
        }
        val kfArr = JSONArray()
        c.keyframes.forEach { k ->
            kfArr.put(JSONObject().apply {
                put("id", k.id)
                put("property", k.property.name)
                put("relativeTimeMs", k.relativeTimeMs)
                put("value", k.value.toDouble())
                put("easing", k.easing.name)
            })
        }
        put("keyframes", kfArr)
    }

    private fun decodeClip(o: JSONObject): TimelineClip? {
        val tt = TrackType.values().firstOrNull { it.name == o.optString("trackType") } ?: return null
        val wfArr = o.optJSONArray("waveformPeaks")
        val wf = if (wfArr != null) {
            (0 until wfArr.length()).map { wfArr.optDouble(it, 0.0).toFloat() }
        } else emptyList()

        val scpArr = o.optJSONArray("speedCurvePoints")
        val scp = if (scpArr != null) {
            (0 until scpArr.length()).mapNotNull { idx ->
                val po = scpArr.optJSONObject(idx) ?: return@mapNotNull null
                SpeedCurvePoint(
                    normalizedTime = po.optDouble("t", 0.0).toFloat().coerceIn(0f, 1f),
                    speedMult = po.optDouble("s", 1.0).toFloat().coerceIn(0.2f, 4.0f)
                )
            }
        } else emptyList()

        val mtpArr = o.optJSONArray("motionTrackPoints")
        val mtp = if (mtpArr != null) {
            (0 until mtpArr.length()).mapNotNull { idx ->
                val mo = mtpArr.optJSONObject(idx) ?: return@mapNotNull null
                MotionTrackPoint(
                    relativeTimeMs = mo.optLong("t", 0L).coerceAtLeast(0L),
                    x = mo.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                    y = mo.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                    scale = mo.optDouble("sc", 1.0).toFloat().coerceIn(0.2f, 4f)
                )
            }
        } else emptyList()

        val caObj = o.optJSONObject("colorAdjust")
        val colorAdj = if (caObj != null) {
            ColorAdjustment(
                brightness = caObj.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                contrast = caObj.optDouble("contrast", 1.0).toFloat().coerceIn(0.2f, 2.2f),
                saturation = caObj.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2.5f),
                exposure = caObj.optDouble("exposure", 0.0).toFloat().coerceIn(-1f, 1f),
                warmth = caObj.optDouble("warmth", 0.0).toFloat().coerceIn(-1f, 1f),
                tint = caObj.optDouble("tint", 0.0).toFloat().coerceIn(-1f, 1f),
                sharpness = caObj.optDouble("sharpness", 0.0).toFloat().coerceIn(0f, 1f),
                vignette = caObj.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 1f)
            )
        } else ColorAdjustment()

        val tcObj = o.optJSONObject("templateConfig")
        val tc = tcObj?.let {
            TemplateConfig(
                templateKind = TemplateKind.values().firstOrNull { k -> k.name == it.optString("templateKind") }
                    ?: TemplateKind.TEXT_TEMPLATE,
                presetSlot = it.optString("presetSlot", "T1"),
                backgroundVideoUri = it.optString("backgroundVideoUri", ""),
                englishFontPath = it.optString("englishFontPath", ""),
                amharicFontPath = it.optString("amharicFontPath", ""),
                text = it.optString("text", ""),
                fontSizeSp = it.optInt("fontSizeSp", 34),
                fontColorHex = it.optString("fontColorHex", "#FFFFFF"),
                backgroundColorHex = it.optString("backgroundColorHex", "#AA0B1020"),
                textPosition = it.optString("textPosition", "CENTER"),
                textAlignment = it.optString("textAlignment", "CENTER"),
                shadowEnabled = it.optBoolean("shadowEnabled", true),
                outlineEnabled = it.optBoolean("outlineEnabled", true),
                animation = it.optString("animation", "FADE_IN"),
                transition = TransitionType.values().firstOrNull { tr -> tr.name == it.optString("transition") }
                    ?: TransitionType.NONE
            )
        }

        val tsObj = o.optJSONObject("textStyle")
        val ts = tsObj?.let {
            TextClipStyle(
                text = it.optString("text", ""),
                englishFontPath = it.optString("englishFontPath", ""),
                amharicFontPath = it.optString("amharicFontPath", ""),
                fontSizeSp = it.optInt("fontSizeSp", 32),
                fontColorHex = it.optString("fontColorHex", "#FFFFFF"),
                backgroundColorHex = it.optString("backgroundColorHex", "#66000000"),
                bold = it.optBoolean("bold", true),
                italic = it.optBoolean("italic", false),
                alignment = it.optString("alignment", "CENTER"),
                outlineEnabled = it.optBoolean("outlineEnabled", true),
                shadowEnabled = it.optBoolean("shadowEnabled", true),
                animation = it.optString("animation", "NONE"),
                transition = TransitionType.values().firstOrNull { tr -> tr.name == it.optString("transition") }
                    ?: TransitionType.NONE,
                isSubtitle = it.optBoolean("isSubtitle", false)
            )
        }

        val kfArr = o.optJSONArray("keyframes")
        val kfs = if (kfArr != null) {
            (0 until kfArr.length()).mapNotNull { idx ->
                val ko = kfArr.getJSONObject(idx)
                val prop = KeyframeProperty.values().firstOrNull { p -> p.name == ko.optString("property") }
                    ?: return@mapNotNull null
                val easing = KeyframeEasing.values().firstOrNull { es -> es.name == ko.optString("easing") }
                    ?: KeyframeEasing.SMOOTH
                KeyframePoint(
                    id = ko.optString("id", UUID.randomUUID().toString()),
                    property = prop,
                    relativeTimeMs = ko.optLong("relativeTimeMs", 0L),
                    value = ko.optDouble("value", 0.0).toFloat(),
                    easing = easing
                )
            }
        } else emptyList()

        val clipMask = OverlayMaskShape.values().firstOrNull { it.name == o.optString("maskShape") }
            ?: OverlayMaskShape.NONE
        val speedCurve = SpeedCurvePreset.values().firstOrNull { it.name == o.optString("speedCurvePreset") }
            ?: SpeedCurvePreset.UNIFORM
        val bgRem = BackgroundRemovalMode.values().firstOrNull { it.name == o.optString("bgRemovalMode") }
            ?: if (o.optBoolean("chromaKeyEnabled", false)) BackgroundRemovalMode.CHROMA_KEY else BackgroundRemovalMode.NONE
        val clipAnim = ClipAnimationPreset.values().firstOrNull { it.name == o.optString("clipAnimation") }
            ?: ClipAnimationPreset.NONE

        return TimelineClip(
            id = o.optString("id", UUID.randomUUID().toString()),
            trackType = tt,
            name = o.optString("name", tt.label),
            startMs = o.optLong("startMs", 0L),
            durationMs = o.optLong("durationMs", 3000L),
            mediaUri = o.optString("mediaUri", ""),
            mediaDurationMs = o.optLong("mediaDurationMs", 3000L),
            sourceStartMs = o.optLong("sourceStartMs", 0L),
            sourceEndMs = o.optLong("sourceEndMs", 3000L),
            sectionId = o.optString("sectionId", ""),
            zIndex = o.optInt("zIndex", 0),
            isAnimatedMedia = o.optBoolean("isAnimatedMedia", false),
            mimeType = o.optString("mimeType", ""),
            speed = o.optDouble("speed", 1.0).toFloat(),
            speedCurvePreset = speedCurve,
            speedCurvePoints = scp,
            reversed = o.optBoolean("reversed", false),
            isFreezeFrame = o.optBoolean("isFreezeFrame", false),
            freezeAtSourceMs = o.optLong("freezeAtSourceMs", 0L),
            cropLeft = o.optDouble("cropLeft", 0.0).toFloat(),
            cropTop = o.optDouble("cropTop", 0.0).toFloat(),
            cropRight = o.optDouble("cropRight", 1.0).toFloat(),
            cropBottom = o.optDouble("cropBottom", 1.0).toFloat(),
            posX = o.optDouble("posX", 0.5).toFloat(),
            posY = o.optDouble("posY", 0.5).toFloat(),
            scale = o.optDouble("scale", 1.0).toFloat(),
            baseVideoZoom = o.optDouble("baseVideoZoom", 1.0).toFloat(),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
            flipHorizontal = o.optBoolean("flipHorizontal", false),
            flipVertical = o.optBoolean("flipVertical", false),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            stabilizeEnabled = o.optBoolean("stabilizeEnabled", false),
            chromaKeyEnabled = o.optBoolean("chromaKeyEnabled", false),
            chromaKeyColorHex = o.optString("chromaKeyColorHex", "#00FF00"),
            chromaKeyTolerance = o.optDouble("chromaKeyTolerance", 0.25).toFloat(),
            bgRemovalMode = bgRem,
            bgRemovalStrength = o.optDouble("bgRemovalStrength", 0.45).toFloat().coerceIn(0.05f, 1f),
            motionTrackEnabled = o.optBoolean("motionTrackEnabled", false),
            motionTrackPoints = mtp,
            motionFollowClipId = o.optString("motionFollowClipId", ""),
            maskShape = clipMask,
            maskFeather = o.optDouble("maskFeather", 0.0).toFloat(),
            clipToSectionRegion = o.optBoolean("clipToSectionRegion", true),
            volume = o.optDouble("volume", 1.0).toFloat(),
            muted = o.optBoolean("muted", false),
            fadeInMs = o.optLong("fadeInMs", 0L),
            fadeOutMs = o.optLong("fadeOutMs", 0L),
            panBalance = o.optDouble("panBalance", 0.0).toFloat(),
            noiseReductionEnabled = o.optBoolean("noiseReductionEnabled", false),
            waveformPeaks = wf,
            filter = FilterPreset.values().firstOrNull { f -> f.name == o.optString("filter") } ?: FilterPreset.ORIGINAL,
            filterIntensity = o.optDouble("filterIntensity", 1.0).toFloat(),
            colorAdjust = colorAdj,
            effect = EffectType.values().firstOrNull { e -> e.name == o.optString("effect") } ?: EffectType.NONE,
            effectIntensity = o.optDouble("effectIntensity", 0.65).toFloat(),
            transitionIn = TransitionType.values().firstOrNull { tr -> tr.name == o.optString("transitionIn") } ?: TransitionType.NONE,
            transitionDurationMs = o.optLong("transitionDurationMs", 500L),
            clipAnimation = clipAnim,
            clipAnimDurationMs = o.optLong("clipAnimDurationMs", 500L),
            stickerGlyph = o.optString("stickerGlyph", ""),
            templateConfig = tc,
            textStyle = ts,
            keyframes = kfs
        )
    }
}
