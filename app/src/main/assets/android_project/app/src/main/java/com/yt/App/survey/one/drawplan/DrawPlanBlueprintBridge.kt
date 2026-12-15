package com.yt.App.survey.one.drawplan

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.yt.App.data.DrawPlanProjectEntity
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.yt.survey.gimt.pdf.PdfExport
import com.yt.App.yt.survey.gimt.pdf.PdfPrint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Shared architectural CAD bridge connecting DrawPlan CAD projects with Property Valuation
 * floor layers, A4 Blueprint PDF exports, and PdfDocumentStudio reports.
 */
object DrawPlanBlueprintBridge {

    fun renderProjectBlueprintBitmap(
        proj: DrawPlanProjectEntity,
        doc: DrawPlanDocument,
        widthPx: Int = 1400,
        heightPx: Int = 980
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        // Compute tight bounding box across boundary, rooms, and walls so plan fills sheet nicely
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        doc.plot.boundary.forEach { p ->
            minX = min(minX, p.x); minY = min(minY, p.y)
            maxX = max(maxX, p.x); maxY = max(maxY, p.y)
        }
        doc.rooms.forEach { r ->
            minX = min(minX, r.x); minY = min(minY, r.y)
            maxX = max(maxX, r.x + r.width); maxY = max(maxY, r.y + r.height)
        }
        doc.walls.forEach { w ->
            minX = min(minX, min(w.x1, w.x2)); minY = min(minY, min(w.y1, w.y2))
            maxX = max(maxX, max(w.x1, w.x2)); maxY = max(maxY, max(w.y1, w.y2))
        }
        if (!minX.isFinite() || maxX - minX < 1f) {
            minX = 0f; minY = 0f; maxX = 18f; maxY = 12f
        }

        val spanW = (maxX - minX).coerceAtLeast(4f)
        val spanH = (maxY - minY).coerceAtLeast(4f)
        val padL = 70f
        val padT = 110f
        val drawW = widthPx - 140f
        val drawH = heightPx - 190f
        val zoom = min(drawW / spanW, drawH / spanH).coerceIn(20f, 120f)
        val ox = padL + (drawW - spanW * zoom) * 0.5f - minX * zoom
        val oy = padT + (drawH - spanH * zoom) * 0.5f - minY * zoom

        // Grid
        val gridPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1.2f
        }
        var gx = 60f
        while (gx < widthPx - 50f) {
            c.drawLine(gx, 92f, gx, heightPx - 58f, gridPaint)
            gx += zoom
        }
        var gy = 92f
        while (gy < heightPx - 58f) {
            c.drawLine(50f, gy, widthPx - 50f, gy, gridPaint)
            gy += zoom
        }

