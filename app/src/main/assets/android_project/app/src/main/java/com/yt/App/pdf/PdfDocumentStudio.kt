package com.yt.App.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.yt.App.data.DrawPlanProjectEntity
import com.yt.App.data.ServeyCanonicalData
import com.yt.App.data.SurveyEstimationEntity
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.survey.one.drawplan.DrawPlanBlueprintBridge
import com.yt.App.survey.one.drawplan.DrawPlanGeometry
import com.yt.App.survey.one.drawplan.DrawPlanJsonCodec
import com.yt.App.ui.screens.GlobalFullScreenImageDialog
import com.yt.App.ui.screens.GlobalInlineImageCard
import com.yt.App.ui.screens.ImageCropEditorDialog
import com.yt.App.ui.theme.YtTheme
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.data.EstimationRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

enum class PdfPageSize(val id: String, val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", "A4 (595×842)", 595, 842),
    A3("A3", "A3 (842×1191)", 842, 1191),
    A5("A5", "A5 (420×595)", 420, 595),
    LETTER("Letter", "Letter (612×792)", 612, 792);

    companion object {
        fun fromId(id: String): PdfPageSize = values().firstOrNull { it.id.equals(id, true) } ?: A4
    }
}

enum class PdfStudioTemplate(
    val id: String,
    val label: String,
    val amharicSubtitle: String,
    val isLockedMaster: Boolean = false
) {
    BLANK("blank", "Blank Sheet", "ባዶ የA4 ገጽ"),
    OFFICIAL_LETTER("letter", "Amharic Letter", "ኦፊሴላዊ ደብዳቤ (Letter)"),
    VALUATION_SUMMARY("valuation", "Valuation Report", "የቤት ዝርዝር ግምት ሪፖርት"),
    DRAWPLAN_SURVEY("drawplan", "DrawPlan CAD", "የፕላንና መሬት ልኬት ሪፖርት"),
    HOLDING_DOSSIER("holding", "Holding Cert", "የይዞታ ማረጋገጫ 12 ደረጃዎች"),
    REF_A_TRANSFER_VALUATION("ref_a", "Ref A: ዝውውር ግምት", "የንብረት ዝውውር ግምት ማስታወሻ", true),
    REF_B_PROPERTY_TRANSFER("ref_b", "Ref B: ማዛወሪያ ቅፅ A-G", "የማይንቀሳቀስ ንብረት ማዛወሪያ ቅፅ (A–G)", true),
    PROPERTY_TRANSFER_AI("transfer_ai", "Transfer A–I", "የንብረት ማዛወሪያ ቅፅ (ክፍል A–I)", true),
    VALUATION_DUAL_COPY("valuation_dual", "Valuation 2-Copy", "የግምት ደብዳቤ (2 ቅጂዎች Landscape)", true),
    AUTHORIZATION_STAMP("auth_stamp", "Auth & Sample Stamp", "የውክልና ደብዳቤ እና ናሙና ማህተም"),
    SURVEY_QUESTIONNAIRE("survey_form", "Survey Form", "የመረጃ መሰብሰቢያ መጠይቅ ቅፅ");

    companion object {
        fun fromId(id: String): PdfStudioTemplate = values().firstOrNull { it.id == id } ?: BLANK
    }
}

enum class PdfBlockKind(val id: String, val label: String) {
    HEADING("heading", "Heading"),
    PARAGRAPH("paragraph", "Paragraph"),
    KEY_VALUE("kv", "Key : Value"),
    FORM_FIELD("form_field", "Form Field"),
    DIVIDER("divider", "Divider"),
    IMAGE("image", "Photo / Plan"),
    SIGNATURE_STAMP("signature", "Signature & Stamp");

    companion object {
        fun fromId(id: String): PdfBlockKind = values().firstOrNull { it.id == id } ?: PARAGRAPH
    }
}

enum class PdfBlockAlign(val id: String, val label: String) {
    START("start", "Left"),
    CENTER("center", "Center"),
    END("end", "Right");

    companion object {
        fun fromId(id: String): PdfBlockAlign = values().firstOrNull { it.id == id } ?: START
    }
}

data class PdfContentBlock(
    val id: String = UUID.randomUUID().toString(),
    val kind: PdfBlockKind,
    val title: String = "",
    val body: String = "",
    val imagePath: String = "",
    val originalImagePath: String = "",
    val imageWidthPx: Int = 0,
    val imageHeightPx: Int = 0,
    val align: PdfBlockAlign = PdfBlockAlign.START
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("kind", kind.id)
        put("title", title)
        put("body", body)
        put("imagePath", imagePath)
        put("originalImagePath", originalImagePath)
        put("imageWidthPx", imageWidthPx)
        put("imageHeightPx", imageHeightPx)
        put("align", align.id)
    }

    companion object {
        fun fromJson(obj: JSONObject): PdfContentBlock = PdfContentBlock(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            kind = PdfBlockKind.fromId(obj.optString("kind")),
            title = obj.optString("title"),
            body = obj.optString("body"),
            imagePath = obj.optString("imagePath"),
            originalImagePath = obj.optString("originalImagePath"),
            imageWidthPx = obj.optInt("imageWidthPx", 0),
            imageHeightPx = obj.optInt("imageHeightPx", 0),
            align = PdfBlockAlign.fromId(obj.optString("align"))
        )
    }
}

