package com.yt.App.youtube.record

import org.json.JSONObject

enum class PdfViewMode(val label: String) {
    READING("Reading Mode"),
    ORIGINAL_PDF("Original PDF")
}

enum class TeleprompterScrollMode(val label: String) {
    CONTINUOUS("Continuous Scroll"),
    SEGMENT_PAUSE("Segment Auto-Pause"),
    THREE_LINE_STAGE("3-Line Stage")
}

enum class ReaderThemePreset(
    val label: String,
    val bgColorArgb: Long,
    val textColorArgb: Long,
    val accentArgb: Long
) {
    DARK_NAVY("Dark Navy", 0xFF0E1525L, 0xFFF8FAFCL, 0xFFC8AA6EL),
    AMOLED_BLACK("AMOLED Black", 0xFF000000L, 0xFFFFFFFFL, 0xFFF97316L),
    WARM_SEPIA("Warm Sepia", 0xFF2B2118L, 0xFFF5E6CBL, 0xFFE6B15CL),
    PAPER_LIGHT("Paper Light", 0xFFFFFBF2L, 0xFF141821L, 0xFF1D4ED8L)
}

enum class ReaderFontPreset(val label: String) {
    DEFAULT("System"),
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono"),
    CUSTOM_TTF("Custom TTF")
}

enum class RecordCaptureMode(val label: String) {
    AUDIO_ONLY("Audio (WAV)"),
    CAMERA_VIDEO("Camera (MP4)")
}

enum class CameraLayoutMode(val label: String) {
    PIP("PiP"),
    SPLIT("Split"),
    TRANSLUCENT_OVERLAY("Overlay")
}

/**
 * Persistent reader, PDF, typography, teleprompter, and camera layout state serialized cleanly
 * alongside VoiceEnhancementSettings inside enhancementSettingsJson (preserving DB schema).
 */
