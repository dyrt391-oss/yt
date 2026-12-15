package com.yt.App.youtube.videoedit

import android.content.Context
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class MediaAssetRef(
    val uri: String,
    val displayName: String,
    val clipCount: Int,
    val trackLabels: List<String>,
    val existsLocallyOrAccessible: Boolean
)

/**
 * Pure-Kotlin Multi-Track & Multi-Section Timeline Engine.
 * Preserves all existing 8-track rules:
 * 1. TEMPLATE is always a separate track above VIDEO. Never inserts template into VIDEO.
 * 2. Adding a template places it at exact selected MIN:SEC on TEMPLATE track (never auto-appended after another template).
 * 3. When autoRipple == true:
 *    - Inserting a template splits spanning VIDEO and BG_MUSIC clips at insertMs and shifts subsequent VIDEO and BG_MUSIC clips by +durationMs.
 *    - Extending or shortening a template shifts subsequent VIDEO and BG_MUSIC clips right/left by deltaMs.
 *    - Removing a template shifts subsequent VIDEO and BG_MUSIC clips left and heals contiguous split segments.
 * 4. SFX NEVER moves automatically when a template is added, extended, shortened, or removed!
 * 5. Continuous Horizontal Section Engine (SE1, SE2, SE3, SE4, extensible SE5+):
 *    - Select, Move, Resize (Extend/Shorten with Real Ripple), Reorder, Add, Update, Undo/Redo.
 *    - Extending or shortening a section shifts subsequent sections and their contents WITHOUT stretching internal videos/overlays.
 *    - Moving or reordering a section moves all its internal clips (videos, overlays, masks, chroma key, effects, audio) intact.
 * 6. Extended Pro Tools: Speed Curves, Motion Tracking, Audio Mixer & Auto-Ducking, Color Grading, Animations, Background Removal.
 */
class TimelineEngine(initialState: TimelineState = TimelineState()) {

    var state: TimelineState = initialState
        private set

    private val undoStack = ArrayDeque<TimelineState>()
    private val redoStack = ArrayDeque<TimelineState>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    private fun commit(newState: TimelineState, logEntry: String? = null) {
        undoStack.addLast(state)
        if (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
        val updatedLog = if (logEntry != null) {
            (listOf(logEntry) + newState.editLog).take(40)
        } else newState.editLog
        state = newState.copy(editLog = updatedLog)
    }

    fun replaceState(newState: TimelineState) {
        undoStack.clear()
        redoStack.clear()
        state = newState
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.addLast(state)
        state = undoStack.removeLast()
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.addLast(state)
        state = redoStack.removeLast()
        return true
    }

    fun setAutoRipple(enabled: Boolean) {
        commit(state.copy(autoRipple = enabled), "Auto Ripple: ${if (enabled) "ON" else "OFF"}")
    }

    fun setSnapToEdges(enabled: Boolean) {
        state = state.copy(snapToEdges = enabled)
    }

    fun setShowEditorGuides(enabled: Boolean) {
        state = state.copy(showEditorGuides = enabled)
    }

    fun setPlayhead(ms: Long) {
        state = state.copy(playheadMs = ms.coerceAtLeast(0L))
    }

    fun updateAudioMix(logLabel: String? = null, updater: (AudioMixConfig) -> AudioMixConfig) {
        val nextMix = updater(state.audioMix)
        commit(state.copy(audioMix = nextMix), logLabel)
    }

    fun selectClip(clipId: String, multiSelect: Boolean = false) {
        val next = if (multiSelect) {
            if (state.selectedClipIds.contains(clipId)) state.selectedClipIds - clipId
            else state.selectedClipIds + clipId
        } else {
            setOf(clipId)
        }
        val clip = state.clips.firstOrNull { it.id == clipId }
        val nextSec = clip?.sectionId?.takeIf { sid -> sid.isNotBlank() && state.sections.any { it.id == sid } }
            ?: state.selectedSectionId
        state = state.copy(selectedClipIds = next, selectedSectionId = nextSec)
    }

    fun clearSelection() {
        state = state.copy(selectedClipIds = emptySet())
    }

    // --- Section Engine (SE1..SE4..SE5+) ---

    fun selectSection(sectionId: String, seekPlayheadToStart: Boolean = false) {
        val sec = state.sections.firstOrNull { it.id == sectionId } ?: return
        state = state.copy(
            selectedSectionId = sec.id,
            playheadMs = if (seekPlayheadToStart) sec.startMs else state.playheadMs
        )
    }

    fun addSection(
        code: String? = null,
        kind: SectionKind = SectionKind.PLUS_INSERTION,
        durationMs: Long = 40_000L
    ): TimelineSection {
        val nextIndex = state.sections.size + 1
        val secCode = code?.takeIf { it.isNotBlank() } ?: "SE$nextIndex"
        val start = state.sections.maxOfOrNull { it.endMs } ?: 0L
        val safeDur = durationMs.coerceAtLeast(1000L)
        val created = TimelineSection(
            id = "sec_${secCode.lowercase()}_${UUID.randomUUID().toString().take(6)}",
            code = secCode,
            label = "$secCode (${TimelineTimeUtil.formatMinSec(start)}–${TimelineTimeUtil.formatMinSec(start + safeDur)})",
            kind = kind,
            startMs = start,
            durationMs = safeDur,
            overlayRegionLeft = if (kind == SectionKind.PLUS_INSERTION) 0.08f else 0f,
            overlayRegionTop = if (kind == SectionKind.PLUS_INSERTION) 0.08f else 0f,
            overlayRegionRight = if (kind == SectionKind.PLUS_INSERTION) 0.92f else 1f,
            overlayRegionBottom = if (kind == SectionKind.PLUS_INSERTION) 0.92f else 1f
        )
        commit(
            state.copy(
                sections = (state.sections + created).sortedBy { it.startMs },
                selectedSectionId = created.id
            ),
            "Added section ${created.code}"
        )
        return created
    }

    /**
     * Extends or shortens a section with REAL RIPPLE EDITING:
     * - Shifts all subsequent sections right/left by exact deltaMs.
     * - Shifts all clips owned by subsequent sections by exact deltaMs, preserving all internal
     *   clip durations, split points, chroma key settings, masks, effects, audio sync, and overlay positions.
     * - NEVER stretches internal videos or overlays inside the resized section!
     */
    fun resizeSectionDuration(sectionId: String, newDurationMs: Long): Boolean {
        val sorted = state.sections.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == sectionId }
        if (idx < 0) return false
        val target = sorted[idx]
        val safeNewDur = newDurationMs.coerceAtLeast(1000L)
        val deltaMs = safeNewDur - target.durationMs
        if (deltaMs == 0L) return false

        val oldEndMs = target.endMs
        val newEndMs = target.startMs + safeNewDur
        val subsequentIds = sorted.drop(idx + 1).map { it.id }.toSet()

        val nextSections = sorted.mapIndexed { i, sec ->
            when {
                i == idx -> sec.copy(
                    durationMs = safeNewDur,
                    label = "${sec.code} (${TimelineTimeUtil.formatMinSec(sec.startMs)}–${TimelineTimeUtil.formatMinSec(newEndMs)})"
                )
                i > idx -> {
                    val shiftedStart = max(newEndMs, sec.startMs + deltaMs).coerceAtLeast(0L)
                    sec.copy(
                        startMs = shiftedStart,
                        label = "${sec.code} (${TimelineTimeUtil.formatMinSec(shiftedStart)}–${TimelineTimeUtil.formatMinSec(shiftedStart + sec.durationMs)})"
                    )
                }
                else -> sec
            }
        }

        // Shift clips belonging to subsequent sections (without touching or stretching clips inside target section!)
        val nextClips = state.clips.map { clip ->
            val belongsToSubsequent = when {
                clip.sectionId.isNotBlank() -> subsequentIds.contains(clip.sectionId)
                else -> clip.startMs >= oldEndMs
            }
            if (belongsToSubsequent) {
                val shiftedStart = (clip.startMs + deltaMs).coerceAtLeast(newEndMs)
                clip.copy(startMs = shiftedStart)
            } else {
                clip
            }
        }

        commit(
            state.copy(sections = nextSections, clips = nextClips),
            "Resized ${target.code} to ${TimelineTimeUtil.formatMinSec(safeNewDur)} (Ripple ${if (deltaMs > 0) "+" else ""}${deltaMs / 1000}s)"
        )
        return true
    }

