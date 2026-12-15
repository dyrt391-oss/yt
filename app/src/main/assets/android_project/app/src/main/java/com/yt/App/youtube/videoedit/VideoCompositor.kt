package com.yt.App.youtube.videoedit

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class MediaProbeInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int
)

private data class AnimTransform(
    val alphaMult: Float = 1f,
    val scaleMult: Float = 1f,
    val transXFrac: Float = 0f,
    val transYFrac: Float = 0f,
    val rotDegOffset: Float = 0f
)

/**
 * Memory-bounded (max 24 MB LRU cache) multi-track frame compositor used by both
 * the real-time Preview Player and the H.264 MP4 Export Engine.
 */
class VideoCompositor(private val context: Context) {

    private val cacheKb = min(16 * 1024, (Runtime.getRuntime().maxMemory() / 1024L / 14L).toInt().coerceAtLeast(4096))

    private val frameCache = object : LruCache<String, Bitmap>(cacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val imageCache = object : LruCache<String, Bitmap>(min(6 * 1024, cacheKb)) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val fontCache = HashMap<String, Typeface>()
    @Suppress("DEPRECATION")
    private val gifMovieCache = object : LruCache<String, Movie>(6) {}

    private val retrievers = object : LruCache<String, MediaMetadataRetriever>(4) {
        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: MediaMetadataRetriever,
            newValue: MediaMetadataRetriever?
        ) {
            if (oldValue !== newValue) {
                try { oldValue.release() } catch (_: Exception) {}
            }
        }
    }

    fun clearCaches() {
        frameCache.evictAll()
        imageCache.evictAll()
        gifMovieCache.evictAll()
        retrievers.evictAll()
    }