data class RecordReaderSettings(
    val pdfViewMode: PdfViewMode = PdfViewMode.READING,
    val teleprompterMode: TeleprompterScrollMode = TeleprompterScrollMode.CONTINUOUS,
    val fontPreset: ReaderFontPreset = ReaderFontPreset.DEFAULT,
    val customFontPath: String = "",
    val fontBold: Boolean = true,
    val fontItalic: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val lineSpacingMult: Float = 1.45f,
    val paragraphSpacingDp: Int = 14,
    val readingWidthFrac: Float = 0.94f,
    val themePreset: ReaderThemePreset = ReaderThemePreset.DARK_NAVY,
    val pdfZoom: Float = 1.0f,
    val lastPdfPage: Int = 0,
    val lastContinuousScrollPx: Int = 0,
    val startOffsetFrac: Float = 0f,
    val continuousSpeedPxPerSec: Float = 48f,
    val mirrorTeleprompter: Boolean = false,
    val autoPageContinue: Boolean = true,
    val pageContinueDelaySec: Float = 0.8f,
    val countdownSec: Int = 0,
    val captureMode: RecordCaptureMode = RecordCaptureMode.AUDIO_ONLY,
    val cameraLayoutMode: CameraLayoutMode = CameraLayoutMode.PIP,
    val lastVideoPath: String = ""
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("pdfViewMode", pdfViewMode.name)
        put("teleprompterMode", teleprompterMode.name)
        put("fontPreset", fontPreset.name)
        put("customFontPath", customFontPath)
        put("fontBold", fontBold)
        put("fontItalic", fontItalic)
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("lineSpacingMult", lineSpacingMult.toDouble())
        put("paragraphSpacingDp", paragraphSpacingDp)
        put("readingWidthFrac", readingWidthFrac.toDouble())
        put("themePreset", themePreset.name)
        put("pdfZoom", pdfZoom.toDouble())
        put("lastPdfPage", lastPdfPage)
        put("lastContinuousScrollPx", lastContinuousScrollPx)
        put("startOffsetFrac", startOffsetFrac.toDouble())
        put("continuousSpeedPxPerSec", continuousSpeedPxPerSec.toDouble())
        put("mirrorTeleprompter", mirrorTeleprompter)
        put("autoPageContinue", autoPageContinue)
        put("pageContinueDelaySec", pageContinueDelaySec.toDouble())
        put("countdownSec", countdownSec)
        put("captureMode", captureMode.name)
        put("cameraLayoutMode", cameraLayoutMode.name)
        put("lastVideoPath", lastVideoPath)
    }

    companion object {
        fun mergeToEnhancementJson(
            dsp: VoiceEnhancementSettings,
            reader: RecordReaderSettings
        ): String {
            val root = JSONObject(dsp.toJson())
            root.put("readerPrefs", reader.toJsonObject())
            return root.toString()
        }

        fun fromEnhancementJson(json: String): RecordReaderSettings {
            if (json.isBlank() || json == "{}") return RecordReaderSettings()
            return try {
                val root = JSONObject(json)
                val o = root.optJSONObject("readerPrefs") ?: return RecordReaderSettings()
                RecordReaderSettings(
                    pdfViewMode = PdfViewMode.values().firstOrNull { it.name == o.optString("pdfViewMode") }
                        ?: PdfViewMode.READING,
                    teleprompterMode = TeleprompterScrollMode.values().firstOrNull { it.name == o.optString("teleprompterMode") }
                        ?: TeleprompterScrollMode.CONTINUOUS,
                    fontPreset = ReaderFontPreset.values().firstOrNull { it.name == o.optString("fontPreset") }
                        ?: ReaderFontPreset.DEFAULT,
                    customFontPath = o.optString("customFontPath", ""),
                    fontBold = o.optBoolean("fontBold", true),
                    fontItalic = o.optBoolean("fontItalic", false),
                    letterSpacingSp = o.optDouble("letterSpacingSp", 0.0).toFloat().coerceIn(-1f, 6f),
                    lineSpacingMult = o.optDouble("lineSpacingMult", 1.45).toFloat().coerceIn(1.1f, 2.3f),
                    paragraphSpacingDp = o.optInt("paragraphSpacingDp", 14).coerceIn(4, 36),
                    readingWidthFrac = o.optDouble("readingWidthFrac", 0.94).toFloat().coerceIn(0.60f, 1.0f),
                    themePreset = ReaderThemePreset.values().firstOrNull { it.name == o.optString("themePreset") }
                        ?: ReaderThemePreset.DARK_NAVY,
                    pdfZoom = o.optDouble("pdfZoom", 1.0).toFloat().coerceIn(1.0f, 3.0f),
                    lastPdfPage = o.optInt("lastPdfPage", 0).coerceAtLeast(0),
                    lastContinuousScrollPx = o.optInt("lastContinuousScrollPx", 0).coerceAtLeast(0),
                    startOffsetFrac = o.optDouble("startOffsetFrac", 0.0).toFloat().coerceIn(0f, 0.95f),
                    continuousSpeedPxPerSec = o.optDouble("continuousSpeedPxPerSec", 48.0).toFloat().coerceIn(12f, 240f),
                    mirrorTeleprompter = o.optBoolean("mirrorTeleprompter", false),
                    autoPageContinue = o.optBoolean("autoPageContinue", true),
                    pageContinueDelaySec = o.optDouble("pageContinueDelaySec", 0.8).toFloat().coerceIn(0.2f, 5f),
                    countdownSec = o.optInt("countdownSec", 0).coerceIn(0, 10),
                    captureMode = RecordCaptureMode.values().firstOrNull { it.name == o.optString("captureMode") }
                        ?: RecordCaptureMode.AUDIO_ONLY,
                    cameraLayoutMode = CameraLayoutMode.values().firstOrNull { it.name == o.optString("cameraLayoutMode") }
                        ?: CameraLayoutMode.PIP,
                    lastVideoPath = o.optString("lastVideoPath", "")
                )
            } catch (_: Exception) {
                RecordReaderSettings()
            }
        }
    }
}