data class PdfStudioDocument(
    val docId: String = "pdf_${System.currentTimeMillis()}",
    val title: String = "Untitled Document",
    val category: String = "ቅፅ",
    val tag: String = "EditablePDF",
    val notes: String = "",
    val template: PdfStudioTemplate = PdfStudioTemplate.BLANK,
    val headerTitle: String = "የሰነድ ማጠቃለያ / OFFICIAL DOCUMENT",
    val headerSubtitle: String = "ቀን: ${EthiopianCalendarUtil.todayIso()}",
    val footerText: String = "Prepared offline with YT PDF Studio",
    val showPageNumbers: Boolean = true,
    val customFontKey: String = "DEFAULT", // DEFAULT | SERIF | MONO | file:/...ttf
    val fontSizeSp: Float = 10.5f,
    val lineSpacingMult: Float = 1.35f,
    val pageSize: PdfPageSize = PdfPageSize.A4,
    val marginPt: Float = 36f,
    val watermarkText: String = "",
    val isDraft: Boolean = false,
    val folderName: String = "",
    val twoCopySideBySideLandscape: Boolean = false,
    val blocks: List<PdfContentBlock> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun formFieldsCountOrBlocks(): Int = blocks.count { it.kind == PdfBlockKind.FORM_FIELD }

    fun toJsonString(): String = JSONObject().apply {
        put("docId", docId)
        put("title", title)
        put("category", category)
        put("tag", tag)
        put("notes", notes)
        put("template", template.id)
        put("headerTitle", headerTitle)
        put("headerSubtitle", headerSubtitle)
        put("footerText", footerText)
        put("showPageNumbers", showPageNumbers)
        put("customFontKey", customFontKey)
        put("fontSizeSp", fontSizeSp.toDouble())
        put("lineSpacingMult", lineSpacingMult.toDouble())
        put("pageSize", pageSize.id)
        put("marginPt", marginPt.toDouble())
        put("watermarkText", watermarkText)
        put("isDraft", isDraft)
        put("folderName", folderName)
        put("twoCopySideBySideLandscape", twoCopySideBySideLandscape)
        put("blocks", JSONArray(blocks.map { it.toJson() }))
        put("updatedAt", updatedAt)
    }.toString()

    companion object {
        fun fromJsonString(json: String): PdfStudioDocument? = runCatching {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("blocks") ?: JSONArray()
            val list = mutableListOf<PdfContentBlock>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(PdfContentBlock.fromJson(it)) }
            }
            PdfStudioDocument(
                docId = obj.optString("docId").ifBlank { "pdf_${System.currentTimeMillis()}" },
                title = obj.optString("title").ifBlank { "Untitled Document" },
                category = obj.optString("category").ifBlank { "ቅፅ" },
                tag = obj.optString("tag").ifBlank { "EditablePDF" },
                notes = obj.optString("notes"),
                template = PdfStudioTemplate.fromId(obj.optString("template")),
                headerTitle = obj.optString("headerTitle"),
                headerSubtitle = obj.optString("headerSubtitle"),
                footerText = obj.optString("footerText"),
                showPageNumbers = obj.optBoolean("showPageNumbers", true),
                customFontKey = obj.optString("customFontKey").ifBlank { "DEFAULT" },
                fontSizeSp = obj.optDouble("fontSizeSp", 10.5).toFloat().coerceIn(8f, 22f),
                lineSpacingMult = obj.optDouble("lineSpacingMult", 1.35).toFloat().coerceIn(1.0f, 2.2f),
                pageSize = PdfPageSize.fromId(obj.optString("pageSize", "A4")),
                marginPt = obj.optDouble("marginPt", 36.0).toFloat().coerceIn(18f, 72f),
                watermarkText = obj.optString("watermarkText"),
                isDraft = obj.optBoolean("isDraft", false),
                folderName = obj.optString("folderName"),
                twoCopySideBySideLandscape = obj.optBoolean("twoCopySideBySideLandscape", false),
                blocks = list,
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }.getOrNull()

        fun createFromTemplate(template: PdfStudioTemplate): PdfStudioDocument {
            val today = EthiopianCalendarUtil.todayIso()
            val ethToday = EthiopianCalendarUtil.isoToEthiopian(today).formattedNumeric
            return when (template) {
                PdfStudioTemplate.BLANK -> PdfStudioDocument(
                    title = "New A4 Document ($ethToday)",
                    category = "ቅፅ",
                    headerTitle = "DOCUMENT TITLE",
                    headerSubtitle = "Date: $today (Eth: $ethToday)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል 1 / Section 1"),
                        PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "ጽሑፍዎን እዚህ ይጻፉ (Amharic or English)...")
                    )
                )
                PdfStudioTemplate.OFFICIAL_LETTER -> PdfStudioDocument(
                    title = "Official Letter ($ethToday)",
                    category = "ቅፅ",
                    template = template,
                    headerTitle = "ኦፊሴላዊ የጽሕፈት ደብዳቤ / OFFICIAL LETTER",
                    headerSubtitle = "ቁጥር: REF-${System.currentTimeMillis() % 10000}   |   ቀን: $ethToday ($today)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ለ / To", body = "የሚመለከተው ክፍል"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ከ / From", body = "አመልካች / ባለቤት"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ጉዳዩ / Subject", body = "የማረጋገጫ ጥያቄ"),
                        PdfContentBlock(kind = PdfBlockKind.DIVIDER),
                        PdfContentBlock(
                            kind = PdfBlockKind.PARAGRAPH,
                            body = "ከላይ በርዕሱ ለመግለጽ እንደተሞከረው የአገልግሎት እና የሰነድ ማረጋገጫ ጉዳይ እንዲፈጸምልኝ በትህትና እጠይቃለሁ።"
                        ),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "አመልካች / Applicant", body = "ተቀባይ / Approved By")
                    )
                )
                PdfStudioTemplate.VALUATION_SUMMARY -> PdfStudioDocument(
                    title = "Property Valuation Report ($ethToday)",
                    category = "Survey",
                    template = template,
                    headerTitle = "የቤት እና ንብረት ዝርዝር ግምት ማጠቃለያ",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. የንብረት እና ባለቤት መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ባለቤት / Owner", body = "—"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "አድራሻ / Location", body = "—"),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "2. የዋጋ ስሌት ማጠቃለያ"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ጠቅላላ ግምት / Total", body = "0.00 ብር"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ገማች ባለሙያ", body = "ባለቤት / Owner")
                    )
                )
                PdfStudioTemplate.DRAWPLAN_SURVEY -> PdfStudioDocument(
                    title = "DrawPlan Survey Report ($ethToday)",
                    category = "CAD",
                    template = template,
                    headerTitle = "የመሬት ልኬት እና የሕንፃ ፕላን ሪፖርት",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "Architectural Plan & Plot Measurements"),
                        PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "Tap 'Import DrawPlan' above to populate floor areas, plot size, and attach the rendered blueprint image."),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "Surveyor / Draftsperson", body = "Reviewer")
                    )
                )
                PdfStudioTemplate.HOLDING_DOSSIER -> PdfStudioDocument(
                    title = "Holding Verification Dossier ($ethToday)",
                    category = "Lease",
                    template = template,
                    headerTitle = "የይዞታ ማረጋገጫ አሰጣጥ (12 Steps Dossier)",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    blocks = ServeyCanonicalData.holdingSteps.mapIndexed { idx, step ->
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ደረጃ ${idx + 1}", body = "[ ] $step")
                    } + PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "Officer", body = "Authority")
                )
                PdfStudioTemplate.REF_A_TRANSFER_VALUATION -> PdfStudioDocument(
                    title = "የንብረት ዝውውር ግምት ማስታወሻ ($ethToday)",
                    category = "Survey",
                    tag = "Official-RefA",
                    template = template,
                    folderName = "Official Forms",
                    headerTitle = "የንብረት ዝውውር ግምት ማስታወሻ (Reference A)",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    footerText = "Ref A Working Copy · የንብረት ዝውውር ግምት ማስታወሻ",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. የማመልከቻና የንብረት መለያ መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የመዝገብ ቁጥር / Ref No.", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የንብረቱ አስተላላፊ (ሻጭ)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የንብረቱ ተቀባይ (ገዢ)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ክ/ከተማ / ወረዳ / ቀበሌ / ካርታ ቁ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "2. የግምት ስሌት ማጠቃለያ"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "የመሬት ግምት (ብር)", body = "0.00 ብር"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "የግንባታ ዋጋ ግምት (ብር)", body = "0.00 ብር"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ጠቅላላ የተገመተ ዋጋ (ብርና በፊደል)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "ይህ ግምት በወቅታዊ የከተማው የቤትና መሬት ግምት መመሪያ መሠረት መዘጋጀቱ ተረጋግጧል።"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ያዘጋጀው ገማች ባለሙያ", body = "ያጸደቀው ኃላፊና ማህተም")
                    )
                )
                PdfStudioTemplate.REF_B_PROPERTY_TRANSFER -> PdfStudioDocument(
                    title = "የማይንቀሳቀስ ንብረት ማዛወሪያ ቅፅ A-G ($ethToday)",
                    category = "ቅፅ",
                    tag = "Official-RefB",
                    template = template,
                    folderName = "Official Forms",
                    headerTitle = "የማይንቀሳቀስ ንብረት ማዛወሪያ ቅፅ (ክፍል A – G)",
                    headerSubtitle = "Reference B · ቀን: $ethToday ($today)",
                    footerText = "Ref B Working Copy · የማይንቀሳቀስ ንብረት ማዛወሪያ ቅፅ",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል A (Section A)፡ የአስተዳደርና የማመልከቻ መለያ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የመዝገብ ቁጥር እና የዝውውር አይነት (ሽያጭ/ስጦታ/ውርስ)", body = "ሽያጭ"),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል B (Section B)፡ የንብረት አስተላላፊ (ሻጭ) ሙሉ መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ሙሉ ስም፣ መታወቂያ እና ስልክ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል C (Section C)፡ የንብረት ተቀባይ (ገዢ) ሙሉ መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ሙሉ ስም፣ መታወቂያ እና ስልክ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል D (Section D)፡ የማይንቀሳቀስ ንብረቱ ዝርዝር"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የካርታ ቁጥር፣ ስፋት (m²) እና የይዞታ አይነት", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል E (Section E)፡ የግምት፣ የግብርና የክፍያ ማረጋገጫ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የውል ዋጋ፣ የቴምብር ቀረጥና ደረሰኝ ቁጥር", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል F (Section F)፡ የምስክሮችና የሕግ ማረጋገጫ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ምስክር 1 እና ምስክር 2 ሙሉ ስም", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል G (Section G)፡ ፊርማ፣ ማህተም እና የመጨረሻ ውሳኔ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የውሳኔ ሁኔታ (ጸድቋል / በሂደት ላይ)", body = "ጸድቋል"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "አስተላላፊ / ተቀባይ ፊርማ", body = "መርማሪና አጽዳቂ ኃላፊ")
                    )
                )
                PdfStudioTemplate.PROPERTY_TRANSFER_AI -> PdfStudioDocument(
                    title = "የንብረት ማዛወሪያ ቅፅ A–I ($ethToday)",
                    category = "ቅፅ",
                    tag = "Transfer-AI",
                    template = template,
                    folderName = "Official Forms",
                    headerTitle = "የማይንቀሳቀስ ንብረት ማዛወሪያ ቅፅ (ክፍል A – I)",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    footerText = "YT Official Transfer Form (Sections A–I)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል A – B፡ የመዝገብ እና የአስተላላፊ መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የመዝገብ ቁጥር / ዝውውር አይነት", body = "ሽያጭ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "አስተላላፊ (ሻጭ) ሙሉ ስም እና ስልክ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል C – E፡ የተቀባይ እና የንብረት መግለጫ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ተቀባይ (ገዢ) ሙሉ ስም እና መታወቂያ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ክ/ከተማ / ወረዳ / ካርታ ቁጥር / ስፋት (m²)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል F – H፡ የግምት ዋጋ፣ ቀረጥና ምስክሮች"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ጠቅላላ የንብረት ዋጋ (ብር እና በፊደል)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ምስክሮች እና የደረሰኝ ቁጥር", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "ክፍል I፡ ማጽደቂያ ፊርማና ማህተም"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ሻጭ / ገዢ ፊርማ", body = "አጽዳቂ ባለሥልጣንና ማህተም")
                    )
                )
                PdfStudioTemplate.VALUATION_DUAL_COPY -> PdfStudioDocument(
                    title = "የግምት ደብዳቤ 2-Copy Landscape ($ethToday)",
                    category = "Survey",
                    tag = "Valuation-Dual",
                    template = template,
                    folderName = "Valuation",
                    twoCopySideBySideLandscape = true,
                    headerTitle = "የቤት እና ንብረት ግምት ማረጋገጫ ደብዳቤ",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    footerText = "Dual Side-by-Side Print Copy (Original & File Copy)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. የባለንብረትና የቦታ መለያ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "አቶ / ወ/ሮ (ባለንብረት)", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "አድራሻ / ካርታ ቁጥር / ስፋት m²", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "2. የግምት ውጤት (በቁጥርና በፊደል)"),
                        PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ጠቅላላ የቤት ግምት (ብር)", body = "0.00 ETB"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "በፊደል / Amount in Words", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ገማች ባለሙያ", body = "ኃላፊ እና ማህተም")
                    )
                )
                PdfStudioTemplate.AUTHORIZATION_STAMP -> PdfStudioDocument(
                    title = "የውክልና ደብዳቤ & Sample Stamp ($ethToday)",
                    category = "ቅፅ",
                    tag = "Authorization",
                    template = template,
                    watermarkText = "SAMPLE DESIGN",
                    headerTitle = "የውክልና እና የይሁንታ ደብዳቤ / AUTHORIZATION LETTER",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    footerText = "SAMPLE DESIGN — Preview & Official Layout Reference Only",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "የውክልና ዝርዝር መግለጫ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ወካይ ሙሉ ስም", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "ተወካይ ሙሉ ስም", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "እኔ ከላይ ስሜ የተገለጸው ወካይ ተወካዬ በንብረት እና ሰነድ ጉዳዮች ላይ እንዲፈጽም ሙሉ ውክልና ሰጥቻለሁ።"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ወካይ ፊርማ", body = "SAMPLE DESIGN ማህተም")
                    )
                )
                PdfStudioTemplate.SURVEY_QUESTIONNAIRE -> PdfStudioDocument(
                    title = "የመረጃ መሰብሰቢያ መጠይቅ ቅፅ ($ethToday)",
                    category = "Survey",
                    tag = "SurveyForm",
                    template = template,
                    headerTitle = "የመስክ መረጃ መሰብሰቢያ መጠይቅ / FIELD SURVEY FORM",
                    headerSubtitle = "ቀን: $ethToday ($today)",
                    blocks = listOf(
                        PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. የመስክ ዳሰሳ መረጃ"),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የክልል / ከተማ / ወረዳ ስም", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የመረጃ ሰጪ ስም እና ስልክ", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "የይዞታ ሁኔታ / የመሬት ስፋት", body = ""),
                        PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "ማጠቃለያ አስተያየት (Field Remarks):"),
                        PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "መረጃ ሰብሳቢ", body = "ተቆጣጣሪ")
                    )
                )
            }
        }
    }
}

