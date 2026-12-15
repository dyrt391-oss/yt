package com.yt.App.youtube.record

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ExtractedPdfPage(
    val pageNumber: Int,
    val extractedText: String,
    val isLikelyScanned: Boolean,
    val detectedLineRegions: Int = 0
)

data class PdfTextExtractionResult(
    val pageCount: Int,
    val pages: List<ExtractedPdfPage>,
    val combinedText: String,
    val hasScannedPages: Boolean
)

/**
 * Pure-Kotlin PDF Unicode extractor + Android PdfRenderer scanned page analyzer.
 * Supports FlateDecode, ObjStm compressed objects, ToUnicode CMap (bfchar/bfrange),
 * UTF-16BE, Ethiopic Unicode (U+1200..U+137F, U+AB00..U+AB2F), and multi-page order.
 * Safe for 3 GB RAM devices: never loads multiple page bitmaps simultaneously.
 */
object AmharicPdfExtractor {

    suspend fun extractFromUri(context: Context, uri: Uri): PdfTextExtractionResult =
        withContext(Dispatchers.IO) {
            val bytes = readUriBytesLimited(context, uri, maxBytes = 20L * 1024L * 1024L)
            val mime = context.contentResolver.getType(uri) ?: ""
            val headerAscii = if (bytes.isNotEmpty()) String(bytes, 0, min(bytes.size, 1024), StandardCharsets.US_ASCII) else ""
            if (mime.startsWith("text/") || (bytes.isNotEmpty() && !headerAscii.contains("%PDF-"))) {
                val decoded = when {
                    bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                        String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
                    bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                        String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
                    bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                        String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
                    else -> String(bytes, StandardCharsets.UTF_8)
                }.trim()
                val cleaned = cleanExtractedAmharicText(decoded)
                return@withContext PdfTextExtractionResult(
                    pageCount = 1,
                    pages = listOf(ExtractedPdfPage(pageNumber = 1, extractedText = cleaned, isLikelyScanned = false)),
                    combinedText = cleaned,
                    hasScannedPages = false
                )
            }
            val parsed = extractTextFromPdfBytes(bytes)

            var rendererPageCount = parsed.pageCount
            val finalPages = parsed.pages.toMutableList()

            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd: ParcelFileDescriptor ->
                    PdfRenderer(pfd).use { renderer ->
                        rendererPageCount = renderer.pageCount
                        while (finalPages.size < rendererPageCount) {
                            finalPages.add(
                                ExtractedPdfPage(
                                    pageNumber = finalPages.size + 1,
                                    extractedText = "",
                                    isLikelyScanned = true,
                                    detectedLineRegions = 0
                                )
                            )
                        }
                        for (i in 0 until rendererPageCount) {
                            val existing = finalPages[i]
                            if (existing.extractedText.isBlank()) {
                                val lineRegions = analyzeScannedPageBitmap(renderer, i)
                                finalPages[i] = existing.copy(
                                    isLikelyScanned = true,
                                    detectedLineRegions = lineRegions
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep stream-extracted result if PdfRenderer fails on malformed xref
            }

            val combined = buildString {
                finalPages.forEachIndexed { idx, page ->
                    if (page.extractedText.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(page.extractedText.trim())
                    } else if (page.isLikelyScanned) {
                        if (isNotEmpty()) append("\n\n")
                        append("[ገጽ ${idx + 1}: የተቃኘ ምስል (Scanned Page · ${page.detectedLineRegions} መስመሮች ተለይተዋል) — ከምስሉ ላይ እዚህ ይጻፉ/ያርሙ]")
                    }
                }
            }

            PdfTextExtractionResult(
                pageCount = max(rendererPageCount, finalPages.size).coerceAtLeast(1),
                pages = finalPages,
                combinedText = combined,
                hasScannedPages = finalPages.any { it.isLikelyScanned }
            )
        }

    private val pageCacheKb = min(
        10 * 1024,
        (Runtime.getRuntime().maxMemory() / 1024L / 16L).toInt().coerceAtLeast(3072)
    )

    private val pageBitmapCache = object : LruCache<String, Bitmap>(pageCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun clearPageCache() {
        pageBitmapCache.evictAll()
    }

    fun pagesToJson(pages: List<ExtractedPdfPage>): String {
        val arr = JSONArray()
        pages.forEach { p ->
            arr.put(JSONObject().apply {
                put("pageNumber", p.pageNumber)
                put("extractedText", p.extractedText)
                put("isLikelyScanned", p.isLikelyScanned)
                put("detectedLineRegions", p.detectedLineRegions)
            })
        }
        return arr.toString()
    }

    fun jsonToPages(json: String): List<ExtractedPdfPage> {
        if (json.isBlank() || json == "[]") return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ExtractedPdfPage(
                    pageNumber = o.optInt("pageNumber", i + 1),
                    extractedText = o.optString("extractedText", ""),
                    isLikelyScanned = o.optBoolean("isLikelyScanned", false),
                    detectedLineRegions = o.optInt("detectedLineRegions", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getPdfPageCountAndRatios(context: Context, uri: Uri): Pair<Int, List<Float>> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount.coerceAtLeast(1)
                        val ratios = ArrayList<Float>(count)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val ratio = (page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()).coerceIn(0.4f, 2.5f)
                                ratios.add(ratio)
                            }
                        }
                        count to ratios
                    }
                } ?: (1 to listOf(1.414f))
            } catch (_: Exception) {
                1 to listOf(1.414f)
            }
        }

    suspend fun renderPageForPreviewCached(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        highContrastBinarize: Boolean = false,
        maxWidthPx: Int = 1080
    ): Bitmap? {
        val safeW = maxWidthPx.coerceIn(240, 1800)
        val key = "${uri}|$pageIndex|$highContrastBinarize|$safeW"
        pageBitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        val bmp = renderPageForPreview(context, uri, pageIndex, highContrastBinarize, safeW)
        if (bmp != null) {
            pageBitmapCache.put(key, bmp)
        }
        return bmp
    }

    suspend fun prefetchPageForPreview(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        highContrastBinarize: Boolean = false,
        maxWidthPx: Int = 1080
    ) {
        if (pageIndex < 0) return
        val safeW = maxWidthPx.coerceIn(240, 1800)
        val key = "${uri}|$pageIndex|$highContrastBinarize|$safeW"
        if (pageBitmapCache.get(key)?.isRecycled == false) return
        renderPageForPreviewCached(context, uri, pageIndex, highContrastBinarize, safeW)
    }

    suspend fun renderPageForPreview(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        highContrastBinarize: Boolean = false,
        maxWidthPx: Int = 1080
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = min(2.4f, maxWidthPx.toFloat() / page.width.coerceAtLeast(1))
                        val w = (page.width * scale).toInt().coerceIn(200, 1800)
                        val h = (page.height * scale).toInt().coerceIn(200, 2600)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (highContrastBinarize) {
                            enhanceContrastInPlace(bmp)
                        }
                        bmp
                    }
                }
            }
        } catch (_: OutOfMemoryError) {
            pageBitmapCache.evictAll()
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun analyzeScannedPageBitmap(renderer: PdfRenderer, pageIndex: Int): Int {
        var bmp: Bitmap? = null
        return try {
            val created = renderer.openPage(pageIndex).use { page ->
                val w = 480
                val h = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * w).toInt().coerceIn(200, 900)
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { target ->
                    bmp = target
                    target.eraseColor(Color.WHITE)
                    page.render(target, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
            countProjectedTextLines(created)
        } catch (_: Exception) {
            0
        } finally {
            bmp?.recycle()
        }
    }

    private fun countProjectedTextLines(bmp: Bitmap): Int {
        val w = bmp.width
        val h = bmp.height
        val row = IntArray(w)
        var inLine = false
        var lineCount = 0
        var runHeight = 0
        for (y in 0 until h step 2) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            var darkCount = 0
            for (x in 0 until w step 2) {
                val c = row[x]
                val lum = ((Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100)
                if (lum < 175) darkCount++
            }
            val hasInk = darkCount >= 4
            if (hasInk) {
                if (!inLine) {
                    inLine = true
                    runHeight = 1
                } else {
                    runHeight++
                }
            } else if (inLine) {
                if (runHeight >= 2) lineCount++
                inLine = false
                runHeight = 0
            }
        }
        if (inLine && runHeight >= 2) lineCount++
        return lineCount
    }

    private fun enhanceContrastInPlace(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w)
        for (y in 0 until h) {
            bmp.getPixels(pixels, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val c = pixels[x]
                val lum = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                pixels[x] = if (lum < 168) Color.BLACK else Color.WHITE
            }
            bmp.setPixels(pixels, 0, w, 0, y, w, 1)
        }
    }

    private fun readUriBytesLimited(context: Context, uri: Uri, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input: InputStream ->
            val buf = ByteArray(16384)
            var total = 0L
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) break
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }

    /**
     * Pure-Kotlin multi-page PDF text extractor tested directly in unit tests.
     */
    fun extractTextFromPdfBytes(pdfBytes: ByteArray): PdfTextExtractionResult {
        if (pdfBytes.isEmpty()) {
            return PdfTextExtractionResult(1, listOf(ExtractedPdfPage(1, "", true)), "", true)
        }
        val rawLatin = String(pdfBytes, StandardCharsets.ISO_8859_1)
        val objects = parseIndirectObjects(pdfBytes, rawLatin)
        expandObjectStreams(objects)

        val pageRefs = resolvePageObjectRefs(objects)
        val pages = mutableListOf<ExtractedPdfPage>()

        if (pageRefs.isEmpty()) {
            // Fallback: scan all decoded content streams in object order
            val sb = StringBuilder()
            val cmaps = collectAllCMaps(objects)
            objects.values.forEach { obj ->
                val data = obj.decodedStream
                if (data != null && looksLikeContentStream(data)) {
                    val text = parseContentStreamText(String(data, StandardCharsets.ISO_8859_1), cmaps)
                    if (text.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n\n")
                        sb.append(text)
                    }
                }
            }
            val txt = cleanExtractedAmharicText(sb.toString())
            val p = ExtractedPdfPage(1, txt, isLikelyScanned = txt.isBlank())
            return PdfTextExtractionResult(1, listOf(p), txt, p.isLikelyScanned)
        }

        pageRefs.forEachIndexed { idx, pageId ->
            val pageObj = objects[pageId]
            if (pageObj != null) {
                val fontCMaps = resolvePageFontCMaps(pageObj, objects)
                val contentIds = resolvePageContentRefs(pageObj.dict)
                val pageSb = StringBuilder()
                contentIds.forEach { cid ->
                    val cObj = objects[cid]
                    val streamBytes = cObj?.decodedStream
                    if (streamBytes != null) {
                        val parsed = parseContentStreamText(
                            String(streamBytes, StandardCharsets.ISO_8859_1),
                            fontCMaps
                        )
                        if (parsed.isNotBlank()) {
                            if (pageSb.isNotEmpty()) pageSb.append('\n')
                            pageSb.append(parsed)
                        }
                    }
                }
                val cleaned = cleanExtractedAmharicText(pageSb.toString())
                pages.add(
                    ExtractedPdfPage(
                        pageNumber = idx + 1,
                        extractedText = cleaned,
                        isLikelyScanned = cleaned.isBlank()
                    )
                )
            }
        }

        val combined = pages.mapNotNull { it.extractedText.takeIf { t -> t.isNotBlank() } }
            .joinToString("\n\n")
        return PdfTextExtractionResult(
            pageCount = pages.size.coerceAtLeast(1),
            pages = pages,
            combinedText = combined,
            hasScannedPages = pages.any { it.isLikelyScanned }
        )
    }

    private data class PdfObj(
        val id: Int,
        val dict: String,
        val rawStream: ByteArray?,
        var decodedStream: ByteArray? = null
    )

    private data class CMapTable(
        val single: Map<Int, String> = emptyMap(),
        val ranges: List<CMapRange> = emptyList(),
        val byteLenHint: Int = 2
    ) {
        fun decodeHex(hexDigits: String): String {
            val clean = hexDigits.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            if (clean.isEmpty()) return ""
            val padded = if (clean.length % 2 == 1) "${clean}0" else clean

            // Check UTF-16BE BOM FEFF directly
            if (padded.startsWith("FEFF", ignoreCase = true) && padded.length >= 4) {
                return decodeUtf16BeHex(padded.substring(4))
            }

            if (single.isNotEmpty() || ranges.isNotEmpty()) {
                val stepChars = if (byteLenHint == 1 && padded.length % 2 == 0 && single.keys.all { it <= 0xFF }) 2 else 4
                val sb = StringBuilder()
                var i = 0
                while (i < padded.length) {
                    val take = min(stepChars, padded.length - i)
                    val code = padded.substring(i, i + take).toIntOrNull(16) ?: 0
                    val mapped = lookup(code)
                    if (mapped != null) {
                        sb.append(mapped)
                    } else if (stepChars == 4 && take == 4) {
                        // Try 2-char chunks if 4-char not found
                        val hi = padded.substring(i, i + 2).toIntOrNull(16) ?: 0
                        val lo = padded.substring(i + 2, i + 4).toIntOrNull(16) ?: 0
                        val m1 = lookup(hi)
                        val m2 = lookup(lo)
                        if (m1 != null || m2 != null) {
                            if (m1 != null) sb.append(m1)
                            if (m2 != null) sb.append(m2)
                        } else if (code in 0x20..0xFFFF) {
                            sb.append(code.toChar())
                        }
                    } else if (code in 0x20..0xFFFF) {
                        sb.append(code.toChar())
                    }
                    i += take
                }
                return sb.toString()
            }

            // Heuristic: if 4-digit hex chunks decode to Ethiopic or printable Unicode, decode as UTF-16BE
            if (padded.length >= 4 && padded.length % 4 == 0) {
                val u16 = decodeUtf16BeHex(padded)
                if (u16.any { it.code in 0x1200..0x137F || it.code in 0xAB00..0xAB2F }) {
                    return u16
                }
            }

            val bytes = ByteArray(padded.length / 2) { idx ->
                padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
            return String(bytes, StandardCharsets.ISO_8859_1)
        }

        private fun lookup(code: Int): String? {
            single[code]?.let { return it }
            for (r in ranges) {
                if (code in r.start..r.end) {
                    val offset = code - r.start
                    if (r.destList.isNotEmpty() && offset < r.destList.size) {
                        return r.destList[offset]
                    }
                    val targetCodePoint = r.destStartCodePoint + offset
                    return String(Character.toChars(targetCodePoint))
                }
            }
            return null
        }
    }

    private data class CMapRange(
        val start: Int,
        val end: Int,
        val destStartCodePoint: Int,
        val destList: List<String> = emptyList()
    )

    private fun parseIndirectObjects(pdfBytes: ByteArray, rawLatin: String): MutableMap<Int, PdfObj> {
        val map = LinkedHashMap<Int, PdfObj>()
        val objHeaderRegex = Regex("""(\d+)\s+\d+\s+obj\b""")
        val matches = objHeaderRegex.findAll(rawLatin).toList()

        for (m in matches) {
            val objId = m.groupValues[1].toIntOrNull() ?: continue
            val bodyStart = m.range.last + 1
            val endObjIdx = rawLatin.indexOf("endobj", bodyStart)
            if (endObjIdx <= bodyStart) continue
            val bodySlice = rawLatin.substring(bodyStart, endObjIdx)

            val streamKeywordIdx = findStreamKeyword(bodySlice)
            if (streamKeywordIdx >= 0) {
                val dictPart = bodySlice.substring(0, streamKeywordIdx).trim()
                var dataStartInSlice = streamKeywordIdx + "stream".length
                if (dataStartInSlice < bodySlice.length && bodySlice[dataStartInSlice] == '\r') dataStartInSlice++
                if (dataStartInSlice < bodySlice.length && bodySlice[dataStartInSlice] == '\n') dataStartInSlice++

                val endStreamIdx = bodySlice.lastIndexOf("endstream")
                val absStart = bodyStart + dataStartInSlice
                val absEnd = if (endStreamIdx > dataStartInSlice) bodyStart + endStreamIdx else bodyStart + bodySlice.length
                val trimmedEnd = trimTrailingNewlines(pdfBytes, absStart, absEnd)
                val streamBytes = if (trimmedEnd > absStart) pdfBytes.copyOfRange(absStart, trimmedEnd) else ByteArray(0)
                val decoded = decodeStreamBytes(dictPart, streamBytes)
                map[objId] = PdfObj(objId, dictPart, streamBytes, decoded)
            } else {
                map[objId] = PdfObj(objId, bodySlice.trim(), null, null)
            }
        }
        return map
    }

    private fun findStreamKeyword(body: String): Int {
        var idx = 0
        while (true) {
            val found = body.indexOf("stream", idx)
            if (found < 0) return -1
            val beforeOk = found == 0 || body[found - 1].isWhitespace() || body[found - 1] == '>'
            val afterIdx = found + 6
            val afterOk = afterIdx < body.length && (body[afterIdx] == '\r' || body[afterIdx] == '\n')
            if (beforeOk && afterOk) return found
            idx = found + 6
        }
    }

    private fun trimTrailingNewlines(bytes: ByteArray, start: Int, end: Int): Int {
        var e = end
        while (e > start && (bytes[e - 1] == '\n'.code.toByte() || bytes[e - 1] == '\r'.code.toByte())) {
            e--
        }
        return e
    }

    private fun decodeStreamBytes(dict: String, streamBytes: ByteArray): ByteArray {
        if (streamBytes.isEmpty()) return streamBytes
        var data = streamBytes
        if (dict.contains("/ASCIIHexDecode")) {
            data = decodeAsciiHex(String(data, StandardCharsets.ISO_8859_1))
        }
        if (dict.contains("/FlateDecode") || dict.contains("/Fl")) {
            data = inflateBytes(data) ?: data
        }
        return data
    }

    private fun decodeAsciiHex(text: String): ByteArray {
        val hex = text.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        val even = if (hex.length % 2 == 1) "${hex}0" else hex
        return ByteArray(even.length / 2) { i ->
            even.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun inflateBytes(compressed: ByteArray): ByteArray? {
        val inflater = Inflater()
        val maxInflatedBytes = 16 * 1024 * 1024
        return try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream(min(compressed.size * 2, 256 * 1024))
            val buf = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count > 0) {
                    if (out.size() + count > maxInflatedBytes) break
                    out.write(buf, 0, count)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                } else {
                    break
                }
            }
            out.toByteArray()
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun expandObjectStreams(objects: MutableMap<Int, PdfObj>) {
        val objStms = objects.values.filter { it.dict.contains("/ObjStm") && it.decodedStream != null }.toList()
        for (stm in objStms) {
            val raw = String(stm.decodedStream ?: continue, StandardCharsets.ISO_8859_1)
            val firstMatch = Regex("""/First\s+(\d+)""").find(stm.dict)
            val nMatch = Regex("""/N\s+(\d+)""").find(stm.dict)
            val first = firstMatch?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val n = nMatch?.groupValues?.get(1)?.toIntOrNull() ?: continue
            if (first > raw.length) continue
            val headerTokens = raw.substring(0, first).trim().split(Regex("""\s+"""))
            if (headerTokens.size < n * 2) continue
            val pairs = (0 until n).mapNotNull { i ->
                val id = headerTokens[i * 2].toIntOrNull()
                val offset = headerTokens[i * 2 + 1].toIntOrNull()
                if (id != null && offset != null) id to (first + offset) else null
            }
            for (i in pairs.indices) {
                val (id, startPos) = pairs[i]
                val endPos = if (i + 1 < pairs.size) pairs[i + 1].second else raw.length
                if (startPos in 0..endPos && endPos <= raw.length && !objects.containsKey(id)) {
                    objects[id] = PdfObj(id, raw.substring(startPos, endPos).trim(), null, null)
                }
            }
        }
    }

    private fun resolvePageObjectRefs(objects: Map<Int, PdfObj>): List<Int> {
        val rootPages = objects.values.firstOrNull {
            it.dict.contains("/Type") && Regex("""/Type\s*/Pages\b""").containsMatchIn(it.dict) &&
                !objects.values.any { parent ->
                    parent.dict.contains("/Kids") && parent.dict.contains("${it.id} 0 R")
                }
        }
        val ordered = mutableListOf<Int>()
        if (rootPages != null) {
            collectPagesRecursive(rootPages.id, objects, ordered, HashSet())
        }
        if (ordered.isEmpty()) {
            objects.values.filter { Regex("""/Type\s*/Page\b""").containsMatchIn(it.dict) }
                .forEach { ordered.add(it.id) }
        }
        return ordered
    }

    private fun collectPagesRecursive(
        nodeId: Int,
        objects: Map<Int, PdfObj>,
        out: MutableList<Int>,
        visited: MutableSet<Int>
    ) {
        if (!visited.add(nodeId)) return
        val obj = objects[nodeId] ?: return
        if (Regex("""/Type\s*/Page\b""").containsMatchIn(obj.dict) &&
            !Regex("""/Type\s*/Pages\b""").containsMatchIn(obj.dict)
        ) {
            out.add(nodeId)
            return
        }
        val kidsMatch = Regex("""/Kids\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).find(obj.dict)
        if (kidsMatch != null) {
            val refs = Regex("""(\d+)\s+\d+\s+R""").findAll(kidsMatch.groupValues[1])
                .mapNotNull { it.groupValues[1].toIntOrNull() }
            refs.forEach { childId -> collectPagesRecursive(childId, objects, out, visited) }
        }
    }

    private fun resolvePageContentRefs(pageDict: String): List<Int> {
        val arrMatch = Regex("""/Contents\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).find(pageDict)
        if (arrMatch != null) {
            return Regex("""(\d+)\s+\d+\s+R""").findAll(arrMatch.groupValues[1])
                .mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        }
        val singleMatch = Regex("""/Contents\s+(\d+)\s+\d+\s+R""").find(pageDict)
        if (singleMatch != null) {
            return listOfNotNull(singleMatch.groupValues[1].toIntOrNull())
        }
        return emptyList()
    }

    private fun resolvePageFontCMaps(pageObj: PdfObj, objects: Map<Int, PdfObj>): Map<String, CMapTable> {
        val result = LinkedHashMap<String, CMapTable>()
        val resourcesText = resolveResourcesText(pageObj.dict, objects)
        val fontPairs = Regex("""/([A-Za-z0-9_+.-]+)\s+(\d+)\s+\d+\s+R""").findAll(resourcesText)
        for (m in fontPairs) {
            val fontName = m.groupValues[1]
            val fontObjId = m.groupValues[2].toIntOrNull() ?: continue
            val fontObj = objects[fontObjId] ?: continue
            val toUniMatch = Regex("""/ToUnicode\s+(\d+)\s+\d+\s+R""").find(fontObj.dict)
            if (toUniMatch != null) {
                val cmapId = toUniMatch.groupValues[1].toIntOrNull()
                val cmapBytes = cmapId?.let { objects[it]?.decodedStream }
                if (cmapBytes != null) {
                    result[fontName] = parseToUnicodeCMap(String(cmapBytes, StandardCharsets.ISO_8859_1))
                }
            }
        }
        return result
    }

    private fun resolveResourcesText(dict: String, objects: Map<Int, PdfObj>): String {
        val refMatch = Regex("""/Resources\s+(\d+)\s+\d+\s+R""").find(dict)
        if (refMatch != null) {
            val resObj = refMatch.groupValues[1].toIntOrNull()?.let { objects[it] }
            if (resObj != null) return resObj.dict + "\n" + resolveNestedFontDict(resObj.dict, objects)
        }
        return dict + "\n" + resolveNestedFontDict(dict, objects)
    }

    private fun resolveNestedFontDict(dict: String, objects: Map<Int, PdfObj>): String {
        val fMatch = Regex("""/Font\s+(\d+)\s+\d+\s+R""").find(dict)
        return fMatch?.groupValues?.get(1)?.toIntOrNull()?.let { objects[it]?.dict } ?: ""
    }

    private fun collectAllCMaps(objects: Map<Int, PdfObj>): Map<String, CMapTable> {
        val mergedSingle = LinkedHashMap<Int, String>()
        val mergedRanges = mutableListOf<CMapRange>()
        objects.values.forEach { obj ->
            val raw = obj.decodedStream?.let { String(it, StandardCharsets.ISO_8859_1) } ?: return@forEach
            if (raw.contains("beginbfchar") || raw.contains("beginbfrange")) {
                val t = parseToUnicodeCMap(raw)
                mergedSingle.putAll(t.single)
                mergedRanges.addAll(t.ranges)
            }
        }
        return if (mergedSingle.isEmpty() && mergedRanges.isEmpty()) emptyMap()
        else mapOf("DEFAULT" to CMapTable(mergedSingle, mergedRanges))
    }

    private fun parseToUnicodeCMap(cmapText: String): CMapTable {
        val single = LinkedHashMap<Int, String>()
        val ranges = mutableListOf<CMapRange>()
        var minHexLen = 4

        val bfCharRegex = Regex("""beginbfchar(.*?)endbfchar""", RegexOption.DOT_MATCHES_ALL)
        for (block in bfCharRegex.findAll(cmapText)) {
            val pairRegex = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
            for (p in pairRegex.findAll(block.groupValues[1])) {
                val srcHex = p.groupValues[1]
                minHexLen = min(minHexLen, srcHex.length)
                val code = srcHex.toIntOrNull(16) ?: continue
                val unicode = decodeUtf16BeHex(p.groupValues[2])
                if (unicode.isNotEmpty()) single[code] = unicode
            }
        }

        val bfRangeRegex = Regex("""beginbfrange(.*?)endbfrange""", RegexOption.DOT_MATCHES_ALL)
        for (block in bfRangeRegex.findAll(cmapText)) {
            val content = block.groupValues[1]
            val simpleRange = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
            for (r in simpleRange.findAll(content)) {
                minHexLen = min(minHexLen, r.groupValues[1].length)
                val start = r.groupValues[1].toIntOrNull(16) ?: continue
                val end = r.groupValues[2].toIntOrNull(16) ?: continue
                val destCp = decodeUtf16BeHex(r.groupValues[3]).codePointAtOrZero()
                if (end >= start && destCp > 0) {
                    ranges.add(CMapRange(start, end, destCp))
                }
            }
            val arrayRange = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
            for (r in arrayRange.findAll(content)) {
                val start = r.groupValues[1].toIntOrNull(16) ?: continue
                val end = r.groupValues[2].toIntOrNull(16) ?: continue
                val list = Regex("""<([0-9A-Fa-f]+)>""").findAll(r.groupValues[3])
                    .map { decodeUtf16BeHex(it.groupValues[1]) }.toList()
                if (end >= start && list.isNotEmpty()) {
                    ranges.add(CMapRange(start, end, 0, list))
                }
            }
        }

        return CMapTable(
            single = single,
            ranges = ranges,
            byteLenHint = if (minHexLen <= 2) 1 else 2
        )
    }

    private fun String.codePointAtOrZero(): Int = if (isEmpty()) 0 else Character.codePointAt(this, 0)

    private fun decodeUtf16BeHex(hex: String): String {
        val clean = hex.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        val padded = when {
            clean.isEmpty() -> return ""
            clean.length % 2 == 1 -> "0$clean"
            else -> clean
        }
        val bytes = ByteArray(padded.length / 2) { i ->
            padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2) {
            String(bytes, StandardCharsets.UTF_16BE)
        } else {
            String(bytes, StandardCharsets.ISO_8859_1)
        }
    }

    private fun looksLikeContentStream(bytes: ByteArray): Boolean {
        val sample = String(bytes, 0, min(bytes.size, 4096), StandardCharsets.ISO_8859_1)
        return sample.contains("BT") && (sample.contains("Tj") || sample.contains("TJ"))
    }

    private fun parseContentStreamText(stream: String, cmaps: Map<String, CMapTable>): String {
        val sb = StringBuilder()
        var currentFont = cmaps.keys.firstOrNull() ?: "DEFAULT"
        val defaultCmap = cmaps.values.firstOrNull() ?: CMapTable()

        var i = 0
        val len = stream.length
        val tokens = mutableListOf<Pair<String, String>>() // ("STR"|"HEX"|"ARR"|"OP", value)

        while (i < len) {
            val ch = stream[i]
            when {
                ch.isWhitespace() -> i++
                ch == '%' -> {
                    while (i < len && stream[i] != '\n' && stream[i] != '\r') i++
                }
                ch == '(' -> {
                    val (lit, nextIdx) = readPdfLiteralString(stream, i)
                    tokens.add("STR" to lit)
                    i = nextIdx
                }
                ch == '<' -> {
                    if (i + 1 < len && stream[i + 1] == '<') {
                        i += 2
                    } else {
                        val end = stream.indexOf('>', i + 1)
                        if (end < 0) break
                        tokens.add("HEX" to stream.substring(i + 1, end))
                        i = end + 1
                    }
                }
                ch == '>' -> {
                    i += if (i + 1 < len && stream[i + 1] == '>') 2 else 1
                }
                ch == '[' -> {
                    val (arrVal, nextIdx) = readPdfArray(stream, i, cmaps[currentFont] ?: defaultCmap)
                    tokens.add("ARR" to arrVal)
                    i = nextIdx
                }
                ch == '/' -> {
                    var j = i + 1
                    while (j < len && !stream[j].isWhitespace() && stream[j] !in "[]<>()/") j++
                    tokens.add("NAME" to stream.substring(i + 1, j))
                    i = j
                }
                else -> {
                    var j = i
                    while (j < len && !stream[j].isWhitespace() && stream[j] !in "[]<>()/") j++
                    val op = stream.substring(i, j)
                    when (op) {
                        "Tf" -> {
                            val nameTok = tokens.lastOrNull { it.first == "NAME" }
                            if (nameTok != null) currentFont = nameTok.second
                            tokens.clear()
                        }
                        "Tj", "'", "\"" -> {
                            val activeCmap = cmaps[currentFont] ?: defaultCmap
                            val last = tokens.lastOrNull()
                            if (op == "'" || op == "\"") sb.append('\n')
                            if (last != null) {
                                when (last.first) {
                                    "STR" -> sb.append(decodeLiteralBytes(last.second))
                                    "HEX" -> sb.append(activeCmap.decodeHex(last.second))
                                }
                            }
                            tokens.clear()
                        }
                        "TJ" -> {
                            val activeCmap = cmaps[currentFont] ?: defaultCmap
                            // Re-decode if array was parsed under previous font or append decoded array
                            val lastArr = tokens.lastOrNull { it.first == "ARR" }
                            if (lastArr != null) {
                                sb.append(decodeRawArrayString(lastArr.second, activeCmap))
                            }
                            tokens.clear()
                        }
                        "T*" -> {
                            sb.append('\n')
                            tokens.clear()
                        }
                        "Td", "TD" -> {
                            if (tokens.size >= 2) {
                                val ty = tokens.last().second.toFloatOrNull() ?: 0f
                                val tx = tokens[tokens.size - 2].second.toFloatOrNull() ?: 0f
                                if (abs(ty) > 2f) sb.append('\n')
                                if (abs(ty) > 24f) sb.append('\n')
                                if (abs(ty) <= 2f && tx > 12f && sb.isNotEmpty() && !sb.last().isWhitespace()) {
                                    sb.append(' ')
                                }
                            }
                            tokens.clear()
                        }
                        "Tm" -> {
                            if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                            tokens.clear()
                        }
                        "ET" -> {
                            if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                            tokens.clear()
                        }
                        "BT" -> tokens.clear()
                        else -> tokens.add("OP" to op)
                    }
                    i = j
                }
            }
        }
        return sb.toString()
    }

    private fun readPdfLiteralString(stream: String, startIdx: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIdx + 1
        var depth = 1
        while (i < stream.length && depth > 0) {
            val c = stream[i]
            when {
                c == '\\' && i + 1 < stream.length -> {
                    val nxt = stream[i + 1]
                    when (nxt) {
                        'n' -> { sb.append('\n'); i += 2 }
                        'r' -> { sb.append('\r'); i += 2 }
                        't' -> { sb.append('\t'); i += 2 }
                        'b' -> { sb.append('\b'); i += 2 }
                        '(' , ')', '\\' -> { sb.append(nxt); i += 2 }
                        in '0'..'7' -> {
                            var oct = ""
                            var k = i + 1
                            while (k < stream.length && oct.length < 3 && stream[k] in '0'..'7') {
                                oct += stream[k]
                                k++
                            }
                            sb.append(oct.toInt(8).toChar())
                            i = k
                        }
                        else -> { sb.append(nxt); i += 2 }
                    }
                }
                c == '(' -> {
                    depth++
                    sb.append(c)
                    i++
                }
                c == ')' -> {
                    depth--
                    if (depth > 0) sb.append(c)
                    i++
                }
                else -> {
                    sb.append(c)
                    i++
                }
            }
        }
        return sb.toString() to i
    }

    private fun readPdfArray(stream: String, startIdx: Int, @Suppress("UNUSED_PARAMETER") cmap: CMapTable): Pair<String, Int> {
        var i = startIdx + 1
        var depth = 1
        val raw = StringBuilder()
        while (i < stream.length && depth > 0) {
            val c = stream[i]
            if (c == '(') {
                val (lit, next) = readPdfLiteralString(stream, i)
                raw.append('(').append(lit).append(')')
                i = next
                continue
            }
            if (c == '[') depth++
            if (c == ']') {
                depth--
                if (depth == 0) { i++; break }
            }
            raw.append(c)
            i++
        }
        return raw.toString() to i
    }

    private fun decodeRawArrayString(rawArr: String, cmap: CMapTable): String {
        val out = StringBuilder()
        var i = 0
        while (i < rawArr.length) {
            val c = rawArr[i]
            when {
                c == '(' -> {
                    val (lit, next) = readPdfLiteralString(rawArr, i)
                    out.append(decodeLiteralBytes(lit))
                    i = next
                }
                c == '<' -> {
                    val end = rawArr.indexOf('>', i + 1)
                    if (end < 0) break
                    out.append(cmap.decodeHex(rawArr.substring(i + 1, end)))
                    i = end + 1
                }
                c == '-' || c.isDigit() -> {
                    var j = i + 1
                    while (j < rawArr.length && (rawArr[j].isDigit() || rawArr[j] == '.')) j++
                    val num = rawArr.substring(i, j).toFloatOrNull() ?: 0f
                    if (num <= -160f && out.isNotEmpty() && !out.last().isWhitespace()) {
                        out.append(' ')
                    }
                    i = j
                }
                else -> i++
            }
        }
        return out.toString()
    }

    private fun decodeLiteralBytes(raw: String): String {
        if (raw.length >= 2 && raw[0] == '\u00FE' && raw[1] == '\u00FF') {
            val bytes = raw.substring(2).toByteArray(StandardCharsets.ISO_8859_1)
            return String(bytes, StandardCharsets.UTF_16BE)
        }
        val bytes = raw.toByteArray(StandardCharsets.ISO_8859_1)
        val utf8 = String(bytes, StandardCharsets.UTF_8)
        return if (!utf8.contains('\uFFFD')) utf8 else raw
    }

    fun cleanExtractedAmharicText(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]"), "")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .lines()
            .joinToString("\n") { it.trim() }
            .trim()
    }
}