    /**
     * Moves a section cleanly on the horizontal timeline and translates ALL clips linked to that
     * section together without altering any internal clip durations or effects.
     */
    fun moveSection(sectionId: String, newStartMs: Long): Boolean {
        val target = state.sections.firstOrNull { it.id == sectionId } ?: return false
        val safeStart = newStartMs.coerceAtLeast(0L)
        val deltaMs = safeStart - target.startMs
        if (deltaMs == 0L) return false

        val nextSections = state.sections.map { sec ->
            if (sec.id == sectionId) {
                sec.copy(
                    startMs = safeStart,
                    label = "${sec.code} (${TimelineTimeUtil.formatMinSec(safeStart)}–${TimelineTimeUtil.formatMinSec(safeStart + sec.durationMs)})"
                )
            } else sec
        }.sortedBy { it.startMs }

        val nextClips = state.clips.map { clip ->
            val inSection = if (clip.sectionId.isNotBlank()) {
                clip.sectionId == sectionId
            } else {
                clip.startMs >= target.startMs && clip.startMs < target.endMs
            }
            if (inSection) {
                clip.copy(startMs = (clip.startMs + deltaMs).coerceAtLeast(0L))
            } else clip
        }

        commit(
            state.copy(sections = nextSections, clips = nextClips),
            "Moved ${target.code} to ${TimelineTimeUtil.formatMinSec(safeStart)}"
        )
        return true
    }

    /**
     * Reorders horizontal sections contiguously, moving every section's linked videos, overlays,
     * masks, chroma key, audio, and effects intact with the section.
     */
    fun reorderSection(sectionId: String, newIndex: Int): Boolean {
        val sorted = state.sections.sortedBy { it.startMs }.toMutableList()
        val oldIndex = sorted.indexOfFirst { it.id == sectionId }
        if (oldIndex < 0) return false
        val clampedTarget = newIndex.coerceIn(0, sorted.lastIndex)
        if (clampedTarget == oldIndex) return false

        val originStartMs = sorted.firstOrNull()?.startMs ?: 0L
        val oldStarts = sorted.associate { it.id to it.startMs }
        val oldRanges = sorted.associate { it.id to (it.startMs to it.endMs) }

        val item = sorted.removeAt(oldIndex)
        sorted.add(clampedTarget, item)

        var cursor = originStartMs
        val newSections = sorted.map { sec ->
            val updated = sec.copy(
                startMs = cursor,
                label = "${sec.code} (${TimelineTimeUtil.formatMinSec(cursor)}–${TimelineTimeUtil.formatMinSec(cursor + sec.durationMs)})"
            )
            cursor += sec.durationMs
            updated
        }
        val deltaBySectionId = newSections.associate { sec ->
            sec.id to (sec.startMs - (oldStarts[sec.id] ?: sec.startMs))
        }

        val nextClips = state.clips.map { clip ->
            val resolvedSecId = clip.sectionId.takeIf { it.isNotBlank() && deltaBySectionId.containsKey(it) }
                ?: oldRanges.entries.firstOrNull { (_, range) ->
                    clip.startMs >= range.first && clip.startMs < range.second
                }?.key
            if (resolvedSecId != null) {
                val delta = deltaBySectionId[resolvedSecId] ?: 0L
                clip.copy(
                    sectionId = resolvedSecId,
                    startMs = (clip.startMs + delta).coerceAtLeast(0L)
                )
            } else clip
        }

        commit(
            state.copy(sections = newSections, clips = nextClips, selectedSectionId = sectionId),
            "Reordered ${item.code} to slot #${clampedTarget + 1}"
        )
        return true
    }

    fun updateSection(sectionId: String, logLabel: String? = null, updater: (TimelineSection) -> TimelineSection): Boolean {
        val target = state.sections.firstOrNull { it.id == sectionId } ?: return false
        val updated = updater(target)
        val next = state.sections.map { if (it.id == sectionId) updated else it }
        commit(state.copy(sections = next), logLabel)
        return true
    }