data class FontChoice(val key: String, val label: String)

object PdfFontLibrary {
    fun fontsDir(context: Context): File = File(context.filesDir, "yt_fonts").apply { mkdirs() }

    fun listAvailableFonts(context: Context): List<FontChoice> {
        val builtIn = listOf(
            FontChoice("DEFAULT", "Default (System Ethiopic)"),
            FontChoice("SERIF", "Serif Formal"),
            FontChoice("MONO", "Monospace Technical")
        )
        val imported = fontsDir(context).listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
            ?.sortedBy { it.name.lowercase(Locale.US) }
            ?.map { f -> FontChoice("file:${f.absolutePath}", "Font: ${f.nameWithoutExtension}") }
            .orEmpty()
        return builtIn + imported
    }

    fun importFontFile(context: Context, uri: Uri): Result<File> = runCatching {
        var displayName = "CustomFont_${System.currentTimeMillis()}.ttf"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val raw = c.getString(idx)
                    if (!raw.isNullOrBlank()) displayName = raw
                }
            }
        }
        val cleanName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = if (cleanName.endsWith(".otf", true)) "" else if (cleanName.endsWith(".ttf", true)) "" else ".ttf"
        val dest = File(fontsDir(context), "$cleanName$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { out -> input.copyTo(out) }
        } ?: error("Cannot read font file")
        Typeface.createFromFile(dest)
        dest
    }

    fun resolveTypeface(fontKey: String, bold: Boolean): Typeface {
        val base = when {
            fontKey == "SERIF" -> Typeface.SERIF
            fontKey == "MONO" -> Typeface.MONOSPACE
            fontKey.startsWith("file:") -> {
                val f = File(fontKey.removePrefix("file:"))
                if (f.exists()) runCatching { Typeface.createFromFile(f) }.getOrNull() ?: Typeface.DEFAULT
                else Typeface.DEFAULT
            }
            else -> Typeface.DEFAULT
        }
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }
}

object PdfStudioDataBridge {
    fun populateFromEstimation(entity: SurveyEstimationEntity): PdfStudioDocument {
        val rec = EstimationRecord.fromEntity(entity)
        val computed = EstimationCalculator.computeEstimation(
            sectionA = rec.sectionA,
            sectionB = rec.sectionB,
            mode = rec.mode,
            manualTotalInput = rec.manualTotalInput,
            percentageText = rec.percentageText
        )
        val blocks = mutableListOf<PdfContentBlock>()
        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. የግምት መግለጫ መረጃ (Yt/survey/ግምት/)"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "አቶ/ወሮ (Owner)", body = rec.ownerName.ifBlank { "—" }))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "አድራሻ (Address)", body = rec.address.ifBlank { "—" }))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "የቤት አይነት / ሰነድ ቁጥር", body = "${rec.houseType.ifBlank { "—" }} | Doc: ${rec.documentNumber.ifBlank { "—" }}"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ስፋት (Area m²)", body = "የቦታው ስፋት: ${rec.landAreaSqM.ifBlank { "—" }} m²  |  የተሰራበት ስፋት: ${rec.builtAreaSqM.ifBlank { "—" }} m²"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ገማች ስም / ቀን", body = "${rec.valuatorName.ifBlank { "—" }} · ${rec.estimateDate}"))

        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "2. የሀ/ ክፍል (${computed.sectionATotalFormatted} ብር)"))
        rec.sectionA.forEachIndexed { idx, item ->
            val rawAmt = computed.displayAmountsA.getOrElse(idx) { "0" }
            val fmtAmt = EstimationCalculator.formatEtb(EstimationCalculator.parseDecimal(rawAmt))
            blocks.add(
                PdfContentBlock(
                    kind = PdfBlockKind.KEY_VALUE,
                    title = "${item.code} · ${item.title}",
                    body = "$fmtAmt ብር"
                )
            )
        }

        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "3. የለ/ ክፍል (${computed.sectionBTotalFormatted} ብር)"))
        rec.sectionB.forEachIndexed { idx, item ->
            val rawAmt = computed.displayAmountsB.getOrElse(idx) { "0" }
            val fmtAmt = EstimationCalculator.formatEtb(EstimationCalculator.parseDecimal(rawAmt))
            blocks.add(
                PdfContentBlock(
                    kind = PdfBlockKind.KEY_VALUE,
                    title = "${item.code} · ${item.title}",
                    body = "$fmtAmt ብር"
                )
            )
        }

        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "4. የዋጋ ማጠቃለያ (Final Calculation)"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "TOTAL_SUM (ሀ + ለ)", body = "${computed.totalSumFormatted} ብር (${rec.mode.name})"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Total Sum × Land Value (${computed.percentageFormatted}%)", body = "${computed.finalResultFormatted} ብር"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "በፊደል: ${computed.finalResultAmharicWords}"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "ገማች: ${rec.valuatorName.ifBlank { "____" }}", body = "ባለቤት: ${rec.ownerName.ifBlank { "____" }}"))

        return PdfStudioDocument(
            title = "ግምት: ${rec.ownerName.ifBlank { rec.documentNumber.ifBlank { "#${entity.id}" } }}",
            category = "ግምት",
            tag = "Estimation",
            template = PdfStudioTemplate.VALUATION_SUMMARY,
            headerTitle = "የንብረት ግምት መግለጫ ሪፖርት",
            headerSubtitle = "Doc: ${rec.documentNumber.ifBlank { "—" }} | ቀን: ${rec.estimateDate}",
            blocks = blocks
        )
    }

    suspend fun populateFromDrawPlan(
        context: Context,
        proj: DrawPlanProjectEntity
    ): PdfStudioDocument = withContext(Dispatchers.IO) {
        val doc = DrawPlanJsonCodec.decode(proj.documentJson)
        val unit = proj.unit.ifBlank { "m" }
        val plotArea = DrawPlanGeometry.polygonAreaSqM(doc.plot.boundary)
        val plotPerim = DrawPlanGeometry.polygonPerimeterM(doc.plot.boundary)
        val bldArea = DrawPlanGeometry.totalBuildingAreaSqM(doc)

        val dir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
        val bpFile = File(dir, "dp_img_${proj.id}_${System.currentTimeMillis()}.png")
        val bmp = DrawPlanBlueprintBridge.renderProjectBlueprintBitmap(proj, doc, 1400, 980)
        FileOutputStream(bpFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
        bmp.recycle()

        val blocks = mutableListOf<PdfContentBlock>()
        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "1. Architectural DrawPlan & Survey Summary"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Project Name", body = "${proj.name} (${proj.category})"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Location & Road", body = "${proj.locationText.ifBlank { "—" }} · Frontage: ${doc.plot.roadSide}"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Plot Area & Perimeter", body = "${DrawPlanGeometry.formatArea(plotArea, unit)} · Perim: ${DrawPlanGeometry.formatLength(plotPerim, unit)}"))
        blocks.add(PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Building Footprint", body = "${DrawPlanGeometry.formatArea(bldArea, unit)} · Status: ${doc.plot.surveyStatus}"))
        blocks.add(
            PdfContentBlock(
                kind = PdfBlockKind.IMAGE,
                title = "Blueprint: ${proj.name}",
                body = "${doc.rooms.size} rooms · ${doc.walls.size} walls · ${doc.openings.size} doors/windows",
                imagePath = bpFile.absolutePath,
                originalImagePath = bpFile.absolutePath,
                imageWidthPx = 1400,
                imageHeightPx = 980
            )
        )
        blocks.add(PdfContentBlock(kind = PdfBlockKind.HEADING, title = "2. Room Schedule"))
        doc.rooms.forEachIndexed { idx, r ->
            val area = r.width * r.height
            blocks.add(
                PdfContentBlock(
                    kind = PdfBlockKind.KEY_VALUE,
                    title = "${idx + 1}. ${r.name}",
                    body = "${String.format(Locale.US, "%.2f", r.width)}$unit × ${String.format(Locale.US, "%.2f", r.height)}$unit (${DrawPlanGeometry.formatArea(area, unit)})"
                )
            )
        }
        blocks.add(PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "Surveyor / CAD Author", body = "Supervisor"))

        PdfStudioDocument(
            title = "DrawPlan: ${proj.name}",
            category = "CAD",
            tag = "DrawPlan",
            template = PdfStudioTemplate.DRAWPLAN_SURVEY,
            headerTitle = "የመሬት ልኬት እና የሕንፃ ፕላን ሪፖርት",
            headerSubtitle = "Project: ${proj.name} | Unit: $unit | ${EthiopianCalendarUtil.todayIso()}",
            blocks = blocks
        )
    }

    fun populateFromHoldingChecklist(completedIndices: Set<Int>): PdfStudioDocument {
        val blocks = ServeyCanonicalData.holdingSteps.mapIndexed { idx, step ->
            val mark = if (completedIndices.contains(idx)) "[✓] Done" else "[ ] Pending"
            PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "ደረጃ ${idx + 1}", body = "$mark — $step")
        } + PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "Inspector", body = "Director")

        return PdfStudioDocument(
            title = "Holding Checklist (${completedIndices.size}/12)",
            category = "Lease",
            tag = "Holding",
            template = PdfStudioTemplate.HOLDING_DOSSIER,
            headerTitle = "የይዞታ ማረጋገጫ አሰጣጥ (12 Steps Checklist)",
            headerSubtitle = "Progress: ${completedIndices.size} / ${ServeyCanonicalData.holdingSteps.size} | ${EthiopianCalendarUtil.todayIso()}",
            blocks = blocks
        )
    }
}

