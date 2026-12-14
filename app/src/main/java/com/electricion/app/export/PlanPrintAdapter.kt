package com.electricion.app.export

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.electricion.app.model.Project
import java.io.FileOutputStream

/**
 * Prints the same pages as the PDF export, laid out for the paper chosen in the print dialog.
 * Every drawing is scaled to fit its page, so A4, A3, Letter etc. all work.
 */
class PlanPrintAdapter(private val context: Context, private val project: Project) : PrintDocumentAdapter() {
    private var pageW = 842
    private var pageH = 595

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val media = newAttributes.mediaSize ?: PrintAttributes.MediaSize.ISO_A4.asLandscape()
        // Paper size comes in thousandths of an inch; PDF pages are in points (1/72 inch).
        val w = media.widthMils * 72 / 1000
        val h = media.heightMils * 72 / 1000
        // Plans and diagrams are wide, so lay pages out in landscape.
        pageW = maxOf(w, h)
        pageH = minOf(w, h)
        val info = PrintDocumentInfo.Builder("${PdfExporter.safeName(project)}.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .build()
        callback.onLayoutFinished(info, oldAttributes?.mediaSize != newAttributes.mediaSize)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            FileOutputStream(destination.fileDescriptor).use { PdfExporter.write(context, project, it, pageW, pageH) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        }
    }

    companion object {
        fun print(context: Context, project: Project) {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val attrs = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape()).build()
            pm.print(project.name, PlanPrintAdapter(context, project), attrs)
        }
    }
}