    fun probeMedia(uriString: String): MediaProbeInfo {
        if (uriString.isBlank()) return MediaProbeInfo(5000L, 1280, 720)
        val retriever = MediaMetadataRetriever()
        return try {
            setDataSourceSafe(retriever, uriString)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            MediaProbeInfo(dur.coerceAtLeast(500L), w.coerceAtLeast(160), h.coerceAtLeast(160))
        } catch (_: Exception) {
            MediaProbeInfo(5000L, 1280, 720)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * Renders the complete 8-track timeline composition at timelineMs onto targetCanvas.
     */
    fun renderFrame(
        targetCanvas: Canvas,
        width: Int,
        height: Int,
        state: TimelineState,
        timelineMs: Long,
        forExport: Boolean = false
    ) {
        targetCanvas.drawColor(Color.BLACK)
        val activeEffects = if (state.isTrackVisible(TrackType.EFFECT)) {
            state.clips.filter { it.trackType == TrackType.EFFECT && timelineMs in it.startMs..it.endMs }
        } else emptyList()

        // Apply global SHAKE transform from active EFFECT clip if present
        var shakeDx = 0f
        var shakeDy = 0f
        activeEffects.firstOrNull { it.effect == EffectType.SHAKE }?.let { eff ->
            val phase = (timelineMs / 35.0)
            val amp = eff.effectIntensity * width * 0.018f
            shakeDx = (sin(phase * 2.7) * amp).toFloat()
            shakeDy = (sin(phase * 3.9 + 1.1) * amp).toFloat()
        }

        targetCanvas.save()
        if (shakeDx != 0f || shakeDy != 0f) {
            targetCanvas.translate(shakeDx, shakeDy)
        }

        val activeSection = state.sectionAt(timelineMs)

        // 1. VIDEO track (scaled independently by Base Video Zoom; never affects overlays)
        if (state.isTrackVisible(TrackType.VIDEO)) {
            val videoClips = state.clips
                .filter { it.trackType == TrackType.VIDEO && timelineMs in it.startMs..it.endMs }
                .sortedBy { it.startMs }
            for (clip in videoClips) {
                drawVisualClip(targetCanvas, width, height, clip, activeSection, timelineMs, forExport)
            }
        }

        // 2. TEMPLATE track (always independent above VIDEO)
        if (state.isTrackVisible(TrackType.TEMPLATE)) {
            val tmplClips = state.clips
                .filter { it.trackType == TrackType.TEMPLATE && timelineMs in it.startMs..it.endMs }
                .sortedBy { it.startMs }
            for (clip in tmplClips) {
                drawTemplateClip(targetCanvas, width, height, clip, timelineMs, forExport)
            }
        }

        // 3. OVERLAY & STICKER tracks sorted by zIndex + track order + startMs
        val overlayVisible = state.isTrackVisible(TrackType.OVERLAY)
        val stickerVisible = state.isTrackVisible(TrackType.STICKER)
        if (overlayVisible || stickerVisible) {
            state.clips
                .filter {
                    timelineMs in it.startMs..it.endMs &&
                        ((overlayVisible && it.trackType == TrackType.OVERLAY) ||
                            (stickerVisible && it.trackType == TrackType.STICKER))
                }
                .sortedWith(compareBy<TimelineClip> { it.zIndex }.thenBy { it.trackType.order }.thenBy { it.startMs })
                .forEach { drawStickerOrOverlayClip(targetCanvas, width, height, state, it, activeSection, timelineMs, forExport) }
        }

        // 4. TEXT & SRT Captions track
        if (state.isTrackVisible(TrackType.TEXT)) {
            state.clips
                .filter { it.trackType == TrackType.TEXT && timelineMs in it.startMs..it.endMs }
                .sortedBy { it.startMs }
                .forEach { drawTextClip(targetCanvas, width, height, state, it, timelineMs) }
        }

        targetCanvas.restore()

        // 5. Post-render EFFECT passes
        activeEffects.forEach { eff ->
            drawPostEffect(targetCanvas, width, height, eff, timelineMs)
        }

        // 6. Editor-only motion track reticle for tracked selected clips (never exported)
        if (!forExport && state.showEditorGuides) {
            state.clips
                .filter {
                    state.selectedClipIds.contains(it.id) &&
                        it.motionTrackEnabled &&
                        timelineMs in it.startMs..it.endMs
                }
                .forEach { clip ->
                    val pt = TimelineEngine.evaluateMotionPoint(clip, timelineMs) ?: return@forEach
                    val cx = pt.x * width
                    val cy = pt.y * height
                    val r = min(width, height) * 0.045f
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#38BDF8")
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    }
                    targetCanvas.drawCircle(cx, cy, r, p)
                    targetCanvas.drawLine(cx - r * 1.4f, cy, cx + r * 1.4f, cy, p)
                    targetCanvas.drawLine(cx, cy - r * 1.4f, cx, cy + r * 1.4f, p)
                }
        }
    }

    private fun computeMotionFollowOffset(state: TimelineState, clip: TimelineClip, timelineMs: Long): Pair<Float, Float> {
        if (clip.motionFollowClipId.isBlank()) return 0f to 0f
        val target = state.clips.firstOrNull { it.id == clip.motionFollowClipId } ?: return 0f to 0f
        val pts = target.motionTrackPoints
        if (pts.isEmpty()) return 0f to 0f
        val anchor = pts.first()
        val current = TimelineEngine.evaluateMotionPoint(target, timelineMs) ?: return 0f to 0f
        return (current.x - anchor.x) to (current.y - anchor.y)
    }

    private fun computeClipAnimation(clip: TimelineClip, timelineMs: Long): AnimTransform {
        if (clip.clipAnimation == ClipAnimationPreset.NONE) return AnimTransform()
        val dur = clip.clipAnimDurationMs.coerceIn(150L, clip.durationMs.coerceAtLeast(150L))
        val intoClip = (timelineMs - clip.startMs).coerceAtLeast(0L)
        val fromEnd = (clip.endMs - timelineMs).coerceAtLeast(0L)
        val inProg = (intoClip.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val outProg = (fromEnd.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val easeOut = 1f - (1f - inProg) * (1f - inProg)

        return when (clip.clipAnimation) {
            ClipAnimationPreset.NONE -> AnimTransform()
            ClipAnimationPreset.FADE_IN -> AnimTransform(alphaMult = easeOut)
            ClipAnimationPreset.POP_IN -> AnimTransform(
                alphaMult = min(1f, inProg * 3f),
                scaleMult = 0.65f + 0.35f * easeOut + (if (inProg > 0.6f && inProg < 0.95f) 0.06f else 0f)
            )
            ClipAnimationPreset.SLIDE_LEFT -> AnimTransform(transXFrac = (1f - easeOut) * 0.45f, alphaMult = easeOut)
            ClipAnimationPreset.SLIDE_RIGHT -> AnimTransform(transXFrac = -(1f - easeOut) * 0.45f, alphaMult = easeOut)
            ClipAnimationPreset.SLIDE_UP -> AnimTransform(transYFrac = (1f - easeOut) * 0.40f, alphaMult = easeOut)
            ClipAnimationPreset.SLIDE_DOWN -> AnimTransform(transYFrac = -(1f - easeOut) * 0.40f, alphaMult = easeOut)
            ClipAnimationPreset.ZOOM_IN -> AnimTransform(scaleMult = 0.78f + 0.22f * easeOut, alphaMult = min(1f, inProg * 2.5f))
            ClipAnimationPreset.ZOOM_OUT -> AnimTransform(scaleMult = 1.25f - 0.25f * easeOut, alphaMult = min(1f, inProg * 2.5f))
            ClipAnimationPreset.SPIN_IN -> AnimTransform(rotDegOffset = (1f - easeOut) * -180f, scaleMult = 0.55f + 0.45f * easeOut, alphaMult = easeOut)
            ClipAnimationPreset.SHAKE_IN -> {
                val decay = (1f - inProg).coerceAtLeast(0f)
                val sx = sin(intoClip / 28.0).toFloat() * 0.03f * decay
                AnimTransform(transXFrac = sx)
            }
            ClipAnimationPreset.FADE_OUT -> AnimTransform(alphaMult = outProg)
            ClipAnimationPreset.SLIDE_OUT_LEFT -> AnimTransform(transXFrac = -(1f - outProg) * 0.45f, alphaMult = outProg)
            ClipAnimationPreset.ZOOM_OUT_EXIT -> AnimTransform(scaleMult = 0.72f + 0.28f * outProg, alphaMult = outProg)
            ClipAnimationPreset.COMBO_BOUNCE -> {
                val bounce = 1f + sin(inProg * PI).toFloat() * 0.14f * (1f - inProg)
                AnimTransform(scaleMult = bounce * (0.85f + 0.15f * min(1f, outProg * 2f)), alphaMult = min(1f, min(inProg * 4f, outProg * 4f)))
            }
        }
    }

    private fun drawVisualClip(
        canvas: Canvas,
        width: Int,
        height: Int,
        clip: TimelineClip,
        section: TimelineSection?,
        timelineMs: Long,
        forExport: Boolean
    ) {
        val sourceMs = computeSourceTimestampMs(clip, timelineMs)
        val bmp = if (clip.mediaUri.isNotBlank()) {
            sampleVideoFrame(clip.mediaUri, sourceMs, maxW = if (forExport) width else min(width, 640))
        } else null

        val panOffsetX = ((section?.baseVideoPanX ?: 0.5f) - 0.5f)
        val panOffsetY = ((section?.baseVideoPanY ?: 0.5f) - 0.5f)
        val posX = TimelineEngine.interpolateProperty(clip, KeyframeProperty.POSITION_X, timelineMs, clip.posX) + panOffsetX
        val posY = TimelineEngine.interpolateProperty(clip, KeyframeProperty.POSITION_Y, timelineMs, clip.posY) + panOffsetY
        val baseZoom = clip.baseVideoZoom * (section?.baseVideoZoom ?: 1.0f)
        val kfScale = TimelineEngine.interpolateProperty(clip, KeyframeProperty.SCALE, timelineMs, clip.scale) * baseZoom
        val rotDeg = TimelineEngine.interpolateProperty(clip, KeyframeProperty.ROTATION, timelineMs, clip.rotationDeg)
        val baseOpacity = TimelineEngine.interpolateProperty(clip, KeyframeProperty.OPACITY, timelineMs, clip.opacity)

        // Transition progress at clip start
        val relMs = (timelineMs - clip.startMs).coerceAtLeast(0L)
        val transProg = if (clip.transitionIn != TransitionType.NONE && clip.transitionDurationMs > 0L && relMs < clip.transitionDurationMs) {
            (relMs.toFloat() / clip.transitionDurationMs.toFloat()).coerceIn(0f, 1f)
        } else 1f

        val anim = computeClipAnimation(clip, timelineMs)
        var alpha = (baseOpacity * anim.alphaMult * 255f).toInt().coerceIn(0, 255)
        var extraScale = anim.scaleMult
        var extraTransX = anim.transXFrac * width
        val extraTransY = anim.transYFrac * height
        var extraRot = anim.rotDegOffset

        when (clip.transitionIn) {
            TransitionType.FADE, TransitionType.DISSOLVE -> alpha = (alpha * transProg).toInt()
            TransitionType.ZOOM -> {
                extraScale *= (0.72f + 0.28f * transProg)
                alpha = (alpha * transProg).toInt()
            }
            TransitionType.SLIDE -> extraTransX += (1f - transProg) * width
            TransitionType.ROTATE -> {
                extraRot += (1f - transProg) * 35f
                alpha = (alpha * transProg).toInt()
            }
            else -> {}
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha
            colorFilter = buildCombinedColorMatrix(clip.filter, clip.filterIntensity, clip.colorAdjust)
        }

        canvas.save()
        if (clip.transitionIn == TransitionType.WIPE && transProg < 1f) {
            canvas.clipRect(0f, 0f, width * transProg, height.toFloat())
        }

        val cx = posX * width + extraTransX
        val cy = posY * height + extraTransY
        canvas.translate(cx, cy)
        canvas.rotate(rotDeg + extraRot)
        canvas.scale(
            kfScale * extraScale * (if (clip.flipHorizontal) -1f else 1f),
            kfScale * extraScale * (if (clip.flipVertical) -1f else 1f)
        )

        if (bmp != null) {
            val cLeft = (clip.cropLeft.coerceIn(0f, 0.9f) * bmp.width).toInt()
            val cTop = (clip.cropTop.coerceIn(0f, 0.9f) * bmp.height).toInt()
            val cRight = (clip.cropRight.coerceIn(0.1f, 1f) * bmp.width).toInt().coerceAtLeast(cLeft + 4)
            val cBottom = (clip.cropBottom.coerceIn(0.1f, 1f) * bmp.height).toInt().coerceAtLeast(cTop + 4)

            val stabMarginX = if (clip.stabilizeEnabled) ((cRight - cLeft) * 0.05f).toInt() else 0
            val stabMarginY = if (clip.stabilizeEnabled) ((cBottom - cTop) * 0.05f).toInt() else 0
            val srcRect = Rect(cLeft + stabMarginX, cTop + stabMarginY, cRight - stabMarginX, cBottom - stabMarginY)

            val srcW = (srcRect.width()).coerceAtLeast(1).toFloat()
            val srcH = (srcRect.height()).coerceAtLeast(1).toFloat()
            val fitScale = min(width / srcW, height / srcH)
            val dstW = srcW * fitScale
            val dstH = srcH * fitScale
            val dstRect = RectF(-dstW / 2f, -dstH / 2f, dstW / 2f, dstH / 2f)

            val effectiveBgMode = resolveEffectiveBgRemoval(clip)
            val toDraw = if (effectiveBgMode != BackgroundRemovalMode.NONE) {
                applyBackgroundRemoval(bmp, effectiveBgMode, clip.chromaKeyColorHex, clip.chromaKeyTolerance, clip.bgRemovalStrength)
            } else bmp

            canvas.drawBitmap(toDraw, srcRect, dstRect, paint)
            if (toDraw !== bmp) toDraw.recycle()
        } else {
            val boxPaint = Paint().apply {
                color = Color.parseColor("#1D2A44")
                this.alpha = alpha
            }
            canvas.drawRect(-width / 2f, -height / 2f, width / 2f, height / 2f, boxPaint)
        }

        if (clip.transitionIn == TransitionType.FLASH && transProg < 1f) {
            val flashPaint = Paint().apply { color = Color.argb(((1f - transProg) * 210).toInt(), 255, 255, 255) }
            canvas.drawRect(-width / 2f, -height / 2f, width / 2f, height / 2f, flashPaint)
        }

        canvas.restore()

        if (clip.colorAdjust.vignette > 0.02f) {
            drawVignettePass(canvas, width, height, clip.colorAdjust.vignette)
        }
        if (clip.effect != EffectType.NONE) {
            drawPostEffect(canvas, width, height, clip, timelineMs)
        }
    }

    private fun drawTemplateClip(
        canvas: Canvas,
        width: Int,
        height: Int,
        clip: TimelineClip,
        timelineMs: Long,
        forExport: Boolean
    ) {
        val tc = clip.templateConfig ?: TemplateConfig()
        val relMs = (timelineMs - clip.startMs).coerceAtLeast(0L)
        val prog = (relMs.toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

        val bgColor = parseColorSafe(tc.backgroundColorHex, Color.argb(210, 11, 16, 32))
        canvas.save()

        val bgUri = tc.backgroundVideoUri.ifBlank { clip.mediaUri }
        if (bgUri.isNotBlank()) {
            val srcMs = computeSourceTimestampMs(clip, timelineMs)
            val bmp = sampleVideoFrame(bgUri, srcMs, maxW = if (forExport) width else min(width, 640))
            if (bmp != null) {
                val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
                val p = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = buildCombinedColorMatrix(clip.filter, clip.filterIntensity, clip.colorAdjust)
                }
                canvas.drawBitmap(bmp, null, dst, p)
            } else {
                canvas.drawColor(bgColor)
            }
        } else {
            canvas.drawColor(bgColor)
        }

        val displayText = when (tc.animation) {
            "TYPEWRITER" -> {
                val chars = ((tc.text.length * min(1f, prog * 1.4f))).toInt().coerceIn(0, tc.text.length)
                tc.text.take(chars)
            }
            else -> tc.text
        }

        if (displayText.isNotBlank()) {
            val alpha = when (tc.animation) {
                "FADE_IN" -> min(1f, prog * 4f)
                else -> 1f
            }
            val slideY = if (tc.animation == "SLIDE_UP") (1f - min(1f, prog * 4f)) * height * 0.14f else 0f
            val popScale = if (tc.animation == "POP") 0.7f + 0.3f * min(1f, prog * 5f) else 1f
            val yRatio = when (tc.textPosition) {
                "TOP" -> 0.18f
                "BOTTOM" -> 0.80f
                else -> 0.50f
            }
            renderRichText(
                canvas = canvas,
                width = width,
                height = height,
                text = displayText,
                fontSizeSp = tc.fontSizeSp,
                fontColorHex = tc.fontColorHex,
                alignment = tc.textAlignment,
                posX = clip.posX,
                posY = yRatio,
                slideOffsetY = slideY,
                scale = popScale,
                alpha = alpha,
                bold = true,
                italic = false,
                outline = tc.outlineEnabled,
                shadow = tc.shadowEnabled,
                englishFontPath = tc.englishFontPath,
                amharicFontPath = tc.amharicFontPath,
                boxBgHex = "#00000000"
            )
        }
        canvas.restore()
    }

    private fun drawTextClip(
        canvas: Canvas,
        width: Int,
        height: Int,
        state: TimelineState,
        clip: TimelineClip,
        timelineMs: Long
    ) {
        val ts = clip.textStyle ?: return
        if (ts.text.isBlank()) return
        val relMs = (timelineMs - clip.startMs).coerceAtLeast(0L)
        val prog = (relMs.toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val display = if (ts.animation == "TYPEWRITER") {
            ts.text.take((ts.text.length * min(1f, prog * 1.3f)).toInt())
        } else ts.text

        val (followDx, followDy) = computeMotionFollowOffset(state, clip, timelineMs)
        val anim = computeClipAnimation(clip, timelineMs)
        val yRatio = TimelineEngine.interpolateProperty(clip, KeyframeProperty.TEXT_POSITION, timelineMs, clip.posY) + followDy + anim.transYFrac
        val xRatio = TimelineEngine.interpolateProperty(clip, KeyframeProperty.POSITION_X, timelineMs, clip.posX) + followDx + anim.transXFrac
        val sizeSp = TimelineEngine.interpolateProperty(clip, KeyframeProperty.TEXT_SIZE, timelineMs, ts.fontSizeSp.toFloat()).toInt()
        val opacity = TimelineEngine.interpolateProperty(clip, KeyframeProperty.OPACITY, timelineMs, clip.opacity) * anim.alphaMult

        renderRichText(
            canvas = canvas,
            width = width,
            height = height,
            text = display,
            fontSizeSp = sizeSp,
            fontColorHex = ts.fontColorHex,
            alignment = ts.alignment,
            posX = xRatio,
            posY = yRatio,
            slideOffsetY = 0f,
            scale = anim.scaleMult,
            alpha = opacity,
            bold = ts.bold,
            italic = ts.italic,
            outline = ts.outlineEnabled,
            shadow = ts.shadowEnabled,
            englishFontPath = ts.englishFontPath,
            amharicFontPath = ts.amharicFontPath,
            boxBgHex = ts.backgroundColorHex
        )
    }

    private fun renderRichText(
        canvas: Canvas,
        width: Int,
        height: Int,
        text: String,
        fontSizeSp: Int,
        fontColorHex: String,
        alignment: String,
        posX: Float,
        posY: Float,
        slideOffsetY: Float,
        scale: Float,
        alpha: Float,
        bold: Boolean,
        italic: Boolean,
        outline: Boolean,
        shadow: Boolean,
        englishFontPath: String,
        amharicFontPath: String,
        boxBgHex: String
    ) {
        val hasEthiopic = text.any { it.code in 0x1200..0x137F || it.code in 0xAB00..0xAB2F }
        val chosenFontPath = if (hasEthiopic && amharicFontPath.isNotBlank()) amharicFontPath else englishFontPath
        val baseTf = loadTypeface(chosenFontPath) ?: Typeface.DEFAULT
        val styleBits = (if (bold) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0)
        val tf = Typeface.create(baseTf, styleBits)

        val pxSize = (fontSizeSp * (width / 720f) * 1.4f).coerceIn(14f, width * 0.16f)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = pxSize
            color = parseColorSafe(fontColorHex, Color.WHITE)
            this.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
            if (shadow) {
                setShadowLayer(6f, 2f, 3f, Color.argb(200, 0, 0, 0))
            }
        }

        val layoutAlign = when (alignment) {
            "LEFT", "START" -> Layout.Alignment.ALIGN_NORMAL
            "RIGHT", "END" -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }
        val boxMaxWidth = (width * 0.86f).toInt().coerceAtLeast(100)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, boxMaxWidth)
            .setAlignment(layoutAlign)
            .setLineSpacing(0f, 1.15f)
            .build()

        canvas.save()
        val cx = posX * width
        val cy = posY * height + slideOffsetY
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-boxMaxWidth / 2f, -layout.height / 2f)

        val bgColor = parseColorSafe(boxBgHex, Color.TRANSPARENT)
        if (Color.alpha(bgColor) > 4) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            canvas.drawRoundRect(
                RectF(-14f, -8f, boxMaxWidth + 14f, layout.height + 8f),
                12f, 12f, bgPaint
            )
        }

        if (outline) {
            val strokeTp = TextPaint(tp).apply {
                style = Paint.Style.STROKE
                strokeWidth = (pxSize * 0.11f).coerceIn(2f, 8f)
                color = Color.BLACK
                this.alpha = (alpha.coerceIn(0f, 1f) * 235).toInt()
                clearShadowLayer()
            }
            StaticLayout.Builder.obtain(text, 0, text.length, strokeTp, boxMaxWidth)
                .setAlignment(layoutAlign)
                .setLineSpacing(0f, 1.15f)
                .build()
                .draw(canvas)
        }

        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawStickerOrOverlayClip(
        canvas: Canvas,
        width: Int,
        height: Int,
        state: TimelineState,
        clip: TimelineClip,
        section: TimelineSection?,
        timelineMs: Long,
        forExport: Boolean
    ) {
        val (followDx, followDy) = computeMotionFollowOffset(state, clip, timelineMs)
        val anim = computeClipAnimation(clip, timelineMs)
        val posX = TimelineEngine.interpolateProperty(clip, KeyframeProperty.POSITION_X, timelineMs, clip.posX) + followDx + anim.transXFrac
        val posY = TimelineEngine.interpolateProperty(clip, KeyframeProperty.POSITION_Y, timelineMs, clip.posY) + followDy + anim.transYFrac
        val secOverlayZoom = section?.overlayZoom ?: 1.0f
        val sc = TimelineEngine.interpolateProperty(clip, KeyframeProperty.SCALE, timelineMs, clip.scale) * secOverlayZoom * anim.scaleMult
        val rot = TimelineEngine.interpolateProperty(clip, KeyframeProperty.ROTATION, timelineMs, clip.rotationDeg) + anim.rotDegOffset
        val op = TimelineEngine.interpolateProperty(clip, KeyframeProperty.OPACITY, timelineMs, clip.opacity) * anim.alphaMult

        canvas.save()

        if (clip.clipToSectionRegion && section != null) {
            val regRect = RectF(
                section.overlayRegionLeft.coerceIn(0f, 0.9f) * width,
                section.overlayRegionTop.coerceIn(0f, 0.9f) * height,
                section.overlayRegionRight.coerceIn(0.1f, 1f) * width,
                section.overlayRegionBottom.coerceIn(0.1f, 1f) * height
            )
            if (section.overlayMaskShape != OverlayMaskShape.NONE ||
                section.overlayRegionLeft > 0f || section.overlayRegionTop > 0f ||
                section.overlayRegionRight < 1f || section.overlayRegionBottom < 1f
            ) {
                clipCanvasToMask(canvas, regRect, section.overlayMaskShape)
            }
        }

        canvas.translate(posX * width, posY * height)
        canvas.rotate(rot)
        canvas.scale(
            sc * (if (clip.flipHorizontal) -1f else 1f),
            sc * (if (clip.flipVertical) -1f else 1f)
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (op.coerceIn(0f, 1f) * 255).toInt()
            colorFilter = buildCombinedColorMatrix(clip.filter, clip.filterIntensity, clip.colorAdjust)
        }

        if (clip.textStyle != null && clip.textStyle.text.isNotBlank() && clip.mediaUri.isBlank()) {
            canvas.restore()
            drawTextClip(canvas, width, height, state, clip, timelineMs)
            return
        }

        if (clip.mediaUri.isNotBlank()) {
            val isGifOrAnim = clip.isAnimatedMedia ||
                clip.mimeType.contains("gif", ignoreCase = true) ||
                clip.mediaUri.endsWith(".gif", ignoreCase = true)
            val isVideoOverlay = !isGifOrAnim && (
                clip.mimeType.startsWith("video/") ||
                    clip.mediaUri.endsWith(".mp4", ignoreCase = true) ||
                    clip.mediaUri.endsWith(".mov", ignoreCase = true) ||
                    clip.mediaUri.endsWith(".mkv", ignoreCase = true)
                )

            val animatedDrawn = if (isGifOrAnim) {
                drawAnimatedGifOverlay(canvas, width, height, clip, timelineMs, paint)
            } else false

            if (!animatedDrawn) {
                val bmp = if (isVideoOverlay) {
                    val srcMs = computeSourceTimestampMs(clip, timelineMs)
                    sampleVideoFrame(clip.mediaUri, srcMs, maxW = if (forExport) width else min(width, 640))
                } else {
                    loadImageSafe(clip.mediaUri, maxDim = if (forExport) 1080 else 512)
                }

                if (bmp != null) {
                    val cLeft = (clip.cropLeft.coerceIn(0f, 0.9f) * bmp.width).toInt()
                    val cTop = (clip.cropTop.coerceIn(0f, 0.9f) * bmp.height).toInt()
                    val cRight = (clip.cropRight.coerceIn(0.1f, 1f) * bmp.width).toInt().coerceAtLeast(cLeft + 4)
                    val cBottom = (clip.cropBottom.coerceIn(0.1f, 1f) * bmp.height).toInt().coerceAtLeast(cTop + 4)
                    val srcRect = Rect(cLeft, cTop, cRight, cBottom)

                    val aspect = (srcRect.height().toFloat() / srcRect.width().coerceAtLeast(1))
                    val targetW = if (isVideoOverlay) width * 0.45f else width * 0.36f
                    val targetH = targetW * aspect
                    val dstRect = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)

                    if (clip.maskShape != OverlayMaskShape.NONE) {
                        clipCanvasToMask(canvas, dstRect, clip.maskShape)
                    }

                    val effectiveBgMode = resolveEffectiveBgRemoval(clip)
                    val toDraw = if (effectiveBgMode != BackgroundRemovalMode.NONE) {
                        applyBackgroundRemoval(bmp, effectiveBgMode, clip.chromaKeyColorHex, clip.chromaKeyTolerance, clip.bgRemovalStrength)
                    } else bmp

                    canvas.drawBitmap(toDraw, srcRect, dstRect, paint)
                    if (toDraw !== bmp) toDraw.recycle()
                }
            }
        } else if (clip.stickerGlyph.isNotBlank()) {
            when (clip.stickerGlyph) {
                "SHAPE_CIRCLE" -> {
                    val p = Paint(paint).apply { color = Color.parseColor("#3B82F6"); style = Paint.Style.STROKE; strokeWidth = 8f }
                    canvas.drawCircle(0f, 0f, width * 0.10f, p)
                }
                "SHAPE_ARROW" -> {
                    val p = Paint(paint).apply { color = Color.parseColor("#F59E0B"); style = Paint.Style.FILL }
                    val path = Path().apply {
                        moveTo(-50f, -15f); lineTo(20f, -15f); lineTo(20f, -40f)
                        lineTo(65f, 0f); lineTo(20f, 40f); lineTo(20f, 15f); lineTo(-50f, 15f); close()
                    }
                    canvas.drawPath(path, p)
                }
                "SHAPE_SUBSCRIBE" -> {
                    val bg = Paint(paint).apply { color = Color.parseColor("#DC2626") }
                    canvas.drawRoundRect(RectF(-110f, -32f, 110f, 32f), 16f, 16f, bg)
                    val tp = Paint(paint).apply {
                        color = Color.WHITE
                        textSize = 28f
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    canvas.drawText("SUBSCRIBE", 0f, 10f, tp)
                }
                else -> {
                    val tp = Paint(paint).apply {
                        textSize = width * 0.12f
                        textAlign = Paint.Align.CENTER
                        color = Color.WHITE
                    }
                    canvas.drawText(clip.stickerGlyph, 0f, tp.textSize * 0.35f, tp)
                }
            }
        }
        canvas.restore()
    }

    private fun resolveEffectiveBgRemoval(clip: TimelineClip): BackgroundRemovalMode = when {
        clip.bgRemovalMode != BackgroundRemovalMode.NONE -> clip.bgRemovalMode
        clip.chromaKeyEnabled -> BackgroundRemovalMode.CHROMA_KEY
        else -> BackgroundRemovalMode.NONE
    }

    private fun clipCanvasToMask(canvas: Canvas, bounds: RectF, shape: OverlayMaskShape) {
        val path = Path()
        when (shape) {
            OverlayMaskShape.NONE, OverlayMaskShape.RECTANGLE -> path.addRect(bounds, Path.Direction.CW)
            OverlayMaskShape.ROUNDED_RECT -> {
                val r = min(bounds.width(), bounds.height()) * 0.14f
                path.addRoundRect(bounds, r, r, Path.Direction.CW)
            }
            OverlayMaskShape.CIRCLE -> {
                val radius = min(bounds.width(), bounds.height()) * 0.5f
                path.addCircle(bounds.centerX(), bounds.centerY(), radius, Path.Direction.CW)
            }
            OverlayMaskShape.ELLIPSE -> path.addOval(bounds, Path.Direction.CW)
            OverlayMaskShape.DIAMOND -> {
                path.moveTo(bounds.centerX(), bounds.top)
                path.lineTo(bounds.right, bounds.centerY())
                path.lineTo(bounds.centerX(), bounds.bottom)
                path.lineTo(bounds.left, bounds.centerY())
                path.close()
            }
        }
        canvas.clipPath(path)
    }

    @Suppress("DEPRECATION")
    private fun drawAnimatedGifOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        clip: TimelineClip,
        timelineMs: Long,
        paint: Paint
    ): Boolean {
        val movie = loadGifMovieSafe(clip.mediaUri) ?: return false
        val mw = movie.width().coerceAtLeast(1)
        val mh = movie.height().coerceAtLeast(1)
        val dur = movie.duration().coerceAtLeast(1000)
        val relMs = ((timelineMs - clip.startMs).coerceAtLeast(0L) % dur.toLong()).toInt()
        movie.setTime(relMs)

        val targetW = width * 0.38f
        val targetH = targetW * (mh.toFloat() / mw.toFloat())
        val dstRect = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)