object PdfStudioEngine {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_W = 595 - 72

    fun docsDir(context: Context): File = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")

    fun companionJsonFile(context: Context, docId: String): File = File(docsDir(context), "$docId.doc.json")

    fun outputPdfFile(context: Context, docId: String): File = File(docsDir(context), "$docId.pdf")

    fun findEditableDocumentForUri(context: Context, uriString: String): PdfStudioDocument? {
        if (uriString.isBlank()) return null
        val pdfFile = runCatching {
            when {
                uriString.startsWith("file://") -> Uri.parse(uriString).path?.let { File(it) }
                uriString.startsWith("/") -> File(uriString)
                else -> null
            }
        }.getOrNull() ?: return null
        val docId = pdfFile.nameWithoutExtension
        val jsonFile = companionJsonFile(context, docId)
        if (!jsonFile.exists()) return null
        return runCatching { PdfStudioDocument.fromJsonString(jsonFile.readText()) }.getOrNull()
    }

    suspend fun saveAndRenderDocument(
        context: Context,
        studioDoc: PdfStudioDocument
    ): Pair<File, Int> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updatedDoc = studioDoc.copy(updatedAt = now)
        val jsonFile = companionJsonFile(context, updatedDoc.docId)
        jsonFile.writeText(updatedDoc.toJsonString())