        // Outer architectural border & title header
        c.drawRect(
            24f, 24f, widthPx - 24f, heightPx - 24f,
            Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.STROKE; strokeWidth = 2.5f }
        )
        c.drawRect(
            24f, 24f, widthPx - 24f, 82f,
            Paint().apply { color = Color.rgb(248, 250, 252) }
        )
        c.drawLine(
            24f, 82f, widthPx - 24f, 82f,
            Paint().apply { color = Color.rgb(15, 23, 42); strokeWidth = 2f }
        )

        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 18f
            isAntiAlias = true
        }
        val unit = proj.unit.ifBlank { "m" }
        val plotArea = DrawPlanGeometry.polygonAreaSqM(doc.plot.boundary)
        val bldArea = DrawPlanGeometry.totalBuildingAreaSqM(doc)
        c.drawText("BLUEPRINT · ${proj.name} (${proj.category})", 44f, 52f, titlePaint)
        c.drawText(
            "Plot: ${DrawPlanGeometry.formatArea(plotArea, unit)} · Building: ${DrawPlanGeometry.formatArea(bldArea, unit)} · Road: ${doc.plot.roadSide} · ${doc.plot.surveyStatus}",
            44f, 74f, subPaint
        )

        // Plot Boundary
        if (doc.plot.boundary.size >= 3) {
            val plotPaint = Paint().apply {
                color = Color.rgb(5, 150, 105)
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                isAntiAlias = true
            }
            for (i in doc.plot.boundary.indices) {
                val p1 = doc.plot.boundary[i]
                val p2 = doc.plot.boundary[(i + 1) % doc.plot.boundary.size]
                c.drawLine(ox + p1.x * zoom, oy + p1.y * zoom, ox + p2.x * zoom, oy + p2.y * zoom, plotPaint)
            }
        }

        // Rooms
        val roomFill = Paint().apply { color = Color.argb(28, 37, 99, 235); style = Paint.Style.FILL }
        val roomStroke = Paint().apply { color = Color.rgb(37, 99, 235); style = Paint.Style.STROKE; strokeWidth = 2f; isAntiAlias = true }
        val textPaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 19f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val dimPaint = Paint().apply { color = Color.rgb(51, 65, 85); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        doc.rooms.forEach { r ->
            val rx1 = ox + r.x * zoom
            val ry1 = oy + r.y * zoom
            val rx2 = ox + (r.x + r.width) * zoom
            val ry2 = oy + (r.y + r.height) * zoom
            c.drawRect(rx1, ry1, rx2, ry2, roomFill)
            c.drawRect(rx1, ry1, rx2, ry2, roomStroke)
            val area = r.width * r.height
            c.drawText(r.name, rx1 + 10f, (ry1 + ry2) * 0.5f - 6f, textPaint)
            c.drawText(DrawPlanGeometry.formatArea(area, unit), rx1 + 10f, (ry1 + ry2) * 0.5f + 16f, dimPaint)
        }

        // Walls
        val wallPaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 8f
            strokeCap = Paint.Cap.SQUARE
            isAntiAlias = true
        }
        doc.walls.forEach { w ->
            val x1 = ox + w.x1 * zoom
            val y1 = oy + w.y1 * zoom
            val x2 = ox + w.x2 * zoom
            val y2 = oy + w.y2 * zoom
            c.drawLine(x1, y1, x2, y2, wallPaint)
            val len = hypot(w.x2 - w.x1, w.y2 - w.y1)
            if (len >= 0.4f) {
                c.drawText(DrawPlanGeometry.formatLength(len, unit), (x1 + x2) * 0.5f - 18f, (y1 + y2) * 0.5f - 10f, dimPaint)
            }
        }

        // Openings
        val doorPaint = Paint().apply { color = Color.rgb(217, 119, 6); strokeWidth = 4f; style = Paint.Style.STROKE; isAntiAlias = true }
        val winPaint = Paint().apply { color = Color.rgb(14, 165, 233); strokeWidth = 5f; style = Paint.Style.STROKE; isAntiAlias = true }
        doc.openings.forEach { op ->
            val cxp = ox + op.x * zoom
            val cyp = oy + op.y * zoom
            val half = (op.widthM * zoom * 0.5f).coerceAtLeast(10f)
            if (op.kind == "door") {
                c.drawCircle(cxp, cyp, half, doorPaint)
            } else {
                c.drawRect(cxp - half, cyp - 5f, cxp + half, cyp + 5f, winPaint)
            }
        }

        // Footer scale stamp
        c.drawText(
            "Rooms: ${doc.rooms.size} · Walls: ${doc.walls.size} · Openings: ${doc.openings.size} · Furniture: ${doc.furniture.size}",
            44f, heightPx - 36f, subPaint
        )
        return bmp
    }

    /**
     * Generates a structured multi-detail A4 Engineering / Architectural PDF sheet from a DrawPlan project.
     */
    suspend fun generateBlueprintPdfFile(
        context: Context,
        proj: DrawPlanProjectEntity,
        doc: DrawPlanDocument
    ): File = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val hiScale = 2f
        val bmp = Bitmap.createBitmap((pageW * hiScale).toInt(), (pageH * hiScale).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(hiScale, hiScale)
        c.drawColor(Color.WHITE)

        val borderPaint = Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.STROKE; strokeWidth = 1.4f }
        c.drawRect(18f, 18f, pageW - 18f, pageH - 18f, borderPaint)

        val titlePaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 14f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val h2Paint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyPaint = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 8.5f; isAntiAlias = true }
        val mutedPaint = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 8f; isAntiAlias = true }

        var y = 42f
        c.drawText("ARCHITECTURAL FLOOR PLAN & SURVEY SHEET (DRAWPLAN)", 32f, y, titlePaint)
        y += 16f
        val unit = proj.unit.ifBlank { "m" }
        val plotArea = DrawPlanGeometry.polygonAreaSqM(doc.plot.boundary)
        val plotPerim = DrawPlanGeometry.polygonPerimeterM(doc.plot.boundary)
        val bldArea = DrawPlanGeometry.totalBuildingAreaSqM(doc)
        val coverage = if (plotArea > 0f) (bldArea / plotArea) * 100f else 0f
        c.drawText("Project: ${proj.name}  |  Type: ${proj.category}  |  Location: ${proj.locationText.ifBlank { "—" }}", 32f, y, mutedPaint)
        y += 14f
        c.drawText(
            "Plot Area: ${DrawPlanGeometry.formatArea(plotArea, unit)}  |  Perimeter: ${DrawPlanGeometry.formatLength(plotPerim, unit)}  |  Building Footprint: ${DrawPlanGeometry.formatArea(bldArea, unit)} (${String.format(Locale.US, "%.1f", coverage)}%)",
            32f, y, bodyPaint
        )
        y += 14f

        val bp = renderProjectBlueprintBitmap(proj, doc, 1400, 980)
        val targetW = pageW - 64f
        val targetH = targetW * (bp.height.toFloat() / bp.width.toFloat())
        c.drawBitmap(bp, null, RectF(32f, y, 32f + targetW, y + targetH), null)
        c.drawRect(32f, y, 32f + targetW, y + targetH, Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 1f })
        bp.recycle()
        y += targetH + 18f

        c.drawText("ROOM SCHEDULE (${doc.rooms.size} Rooms)  ·  Road Side: ${doc.plot.roadSide}  ·  Survey: ${doc.plot.surveyStatus}", 32f, y, h2Paint)
        y += 14f
        doc.rooms.take(18).forEachIndexed { idx, r ->
            if (y < pageH - 42f) {
                val area = r.width * r.height
                c.drawText(
                    "${idx + 1}. ${r.name}  —  ${String.format(Locale.US, "%.2f", r.width)}$unit × ${String.format(Locale.US, "%.2f", r.height)}$unit  (${DrawPlanGeometry.formatArea(area, unit)})",
                    38f, y, bodyPaint
                )
                y += 12f
            }
        }

        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = pdf.startPage(pageInfo)
        page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), null)
        pdf.finishPage(page)
        bmp.recycle()

        val dir = SafeMediaImportManager.mediaRootDir(context, "drawplan_pdfs")
        val out = File(dir, "DrawPlan_${proj.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Plan" }}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(out).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        out
    }

    fun sharePngFile(context: Context, pngFile: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        PdfPrint.printExistingFile(context, pdfFile, jobName)
    }

    fun sharePdfFile(context: Context, pdfFile: File, subject: String) {
        PdfExport.sharePdfFile(context, pdfFile, subject)
    }
}
