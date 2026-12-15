package com.yt.App.yt.survey.gimt.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.yt.survey.gimt.calculation.ComputedEstimationResult
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.calculation.EstimationMode
import com.yt.App.yt.survey.gimt.data.EstimationRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders strictly the Upper Estimation Form onto an A4 Portrait (595 x 842 pt) PDF page.
 * The bottom Blue/Green Calculation Panel controls are strictly EXCLUDED from PDF output.
 */
object A4FormRenderer {
    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842

    fun drawFormOnPageCanvas(
        context: Context,
        canvas: Canvas,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ) {
        val regFace = AmharicFontManager.regularTypeface(context)
        val boldFace = AmharicFontManager.boldTypeface(context)

        canvas.drawColor(Color.WHITE)

        val borderDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val borderMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val fillHeader = Paint().apply { color = Color.rgb(15, 23, 42) }
        val fillMeta = Paint().apply { color = Color.rgb(248, 250, 252) }
        val fillTableHead = Paint().apply { color = Color.rgb(30, 41, 59) }
        val fillAltRow = Paint().apply { color = Color.rgb(248, 250, 252) }
        val fillSubtotal = Paint().apply { color = Color.rgb(239, 246, 255) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 154, 46)
            textSize = 14.5f
            typeface = boldFace
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = boldFace
        }
        val whiteRightBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = boldFace
            textAlign = Paint.Align.RIGHT
        }
        val subLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 8.4f
            typeface = regFace
        }
        val darkBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = boldFace
        }
        val darkBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.8f
            typeface = regFace
        }
        val rightBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.2f
            typeface = boldFace
            textAlign = Paint.Align.RIGHT
        }

        // Outer Frame
        val marginX = 24f
        val contentW = A4_WIDTH_PT - marginX * 2f
        val rightEdge = A4_WIDTH_PT - marginX
        canvas.drawRect(marginX, 22f, rightEdge, A4_HEIGHT_PT - 22f, borderDark)

        // Banner
        canvas.drawRect(marginX, 22f, rightEdge, 68f, fillHeader)
        canvas.drawText("የቤት እና ንብረት ግምት ቅፅ (Yt/survey/ግምት)", marginX + 12f, 43f, titlePaint)
        val ethDate = EthiopianCalendarUtil.formatShortAmharicFromIso(record.estimateDate)
        val modeTag = if (record.mode == EstimationMode.MANUAL) "MANUAL" else "AUTO"
        canvas.drawText(
            "ሰነድ ቁጥር፦ ${record.documentNumber.ifBlank { "—" }}   |   ቀን፦ ${record.estimateDate} ($ethDate)   |   $modeTag",
            marginX + 12f,
            59f,
            subLightPaint
        )

        // Metadata box
        var y = 76f
        val metaRect = RectF(marginX + 8f, y, rightEdge - 8f, y + 60f)
        canvas.drawRect(metaRect, fillMeta)
        canvas.drawRect(metaRect, borderMuted)

        canvas.drawText(
            "አቶ / ወ/ሮ፦ ${record.ownerName.ifBlank { "___________________________" }}",
            metaRect.left + 10f,
            y + 16f,
            darkBold
        )
        canvas.drawText(
            "አድራሻ፦ ${record.address.ifBlank { "____________" }}",
            metaRect.left + 10f,
            y + 34f,
            darkBody
        )
        canvas.drawText(
            "የቤት አይነት፦ ${record.houseType.ifBlank { "____________" }}",
            metaRect.left + 265f,
            y + 34f,
            darkBody
        )
        canvas.drawText(
            "የቦታው ስፋት፦ ${record.landAreaSqM.ifBlank { "____" }} m²",
            metaRect.left + 10f,
            y + 51f,
            darkBody
        )
        canvas.drawText(
            "የተሰራበት፦ ${record.builtAreaSqM.ifBlank { "____" }} m²",
            metaRect.left + 165f,
            y + 51f,
            darkBody
        )
        canvas.drawText(
            "ገማች፦ ${record.valuatorName.ifBlank { "__________" }}",
            metaRect.left + 325f,
            y + 51f,
            darkBody
        )
        y += 70f

        fun drawCategoryTable(
            heading: String,
            items: List<Triple<String, String, String>>,
            subtotalLabel: String,
            subtotalFormatted: String
        ) {
            val tblLeft = marginX + 8f
            val tblRight = rightEdge - 8f
            val codeSplit = tblLeft + 48f
            val priceSplit = tblRight - 140f

            // Table Header
            canvas.drawRect(tblLeft, y, tblRight, y + 20f, fillTableHead)
            canvas.drawText(heading, tblLeft + 8f, y + 13.5f, whiteBold)
            canvas.drawText("ዋጋ (ETB)", tblRight - 8f, y + 13.5f, whiteRightBold)
            y += 20f

            val rowH = 21f
            items.forEachIndexed { idx, (code, title, priceText) ->
                if (idx % 2 == 1) {
                    canvas.drawRect(tblLeft, y, tblRight, y + rowH, fillAltRow)
                }
                canvas.drawRect(tblLeft, y, tblRight, y + rowH, borderMuted)
                canvas.drawLine(codeSplit, y, codeSplit, y + rowH, borderMuted)
                canvas.drawLine(priceSplit, y, priceSplit, y + rowH, borderMuted)

                canvas.drawText(code, tblLeft + 7f, y + 14f, darkBold)
                canvas.drawText(title.take(44), codeSplit + 7f, y + 14f, darkBody)
                canvas.drawText("$priceText ብር", tblRight - 8f, y + 14f, rightBold)
                y += rowH
            }

            // Subtotal row
            canvas.drawRect(tblLeft, y, tblRight, y + 21f, fillSubtotal)
            canvas.drawRect(tblLeft, y, tblRight, y + 21f, borderDark)
            canvas.drawText(subtotalLabel, tblLeft + 8f, y + 14.5f, darkBold)
            canvas.drawText("$subtotalFormatted ብር", tblRight - 8f, y + 14.5f, rightBold)
            y += 29f
        }

        val rowsA = record.sectionA.mapIndexed { idx, item ->
            val raw = computed.displayAmountsA.getOrElse(idx) { item.displayAmount }
            val fmt = EstimationCalculator.formatEtb(EstimationCalculator.parseDecimal(raw))
            Triple(item.code, item.title, fmt)
        }
        val rowsB = record.sectionB.mapIndexed { idx, item ->
            val raw = computed.displayAmountsB.getOrElse(idx) { item.displayAmount }
            val fmt = EstimationCalculator.formatEtb(EstimationCalculator.parseDecimal(raw))
            Triple(item.code, item.title, fmt)
        }

        drawCategoryTable(
            heading = "ሀ/ ከመሠረት በታች የሥራ ዝርዝር (Work Category ሀ — 3 Items)",
            items = rowsA,
            subtotalLabel = "የሀ/ ድምር (A_TOTAL)",
            subtotalFormatted = computed.sectionATotalFormatted
        )

        drawCategoryTable(
            heading = "ለ/ ከመሠረት በላይ የሥራ ዝርዝር (Work Category ለ — 9 Items)",
            items = rowsB,
            subtotalLabel = "የለ/ ድምር (B_TOTAL)",
            subtotalFormatted = computed.sectionBTotalFormatted
        )

        // Combined Total Sum Bar
        val boxL = marginX + 8f
        val boxR = rightEdge - 8f
        canvas.drawRect(boxL, y, boxR, y + 25f, fillHeader)
        canvas.drawText("ጠቅላላ የሥራ ድምር (TOTAL_SUM = ሀ + ለ)", boxL + 10f, y + 16f, titlePaint.apply { textSize = 10.5f })
        canvas.drawText("${computed.totalSumFormatted} ETB", boxR - 10f, y + 16f, whiteRightBold.apply { textSize = 10.5f })
        y += 32f

        // Required Bottom Formula Line & Pure Amharic Words
        val resultBoxH = 66f
        canvas.drawRect(boxL, y, boxR, y + resultBoxH, fillMeta)
        canvas.drawRect(boxL, y, boxR, y + resultBoxH, borderDark)

        canvas.drawText(
            "Total Sum × Land Value  ${computed.percentageFormatted}%  =  ${computed.finalResultFormatted} ETB",
            boxL + 10f,
            y + 18f,
            darkBold.apply { textSize = 10.2f }
        )
        canvas.drawLine(boxL + 10f, y + 26f, boxR - 10f, y + 26f, borderMuted)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = boldFace
        }
        val wordsLayout = StaticLayout.Builder
            .obtain("በፊደል፦ ${computed.finalResultAmharicWords}", 0, "በፊደል፦ ${computed.finalResultAmharicWords}".length, tp, (boxR - boxL - 20f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(boxL + 10f, y + 32f)
        wordsLayout.draw(canvas)
        canvas.restore()

        // Signature Strip
        val sigY = A4_HEIGHT_PT - 48f
        canvas.drawLine(boxL + 8f, sigY, boxL + 210f, sigY, borderDark)
        canvas.drawLine(boxR - 210f, sigY, boxR - 8f, sigY, borderDark)
        canvas.drawText("የባለቤት ፊርማ (${record.ownerName.ifBlank { "________" }})", boxL + 8f, sigY + 13f, darkBody.apply { textSize = 8f })
        canvas.drawText("የገማች ፊርማ እና ማህተም (${record.valuatorName.ifBlank { "________" }})", boxR - 210f, sigY + 13f, darkBody.apply { textSize = 8f })
    }
}

object EstimationPdfGenerator {
    fun buildA4PdfDocument(
        context: Context,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ): PdfDocument {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(
            A4FormRenderer.A4_WIDTH_PT,
            A4FormRenderer.A4_HEIGHT_PT,
            1
        ).create()
        val page = pdf.startPage(pageInfo)
        A4FormRenderer.drawFormOnPageCanvas(context, page.canvas, record, computed)
        pdf.finishPage(page)
        return pdf
    }

    suspend fun generatePdfFile(
        context: Context,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ): File = withContext(Dispatchers.IO) {
        val dir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
        val cleanDate = record.estimateDate.takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) }
            ?: EthiopianCalendarUtil.todayIso()
        val file = File(dir, "YT_Estimation_${cleanDate}_${System.currentTimeMillis().toString().takeLast(4)}.pdf")
        val doc = buildA4PdfDocument(context, record, computed)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        file
    }

    fun suggestedExportFileName(record: EstimationRecord): String {
        val cleanDate = record.estimateDate.takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) }
            ?: EthiopianCalendarUtil.todayIso()
        return "YT_Estimation_$cleanDate.pdf"
    }
}
