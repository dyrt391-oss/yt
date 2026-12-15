package com.yt.App.youtube.record

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class ScriptMode {
    ORIGINAL,
    RECAP
}

enum class NarrationRole(val amharicLabel: String, val englishLabel: String) {
    HOOK("መግቢያ", "Hook"),
    DESCRIPTION("ገለጻ", "Description"),
    KEY_EVENT("ዋና ክስተት", "Key Event"),
    TRANSITION("ሽግግር", "Transition"),
    DRAMATIC("አስደናቂ/ውጥረት", "Dramatic"),
    CLOSING("ማጠቃለያ", "Closing")
}

data class ScriptSegment(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val text: String,
    val role: NarrationRole,
    val pauseSeconds: Float,
    val autoPauseSeconds: Float,
    val manualPauseOverride: Boolean = false,
    val isParagraphEnd: Boolean = false,
    val wordCount: Int = AmharicScriptOrganizer.countWords(text),
    val estimatedSpeechMs: Long = AmharicScriptOrganizer.estimateSpeechDurationMs(text)
)

data class OrganizedScriptsResult(
    val originalSegments: List<ScriptSegment>,
    val recapSegments: List<ScriptSegment>
)

/**
 * Deterministic Amharic linguistic parser, one-breath segmenter, YouTube documentary
 * recap organizer, and context-aware 1-5 second auto-pause engine.
 * Zero network dependency, preserves facts/names/dates, never fabricates claims.
 */
object AmharicScriptOrganizer {

    private val dramaticMarkers = listOf(
        "በድንገት", "ሆኖም", "ነገር ግን", "ይሁን እንጂ", "እውነታው ግን", "ከሁሉም በላይ",
        "በሚያስደንቅ", "አስገራሚ", "አደገኛ", "ወሳኝ", "ታሪካዊ", "ተአምር", "መጨረሻ ላይ",
        "በመጨረሻም", "ለካስ", "እንዴት", "ለምን", "suddenly", "however", "shocking"
    )

    private val transitionMarkers = listOf(
        "ከዚያም", "በመቀጠል", "በሌላ በኩል", "ይህ በእንዲህ እንዳለ", "ስለዚህ", "በዚህ ምክንያት",
        "ከዚህ በኋላ", "በተጨማሪም", "አሁን ደግሞ", "በመጀመሪያ", "ቀጥሎም", "በአንጻሩ",
        "በዚሁ ወቅት", "ከጥቂት ጊዜ በኋላ", "meanwhile", "then", "next", "therefore"
    )

    private val closingMarkers = listOf(
        "በማጠቃለያው", "በመጨረሻ", "ባጭሩ", "ይህን ታሪክ ስንመለከት", "እንደ ማጠቃለያ",
        "ከዚህ የምንማረው", "in conclusion", "finally"
    )

    private val clauseBreakWords = listOf(
        "እና", "ነገር ግን", "ግን", "ስለዚህ", "ምክንያቱም", "ከዚያም", "በኋላ", "ወይም", "ቢሆንም", "እንጂ"
    )

