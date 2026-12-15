package com.yt.App.yt.survey.gimt.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.yt.App.data.PdfFormMetadataEntity
import com.yt.App.data.YtDao
import com.yt.App.yt.survey.gimt.calculation.ComputedEstimationResult
import com.yt.App.yt.survey.gimt.data.EstimationRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PdfExport {
    /**
     * Writes the A4 Estimation Form PDF directly to the user-selected SAF Uri.
     */
    suspend fun exportToUri(
        context: Context,
        targetUri: Uri,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val doc = EstimationPdfGenerator.buildA4PdfDocument(context, record, computed)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                doc.writeTo(out)
            }
            doc.close()
            true
        }.getOrDefault(false)
    }

    /**
     * Generates the A4 Estimation PDF and registers it inside Yt/Survey/pdf/ (pdf_forms_meta)
     * so users can view, edit notes, merge, annotate, share, or print inside PdfFormsScreen.
     */
    suspend fun saveIntoPdfFormsLibrary(
        context: Context,
        dao: YtDao,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ): File = withContext(Dispatchers.IO) {
        val pdfFile = EstimationPdfGenerator.generatePdfFile(context, record, computed)
        val ownerPart = record.ownerName.trim().ifBlank { record.documentNumber.ifBlank { "ግምት" } }
        dao.upsertPdfForm(
            PdfFormMetadataEntity(
                name = "$ownerPart - ${EstimationPdfGenerator.suggestedExportFileName(record)}",
                category = "ግምት",
                tag = "A4-${computed.percentageFormatted}%",
                favorite = false,
                uriString = pdfFile.absolutePath,
                pageCount = 1,
                notes = "${computed.finalResultFormatted} ETB · ${computed.finalResultAmharicWords}",
                updatedAt = System.currentTimeMillis()
            )
        )
        pdfFile
    }

    fun sharePdfFile(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