        return try {
            val frameBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            val frameCanvas = Canvas(frameBmp)
            frameCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            movie.draw(frameCanvas, 0f, 0f)

            if (clip.maskShape != OverlayMaskShape.NONE) {
                clipCanvasToMask(canvas, dstRect, clip.maskShape)
            }
            val effectiveBgMode = resolveEffectiveBgRemoval(clip)
            val finalBmp = if (effectiveBgMode != BackgroundRemovalMode.NONE) {
                applyBackgroundRemoval(frameBmp, effectiveBgMode, clip.chromaKeyColorHex, clip.chromaKeyTolerance, clip.bgRemovalStrength).also {
                    if (it !== frameBmp) frameBmp.recycle()
                }
            } else frameBmp

            canvas.drawBitmap(finalBmp, null, dstRect, paint)
            finalBmp.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun loadGifMovieSafe(uriString: String): Movie? {
        if (uriString.isBlank()) return null
        gifMovieCache.get(uriString)?.let { return it }
        return try {
            val bytes = if (File(uriString).exists()) {
                File(uriString).readBytes()
            } else {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use { it.readBytes() }
            }
            if (bytes != null && bytes.isNotEmpty()) {
                Movie.decodeByteArray(bytes, 0, bytes.size)?.also {
                    gifMovieCache.put(uriString, it)
                }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun drawVignettePass(canvas: Canvas, width: Int, height: Int, amount: Float) {
        val clamped = amount.coerceIn(0f, 1f)
        val p = Paint().apply {
            shader = RadialGradient(
                width / 2f, height / 2f,
                max(width, height) * 0.68f,
                intArrayOf(Color.TRANSPARENT, Color.argb((215 * clamped).toInt(), 0, 0, 0)),
                floatArrayOf(0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
    }

    private fun drawPostEffect(canvas: Canvas, width: Int, height: Int, clip: TimelineClip, timelineMs: Long) {
        val intensity = clip.effectIntensity.coerceIn(0.1f, 1f)
        when (clip.effect) {
            EffectType.VIGNETTE -> drawVignettePass(canvas, width, height, intensity)
            EffectType.LIGHT_LEAK -> {
                val p = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, width * 0.7f, height * 0.6f,
                        Color.argb((130 * intensity).toInt(), 255, 145, 55),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            EffectType.FLASH -> {
                val pulse = ((sin(timelineMs / 65.0) + 1.0) * 0.5).toFloat()
                val p = Paint().apply { color = Color.argb((110 * intensity * pulse).toInt(), 255, 255, 255) }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            EffectType.GLOW -> {
                val p = Paint().apply {
                    shader = RadialGradient(
                        width / 2f, height / 2f, width * 0.6f,
                        Color.argb((80 * intensity).toInt(), 255, 240, 200),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            EffectType.GLITCH, EffectType.RGB_SPLIT -> {
                val rnd = Random((timelineMs / 50L).toInt())
                val barCount = (4 * intensity).toInt().coerceAtLeast(2)
                val p = Paint()
                for (i in 0 until barCount) {
                    val y = rnd.nextFloat() * height
                    val h = 6f + rnd.nextFloat() * 18f
                    p.color = if (i % 2 == 0) Color.argb(95, 0, 240, 255) else Color.argb(95, 255, 40, 120)
                    canvas.drawRect(0f, y, width.toFloat(), y + h, p)
                }
            }
            EffectType.FILM_GRAIN, EffectType.NOISE -> {
                val rnd = Random((timelineMs / 40L).toInt())
                val p = Paint().apply { color = Color.argb((55 * intensity).toInt(), 220, 220, 220) }
                for (i in 0 until 85) {
                    val x = rnd.nextFloat() * width
                    val y = rnd.nextFloat() * height
                    canvas.drawRect(x, y, x + 2.5f, y + 2.5f, p)
                }
            }
            EffectType.BLUR, EffectType.MOTION_BLUR -> {
                val p = Paint().apply { color = Color.argb((42 * intensity).toInt(), 20, 24, 34) }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            else -> {}
        }
    }

    private fun buildCombinedColorMatrix(
        preset: FilterPreset,
        intensity: Float,
        adjust: ColorAdjustment
    ): ColorMatrixColorFilter? {
        if (preset == FilterPreset.ORIGINAL && adjust.isIdentity()) return null

        val combined = ColorMatrix()

        // 1. Apply Filter Preset
        if (preset != FilterPreset.ORIGINAL) {
            val presetCm = ColorMatrix()
            when (preset) {
                FilterPreset.BLACK_AND_WHITE -> presetCm.setSaturation(1f - intensity)
                FilterPreset.CINEMATIC -> presetCm.set(
                    floatArrayOf(
                        1.12f, 0f, -0.04f, 0f, -8f,
                        0f, 1.04f, 0.02f, 0f, -6f,
                        -0.05f, 0.04f, 1.15f, 0f, 4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                FilterPreset.VINTAGE -> presetCm.set(
                    floatArrayOf(
                        0.95f, 0.25f, 0.05f, 0f, 10f,
                        0.05f, 0.85f, 0.05f, 0f, 6f,
                        0f, 0.1f, 0.65f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                FilterPreset.WARM -> presetCm.setScale(1.14f, 1.03f, 0.88f, 1f)
                FilterPreset.COOL -> presetCm.setScale(0.88f, 1.02f, 1.18f, 1f)
                FilterPreset.CONTRAST -> {
                    val c = 1f + 0.5f * intensity
                    val t = (-0.5f * c + 0.5f) * 255f
                    presetCm.set(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f))
                }
                FilterPreset.BRIGHTNESS -> {
                    val b = 45f * intensity
                    presetCm.set(floatArrayOf(1f, 0f, 0f, 0f, b, 0f, 1f, 0f, 0f, b, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f))
                }
                FilterPreset.SATURATION -> presetCm.setSaturation(1f + 0.85f * intensity)
                FilterPreset.EXPOSURE -> presetCm.setScale(1f + 0.35f * intensity, 1f + 0.35f * intensity, 1f + 0.35f * intensity, 1f)
                FilterPreset.SHARPNESS -> presetCm.setScale(1.06f, 1.06f, 1.06f, 1f)
                FilterPreset.ORIGINAL -> {}
            }
            combined.postConcat(presetCm)
        }

        // 2. Apply Manual Color Grading Sliders
        if (!adjust.isIdentity()) {
            // Saturation
            if (adjust.saturation != 1f) {
                val satCm = ColorMatrix().apply { setSaturation(adjust.saturation.coerceIn(0f, 2.5f)) }
                combined.postConcat(satCm)
            }
            // Exposure + Warmth + Tint + Sharpness punch
            val expMult = (1f + adjust.exposure * 0.7f).coerceIn(0.3f, 2.2f)
            val sharpBoost = 1f + adjust.sharpness * 0.14f
            val rScale = (expMult * sharpBoost * (1f + adjust.warmth * 0.24f) * (1f - adjust.tint * 0.10f)).coerceIn(0.2f, 2.5f)
            val gScale = (expMult * sharpBoost * (1f + adjust.tint * 0.20f)).coerceIn(0.2f, 2.5f)
            val bScale = (expMult * sharpBoost * (1f - adjust.warmth * 0.24f) * (1f - adjust.tint * 0.10f)).coerceIn(0.2f, 2.5f)
            if (rScale != 1f || gScale != 1f || bScale != 1f) {
                val scaleCm = ColorMatrix().apply { setScale(rScale, gScale, bScale, 1f) }
                combined.postConcat(scaleCm)
            }
            // Contrast + Brightness
            val c = adjust.contrast.coerceIn(0.25f, 2.2f)
            val bOff = adjust.brightness.coerceIn(-1f, 1f) * 90f
            val t = (-0.5f * c + 0.5f) * 255f + bOff
            if (c != 1f || bOff != 0f) {
                val cbCm = ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                combined.postConcat(cbCm)
            }
        }

        return ColorMatrixColorFilter(combined)
    }

    private fun applyBackgroundRemoval(
        src: Bitmap,
        mode: BackgroundRemovalMode,
        chromaHex: String,
        chromaTol: Float,
        strength: Float
    ): Bitmap {
        return when (mode) {
            BackgroundRemovalMode.NONE -> src
            BackgroundRemovalMode.CHROMA_KEY -> applySimpleChromaKey(src, chromaHex, chromaTol)
            BackgroundRemovalMode.LUMA_DARK_CUT -> applyLumaCut(src, removeDark = true, strength = strength)
            BackgroundRemovalMode.LUMA_BRIGHT_CUT -> applyLumaCut(src, removeDark = false, strength = strength)
            BackgroundRemovalMode.SMART_PORTRAIT_MATTE -> applySmartPerimeterMatte(src, strength)
        }
    }

    private fun applyLumaCut(src: Bitmap, removeDark: Boolean, strength: Float): Bitmap {
        val copy = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = copy.width
        val h = copy.height
        val row = IntArray(w)
        val threshold = (strength.coerceIn(0.1f, 0.9f) * 200f)
        val feather = 36f
        for (y in 0 until h) {
            copy.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val p = row[x]
                val a = Color.alpha(p)
                if (a == 0) continue
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val dist = if (removeDark) luma else (255f - luma)
                if (dist <= threshold) {
                    row[x] = Color.TRANSPARENT
                } else if (dist < threshold + feather) {
                    val t = ((dist - threshold) / feather).coerceIn(0f, 1f)
                    row[x] = Color.argb((a * t).toInt().coerceIn(0, 255), r, g, b)
                }
            }
            copy.setPixels(row, 0, w, 0, y, w, 1)
        }
        return copy
    }

    /**
     * Adaptive border-color + center-weighted portrait/subject matte that separates
     * studio/wall backgrounds cleanly on-device with smooth edge alpha feathering.
     */
    private fun applySmartPerimeterMatte(src: Bitmap, strength: Float): Bitmap {
        val copy = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = copy.width
        val h = copy.height
        // Sample average backdrop color along top/left/right perimeter edges
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var cnt = 0L
        val stepX = max(1, w / 24)
        val stepY = max(1, h / 24)
        for (x in 0 until w step stepX) {
            val topP = copy.getPixel(x, 0)
            sumR += Color.red(topP); sumG += Color.green(topP); sumB += Color.blue(topP); cnt++
        }
        for (y in 0 until h step stepY) {
            val lP = copy.getPixel(0, y)
            val rP = copy.getPixel(w - 1, y)
            sumR += Color.red(lP) + Color.red(rP)
            sumG += Color.green(lP) + Color.green(rP)
            sumB += Color.blue(lP) + Color.blue(rP)
            cnt += 2
        }
        val bgR = (sumR / max(1L, cnt)).toInt()
        val bgG = (sumG / max(1L, cnt)).toInt()
        val bgB = (sumB / max(1L, cnt)).toInt()

        val hardDist = strength.coerceIn(0.1f, 0.95f) * 145f
        val softDist = hardDist + 48f
        val row = IntArray(w)
        val cx = w / 2f
        val cy = h * 0.48f

        for (y in 0 until h) {
            copy.getPixels(row, 0, w, 0, y, w, 1)
            val ny = (y - cy) / (h * 0.55f).coerceAtLeast(1f)
            for (x in 0 until w) {
                val p = row[x]
                val a = Color.alpha(p)
                if (a == 0) continue
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                val nx = (x - cx) / (w * 0.48f).coerceAtLeast(1f)
                val radialBias = hypot(nx, ny).coerceIn(0.4f, 1.35f)
                val dr = (r - bgR).toFloat()
                val dg = (g - bgG).toFloat()
                val db = (b - bgB).toFloat()
                val colorDist = sqrt(dr * dr + dg * dg + db * db) / radialBias
                if (colorDist <= hardDist) {
                    row[x] = Color.TRANSPARENT
                } else if (colorDist < softDist) {
                    val t = ((colorDist - hardDist) / (softDist - hardDist)).coerceIn(0f, 1f)
                    row[x] = Color.argb((a * t).toInt().coerceIn(0, 255), r, g, b)
                }
            }
            copy.setPixels(row, 0, w, 0, y, w, 1)
        }
        return copy
    }

    private fun applySimpleChromaKey(src: Bitmap, colorHex: String, tolerance: Float): Bitmap {
        val target = parseColorSafe(colorHex, Color.GREEN)
        val tr = Color.red(target)
        val tg = Color.green(target)
        val tb = Color.blue(target)
        val hardDistSq = (tolerance.coerceIn(0.05f, 0.85f) * 380f).let { it * it }
        val softDistSq = (tolerance.coerceIn(0.05f, 0.85f) * 485f).let { it * it }
        val copy = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = copy.width
        val h = copy.height
        val row = IntArray(w)
        for (y in 0 until h) {
            copy.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val p = row[x]
                val a = Color.alpha(p)
                if (a == 0) continue
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                val dr = r - tr
                val dg = g - tg
                val db = b - tb
                val distSq = (dr * dr + dg * dg + db * db).toFloat()
                if (distSq <= hardDistSq) {
                    row[x] = Color.TRANSPARENT
                } else if (distSq < softDistSq) {
                    val t = ((distSq - hardDistSq) / (softDistSq - hardDistSq).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val newA = (a * t).toInt().coerceIn(0, 255)
                    row[x] = Color.argb(newA, r, g, b)
                }
            }
            copy.setPixels(row, 0, w, 0, y, w, 1)
        }
        return copy
    }

    /**
     * Computes real on-device SAD block-matched motion tracking anchor points across a video clip.
     */
    fun autoTrackRegion(
        clip: TimelineClip,
        initNormX: Float = 0.5f,
        initNormY: Float = 0.45f,
        samples: Int = 12
    ): List<MotionTrackPoint> {
        val count = samples.coerceIn(4, 24)
        if (clip.mediaUri.isBlank()) {
            return listOf(MotionTrackPoint(0L, initNormX, initNormY, 1f))
        }
        val tw = 128
        val patchR = 6
        val searchR = 14
        val points = mutableListOf<MotionTrackPoint>()
        var curX = (initNormX.coerceIn(0.15f, 0.85f) * tw).toInt()
        var curY = 0
        var th = 72
        var refPatch: IntArray? = null

        for (i in 0 until count) {
            val relMs = (i * clip.durationMs) / max(1, count - 1)
            val srcMs = computeSourceTimestampMs(clip, clip.startMs + relMs)
            val bmp = sampleVideoFrame(clip.mediaUri, srcMs, maxW = tw) ?: continue
            th = bmp.height.coerceAtLeast(32)
            if (refPatch == null) {
                curX = (initNormX.coerceIn(0.15f, 0.85f) * bmp.width).toInt()
                curY = (initNormY.coerceIn(0.15f, 0.85f) * th).toInt()
                refPatch = extractLumaPatch(bmp, curX, curY, patchR)
                points.add(MotionTrackPoint(relMs, curX.toFloat() / bmp.width, curY.toFloat() / th, 1f))
            } else {
                var bestX = curX
                var bestY = curY
                var bestSad = Long.MAX_VALUE
                val minX = max(patchR, curX - searchR)
                val maxX = min(bmp.width - 1 - patchR, curX + searchR)
                val minY = max(patchR, curY - searchR)
                val maxY = min(th - 1 - patchR, curY + searchR)
                for (sy in minY..maxY step 2) {
                    for (sx in minX..maxX step 2) {
                        val sad = computePatchSad(bmp, refPatch, sx, sy, patchR)
                        if (sad < bestSad) {
                            bestSad = sad
                            bestX = sx
                            bestY = sy
                        }
                    }
                }
                curX = bestX
                curY = bestY
                points.add(MotionTrackPoint(relMs, curX.toFloat() / bmp.width, curY.toFloat() / th, 1f))
            }
        }
        return if (points.isEmpty()) listOf(MotionTrackPoint(0L, initNormX, initNormY, 1f)) else points
    }

    private fun extractLumaPatch(bmp: Bitmap, cx: Int, cy: Int, r: Int): IntArray {
        val side = r * 2 + 1
        val patch = IntArray(side * side)
        var idx = 0
        for (dy in -r..r) {
            val py = (cy + dy).coerceIn(0, bmp.height - 1)
            for (dx in -r..r) {
                val px = (cx + dx).coerceIn(0, bmp.width - 1)
                val c = bmp.getPixel(px, py)
                patch[idx++] = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
            }
        }
        return patch
    }

    private fun computePatchSad(bmp: Bitmap, ref: IntArray, cx: Int, cy: Int, r: Int): Long {
        var sad = 0L
        var idx = 0
        for (dy in -r..r) {
            val py = (cy + dy).coerceIn(0, bmp.height - 1)
            for (dx in -r..r) {
                val px = (cx + dx).coerceIn(0, bmp.width - 1)
                val c = bmp.getPixel(px, py)
                val luma = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                sad += abs(luma - ref[idx++])
            }
        }
        return sad
    }

    fun computeSourceTimestampMs(clip: TimelineClip, timelineMs: Long): Long {
        if (clip.isFreezeFrame) return clip.freezeAtSourceMs
        val rel = (timelineMs - clip.startMs).coerceIn(0L, clip.durationMs)
        val mapped = TimelineEngine.integrateCurveSourceMs(clip, rel)
        return if (clip.reversed) {
            (clip.sourceEndMs - (mapped - clip.sourceStartMs)).coerceAtLeast(0L)
        } else mapped
    }

    fun sampleVideoFrame(uriString: String, timeMs: Long, maxW: Int = 640): Bitmap? {
        if (uriString.isBlank()) return null
        val quantizedMs = (timeMs / 40L) * 40L
        val key = "$uriString|$quantizedMs|$maxW"
        frameCache.get(key)?.let { return it }

        return try {
            val retriever = retrievers.get(uriString) ?: MediaMetadataRetriever().also {
                setDataSourceSafe(it, uriString)
                retrievers.put(uriString, it)
            }
            val timeUs = quantizedMs.coerceAtLeast(0L) * 1000L
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val maxH = (maxW * 9) / 16
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxW, maxH.coerceAtLeast(360))
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            if (raw != null) {
                val scaled = if (raw.width > maxW) {
                    val targetH = ((raw.height.toFloat() / raw.width) * maxW).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(raw, maxW, targetH, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else raw
                frameCache.put(key, scaled)
                scaled
            } else null
        } catch (_: OutOfMemoryError) {
            frameCache.evictAll()
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun loadImageSafe(uriString: String, maxDim: Int): Bitmap? {
        val safeMaxDim = maxDim.coerceAtLeast(64)
        val key = "$uriString|$safeMaxDim"
        imageCache.get(key)?.let { return it }
        return try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > safeMaxDim || bounds.outHeight / sample > safeMaxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (bmp != null) imageCache.put(key, bmp)
            bmp
        } catch (_: OutOfMemoryError) {
            imageCache.evictAll()
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun loadTypeface(pathOrUri: String): Typeface? {
        if (pathOrUri.isBlank()) return null
        fontCache[pathOrUri]?.let { return it }
        return try {
            val f = File(pathOrUri)
            val tf = if (f.exists()) Typeface.createFromFile(f) else {
                val cacheFont = File(context.cacheDir, "font_${pathOrUri.hashCode()}.ttf")
                if (!cacheFont.exists()) {
                    context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use { input ->
                        FileOutputStream(cacheFont).use { out -> input.copyTo(out) }
                    }
                }
                if (cacheFont.exists()) Typeface.createFromFile(cacheFont) else null
            }
            if (tf != null) fontCache[pathOrUri] = tf
            tf
        } catch (_: Exception) {
            null
        }
    }

    private fun setDataSourceSafe(retriever: MediaMetadataRetriever, uriString: String) {
        val f = File(uriString)
        if (f.exists()) {
            retriever.setDataSource(f.absolutePath)
        } else {
            retriever.setDataSource(context, Uri.parse(uriString))
        }
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }

    fun extractFramePngToGallery(state: TimelineState, atMs: Long): String? {
        val w = 1280
        val h = 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return try {
            renderFrame(Canvas(bmp), w, h, state, atMs, forExport = true)
            val filename = "YT_Frame_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/YT")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    uri.toString()
                } else null
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "YT").apply { mkdirs() }
                val out = File(dir, filename)
                FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                out.absolutePath
            }
        } catch (_: Exception) {
            null
        } finally {
            bmp.recycle()
        }
    }

    fun extractAudioWaveformPeaksFromUri(uriString: String, bars: Int = 48): List<Float> {
        if (uriString.isBlank()) return emptyList()
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        return try {
            extractor = MediaExtractor()
            val f = File(uriString)
            if (f.exists()) extractor.setDataSource(f.absolutePath)
            else extractor.setDataSource(context, Uri.parse(uriString), null)

            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    format = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || format == null) return List(bars) { 0.35f }

            extractor.selectTrack(audioTrackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return List(bars) { 0.35f }
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val peaks = MutableList(bars) { 0.08f }
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var chunksDecoded = 0

            while (!outputDone && chunksDecoded < bars * 4) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 2) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortBuf = outBuf.asShortBuffer()
                        var maxVal = 0
                        while (shortBuf.hasRemaining()) {
                            val v = abs(shortBuf.get().toInt())
                            if (v > maxVal) maxVal = v
                        }
                        val barIdx = (chunksDecoded * bars / (bars * 4)).coerceIn(0, bars - 1)
                        val norm = (maxVal / 32768f).coerceIn(0.05f, 1f)
                        if (norm > peaks[barIdx]) peaks[barIdx] = norm
                        chunksDecoded++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
            }
            peaks
        } catch (_: Exception) {
            List(bars) { 0.3f }
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor?.release() } catch (_: Exception) {}
        }
    }
}