        val pdfFile = outputPdfFile(context, updatedDoc.docId)
        val pageCount = renderToPdfFile(context, updatedDoc, pdfFile)
        pdfFile to pageCount
    }

    fun renderToPdfFile(context: Context, studioDoc: PdfStudioDocument, outFile: File): Int {
        val pageW = studioDoc.pageSize.widthPt
        val pageH = studioDoc.pageSize.heightPt
        val marginX = studioDoc.marginPt.coerceIn(18f, 72f)
        val contentW = (pageW - (marginX * 2f).toInt()).coerceAtLeast(220)
        val hiScale = 2f
        val bmpPages = mutableListOf<Bitmap>()
        var curBmp = Bitmap.createBitmap((pageW * hiScale).toInt(), (pageH * hiScale).toInt(), Bitmap.Config.ARGB_8888)
        var curCanvas = Canvas(curBmp)
        curCanvas.scale(hiScale, hiScale)
        bmpPages.add(curBmp)

        val tfRegular = PdfFontLibrary.resolveTypeface(studioDoc.customFontKey, bold = false)
        val tfBold = PdfFontLibrary.resolveTypeface(studioDoc.customFontKey, bold = true)

        fun initChrome(c: Canvas) {
            c.drawColor(AndroidColor.WHITE)
            c.drawRect(
                20f, 20f, pageW - 20f, pageH - 20f,
                Paint().apply { color = AndroidColor.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 1.1f }
            )
            if (studioDoc.watermarkText.isNotBlank()) {
                c.save()
                c.translate(pageW * 0.5f, pageH * 0.5f)
                c.rotate(-35f)
                c.drawText(
                    studioDoc.watermarkText.take(36),
                    0f, 0f,
                    Paint().apply {
                        color = AndroidColor.argb(38, 200, 170, 110)
                        textSize = 40f
                        textAlign = Paint.Align.CENTER
                        typeface = tfBold
                        isAntiAlias = true
                    }
                )
                c.restore()
            }
            if (studioDoc.headerTitle.isNotBlank()) {
                c.drawText(
                    studioDoc.headerTitle.take(64),
                    marginX, 40f,
                    Paint().apply {
                        color = AndroidColor.rgb(15, 23, 42)
                        textSize = 11f
                        typeface = tfBold
                        isAntiAlias = true
                    }
                )
            }
            if (studioDoc.headerSubtitle.isNotBlank()) {
                c.drawText(
                    studioDoc.headerSubtitle.take(56),
                    pageW - marginX, 40f,
                    Paint().apply {
                        color = AndroidColor.rgb(71, 85, 105)
                        textSize = 8f
                        textAlign = Paint.Align.RIGHT
                        typeface = tfRegular
                        isAntiAlias = true
                    }
                )
            }
            c.drawLine(
                marginX, 48f, pageW - marginX, 48f,
                Paint().apply { color = AndroidColor.rgb(15, 23, 42); strokeWidth = 1.2f }
            )
        }

        initChrome(curCanvas)
        var y = 64f
        val maxY = pageH - 48f

        fun newPage() {
            curBmp = Bitmap.createBitmap((pageW * hiScale).toInt(), (pageH * hiScale).toInt(), Bitmap.Config.ARGB_8888)
            curCanvas = Canvas(curBmp)
            curCanvas.scale(hiScale, hiScale)
            bmpPages.add(curBmp)
            initChrome(curCanvas)
            y = 64f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > maxY) newPage()
        }

        fun buildStaticLayout(
            text: String,
            widthPx: Int,
            sizeSp: Float,
            bold: Boolean,
            align: PdfBlockAlign,
            colorInt: Int
        ): StaticLayout {
            val tp = TextPaint().apply {
                color = colorInt
                textSize = sizeSp
                typeface = if (bold) tfBold else tfRegular
                isAntiAlias = true
            }
            val layoutAlign = when (align) {
                PdfBlockAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                PdfBlockAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
                else -> Layout.Alignment.ALIGN_NORMAL
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, tp, widthPx.coerceAtLeast(60))
                .setAlignment(layoutAlign)
                .setLineSpacing(2f, studioDoc.lineSpacingMult)
                .build()
        }

        studioDoc.blocks.forEach { block ->
            when (block.kind) {
                PdfBlockKind.HEADING -> {
                    val headingText = block.title.ifBlank { block.body }
                    if (headingText.isNotBlank()) {
                        val sl = buildStaticLayout(headingText, contentW - 12, studioDoc.fontSizeSp + 2f, true, block.align, AndroidColor.WHITE)
                        val boxH = sl.height + 10f
                        ensureSpace(boxH + 6f)
                        curCanvas.drawRect(marginX, y, pageW - marginX, y + boxH, Paint().apply { color = AndroidColor.rgb(15, 23, 42) })
                        curCanvas.save()
                        curCanvas.translate(marginX + 6f, y + 5f)
                        sl.draw(curCanvas)
                        curCanvas.restore()
                        y += boxH + 8f
                    }
                }
                PdfBlockKind.PARAGRAPH -> {
                    val text = listOfNotNull(
                        block.title.takeIf { it.isNotBlank() },
                        block.body.takeIf { it.isNotBlank() }
                    ).joinToString("\n")
                    if (text.isNotBlank()) {
                        val sl = buildStaticLayout(text, contentW - 8, studioDoc.fontSizeSp, false, block.align, AndroidColor.rgb(15, 23, 42))
                        ensureSpace(minOf(sl.height.toFloat() + 6f, maxY - 70f))
                        if (y + sl.height > maxY) newPage()
                        curCanvas.save()
                        curCanvas.translate(marginX + 4f, y)
                        sl.draw(curCanvas)
                        curCanvas.restore()
                        y += sl.height + 8f
                    }
                }
                PdfBlockKind.KEY_VALUE -> {
                    val keyW = (contentW * 0.36f).toInt()
                    val valW = contentW - keyW - 16
                    val slK = buildStaticLayout(block.title.ifBlank { "—" }, keyW, studioDoc.fontSizeSp - 0.5f, true, PdfBlockAlign.START, AndroidColor.rgb(51, 65, 85))
                    val slV = buildStaticLayout(block.body.ifBlank { "—" }, valW, studioDoc.fontSizeSp - 0.5f, false, block.align, AndroidColor.rgb(15, 23, 42))
                    val rowH = maxOf(slK.height, slV.height) + 10f
                    ensureSpace(rowH + 2f)
                    curCanvas.drawRect(marginX, y, marginX + keyW + 8f, y + rowH, Paint().apply { color = AndroidColor.rgb(248, 250, 252) })
                    curCanvas.drawRect(marginX, y, pageW - marginX, y + rowH, Paint().apply { color = AndroidColor.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.8f })
                    curCanvas.drawLine(marginX + keyW + 8f, y, marginX + keyW + 8f, y + rowH, Paint().apply { color = AndroidColor.rgb(203, 213, 225); strokeWidth = 0.8f })
                    curCanvas.save()
                    curCanvas.translate(marginX + 4f, y + 5f)
                    slK.draw(curCanvas)
                    curCanvas.restore()
                    curCanvas.save()
                    curCanvas.translate(marginX + keyW + 12f, y + 5f)
                    slV.draw(curCanvas)
                    curCanvas.restore()
                    y += rowH + 2f
                }
                PdfBlockKind.FORM_FIELD -> {
                    val slLabel = buildStaticLayout(block.title.ifBlank { "Form Field" }, contentW - 16, studioDoc.fontSizeSp - 1.5f, true, PdfBlockAlign.START, AndroidColor.rgb(71, 85, 105))
                    val slVal = buildStaticLayout(block.body.ifBlank { "________________________________________" }, contentW - 16, studioDoc.fontSizeSp, false, block.align, AndroidColor.rgb(15, 23, 42))
                    val boxH = slLabel.height + slVal.height + 14f
                    ensureSpace(boxH + 4f)
                    curCanvas.drawRect(marginX, y, pageW - marginX, y + boxH, Paint().apply { color = AndroidColor.rgb(252, 250, 245) })
                    curCanvas.drawRect(marginX, y, pageW - marginX, y + boxH, Paint().apply { color = AndroidColor.rgb(200, 170, 110); style = Paint.Style.STROKE; strokeWidth = 0.9f })
                    curCanvas.save()
                    curCanvas.translate(marginX + 8f, y + 4f)
                    slLabel.draw(curCanvas)
                    curCanvas.translate(0f, slLabel.height + 4f)
                    slVal.draw(curCanvas)
                    curCanvas.restore()
                    y += boxH + 5f
                }
                PdfBlockKind.DIVIDER -> {
                    ensureSpace(14f)
                    y += 5f
                    curCanvas.drawLine(marginX, y, pageW - marginX, y, Paint().apply { color = AndroidColor.rgb(148, 163, 184); strokeWidth = 1f })
                    y += 8f
                }
                PdfBlockKind.IMAGE -> {
                    if (block.imagePath.isNotBlank()) {
                        val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(block.imagePath) }.getOrNull()
                        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                            val maxImgW = contentW - 12f
                            val maxImgH = 260f
                            val scale = minOf(maxImgW / bmp.width.toFloat(), maxImgH / bmp.height.toFloat())
                            val dw = bmp.width * scale
                            val dh = bmp.height * scale
                            val capText = listOfNotNull(
                                block.title.takeIf { it.isNotBlank() },
                                block.body.takeIf { it.isNotBlank() }
                            ).joinToString(" — ")
                            val capSl = if (capText.isNotBlank()) {
                                buildStaticLayout(capText, contentW - 12, (studioDoc.fontSizeSp - 1.5f).coerceAtLeast(8f), true, PdfBlockAlign.CENTER, AndroidColor.rgb(51, 65, 85))
                            } else null
                            val totalH = dh + (capSl?.height ?: 0) + 18f
                            ensureSpace(totalH)
                            curCanvas.drawRect(marginX, y, pageW - marginX, y + totalH, Paint().apply { color = AndroidColor.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.9f })
                            val left = marginX + (contentW - dw) * 0.5f
                            curCanvas.drawBitmap(bmp, null, RectF(left, y + 6f, left + dw, y + 6f + dh), null)
                            bmp.recycle()
                            if (capSl != null) {
                                curCanvas.save()
                                curCanvas.translate(marginX + 6f, y + dh + 10f)
                                capSl.draw(curCanvas)
                                curCanvas.restore()
                            }
                            y += totalH + 8f
                        }
                    }
                }
                PdfBlockKind.SIGNATURE_STAMP -> {
                    ensureSpace(78f)
                    val boxH = 66f
                    curCanvas.drawRect(marginX, y, pageW - marginX, y + boxH, Paint().apply { color = AndroidColor.rgb(15, 23, 42); style = Paint.Style.STROKE; strokeWidth = 1f })
                    val pSig = Paint().apply { color = AndroidColor.rgb(15, 23, 42); textSize = 9f; typeface = tfRegular; isAntiAlias = true }
                    curCanvas.drawText("${block.title.ifBlank { "Prepared By" }}: ___________________", marginX + 10f, y + 24f, pSig)
                    curCanvas.drawText("Date / Signature: ___________________", marginX + 10f, y + 48f, pSig)
                    curCanvas.drawText("${block.body.ifBlank { "Approved By" }}: ___________________", marginX + contentW * 0.52f, y + 24f, pSig)
                    curCanvas.drawText("Official Seal / ማህተም", marginX + contentW * 0.52f, y + 48f, pSig)
                    y += boxH + 10f
                }
            }
        }

        val doc = PdfDocument()
        val total = bmpPages.size
        bmpPages.forEachIndexed { idx, bmp ->
            val c = Canvas(bmp)
            c.scale(hiScale, hiScale)
            if (studioDoc.footerText.isNotBlank()) {
                c.drawText(
                    studioDoc.footerText.take(64),
                    marginX, pageH - 28f,
                    Paint().apply { color = AndroidColor.rgb(100, 116, 139); textSize = 7.5f; typeface = tfRegular; isAntiAlias = true }
                )
            }
            if (studioDoc.showPageNumbers) {
                c.drawText(
                    "Page ${idx + 1} of $total",
                    pageW - marginX, pageH - 28f,
                    Paint().apply { color = AndroidColor.rgb(71, 85, 105); textSize = 8f; textAlign = Paint.Align.RIGHT; typeface = tfBold; isAntiAlias = true }
                )
            }
            if (studioDoc.twoCopySideBySideLandscape) {
                val landW = 842
                val landH = 595
                val page = doc.startPage(PdfDocument.PageInfo.Builder(landW, landH, idx + 1).create())
                val outC = page.canvas
                outC.drawColor(AndroidColor.WHITE)
                outC.drawBitmap(bmp, null, RectF(16f, 16f, 411f, 579f), null)
                outC.drawBitmap(bmp, null, RectF(431f, 16f, 826f, 579f), null)
                val cutPaint = Paint().apply {
                    color = AndroidColor.rgb(148, 163, 184)
                    strokeWidth = 1f
                    pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 4f), 0f)
                }
                outC.drawLine(421f, 12f, 421f, 583f, cutPaint)
                doc.finishPage(page)
            } else {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), null)
                doc.finishPage(page)
            }
            bmp.recycle()
        }
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return total
    }

    fun toShareableUri(context: Context, uriString: String): Uri? = runCatching {
        val trimmed = uriString.trim()
        when {
            trimmed.startsWith("content://") -> Uri.parse(trimmed)
            trimmed.startsWith("file://") -> {
                val p = Uri.parse(trimmed).path ?: return null
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(p))
            }
            trimmed.startsWith("/") -> {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(trimmed))
            }
            else -> Uri.parse(trimmed)
        }
    }.getOrNull()

    fun sharePdfUriSafely(context: Context, uriString: String, subject: String): Boolean = runCatching {
        val shareUri = toShareableUri(context, uriString) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
        true
    }.getOrDefault(false)

    fun printPdfUriSafely(context: Context, uriString: String, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        printManager.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName.ifBlank { "YT_Document.pdf" })
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    val fd = destination?.fileDescriptor
                    if (fd == null) {
                        callback?.onWriteFailed("Missing print destination")
                        return
                    }
                    val trimmed = uriString.trim()
                    val opened = when {
                        trimmed.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(trimmed))
                        trimmed.startsWith("file://") -> Uri.parse(trimmed).path?.let { FileInputStream(File(it)) }
                        else -> FileInputStream(File(trimmed))
                    }
                    if (opened == null) {
                        callback?.onWriteFailed("Cannot open PDF for print")
                        return
                    }
                    opened.use { input ->
                        FileOutputStream(fd).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message ?: "Print failed")
                }
            }
        }, null)
    }

    suspend fun renderPreviewBitmaps(context: Context, uriString: String): List<Bitmap> = withContext(Dispatchers.IO) {
        val list = mutableListOf<Bitmap>()
        runCatching {
            val pfd = when {
                uriString.startsWith("content://") -> context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
                uriString.startsWith("file://") -> Uri.parse(uriString).path?.let {
                    ParcelFileDescriptor.open(File(it), ParcelFileDescriptor.MODE_READ_ONLY)
                }
                else -> ParcelFileDescriptor.open(File(uriString), ParcelFileDescriptor.MODE_READ_ONLY)
            }
            pfd?.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(24)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val targetW = 900
                            val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height.coerceAtLeast(1)).toInt().coerceIn(360, 1500)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            list.add(bmp)
                        }
                    }
                }
            }
        }
        list
    }

    private fun openPdfFd(context: Context, uriString: String): ParcelFileDescriptor? {
        val trimmed = uriString.trim()
        return when {
            trimmed.startsWith("content://") -> context.contentResolver.openFileDescriptor(Uri.parse(trimmed), "r")
            trimmed.startsWith("file://") -> Uri.parse(trimmed).path?.let { File(it) }?.takeIf { it.exists() }
                ?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
            trimmed.startsWith("/") -> File(trimmed).takeIf { it.exists() }
                ?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
            else -> context.contentResolver.openFileDescriptor(Uri.parse(trimmed), "r")
        }
    }

    suspend fun rotatePdfPageToNewFile(
        context: Context,
        uriString: String,
        targetPageIdx: Int,
        rotateDeg: Int,
        baseName: String
    ): Pair<File, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
            val safeBase = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(28).ifBlank { "doc" }
            val outFile = File(outDir, "${safeBase}_rot_${System.currentTimeMillis()}.pdf")
            var totalPages = 0
            openPdfFd(context, uriString)?.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    totalPages = renderer.pageCount.coerceAtLeast(1)
                    val outDoc = PdfDocument()
                    for (i in 0 until totalPages) {
                        renderer.openPage(i).use { page ->
                            val scale = 2.0f
                            val rw = (page.width * scale).toInt().coerceIn(400, 1800)
                            val rh = (page.height * scale).toInt().coerceIn(400, 2400)
                            val rawBmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                            Canvas(rawBmp).drawColor(AndroidColor.WHITE)
                            page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val normDeg = ((rotateDeg % 360) + 360) % 360
                            val finalBmp = if (i == targetPageIdx && normDeg != 0) {
                                val m = android.graphics.Matrix().apply { postRotate(normDeg.toFloat()) }
                                Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, m, true).also {
                                    if (it !== rawBmp) rawBmp.recycle()
                                }
                            } else rawBmp

                            val swap = (i == targetPageIdx) && (normDeg == 90 || normDeg == 270)
                            val pw = if (swap) page.height.coerceAtLeast(1) else page.width.coerceAtLeast(1)
                            val ph = if (swap) page.width.coerceAtLeast(1) else page.height.coerceAtLeast(1)
                            val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(pw, ph, i + 1).create())
                            outPage.canvas.drawBitmap(finalBmp, null, RectF(0f, 0f, pw.toFloat(), ph.toFloat()), null)
                            outDoc.finishPage(outPage)
                            finalBmp.recycle()
                        }
                    }
                    FileOutputStream(outFile).use { outDoc.writeTo(it) }
                    outDoc.close()
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile to totalPages else null
        }.getOrNull()
    }

    suspend fun splitSinglePageToNewFile(
        context: Context,
        uriString: String,
        targetPageIdx: Int,
        baseName: String
    ): Pair<File, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
            val safeBase = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(28).ifBlank { "doc" }
            val outFile = File(outDir, "${safeBase}_p${targetPageIdx + 1}_${System.currentTimeMillis()}.pdf")
            openPdfFd(context, uriString)?.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    val safeIdx = targetPageIdx.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                    val outDoc = PdfDocument()
                    renderer.openPage(safeIdx).use { page ->
                        val rw = (page.width * 2.0f).toInt().coerceIn(400, 1800)
                        val rh = (page.height * 2.0f).toInt().coerceIn(400, 2400)
                        val bmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1), 1).create())
                        outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                        outDoc.finishPage(outPage)
                        bmp.recycle()
                    }
                    FileOutputStream(outFile).use { outDoc.writeTo(it) }
                    outDoc.close()
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile to 1 else null
        }.getOrNull()
    }

    suspend fun mergeTwoPdfsToNewFile(
        context: Context,
        firstUriString: String,
        secondUriString: String,
        baseName: String
    ): Pair<File, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
            val safeBase = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(24).ifBlank { "merged" }
            val outFile = File(outDir, "${safeBase}_merged_${System.currentTimeMillis()}.pdf")
            val outDoc = PdfDocument()
            var pageCounter = 0

            suspend fun appendPdf(src: String) {
                openPdfFd(context, src)?.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                pageCounter++
                                val rw = (page.width * 1.8f).toInt().coerceIn(400, 1600)
                                val rh = (page.height * 1.8f).toInt().coerceIn(400, 2200)
                                val bmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1), pageCounter).create())
                                outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                                outDoc.finishPage(outPage)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
            appendPdf(firstUriString)
            appendPdf(secondUriString)
            FileOutputStream(outFile).use { outDoc.writeTo(it) }
            outDoc.close()
            if (pageCounter > 0 && outFile.exists() && outFile.length() > 0L) outFile to pageCounter else null
        }.getOrNull()
    }

    suspend fun stampAnnotationToNewFile(
        context: Context,
        uriString: String,
        targetPageIdx: Int,
        noteText: String,
        baseName: String
    ): Pair<File, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = SafeMediaImportManager.mediaRootDir(context, "pdf_docs")
            val safeBase = baseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(26).ifBlank { "doc" }
            val outFile = File(outDir, "${safeBase}_note_${System.currentTimeMillis()}.pdf")
            var totalPages = 0
            val tf = PdfFontLibrary.resolveTypeface(PdfFontLibrary.listAvailableFonts(context).firstOrNull()?.key ?: "DEFAULT", bold = false)
            openPdfFd(context, uriString)?.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    totalPages = renderer.pageCount.coerceAtLeast(1)
                    val outDoc = PdfDocument()
                    for (i in 0 until totalPages) {
                        renderer.openPage(i).use { page ->
                            val rw = (page.width * 2.0f).toInt().coerceIn(400, 1800)
                            val rh = (page.height * 2.0f).toInt().coerceIn(400, 2400)
                            val bmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1), i + 1).create())
                            val c = outPage.canvas
                            c.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                            if (i == targetPageIdx && noteText.isNotBlank()) {
                                val boxTop = (page.height - 72f).coerceAtLeast(24f)
                                val bgPaint = Paint().apply { color = AndroidColor.argb(235, 250, 244, 230) }
                                val borderPaint = Paint().apply { color = AndroidColor.rgb(200, 170, 110); style = Paint.Style.STROKE; strokeWidth = 1.5f }
                                val rect = RectF(28f, boxTop, (page.width - 28f).coerceAtLeast(160f), page.height - 20f)
                                c.drawRoundRect(rect, 6f, 6f, bgPaint)
                                c.drawRoundRect(rect, 6f, 6f, borderPaint)
                                val textPaint = Paint().apply {
                                    color = AndroidColor.rgb(20, 20, 20)
                                    textSize = 10f
                                    typeface = tf
                                    isAntiAlias = true
                                }
                                c.drawText("ማስታወሻ / Note: ${noteText.take(92)}", 38f, boxTop + 20f, textPaint)
                            }
                            outDoc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                    FileOutputStream(outFile).use { outDoc.writeTo(it) }
                    outDoc.close()
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile to totalPages else null
        }.getOrNull()
    }
}