    fun deleteSection(sectionId: String): Boolean {
        if (state.sections.size <= 1) return false
        val sorted = state.sections.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == sectionId }
        if (idx < 0) return false
        val target = sorted[idx]
        val remaining = sorted.filterNot { it.id == sectionId }.mapIndexed { i, sec ->
            if (i >= idx && state.autoRipple) {
                val shifted = (sec.startMs - target.durationMs).coerceAtLeast(0L)
                sec.copy(
                    startMs = shifted,
                    label = "${sec.code} (${TimelineTimeUtil.formatMinSec(shifted)}–${TimelineTimeUtil.formatMinSec(shifted + sec.durationMs)})"
                )
            } else sec
        }
        val filteredClips = state.clips.filterNot { it.sectionId == sectionId }.map { c ->
            if (state.autoRipple && c.startMs >= target.endMs) {
                c.copy(startMs = (c.startMs - target.durationMs).coerceAtLeast(0L))
            } else c
        }
        commit(
            state.copy(
                sections = remaining,
                clips = filteredClips,
                selectedSectionId = remaining.firstOrNull()?.id
            ),
            "Deleted section ${target.code}"
        )
        return true
    }

    fun renameSection(sectionId: String, newTitle: String): Boolean {
        val trimmed = newTitle.trim().ifBlank { return false }
        val target = state.sections.firstOrNull { it.id == sectionId } ?: return false
        val updated = state.sections.map {
            if (it.id == sectionId) it.copy(
                code = trimmed.take(16),
                label = "${trimmed.take(16)} (${TimelineTimeUtil.formatMinSec(it.startMs)}–${TimelineTimeUtil.formatMinSec(it.endMs)})"
            ) else it
        }
        commit(state.copy(sections = updated), "Renamed ${target.code} to $trimmed")
        return true
    }

    fun moveClipToSection(clipId: String, targetSectionId: String): Boolean {
        val clip = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(clip.trackType)) return false
        val targetSec = state.sections.firstOrNull { it.id == targetSectionId } ?: return false
        val oldSec = state.sectionById(clip.sectionId) ?: state.sectionAt(clip.startMs)
        val relOffset = if (oldSec != null) (clip.startMs - oldSec.startMs).coerceIn(0L, max(0L, targetSec.durationMs - 250L)) else 0L
        val nextStart = (targetSec.startMs + relOffset).coerceAtLeast(targetSec.startMs)
        return updateClip(clipId, "Moved '${clip.name}' to ${targetSec.code}") {
            it.copy(sectionId = targetSec.id, startMs = nextStart)
        }
    }

    /**
     * Imports a Main Video dedicated to a specific section (SE1..SE4..SE5+).
     */
    fun importMainVideoIntoSection(
        sectionId: String,
        name: String,
        mediaUri: String,
        mediaDurationMs: Long,
        waveformPeaks: List<Float> = emptyList()
    ): TimelineClip? {
        val sec = state.sections.firstOrNull { it.id == sectionId } ?: return null
        val safeMediaDur = mediaDurationMs.coerceAtLeast(500L)
        val clipDur = minOf(safeMediaDur, sec.durationMs.coerceAtLeast(1000L))
        val existingSectionVideos = state.clips.filter { it.trackType == TrackType.VIDEO && it.sectionId == sectionId }
        val insertAt = if (existingSectionVideos.isEmpty()) {
            sec.startMs
        } else {
            existingSectionVideos.maxOf { it.endMs }.coerceIn(sec.startMs, sec.endMs)
        }
        val clip = TimelineClip(
            trackType = TrackType.VIDEO,
            name = "${sec.code} · ${name.ifBlank { "Main Video" }}",
            startMs = insertAt,
            durationMs = clipDur,
            mediaUri = mediaUri,
            mediaDurationMs = safeMediaDur,
            sourceStartMs = 0L,
            sourceEndMs = clipDur,
            sectionId = sec.id,
            waveformPeaks = waveformPeaks
        )
        commit(
            state.copy(clips = state.clips + clip, selectedClipIds = setOf(clip.id), selectedSectionId = sec.id),
            "Imported Main Video into ${sec.code}"
        )
        return clip
    }

    /**
     * Inserts a Video, Image, GIF, Logo, or Animation overlay into a specific section.
     */
    fun insertOverlayIntoSection(
        sectionId: String,
        name: String,
        mediaUri: String,
        mediaDurationMs: Long,
        isAnimatedMedia: Boolean = false,
        mimeType: String = "",
        trackType: TrackType = TrackType.OVERLAY,
        textStyle: TextClipStyle? = null
    ): TimelineClip? {
        val sec = state.sections.firstOrNull { it.id == sectionId } ?: return null
        val defaultDur = if (mediaDurationMs > 500L && !isAnimatedMedia && mimeType.startsWith("video/")) {
            minOf(mediaDurationMs, sec.durationMs)
        } else {
            minOf(10_000L, sec.durationMs)
        }
        val playheadInSec = state.playheadMs.takeIf { it in sec.startMs until sec.endMs } ?: sec.startMs
        val maxZ = (state.clips.filter { it.sectionId == sectionId && (it.trackType == TrackType.OVERLAY || it.trackType == TrackType.STICKER) }
            .maxOfOrNull { it.zIndex } ?: 0) + 1
        val clip = TimelineClip(
            trackType = trackType,
            name = "${sec.code} Overlay · ${name.ifBlank { "Media" }}",
            startMs = playheadInSec,
            durationMs = defaultDur.coerceAtLeast(500L),
            mediaUri = mediaUri,
            mediaDurationMs = mediaDurationMs.coerceAtLeast(defaultDur),
            sourceStartMs = 0L,
            sourceEndMs = mediaDurationMs.coerceAtLeast(defaultDur),
            sectionId = sec.id,
            zIndex = maxZ,
            isAnimatedMedia = isAnimatedMedia,
            mimeType = mimeType,
            clipToSectionRegion = true,
            textStyle = textStyle
        )
        commit(
            state.copy(
                clips = state.clips + clip,
                selectedClipIds = setOf(clip.id),
                selectedSectionId = sec.id
            ),
            "Inserted overlay into ${sec.code}: ${clip.name}"
        )
        return clip
    }

    fun moveClipLayerOrder(clipId: String, deltaZ: Int): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        val newZ = (target.zIndex + deltaZ).coerceIn(-10, 50)
        return updateClip(clipId, "Layer order Z=$newZ") { it.copy(zIndex = newZ) }
    }

    fun toggleTrackVisibility(trackType: TrackType) {
        val tracks = state.tracks.map {
            if (it.trackType == trackType) it.copy(visible = !it.visible) else it
        }
        commit(state.copy(tracks = tracks))
    }

    fun toggleTrackLock(trackType: TrackType) {
        val tracks = state.tracks.map {
            if (it.trackType == trackType) it.copy(locked = !it.locked) else it
        }
        commit(state.copy(tracks = tracks))
    }

    fun toggleTrackMute(trackType: TrackType) {
        val tracks = state.tracks.map {
            if (it.trackType == trackType) it.copy(muted = !it.muted) else it
        }
        commit(state.copy(tracks = tracks))
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        commit(state.copy(aspectRatio = ratio), "Aspect ratio: ${ratio.label}")
    }

    fun setFps(fps: Int) {
        commit(state.copy(fps = fps.coerceIn(24, 60)), "FPS: $fps")
    }

    fun setProjectName(name: String) {
        commit(state.copy(projectName = name.trim().ifBlank { "Untitled Video Project" }))
    }

    /**
     * Adds a Template strictly to the TEMPLATE track at exact insertMs.
     * When autoRipple is ON, splits affected VIDEO and BG_MUSIC clips at insertMs and shifts
     * subsequent VIDEO & BG_MUSIC clips by +durationMs. SFX NEVER moves.
     */
    fun addTemplateClip(
        name: String,
        insertMs: Long,
        durationMs: Long,
        templateConfig: TemplateConfig
    ): TimelineClip {
        val safeInsert = insertMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(250L)
        val ownerSec = state.sectionAt(safeInsert)?.id ?: ""

        val newTemplate = TimelineClip(
            trackType = TrackType.TEMPLATE,
            name = name.ifBlank { templateConfig.templateKind.label },
            startMs = safeInsert,
            durationMs = safeDur,
            mediaUri = templateConfig.backgroundVideoUri,
            mediaDurationMs = safeDur,
            sourceStartMs = 0L,
            sourceEndMs = safeDur,
            sectionId = ownerSec,
            templateConfig = templateConfig
        )

        val updatedClips = if (state.autoRipple) {
            applyRippleInsertToVideoAndMusic(state.clips, safeInsert, safeDur) + newTemplate
        } else {
            state.clips + newTemplate
        }

        commit(
            state.copy(clips = updatedClips, selectedClipIds = setOf(newTemplate.id)),
            "Added ${templateConfig.templateKind.label} at ${TimelineTimeUtil.formatMinSec(safeInsert)} (${safeDur / 1000}s)"
        )
        return newTemplate
    }

    /**
     * Extends or shortens a template's duration.
     * When autoRipple is ON, subsequent VIDEO and BG_MUSIC clips shift by deltaMs.
     * SFX NEVER moves.
     */
    fun resizeTemplateDuration(templateClipId: String, newDurationMs: Long): Boolean {
        val target = state.clips.firstOrNull { it.id == templateClipId && it.trackType == TrackType.TEMPLATE }
            ?: return false
        if (state.isTrackLocked(TrackType.TEMPLATE)) return false

        val safeNewDur = newDurationMs.coerceAtLeast(250L)
        val deltaMs = safeNewDur - target.durationMs
        if (deltaMs == 0L) return false

        val oldEndMs = target.endMs
        val updatedTemplate = target.copy(
            durationMs = safeNewDur,
            sourceEndMs = target.sourceStartMs + (safeNewDur * target.speed).toLong()
        )

        val nextClips = state.clips.flatMap { c ->
            when {
                c.id == target.id -> listOf(updatedTemplate)
                state.autoRipple && (c.trackType == TrackType.VIDEO || c.trackType == TrackType.BG_MUSIC) -> {
                    if (c.startMs >= oldEndMs) {
                        val minAllowedStart = target.startMs + safeNewDur
                        val shifted = if (deltaMs > 0) c.startMs + deltaMs else max(minAllowedStart, c.startMs + deltaMs)
                        listOf(c.copy(startMs = shifted.coerceAtLeast(0L)))
                    } else if (deltaMs > 0 && c.startMs < oldEndMs && c.endMs > oldEndMs) {
                        val (left, right) = splitSingleClip(c, oldEndMs, rightOffsetMs = deltaMs)
                        listOf(left, right)
                    } else listOf(c)
                }
                else -> listOf(c)
            }
        }

        commit(
            state.copy(clips = nextClips),
            "Resized template '${target.name}' to ${safeNewDur / 1000}s"
        )
        return true
    }

    /**
     * Removes any clip. If removing a TEMPLATE while autoRipple is ON, performs ripple-delete
     * on VIDEO and BG_MUSIC (healing adjacent split halves) while SFX stays untouched.
     */
    fun deleteClip(clipId: String): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(target.trackType)) return false

        val remaining = state.clips.filterNot { it.id == clipId }
        val finalClips = if (target.trackType == TrackType.TEMPLATE && state.autoRipple) {
            applyRippleDeleteToVideoAndMusic(remaining, target.startMs, target.durationMs)
        } else {
            remaining
        }

        commit(
            state.copy(clips = finalClips, selectedClipIds = state.selectedClipIds - clipId),
            "Deleted ${target.trackType.label}: ${target.name}"
        )
        return true
    }

    /**
     * Independent SFX insertion at exact MIN:SEC. Never affected by template ripples.
     */
    fun addSfxClip(
        name: String,
        mediaUri: String,
        insertMs: Long,
        durationMs: Long,
        waveformPeaks: List<Float> = emptyList()
    ): TimelineClip {
        val safeStart = insertMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(250L)
        val clip = TimelineClip(
            trackType = TrackType.SFX,
            name = name.ifBlank { "SFX" },
            startMs = safeStart,
            durationMs = safeDur,
            mediaUri = mediaUri,
            mediaDurationMs = safeDur,
            sourceStartMs = 0L,
            sourceEndMs = safeDur,
            waveformPeaks = waveformPeaks
        )
        commit(
            state.copy(clips = state.clips + clip, selectedClipIds = setOf(clip.id)),
            "Added SFX '${clip.name}' at ${TimelineTimeUtil.formatMinSec(safeStart)}"
        )
        return clip
    }

    fun addClip(clip: TimelineClip): TimelineClip {
        val resolvedSection = clip.sectionId.ifBlank { state.sectionAt(clip.startMs)?.id ?: "" }
        val withSec = if (clip.sectionId == resolvedSection) clip else clip.copy(sectionId = resolvedSection)
        commit(
            state.copy(clips = state.clips + withSec, selectedClipIds = setOf(withSec.id)),
            "Added ${withSec.trackType.label}: ${withSec.name}"
        )
        return withSec
    }

    fun appendVideoOrMusicClip(
        trackType: TrackType,
        name: String,
        mediaUri: String,
        durationMs: Long,
        startAtMs: Long? = null,
        waveformPeaks: List<Float> = emptyList(),
        sectionId: String = ""
    ): TimelineClip {
        val autoStart = startAtMs ?: state.clips.filter { it.trackType == trackType }.maxOfOrNull { it.endMs } ?: 0L
        val safeDur = durationMs.coerceAtLeast(500L)
        val resolvedSec = sectionId.ifBlank { state.sectionAt(autoStart)?.id ?: "" }
        val clip = TimelineClip(
            trackType = trackType,
            name = name,
            startMs = autoStart.coerceAtLeast(0L),
            durationMs = safeDur,
            mediaUri = mediaUri,
            mediaDurationMs = safeDur,
            sourceStartMs = 0L,
            sourceEndMs = safeDur,
            sectionId = resolvedSec,
            waveformPeaks = waveformPeaks
        )
        return addClip(clip)
    }

    /**
     * Manual drag/move override: moves any clip to newStartMs (with optional edge snap),
     * allows manual overlap on every track, and never snaps back automatically.
     */
    fun moveClip(clipId: String, newStartMs: Long, applySnap: Boolean = state.snapToEdges): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(target.trackType)) return false

        var candidate = newStartMs.coerceAtLeast(0L)
        if (applySnap) {
            val snapThresholdMs = 180L
            val edges = mutableListOf(0L, state.playheadMs)
            state.sections.forEach { sec ->
                edges.add(sec.startMs)
                edges.add(sec.endMs)
            }
            state.clips.filter { it.id != clipId }.forEach { other ->
                edges.add(other.startMs)
                edges.add(other.endMs)
            }
            for (edge in edges) {
                if (abs(candidate - edge) <= snapThresholdMs) {
                    candidate = edge
                    break
                }
                if (abs((candidate + target.durationMs) - edge) <= snapThresholdMs) {
                    candidate = (edge - target.durationMs).coerceAtLeast(0L)
                    break
                }
            }
        }

        val updatedSectionId = if (target.trackType == TrackType.SFX) target.sectionId
        else state.sectionAt(candidate)?.id ?: target.sectionId

        val updated = state.clips.map {
            if (it.id == clipId) it.copy(startMs = candidate, sectionId = updatedSectionId) else it
        }
        commit(
            state.copy(clips = updated),
            "Moved '${target.name}' to ${TimelineTimeUtil.formatMinSec(candidate)}"
        )
        return true
    }

    /**
     * Trims start or end handle manually while preserving source in/out accuracy.
     */
    fun trimClip(clipId: String, newStartMs: Long, newEndMs: Long): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(target.trackType)) return false

        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = max(safeStart + 250L, newEndMs)
        val startDeltaTimeline = safeStart - target.startMs
        val newDuration = safeEnd - safeStart
        val newSourceStart = (target.sourceStartMs + (startDeltaTimeline * target.speed).toLong())
            .coerceIn(0L, target.mediaDurationMs.coerceAtLeast(newDuration))
        val newSourceEnd = (newSourceStart + (newDuration * target.speed).toLong())
            .coerceAtMost(max(target.mediaDurationMs, newSourceStart + newDuration))

        val updatedClip = target.copy(
            startMs = safeStart,
            durationMs = newDuration,
            sourceStartMs = newSourceStart,
            sourceEndMs = newSourceEnd
        )
        commit(
            state.copy(clips = state.clips.map { if (it.id == clipId) updatedClip else it }),
            "Trimmed '${target.name}'"
        )
        return true
    }

    fun splitClipAt(clipId: String, splitMs: Long): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(target.trackType)) return false
        if (splitMs <= target.startMs + 150L || splitMs >= target.endMs - 150L) return false

        val (left, right) = splitSingleClip(target, splitMs, rightOffsetMs = 0L)
        val nextClips = state.clips.flatMap {
            if (it.id == clipId) listOf(left, right) else listOf(it)
        }
        commit(
            state.copy(clips = nextClips, selectedClipIds = setOf(right.id)),
            "Split '${target.name}' at ${TimelineTimeUtil.formatMinSec(splitMs)}"
        )
        return true
    }

    fun duplicateClip(clipId: String): TimelineClip? {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return null
        if (state.isTrackLocked(target.trackType)) return null
        val dup = target.copy(
            id = UUID.randomUUID().toString(),
            name = "${target.name} Copy",
            startMs = target.endMs,
            keyframes = target.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        commit(
            state.copy(clips = state.clips + dup, selectedClipIds = setOf(dup.id)),
            "Duplicated '${target.name}'"
        )
        return dup
    }

    fun updateClip(clipId: String, logLabel: String? = null, updater: (TimelineClip) -> TimelineClip): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        if (state.isTrackLocked(target.trackType)) return false
        val updated = updater(target)
        commit(
            state.copy(clips = state.clips.map { if (it.id == clipId) updated else it }),
            logLabel
        )
        return true
    }

    fun applySpeedCurve(clipId: String, preset: SpeedCurvePreset, customPoints: List<SpeedCurvePoint>? = null): Boolean {
        val points = customPoints ?: defaultPointsForSpeedCurve(preset)
        return updateClip(clipId, "Speed curve: ${preset.label}") { clip ->
            clip.copy(
                speedCurvePreset = preset,
                speedCurvePoints = points
            )
        }
    }

    fun setMotionTrackPath(clipId: String, enabled: Boolean, points: List<MotionTrackPoint>): Boolean {
        return updateClip(clipId, if (enabled) "Motion track (${points.size} pts)" else "Motion track OFF") { clip ->
            clip.copy(motionTrackEnabled = enabled, motionTrackPoints = points)
        }
    }

    fun bindMotionFollow(followerClipId: String, targetClipId: String): Boolean {
        return updateClip(followerClipId, if (targetClipId.isBlank()) "Unlinked motion track" else "Linked to motion track") { clip ->
            clip.copy(motionFollowClipId = targetClipId)
        }
    }

    fun relinkMediaUri(oldUri: String, newUri: String, newDurationMs: Long? = null): Int {
        if (oldUri.isBlank() || newUri.isBlank()) return 0
        var updatedCount = 0
        val nextClips = state.clips.map { c ->
            if (c.mediaUri == oldUri) {
                updatedCount++
                c.copy(
                    mediaUri = newUri,
                    mediaDurationMs = newDurationMs ?: c.mediaDurationMs
                )
            } else c
        }
        if (updatedCount > 0) {
            commit(state.copy(clips = nextClips), "Relinked $updatedCount clip(s)")
        }
        return updatedCount
    }

    fun insertFreezeFrame(videoClipId: String, atTimelineMs: Long, freezeDurationMs: Long = 2000L): TimelineClip? {
        val target = state.clips.firstOrNull { it.id == videoClipId && it.trackType == TrackType.VIDEO } ?: return null
        if (atTimelineMs < target.startMs || atTimelineMs > target.endMs) return null

        val sourcePos = target.sourceStartMs + ((atTimelineMs - target.startMs) * target.speed).toLong()
        val freezeClip = target.copy(
            id = UUID.randomUUID().toString(),
            name = "${target.name} (Freeze)",
            startMs = atTimelineMs,
            durationMs = freezeDurationMs,
            isFreezeFrame = true,
            freezeAtSourceMs = sourcePos,
            sourceStartMs = sourcePos,
            sourceEndMs = sourcePos
        )
        val rippled = applyRippleInsertToVideoAndMusic(state.clips, atTimelineMs, freezeDurationMs) + freezeClip
        commit(
            state.copy(clips = rippled, selectedClipIds = setOf(freezeClip.id)),
            "Inserted freeze frame at ${TimelineTimeUtil.formatMinSec(atTimelineMs)}"
        )
        return freezeClip
    }

    fun addOrUpdateKeyframe(
        clipId: String,
        property: KeyframeProperty,
        timelineMs: Long,
        value: Float,
        easing: KeyframeEasing = KeyframeEasing.SMOOTH
    ): Boolean {
        val target = state.clips.firstOrNull { it.id == clipId } ?: return false
        val relMs = (timelineMs - target.startMs).coerceIn(0L, target.durationMs)
        val filtered = target.keyframes.filterNot {
            it.property == property && abs(it.relativeTimeMs - relMs) < 80L
        }
        val nextKfs = (filtered + KeyframePoint(property = property, relativeTimeMs = relMs, value = value, easing = easing))
            .sortedBy { it.relativeTimeMs }
        return updateClip(clipId, "Keyframe ${property.label} (${easing.label}) @ ${TimelineTimeUtil.formatMinSec(timelineMs)}") {
            it.copy(keyframes = nextKfs)
        }
    }

    fun removeKeyframe(clipId: String, keyframeId: String): Boolean {
        return updateClip(clipId, "Removed keyframe") {
            it.copy(keyframes = it.keyframes.filterNot { k -> k.id == keyframeId })
        }
    }

    fun importSrtSubtitles(srtText: String): Int {
        val parsed = SrtParser.parse(srtText)
        if (parsed.isEmpty()) return 0
        val newClips = parsed.mapIndexed { idx, item ->
            TimelineClip(
                trackType = TrackType.TEXT,
                name = "Sub #${idx + 1}",
                startMs = item.startMs,
                durationMs = (item.endMs - item.startMs).coerceAtLeast(300L),
                mediaDurationMs = (item.endMs - item.startMs).coerceAtLeast(300L),
                sourceEndMs = (item.endMs - item.startMs).coerceAtLeast(300L),
                posY = 0.85f,
                textStyle = TextClipStyle(
                    text = item.text,
                    fontSizeSp = 26,
                    isSubtitle = true
                )
            )
        }
        commit(
            state.copy(clips = state.clips + newClips),
            "Imported ${newClips.size} SRT subtitle clips"
        )
        return newClips.size
    }

    private fun applyRippleInsertToVideoAndMusic(
        clips: List<TimelineClip>,
        insertMs: Long,
        gapMs: Long
    ): List<TimelineClip> {
        val result = ArrayList<TimelineClip>(clips.size + 4)
        for (c in clips) {
            if (c.trackType != TrackType.VIDEO && c.trackType != TrackType.BG_MUSIC) {
                result.add(c)
                continue
            }
            when {
                c.endMs <= insertMs -> result.add(c)
                c.startMs >= insertMs -> result.add(c.copy(startMs = c.startMs + gapMs))
                else -> {
                    val (left, right) = splitSingleClip(c, insertMs, rightOffsetMs = gapMs)
                    result.add(left)
                    result.add(right)
                }
            }
        }
        return result
    }

    private fun applyRippleDeleteToVideoAndMusic(
        clips: List<TimelineClip>,
        removedStartMs: Long,
        removedDurationMs: Long
    ): List<TimelineClip> {
        val removedEndMs = removedStartMs + removedDurationMs
        val shifted = clips.map { c ->
            if (c.trackType == TrackType.VIDEO || c.trackType == TrackType.BG_MUSIC) {
                if (c.startMs >= removedEndMs) {
                    c.copy(startMs = (c.startMs - removedDurationMs).coerceAtLeast(removedStartMs))
                } else {
                    c
                }
            } else {
                c
            }
        }
        return healContiguousSplits(shifted)
    }

    private fun healContiguousSplits(clips: List<TimelineClip>): List<TimelineClip> {
        val result = mutableListOf<TimelineClip>()
        val other = clips.filter { it.trackType != TrackType.VIDEO && it.trackType != TrackType.BG_MUSIC }
        result.addAll(other)

        listOf(TrackType.VIDEO, TrackType.BG_MUSIC).forEach { tt ->
            val trackClips = clips.filter { it.trackType == tt }.sortedBy { it.startMs }
            val merged = mutableListOf<TimelineClip>()
            for (c in trackClips) {
                val prev = merged.lastOrNull()
                if (prev != null &&
                    prev.mediaUri == c.mediaUri &&
                    prev.mediaUri.isNotBlank() &&
                    abs(prev.endMs - c.startMs) <= 2L &&
                    abs(prev.sourceEndMs - c.sourceStartMs) <= 15L &&
                    prev.speed == c.speed &&
                    prev.reversed == c.reversed
                ) {
                    merged[merged.lastIndex] = prev.copy(
                        durationMs = prev.durationMs + c.durationMs,
                        sourceEndMs = c.sourceEndMs
                    )
                } else {
                    merged.add(c)
                }
            }
            result.addAll(merged)
        }
        return result
    }

    private fun splitSingleClip(
        clip: TimelineClip,
        splitAtTimelineMs: Long,
        rightOffsetMs: Long
    ): Pair<TimelineClip, TimelineClip> {
        val leftDur = (splitAtTimelineMs - clip.startMs).coerceAtLeast(1L)
        val rightDur = (clip.durationMs - leftDur).coerceAtLeast(1L)
        val sourceMid = (clip.sourceStartMs + (leftDur * clip.speed).toLong())
            .coerceIn(clip.sourceStartMs, max(clip.sourceStartMs, clip.sourceEndMs))

        val left = clip.copy(
            durationMs = leftDur,
            sourceEndMs = sourceMid,
            keyframes = clip.keyframes.filter { it.relativeTimeMs <= leftDur }
        )
        val right = clip.copy(
            id = UUID.randomUUID().toString(),
            startMs = splitAtTimelineMs + rightOffsetMs,
            durationMs = rightDur,
            sourceStartMs = sourceMid,
            keyframes = clip.keyframes.filter { it.relativeTimeMs > leftDur }
                .map { it.copy(id = UUID.randomUUID().toString(), relativeTimeMs = it.relativeTimeMs - leftDur) }
        )
        return left to right
    }

    companion object {
        fun defaultPointsForSpeedCurve(preset: SpeedCurvePreset): List<SpeedCurvePoint> = when (preset) {
            SpeedCurvePreset.UNIFORM -> listOf(SpeedCurvePoint(0f, 1f), SpeedCurvePoint(1f, 1f))
            SpeedCurvePreset.MONTAGE -> listOf(
                SpeedCurvePoint(0f, 1.8f),
                SpeedCurvePoint(0.25f, 0.55f),
                SpeedCurvePoint(0.60f, 1.5f),
                SpeedCurvePoint(1f, 1.0f)
            )
            SpeedCurvePreset.HERO -> listOf(
                SpeedCurvePoint(0f, 1.2f),
                SpeedCurvePoint(0.30f, 2.4f),
                SpeedCurvePoint(0.55f, 0.45f),
                SpeedCurvePoint(0.80f, 2.0f),
                SpeedCurvePoint(1f, 1.0f)
            )
            SpeedCurvePreset.BULLET -> listOf(
                SpeedCurvePoint(0f, 2.8f),
                SpeedCurvePoint(0.35f, 0.40f),
                SpeedCurvePoint(0.70f, 0.40f),
                SpeedCurvePoint(1f, 2.4f)
            )
            SpeedCurvePreset.JUMP_CUT -> listOf(
                SpeedCurvePoint(0f, 0.8f),
                SpeedCurvePoint(0.25f, 2.2f),
                SpeedCurvePoint(0.50f, 0.7f),
                SpeedCurvePoint(0.75f, 2.2f),
                SpeedCurvePoint(1f, 0.9f)
            )
            SpeedCurvePreset.FLASH_IN -> listOf(
                SpeedCurvePoint(0f, 3.0f),
                SpeedCurvePoint(0.35f, 1.0f),
                SpeedCurvePoint(1f, 1.0f)
            )
            SpeedCurvePreset.FLASH_OUT -> listOf(
                SpeedCurvePoint(0f, 1.0f),
                SpeedCurvePoint(0.65f, 1.0f),
                SpeedCurvePoint(1f, 3.0f)
            )
            SpeedCurvePreset.CUSTOM -> listOf(
                SpeedCurvePoint(0f, 1.0f),
                SpeedCurvePoint(0.33f, 1.5f),
                SpeedCurvePoint(0.66f, 0.6f),
                SpeedCurvePoint(1f, 1.2f)
            )
        }

        fun evaluateSpeedAt(clip: TimelineClip, normalizedT: Float): Float {
            if (clip.speedCurvePreset == SpeedCurvePreset.UNIFORM || clip.speedCurvePoints.size < 2) {
                return clip.speed
            }
            val pts = clip.speedCurvePoints.sortedBy { it.normalizedTime }
            val t = normalizedT.coerceIn(0f, 1f)
            if (t <= pts.first().normalizedTime) return pts.first().speedMult * clip.speed
            if (t >= pts.last().normalizedTime) return pts.last().speedMult * clip.speed
            for (i in 0 until pts.lastIndex) {
                val a = pts[i]
                val b = pts[i + 1]
                if (t in a.normalizedTime..b.normalizedTime) {
                    val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(0.0001f)
                    val localT = (t - a.normalizedTime) / span
                    val curveSpeed = a.speedMult + (b.speedMult - a.speedMult) * localT
                    return curveSpeed * clip.speed
                }
            }
            return clip.speed
        }

        /**
         * Numerically integrates variable speed curves across [0..relTimelineMs] so preview
         * and MP4 export both ramp smoothly without jumps.
         */
        fun integrateCurveSourceMs(clip: TimelineClip, relTimelineMs: Long): Long {
            val dur = clip.durationMs.coerceAtLeast(1L)
            val clampedRel = relTimelineMs.coerceIn(0L, dur)
            if (clip.speedCurvePreset == SpeedCurvePreset.UNIFORM || clip.speedCurvePoints.size < 2) {
                return clip.sourceStartMs + (clampedRel * clip.speed).toLong()
            }
            val steps = 24
            val targetNorm = clampedRel.toFloat() / dur.toFloat()
            val dt = targetNorm / steps.toFloat()
            var integral = 0f
            for (i in 0 until steps) {
                val t0 = i * dt
                val t1 = (i + 1) * dt
                val s0 = evaluateSpeedAt(clip, t0)
                val s1 = evaluateSpeedAt(clip, t1)
                integral += 0.5f * (s0 + s1) * dt
            }
            return clip.sourceStartMs + (integral * dur.toFloat()).toLong()
        }

        fun interpolateProperty(
            clip: TimelineClip,
            property: KeyframeProperty,
            timelineMs: Long,
            defaultValue: Float
        ): Float {
            val points = clip.keyframes.filter { it.property == property }.sortedBy { it.relativeTimeMs }
            if (points.isEmpty()) return defaultValue
            val relMs = (timelineMs - clip.startMs).coerceIn(0L, clip.durationMs)
            if (relMs <= points.first().relativeTimeMs) return points.first().value
            if (relMs >= points.last().relativeTimeMs) return points.last().value
            for (i in 0 until points.lastIndex) {
                val a = points[i]
                val b = points[i + 1]
                if (relMs in a.relativeTimeMs..b.relativeTimeMs) {
                    val span = (b.relativeTimeMs - a.relativeTimeMs).coerceAtLeast(1L).toFloat()
                    val t = ((relMs - a.relativeTimeMs).toFloat() / span).coerceIn(0f, 1f)
                    val easedT = when (a.easing) {
                        KeyframeEasing.LINEAR -> t
                        KeyframeEasing.EASE_IN -> t * t
                        KeyframeEasing.EASE_OUT -> 1f - (1f - t) * (1f - t)
                        KeyframeEasing.SMOOTH -> t * t * (3f - 2f * t)
                    }
                    return a.value + (b.value - a.value) * easedT
                }
            }
            return defaultValue
        }

        fun evaluateMotionPoint(clip: TimelineClip, timelineMs: Long): MotionTrackPoint? {
            if (!clip.motionTrackEnabled || clip.motionTrackPoints.isEmpty()) return null
            val pts = clip.motionTrackPoints.sortedBy { it.relativeTimeMs }
            val relMs = (timelineMs - clip.startMs).coerceIn(0L, clip.durationMs)
            if (relMs <= pts.first().relativeTimeMs) return pts.first()
            if (relMs >= pts.last().relativeTimeMs) return pts.last()
            for (i in 0 until pts.lastIndex) {
                val a = pts[i]
                val b = pts[i + 1]
                if (relMs in a.relativeTimeMs..b.relativeTimeMs) {
                    val span = (b.relativeTimeMs - a.relativeTimeMs).coerceAtLeast(1L).toFloat()
                    val t = ((relMs - a.relativeTimeMs).toFloat() / span).coerceIn(0f, 1f)
                    return MotionTrackPoint(
                        relativeTimeMs = relMs,
                        x = a.x + (b.x - a.x) * t,
                        y = a.y + (b.y - a.y) * t,
                        scale = a.scale + (b.scale - a.scale) * t
                    )
                }
            }
            return pts.first()
        }

        fun collectMediaAssets(state: TimelineState): List<MediaAssetRef> {
            val grouped = state.clips.filter { it.mediaUri.isNotBlank() }.groupBy { it.mediaUri }
            return grouped.entries.map { (uri, list) ->
                val f = File(uri)
                val exists = if (uri.startsWith("content://")) true else f.exists()
                MediaAssetRef(
                    uri = uri,
                    displayName = list.first().name,
                    clipCount = list.size,
                    trackLabels = list.map { it.trackType.label }.distinct(),
                    existsLocallyOrAccessible = exists
                )
            }
        }
    }
}

