package com.yt.App.yt.survey.gimt.pdf

import android.content.Context
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.yt.App.yt.survey.gimt.calculation.ComputedEstimationResult
import com.yt.App.yt.survey.gimt.data.EstimationRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfPrint {
    fun printEstimation(
        context: Context,
        record: EstimationRecord,
        computed: ComputedEstimationResult
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = EstimationPdfGenerator.suggestedExportFileName(record).removeSuffix(".pdf")
        val a4Attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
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
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    val fd = destination?.fileDescriptor
                    if (fd == null) {
                        callback?.onWriteFailed("Missing print destination")
                        return
                    }
                    runCatching {
                        val doc = EstimationPdfGenerator.buildA4PdfDocument(context, record, computed)
                        FileOutputStream(fd).use { out -> doc.writeTo(out) }
                        doc.close()
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }.onFailure { err ->
                        callback?.onWriteFailed(err.message ?: "Print failed")
                    }
                }
            },
            a4Attrs
        )
    }

    fun printExistingFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val a4Attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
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
                    val info = PrintDocumentInfo.Builder(pdfFile.name)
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
                    val fd = destination?.fileDescriptor
                    if (fd == null || !pdfFile.exists()) {
                        callback?.onWriteFailed("PDF unavailable for print")
                        return
                    }
                    runCatching {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(fd).use { out -> input.copyTo(out) }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }.onFailure { e ->
                        callback?.onWriteFailed(e.message ?: "Print failed")
                    }
                }
            },
            a4Attrs
        )
    }
}