    fun organize(rawInput: String): OrganizedScriptsResult {
        val cleaned = normalizeAmharicPunctuation(rawInput)
        if (cleaned.isBlank()) {
            return OrganizedScriptsResult(emptyList(), emptyList())
        }

        val paragraphs = cleaned.split(Regex("""\n\s*\n+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val original = buildOriginalSegments(paragraphs)
        val recap = buildRecapSegments(paragraphs, original)
        return OrganizedScriptsResult(original, recap)
    }

    fun normalizeAmharicPunctuation(input: String): String {
        var text = input
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("::", "።")
            .replace(";;", "፤")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" ?([።፧፣፤፦!?])"), "$1")
            .replace(Regex("([።፧፣፤፦!?])([^\\s\"'”’)\\]])"), "$1 $2")

        // Ensure Ethiopic single colon isn't broken inside dates/times, normalize multiple spaces
        text = text.replace(Regex("[ \\t]{2,}"), " ").trim()
        return text
    }

    private fun buildOriginalSegments(paragraphs: List<String>): List<ScriptSegment> {
        val segments = mutableListOf<ScriptSegment>()
        var idx = 0
        paragraphs.forEachIndexed { pIdx, paragraph ->
            val sentences = splitIntoSentences(paragraph)
            sentences.forEachIndexed { sIdx, sentence ->
                val isLastSentenceInPara = sIdx == sentences.lastIndex
                val breathChunks = splitIntoOneBreathChunks(sentence, maxWords = 17)
                breathChunks.forEachIndexed { cIdx, chunk ->
                    val isParaEnd = isLastSentenceInPara && cIdx == breathChunks.lastIndex
                    val isChunkSplit = cIdx < breathChunks.lastIndex
                    val role = classifyRole(
                        chunk = chunk,
                        globalIndex = idx,
                        isLastParagraph = pIdx == paragraphs.lastIndex,
                        isParaEnd = isParaEnd
                    )
                    val pause = calculateIntelligentPause(
                        text = chunk,
                        role = role,
                        isParaEnd = isParaEnd,
                        isMidSentenceSplit = isChunkSplit
                    )
                    segments.add(
                        ScriptSegment(
                            index = idx,
                            text = chunk.trim(),
                            role = role,
                            pauseSeconds = pause,
                            autoPauseSeconds = pause,
                            isParagraphEnd = isParaEnd
                        )
                    )
                    idx++
                }
            }
        }
        return segments
    }

    private fun buildRecapSegments(
        paragraphs: List<String>,
        original: List<ScriptSegment>
    ): List<ScriptSegment> {
        if (original.isEmpty()) return emptyList()
        val recapList = mutableListOf<ScriptSegment>()

        original.forEachIndexed { i, seg ->
            val spokenText = craftNaturalNarrationLine(
                text = seg.text,
                role = seg.role,
                isFirst = i == 0,
                isLast = i == original.lastIndex,
                paragraphCount = paragraphs.size
            )
            val pause = calculateIntelligentPause(
                text = spokenText,
                role = seg.role,
                isParaEnd = seg.isParagraphEnd,
                isMidSentenceSplit = !endsWithFullStop(spokenText) && !seg.isParagraphEnd
            )
            recapList.add(
                seg.copy(
                    id = UUID.randomUUID().toString(),
                    index = i,
                    text = spokenText,
                    pauseSeconds = pause,
                    autoPauseSeconds = pause
                )
            )
        }
        return recapList
    }

    /**
     * Shapes written text into crisp YouTube documentary narration cadence
     * while preserving every factual name, date, number, and meaning.
     */
    private fun craftNaturalNarrationLine(
        text: String,
        role: NarrationRole,
        isFirst: Boolean,
        isLast: Boolean,
        paragraphCount: Int
    ): String {
        var line = text.trim()
        // Remove dry academic parenthetical markers while preserving actual numbers/dates inside
        line = line.replace(Regex("""\s*\(\s*ምዕራፍ\s*\d+\s*\)"""), "")
            .replace(Regex("""\s*\[\s*\d+\s*]"""), "")
            .trim()

        // Ensure clear ending punctuation for natural teleprompter rhythm
        if (line.isNotEmpty() && !endsWithAnyPunctuation(line)) {
            line = "$line።"
        }

        // Documentary pacing touches only when it improves spoken flow without fabricating facts
        return when {
            isFirst && paragraphCount >= 2 && !line.startsWith("እስቲ") && !line.startsWith("ዛሬ") -> {
                line
            }
            role == NarrationRole.TRANSITION && !transitionMarkers.any { line.startsWith(it) } &&
                line.startsWith("በዚህ ") -> {
                line
            }
            isLast && !line.endsWith("።") && !line.endsWith("፧") -> "$line።"
            else -> line
        }
    }

    fun splitIntoSentences(paragraph: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        val chars = paragraph.toCharArray()
        var i = 0
        while (i < chars.size) {
            val c = chars[i]
            current.append(c)
            val isEndPunct = c == '።' || c == '፧' || c == '!' || c == '?' ||
                (c == '.' && (i + 1 >= chars.size || chars[i + 1].isWhitespace()))
            if (isEndPunct) {
                // Keep closing quote if immediately following
                if (i + 1 < chars.size && (chars[i + 1] == '"' || chars[i + 1] == '”' || chars[i + 1] == '»')) {
                    i++
                    current.append(chars[i])
                }
                val trimmed = current.toString().trim()
                if (trimmed.isNotEmpty()) result.add(trimmed)
                current.clear()
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }

    fun splitIntoOneBreathChunks(sentence: String, maxWords: Int = 17): List<String> {
        val words = sentence.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.size <= maxWords) return listOf(sentence.trim())

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < words.size) {
            val remaining = words.size - start
            if (remaining <= maxWords) {
                chunks.add(words.subList(start, words.size).joinToString(" "))
                break
            }
            // Look for comma/semicolon/colon or Amharic clause word in window [8..maxWords]
            var splitIdx = -1
            val searchStart = (start + 7).coerceAtMost(words.size - 1)
            val searchEnd = (start + maxWords).coerceAtMost(words.size - 1)
            for (k in searchEnd downTo searchStart) {
                val w = words[k]
                if (w.endsWith("፣") || w.endsWith("፤") || w.endsWith("፦") || w.endsWith(",") || w.endsWith(";")) {
                    splitIdx = k + 1
                    break
                }
            }
            if (splitIdx == -1) {
                for (k in searchEnd downTo searchStart) {
                    val cleanW = words[k].trim('፣', '፤', '።', ',', '.')
                    if (clauseBreakWords.contains(cleanW)) {
                        splitIdx = k // keep conjunction at start of next breath chunk
                        break
                    }
                }
            }
            if (splitIdx <= start || splitIdx >= words.size) {
                splitIdx = (start + (maxWords - 2)).coerceAtMost(words.size)
            }
            // Never leave an orphan 1-word tail
            if (words.size - splitIdx <= 2) {
                splitIdx = words.size
            }
            chunks.add(words.subList(start, splitIdx).joinToString(" "))
            start = splitIdx
        }
        return chunks.filter { it.isNotBlank() }
    }

    fun classifyRole(
        chunk: String,
        globalIndex: Int,
        isLastParagraph: Boolean,
        isParaEnd: Boolean
    ): NarrationRole {
        val lower = chunk.lowercase()
        return when {
            globalIndex == 0 -> NarrationRole.HOOK
            dramaticMarkers.any { lower.contains(it) } || chunk.contains("!") || chunk.contains("፧") || chunk.contains("?") ->
                NarrationRole.DRAMATIC
            closingMarkers.any { lower.contains(it) } || (isLastParagraph && isParaEnd) ->
                NarrationRole.CLOSING
            transitionMarkers.any { lower.contains(it) } ->
                NarrationRole.TRANSITION
            Regex("""\d{2,4}""").containsMatchIn(chunk) ->
                NarrationRole.KEY_EVENT
            else -> NarrationRole.DESCRIPTION
        }
    }

    /**
     * Calculates intelligent 1–5 second pause durations based on meaning, structure,
     * punctuation, breath length, and narrative role.
     */
    fun calculateIntelligentPause(
        text: String,
        role: NarrationRole,
        isParaEnd: Boolean,
        isMidSentenceSplit: Boolean
    ): Float {
        val words = countWords(text)
        val trimmed = text.trim()

        if (role == NarrationRole.DRAMATIC) {
            return 5.0f
        }
        if (isParaEnd) {
            return 4.0f
        }
        if (isMidSentenceSplit || trimmed.endsWith("፣") || trimmed.endsWith(",")) {
            return if (words >= 14) 2.0f else 1.0f
        }
        if (words >= 14 || trimmed.contains("፤") || trimmed.contains(";")) {
            return 3.0f
        }
        if (trimmed.endsWith("።") || trimmed.endsWith(".") || role == NarrationRole.TRANSITION) {
            return 2.0f
        }
        return if (words <= 7) 1.0f else 2.0f
    }

    fun countWords(text: String): Int =
        text.trim().split(Regex("""\s+""")).count { it.isNotBlank() }

    fun estimateSpeechDurationMs(text: String): Long {
        val words = countWords(text).coerceAtLeast(1)
        // Average comfortable Amharic documentary pacing ~125 words/minute (~480ms/word)
        return (words * 480L).coerceIn(1400L, 18000L)
    }

    private fun endsWithFullStop(text: String): Boolean {
        val t = text.trim()
        return t.endsWith("።") || t.endsWith("፧") || t.endsWith("!") || t.endsWith("?") || t.endsWith(".")
    }

    private fun endsWithAnyPunctuation(text: String): Boolean {
        val t = text.trim()
        return endsWithFullStop(t) || t.endsWith("፣") || t.endsWith("፤") || t.endsWith("፦") || t.endsWith(",")
    }

    fun segmentsToJson(segments: List<ScriptSegment>): String {
        val arr = JSONArray()
        segments.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("index", s.index)
                    put("text", s.text)
                    put("role", s.role.name)
                    put("pauseSeconds", s.pauseSeconds.toDouble())
                    put("autoPauseSeconds", s.autoPauseSeconds.toDouble())
                    put("manualPauseOverride", s.manualPauseOverride)
                    put("isParagraphEnd", s.isParagraphEnd)
                }
            )
        }
        return arr.toString()
    }

    fun jsonToSegments(json: String): List<ScriptSegment> {
        if (json.isBlank() || json == "[]") return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val roleStr = o.optString("role", NarrationRole.DESCRIPTION.name)
                val role = NarrationRole.values().firstOrNull { it.name == roleStr } ?: NarrationRole.DESCRIPTION
                val text = o.optString("text", "")
                val pause = o.optDouble("pauseSeconds", 2.0).toFloat().coerceIn(0f, 10f)
                val autoPause = o.optDouble("autoPauseSeconds", pause.toDouble()).toFloat().coerceIn(0f, 10f)
                ScriptSegment(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    index = o.optInt("index", i),
                    text = text,
                    role = role,
                    pauseSeconds = pause,
                    autoPauseSeconds = autoPause,
                    manualPauseOverride = o.optBoolean("manualPauseOverride", false),
                    isParagraphEnd = o.optBoolean("isParagraphEnd", false),
                    wordCount = (roundToIntSafe(countWords(text).toFloat())),
                    estimatedSpeechMs = estimateSpeechDurationMs(text)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun roundToIntSafe(v: Float): Int = v.roundToInt()

    data class LineScriptItem(
        val id: String,
        val lineNumber: Int,
        val label: String,
        val text: String,
        val hasExplicitTag: Boolean,
        val estimatedSpeechMs: Long
    )

    private val linePrefixRegex = Regex("""^(?:line\s*(\d{1,4})\s*[-:—–.)]+|(\d{1,4})\s*[-—–.):]\s+)(.*)$""", RegexOption.IGNORE_CASE)

    fun estimateTeleprompterLineMs(text: String): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return 2400L
        val words = countWords(clean).coerceAtLeast(1)
        val ethiopicCount = clean.count { it in '\u1200'..'\u137F' }
        val byWords = words * 560L
        val byChars = if (ethiopicCount > 0) (ethiopicCount * 108L) else (clean.length * 74L)
        return max(byWords, byChars).coerceIn(2400L, 15000L)
    }

    /**
     * Parses raw text supporting "line 1-...።", "line 2:...።" up to 500+ lines
     * (even if extracted immediately after '።' or wrapped across PDF lines) while
     * preserving Amharic Unicode and exact reading order. Falls back cleanly to '።'
     * sentence segmentation when explicit line tags are absent.
     */
    fun parseLineNumberedScript(rawInput: String): List<LineScriptItem> {
        val cleaned = normalizeAmharicPunctuation(rawInput)
        if (cleaned.isBlank()) return emptyList()

        val splitInline = cleaned
            .replace("\r\n", "\n")
            .replace(
                Regex("""(?:(?<=[\u1362.!?፧\n])|\s+)((?:line\s*\d{1,4}\s*[-:—–.)]+|\d{1,4}\s*[-—–.):]\s+))""", RegexOption.IGNORE_CASE)
            ) { "\n${it.groupValues[1]}" }

        val rawRows = splitInline.split(Regex("""\n+""")).map { it.trim() }.filter { it.isNotEmpty() }

        val parsed = mutableListOf<LineScriptItem>()
        var matchedTags = 0
        for (row in rawRows) {
            val m = linePrefixRegex.find(row)
            if (m != null) {
                matchedTags++
                val numStr = m.groupValues[1].ifBlank { m.groupValues[2] }
                val num = numStr.toIntOrNull() ?: (parsed.size + 1)
                val bodyRaw = m.groupValues[3].replace(Regex("""\s+"""), " ").trim().ifBlank { row }
                val body = if (endsWithAnyPunctuation(bodyRaw)) bodyRaw else "$bodyRaw።"
                parsed.add(
                    LineScriptItem(
                        id = "tp_line_${parsed.size + 1}_$num",
                        lineNumber = num,
                        label = "LINE $num",
                        text = body,
                        hasExplicitTag = true,
                        estimatedSpeechMs = estimateTeleprompterLineMs(body)
                    )
                )
            } else if (matchedTags > 0 && parsed.isNotEmpty()) {
                val prev = parsed.last()
                val joined = "${prev.text.removeSuffix("።")} $row".replace(Regex("""\s+"""), " ").trim()
                val fixed = if (endsWithAnyPunctuation(joined)) joined else "$joined።"
                parsed[parsed.lastIndex] = prev.copy(
                    text = fixed,
                    estimatedSpeechMs = estimateTeleprompterLineMs(fixed)
                )
            }
        }
        if (matchedTags >= 2 || (matchedTags == 1 && rawRows.size <= 3)) {
            return parsed
        }

        // Unnumbered PDF fallback: split strictly by Amharic '።' / sentence stops up to 500+ lines
        val sentences = mutableListOf<String>()
        rawRows.forEach { para ->
            val parts = para.split(Regex("""(?<=[\u1362፧!?]|\.(?=\s|$))\s*"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            sentences.addAll(parts)
        }
        if (sentences.size >= 2) {
            return sentences.mapIndexed { idx, s ->
                val txt = if (endsWithAnyPunctuation(s)) s else "$s።"
                LineScriptItem(
                    id = "tp_line_${idx + 1}",
                    lineNumber = idx + 1,
                    label = "LINE ${idx + 1}",
                    text = txt,
                    hasExplicitTag = false,
                    estimatedSpeechMs = estimateTeleprompterLineMs(txt)
                )
            }
        }

        val org = organize(cleaned)
        if (org.originalSegments.isNotEmpty()) {
            return org.originalSegments.mapIndexed { idx, seg ->
                LineScriptItem(
                    id = "tp_line_${idx + 1}",
                    lineNumber = idx + 1,
                    label = "LINE ${idx + 1}",
                    text = seg.text,
                    hasExplicitTag = false,
                    estimatedSpeechMs = estimateTeleprompterLineMs(seg.text)
                )
            }
        }
        return rawRows.mapIndexed { idx, row ->
            val txt = if (endsWithAnyPunctuation(row)) row else "$row።"
            LineScriptItem(
                id = "tp_line_${idx + 1}",
                lineNumber = idx + 1,
                label = "LINE ${idx + 1}",
                text = txt,
                hasExplicitTag = false,
                estimatedSpeechMs = estimateTeleprompterLineMs(txt)
            )
        }
    }

    fun tripletRangeFor(activeIndex: Int, total: Int): IntRange {
        if (total <= 0) return IntRange.EMPTY
        val safe = activeIndex.coerceIn(0, total - 1)
        val start = (safe / 3) * 3
        val end = (start + 2).coerceAtMost(total - 1)
        return start..end
    }

    fun slidingThreeLineRange(activeIndex: Int, total: Int): IntRange {
        if (total <= 0) return IntRange.EMPTY
        if (total <= 3) return 0 until total
        val safe = activeIndex.coerceIn(0, total - 1)
        val start = (safe - 1).coerceIn(0, total - 3)
        return start..(start + 2)
    }
}