object CrashRecoveryStore {
    private const val PREF_NAME = "yt_video_editor_recovery"
    private const val KEY_JSON = "last_recovery_json"
    private const val KEY_TS = "last_recovery_ts"

    fun saveCheckpoint(context: Context, state: TimelineState) {
        if (state.clips.isEmpty()) return
        try {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_JSON, TimelineSerializer.encode(state))
                .putLong(KEY_TS, System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {}
    }

    fun loadCheckpoint(context: Context): Pair<TimelineState, Long>? {
        return try {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val json = prefs.getString(KEY_JSON, null) ?: return null
            val ts = prefs.getLong(KEY_TS, 0L)
            if (json.isBlank() || ts <= 0L) return null
            val state = TimelineSerializer.decode(json)
            if (state.clips.isEmpty()) null else state to ts
        } catch (_: Exception) {
            null
        }
    }

    fun clearCheckpoint(context: Context) {
        try {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        } catch (_: Exception) {}
    }
}

data class SrtEntry(val index: Int, val startMs: Long, val endMs: Long, val text: String)

object SrtParser {
    fun parse(srtContent: String): List<SrtEntry> {
        val blocks = srtContent.replace("\r\n", "\n").trim().split(Regex("""\n\s*\n+"""))
        val out = mutableListOf<SrtEntry>()
        val timeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")
        blocks.forEachIndexed { idx, block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 2) return@forEachIndexed
            val timeLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIdx < 0) return@forEachIndexed
            val m = timeRegex.find(lines[timeLineIdx]) ?: return@forEachIndexed
            val startMs = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
            val endMs = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
            val body = lines.drop(timeLineIdx + 1).joinToString("\n").trim()
            if (body.isNotBlank() && endMs > startMs) {
                val num = if (timeLineIdx > 0) lines[0].toIntOrNull() ?: (idx + 1) else (idx + 1)
                out.add(SrtEntry(num, startMs, endMs, body))
            }
        }
        return out
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long {
        val hh = h.toLongOrNull() ?: 0L
        val mm = m.toLongOrNull() ?: 0L
        val ss = s.toLongOrNull() ?: 0L
        val mss = ms.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return hh * 3_600_000L + mm * 60_000L + ss * 1_000L + mss
    }
}

object SrtExporter {
    fun export(clips: List<TimelineClip>): String {
        val textClips = clips
            .filter { it.trackType == TrackType.TEXT && (it.textStyle?.text?.isNotBlank() == true) }
            .sortedBy { it.startMs }
        if (textClips.isEmpty()) return ""
        return buildString {
            textClips.forEachIndexed { idx, clip ->
                append(idx + 1).append('\n')
                append(formatSrtTime(clip.startMs))
                append(" --> ")
                append(formatSrtTime(clip.endMs)).append('\n')
                append(clip.textStyle?.text?.trim().orEmpty()).append("\n\n")
            }
        }.trimEnd()
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hh = safe / 3_600_000L
        val mm = (safe % 3_600_000L) / 60_000L
        val ss = (safe % 60_000L) / 1_000L
        val rem = safe % 1_000L
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", hh, mm, ss, rem)
    }
}