@Composable
fun PdfDocumentEditorDialog(
    initialDoc: PdfStudioDocument,
    estimations: List<SurveyEstimationEntity>,
    drawPlans: List<DrawPlanProjectEntity>,
    holdingCompletedCount: Set<Int>,
    onDismiss: () -> Unit,
    onSaved: (PdfStudioDocument, File, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var doc by remember(initialDoc.docId) { mutableStateOf(initialDoc) }
    var activeMode by remember { mutableStateOf("EDIT") } // EDIT | PREVIEW
    var availableFonts by remember { mutableStateOf(PdfFontLibrary.listAvailableFonts(context)) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var renderingPreview by remember { mutableStateOf(false) }

    var showDataImportPicker by remember { mutableStateOf<String?>(null) } // ESTIMATION | DRAWPLAN
    var cropBlockId by remember { mutableStateOf<String?>(null) }
    var cropSourceUri by remember { mutableStateOf<Uri?>(null) }
    var fullScreenBlock by remember { mutableStateOf<PdfContentBlock?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            previewPages.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            PdfFontLibrary.importFontFile(context, uri).onSuccess { f ->
                availableFonts = PdfFontLibrary.listAvailableFonts(context)
                doc = doc.copy(customFontKey = "file:${f.absolutePath}")
                statusMsg = "Imported font: ${f.nameWithoutExtension}"
            }.onFailure {
                statusMsg = "Font import failed: ${it.message ?: "unsupported file"}"
            }
        }
    }

    val blockImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            cropSourceUri = uri
        } else {
            cropBlockId = null
        }
    }

    val pdfSaveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (file, _) = PdfStudioEngine.saveAndRenderDocument(context, doc)
                withContext(Dispatchers.IO) {
                    FileInputStream(file).use { input ->
                        context.contentResolver.openOutputStream(uri)?.use { out -> input.copyTo(out) }
                    }
                }
                statusMsg = "Exported A4 PDF to chosen location."
            }
        }
    }

    val activeCropUri = cropSourceUri
    if (activeCropUri != null) {
        val editingBlock = doc.blocks.firstOrNull { it.id == cropBlockId }
        ImageCropEditorDialog(
            title = editingBlock?.title?.ifBlank { "PDF Document Image" } ?: "PDF Document Image",
            sourceUri = activeCropUri,
            existingOriginalPath = editingBlock?.originalImagePath?.takeIf { it.isNotBlank() },
            subDir = "pdf_docs",
            prefix = "pdfimg",
            onDismiss = {
                cropSourceUri = null
                cropBlockId = null
            },
            onResult = { res ->
                val newPath = res.savedFile.absolutePath
                if (editingBlock != null) {
                    if (editingBlock.imagePath != newPath && editingBlock.imagePath != res.originalFilePath) {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, editingBlock.imagePath)
                    }
                    doc = doc.copy(
                        blocks = doc.blocks.map {
                            if (it.id == editingBlock.id) {
                                it.copy(
                                    imagePath = newPath,
                                    originalImagePath = res.originalFilePath,
                                    imageWidthPx = res.widthPx,
                                    imageHeightPx = res.heightPx
                                )
                            } else it
                        }
                    )
                } else {
                    val newBlock = PdfContentBlock(
                        kind = PdfBlockKind.IMAGE,
                        title = "Document Figure ${doc.blocks.count { it.kind == PdfBlockKind.IMAGE } + 1}",
                        body = "${res.widthPx}×${res.heightPx}px",
                        imagePath = newPath,
                        originalImagePath = res.originalFilePath,
                        imageWidthPx = res.widthPx,
                        imageHeightPx = res.heightPx
                    )
                    doc = doc.copy(blocks = doc.blocks + newBlock)
                }
                cropSourceUri = null
                cropBlockId = null
                statusMsg = "Inserted cropped image (${res.widthPx}×${res.heightPx}px)."
            }
        )
    }

    fullScreenBlock?.let { blk ->
        GlobalFullScreenImageDialog(
            title = blk.title.ifBlank { "PDF Image" },
            filePath = blk.imagePath,
            originalPath = blk.originalImagePath,
            subtitle = "${blk.imageWidthPx}×${blk.imageHeightPx}px",
            onDismiss = { fullScreenBlock = null },
            onEditCrop = {
                cropBlockId = blk.id
                cropSourceUri = SafeMediaImportManager.toReadableUri(blk.originalImagePath.ifBlank { blk.imagePath })
            },
            onReplace = {
                cropBlockId = blk.id
                blockImagePicker.launch(arrayOf("image/*"))
            },
            onRemove = {
                SafeMediaImportManager.deleteManagedFileIfOwned(context, blk.imagePath)
                doc = doc.copy(blocks = doc.blocks.filterNot { it.id == blk.id })
            }
        )
    }

    showDataImportPicker?.let { mode ->
        AlertDialog(
            onDismissRequest = { showDataImportPicker = null },
            containerColor = YtTheme.colors.surface,
            title = {
                Text(
                    when (mode) {
                        "DRAWPLAN" -> "Import DrawPlan CAD Project"
                        else -> "Import ግምት (Survey Estimation)"
                    },
                    color = YtTheme.colors.onSurface
                )
            },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (mode) {
                        "DRAWPLAN" -> {
                            if (drawPlans.isEmpty()) Text("No saved DrawPlan projects yet.", color = YtTheme.colors.textMuted)
                            drawPlans.forEach { p ->
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val imported = PdfStudioDataBridge.populateFromDrawPlan(context, p).copy(docId = doc.docId)
                                            doc = imported
                                            statusMsg = "Loaded DrawPlan '${p.name}' + Blueprint"
                                        }
                                        showDataImportPicker = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${p.name} · ${p.category}")
                                }
                            }
                        }
                        else -> {
                            if (estimations.isEmpty()) Text("No saved ግምት records yet.", color = YtTheme.colors.textMuted)
                            estimations.forEach { est ->
                                OutlinedButton(
                                    onClick = {
                                        val imported = PdfStudioDataBridge.populateFromEstimation(est).copy(docId = doc.docId)
                                        doc = imported
                                        statusMsg = "Loaded ግምት '${est.ownerName.ifBlank { est.documentNumber.ifBlank { "#${est.id}" } }}'"
                                        showDataImportPicker = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${est.ownerName.ifBlank { est.documentNumber.ifBlank { "Est #${est.id}" } }} · ${EstimationCalculator.formatEtb(est.finalResult)} ብር")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDataImportPicker = null }) { Text("Close") } }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = YtTheme.colors.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PDF Document Studio", fontWeight = FontWeight.Bold, color = YtTheme.colors.onSurface, fontSize = 17.sp)
                        Text("Create, Edit Amharic/English Docs, Insert Cropped Photos, Preview & Export A4", color = YtTheme.colors.textMuted, fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = YtTheme.colors.onSurface)
                    }
                }

                // Edit vs Preview + Save/Share/Print
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = activeMode == "EDIT",
                        onClick = { activeMode = "EDIT" },
                        label = { Text("Editor", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = activeMode == "PREVIEW",
                        onClick = {
                            activeMode = "PREVIEW"
                            renderingPreview = true
                            scope.launch {
                                val (file, _) = PdfStudioEngine.saveAndRenderDocument(context, doc)
                                val pages = PdfStudioEngine.renderPreviewBitmaps(context, file.absolutePath)
                                previewPages.forEach { if (!it.isRecycled) it.recycle() }
                                previewPages = pages
                                renderingPreview = false
                            }
                        },
                        label = { Text("Preview A4", fontSize = 11.sp) }
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val (file, pages) = PdfStudioEngine.saveAndRenderDocument(context, doc)
                                statusMsg = "Saved '${doc.title}' ($pages page(s))"
                                onSaved(doc, file, pages)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YtTheme.colors.primary, contentColor = YtTheme.colors.onPrimary)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = {
                        val slug = doc.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Document" }
                        pdfSaveAsLauncher.launch("$slug.pdf")
                    }) { Text("Export", fontSize = 11.sp) }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val (file, _) = PdfStudioEngine.saveAndRenderDocument(context, doc)
                            PdfStudioEngine.sharePdfUriSafely(context, file.absolutePath, doc.title)
                        }
                    }) { Text("Share", fontSize = 11.sp) }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val (file, _) = PdfStudioEngine.saveAndRenderDocument(context, doc)
                            PdfStudioEngine.printPdfUriSafely(context, file.absolutePath, doc.title)
                        }
                    }) { Text("Print", fontSize = 11.sp) }
                }

                statusMsg?.let { Text(it, color = YtTheme.colors.success, fontSize = 12.sp) }

                if (activeMode == "PREVIEW") {
                    if (renderingPreview) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = YtTheme.colors.primary)
                        }
                    } else if (previewPages.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No rendered pages yet.", color = YtTheme.colors.textMuted)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(previewPages) { idx, bmp ->
                                Surface(color = Color.White, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                                    Column {
                                        Text("Page ${idx + 1} / ${previewPages.size}", color = Color.DarkGray, fontSize = 11.sp, modifier = Modifier.padding(6.dp))
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "A4 Preview Page ${idx + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Templates & Data Import Card
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = YtTheme.colors.surface), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Templates & Survey / Valuation Import", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = YtTheme.colors.primary)
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PdfStudioTemplate.values().forEach { tpl ->
                                            FilterChip(
                                                selected = doc.template == tpl,
                                                onClick = {
                                                    val created = PdfStudioDocument.createFromTemplate(tpl).copy(docId = doc.docId)
                                                    doc = created
                                                    statusMsg = "Applied template: ${tpl.label}"
                                                },
                                                label = { Text(tpl.label, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { showDataImportPicker = "ESTIMATION" }) { Text("+ ግምት (Estimation)", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { showDataImportPicker = "DRAWPLAN" }) { Text("+ DrawPlan CAD", fontSize = 11.sp) }
                                        OutlinedButton(onClick = {
                                            doc = PdfStudioDataBridge.populateFromHoldingChecklist(holdingCompletedCount).copy(docId = doc.docId)
                                            statusMsg = "Imported 12-Step Holding Checklist"
                                        }) { Text("+ Holding 12-Steps", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }

                        // Header, Footer & Amharic Font Controls
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = YtTheme.colors.surface), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Document Setup & Amharic Fonts", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = YtTheme.colors.primary)
                                    OutlinedTextField(value = doc.title, onValueChange = { doc = doc.copy(title = it) }, label = { Text("PDF File Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(value = doc.category, onValueChange = { doc = doc.copy(category = it) }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = doc.tag, onValueChange = { doc = doc.copy(tag = it) }, label = { Text("Tag") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    OutlinedTextField(value = doc.headerTitle, onValueChange = { doc = doc.copy(headerTitle = it) }, label = { Text("Header Title (አማርኛ / English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(value = doc.headerSubtitle, onValueChange = { doc = doc.copy(headerSubtitle = it) }, label = { Text("Header Subtitle / Date") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = doc.footerText, onValueChange = { doc = doc.copy(footerText = it) }, label = { Text("Footer Note") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        PdfPageSize.values().forEach { sz ->
                                            FilterChip(
                                                selected = doc.pageSize == sz,
                                                onClick = { doc = doc.copy(pageSize = sz) },
                                                label = { Text(sz.id, fontSize = 10.sp) }
                                            )
                                        }
                                        FilterChip(
                                            selected = doc.isDraft,
                                            onClick = { doc = doc.copy(isDraft = !doc.isDraft) },
                                            label = { Text(if (doc.isDraft) "Draft" else "Ready", fontSize = 10.sp) }
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(value = doc.watermarkText, onValueChange = { doc = doc.copy(watermarkText = it) }, label = { Text("Watermark") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = doc.folderName, onValueChange = { doc = doc.copy(folderName = it) }, label = { Text("Folder") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        availableFonts.forEach { fc ->
                                            FilterChip(
                                                selected = doc.customFontKey == fc.key,
                                                onClick = { doc = doc.copy(customFontKey = fc.key) },
                                                label = { Text(fc.label, fontSize = 10.sp) }
                                            )
                                        }
                                        OutlinedButton(onClick = { fontPicker.launch(arrayOf("*/*")) }) {
                                            Text("+ Import .ttf/.otf", fontSize = 10.sp)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Size ${doc.fontSizeSp.toInt()}pt", fontSize = 11.sp, color = YtTheme.colors.onSurface)
                                        OutlinedButton(onClick = { doc = doc.copy(fontSizeSp = (doc.fontSizeSp - 1f).coerceAtLeast(8f)) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("A-") }
                                        OutlinedButton(onClick = { doc = doc.copy(fontSizeSp = (doc.fontSizeSp + 1f).coerceAtMost(20f)) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("A+") }
                                        FilterChip(
                                            selected = doc.showPageNumbers,
                                            onClick = { doc = doc.copy(showPageNumbers = !doc.showPageNumbers) },
                                            label = { Text("Page #", fontSize = 10.sp) }
                                        )
                                        FilterChip(
                                            selected = doc.twoCopySideBySideLandscape,
                                            onClick = { doc = doc.copy(twoCopySideBySideLandscape = !doc.twoCopySideBySideLandscape) },
                                            label = { Text("2-Copy Landscape", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        // Add Content Block Bar
                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.HEADING, title = "አዲስ ርዕስ / Heading"))
                                }) { Text("+ Heading", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.PARAGRAPH, body = "ጽሑፍ..."))
                                }) { Text("+ Text", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.KEY_VALUE, title = "Field", body = "Value"))
                                }) { Text("+ Table Row", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.FORM_FIELD, title = "Form Field Label", body = ""))
                                }) { Text("+ Form Field", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    cropBlockId = null
                                    blockImagePicker.launch(arrayOf("image/*"))
                                }) { Text("+ Image / Crop", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.DIVIDER))
                                }) { Text("+ Divider", fontSize = 11.sp) }
                                FilledTonalButton(onClick = {
                                    doc = doc.copy(
                                        watermarkText = doc.watermarkText.ifBlank { "SAMPLE DESIGN" },
                                        blocks = doc.blocks + PdfContentBlock(kind = PdfBlockKind.SIGNATURE_STAMP, title = "Prepared By", body = "SAMPLE DESIGN Stamp")
                                    )
                                }) { Text("+ Sample Stamp", fontSize = 11.sp) }
                            }
                        }

                        // Editable Blocks
                        itemsIndexed(doc.blocks, key = { _, b -> b.id }) { idx, block ->
                            Card(colors = CardDefaults.cardColors(containerColor = YtTheme.colors.surface), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${idx + 1}. ${block.kind.label}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = YtTheme.colors.primary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            IconButton(
                                                enabled = idx > 0,
                                                onClick = {
                                                    val m = doc.blocks.toMutableList()
                                                    val item = m.removeAt(idx)
                                                    m.add(idx - 1, item)
                                                    doc = doc.copy(blocks = m)
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(15.dp)) }
                                            IconButton(
                                                enabled = idx < doc.blocks.lastIndex,
                                                onClick = {
                                                    val m = doc.blocks.toMutableList()
                                                    val item = m.removeAt(idx)
                                                    m.add(idx + 1, item)
                                                    doc = doc.copy(blocks = m)
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(15.dp)) }
                                            IconButton(
                                                onClick = {
                                                    if (block.kind == PdfBlockKind.IMAGE) {
                                                        SafeMediaImportManager.deleteManagedFileIfOwned(context, block.imagePath)
                                                    }
                                                    doc = doc.copy(blocks = doc.blocks.filterNot { it.id == block.id })
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = YtTheme.colors.error, modifier = Modifier.size(15.dp)) }
                                        }
                                    }

                                    when (block.kind) {
                                        PdfBlockKind.HEADING -> {
                                            OutlinedTextField(
                                                value = block.title,
                                                onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(title = v) else it }) },
                                                label = { Text("Section Heading") },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        PdfBlockKind.PARAGRAPH -> {
                                            OutlinedTextField(
                                                value = block.body,
                                                onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(body = v) else it }) },
                                                label = { Text("Paragraph Text (አማርኛ / English)") },
                                                minLines = 2,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        PdfBlockKind.KEY_VALUE -> {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedTextField(
                                                    value = block.title,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(title = v) else it }) },
                                                    label = { Text("Label") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = block.body,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(body = v) else it }) },
                                                    label = { Text("Value") },
                                                    modifier = Modifier.weight(1.4f)
                                                )
                                            }
                                        }
                                        PdfBlockKind.FORM_FIELD -> {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedTextField(
                                                    value = block.title,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(title = v) else it }) },
                                                    label = { Text("Field Label") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = block.body,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(body = v) else it }) },
                                                    label = { Text("Filled Value") },
                                                    modifier = Modifier.weight(1.4f)
                                                )
                                            }
                                        }
                                        PdfBlockKind.SIGNATURE_STAMP -> {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedTextField(
                                                    value = block.title,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(title = v) else it }) },
                                                    label = { Text("Left Signatory") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = block.body,
                                                    onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(body = v) else it }) },
                                                    label = { Text("Right Signatory") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        PdfBlockKind.IMAGE -> {
                                            OutlinedTextField(
                                                value = block.title,
                                                onValueChange = { v -> doc = doc.copy(blocks = doc.blocks.map { if (it.id == block.id) it.copy(title = v) else it }) },
                                                label = { Text("Image Caption") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            if (block.imagePath.isNotBlank()) {
                                                GlobalInlineImageCard(
                                                    imagePath = block.imagePath,
                                                    originalPath = block.originalImagePath,
                                                    itemName = block.title.ifBlank { "PDF Figure" },
                                                    categoryLabel = "PDF A4 Embedded Photo",
                                                    note = block.body,
                                                    resolutionLabel = if (block.imageWidthPx > 0) "${block.imageWidthPx}×${block.imageHeightPx}px" else "",
                                                    onViewFull = { fullScreenBlock = block },
                                                    onEditCrop = {
                                                        cropBlockId = block.id
                                                        cropSourceUri = SafeMediaImportManager.toReadableUri(block.originalImagePath.ifBlank { block.imagePath })
                                                    },
                                                    onReplace = {
                                                        cropBlockId = block.id
                                                        blockImagePicker.launch(arrayOf("image/*"))
                                                    },
                                                    onRemove = {
                                                        SafeMediaImportManager.deleteManagedFileIfOwned(context, block.imagePath)
                                                        doc = doc.copy(blocks = doc.blocks.filterNot { it.id == block.id })
                                                    }
                                                )
                                            }
                                        }
                                        PdfBlockKind.DIVIDER -> {
                                            HorizontalDivider(color = YtTheme.colors.border)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
