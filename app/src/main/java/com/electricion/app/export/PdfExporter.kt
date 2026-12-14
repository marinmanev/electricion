package com.electricion.app.export

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.electricion.app.R
import com.electricion.app.geo.cableLength
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.ui.PlanRenderer
import com.electricion.app.ui.SchematicRenderer
import com.electricion.app.ui.ViewTransform
import java.io.File

/** Exports the plan to an A4 landscape PDF: one page with all circuits, then one page per circuit. */
object PdfExporter {
    private const val W = 842
    private const val H = 595

    fun export(context: Context, project: Project): File {
        val doc = PdfDocument()
        val renderer = PlanRenderer(density = 0.9f)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; isFakeBoldText = true }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = 0xFF37474F.toInt() }
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; isFakeBoldText = true }
        val swatch = Paint()
        val planRect = RectF(24f, 56f, W - 230f, H - 24f)

        fun count(t: PinType, circuitId: String?) =
            project.pins.count { it.type == t && (circuitId == null || it.circuitId == circuitId) }

        var pageNo = 1
        fun page(heading: String, circuitId: String?) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
            val c = page.canvas
            c.drawText("${project.name} · $heading", 24f, 34f, title)
            val t = ViewTransform.fit(project, planRect)
            c.save()
            c.clipRect(planRect)
            renderer.draw(c, project, t, circuitId, showGrid = false, width = W.toFloat(), height = H.toFloat())
            c.restore()

            // Legend on the right
            var y = 64f
            val x = W - 210f
            c.drawText(context.getString(R.string.pdf_legend), x, y, bold); y += 16f
            val shown = if (circuitId == null) project.circuits else project.circuits.filter { it.id == circuitId }
            for (circuit in shown) {
                swatch.color = circuit.color
                c.drawRect(x, y - 8f, x + 10f, y + 2f, swatch)
                c.drawText(circuit.name, x + 16f, y, bold); y += 12f
                val pts = project.pins.count { it.circuitId == circuit.id }
                c.drawText(
                    context.getString(R.string.circuit_summary, circuit.breakerA, circuit.cable, pts, project.cableLength(circuit.id)),
                    x + 16f, y, small,
                ); y += 16f
                if (y > H - 80f) break
            }
            y = H - 56f
            c.drawText(
                context.getString(
                    R.string.pdf_totals,
                    count(PinType.SOCKET, circuitId), count(PinType.SWITCH, circuitId),
                    count(PinType.LIGHT, circuitId), count(PinType.JUNCTION_BOX, circuitId),
                ),
                x, y, small,
            )
            c.drawText(context.getString(R.string.ceiling_height) + ": %.2f".format(project.ceilingHeightM), x, y + 12f, small)
            val note = context.getString(R.string.pdf_cable_note)
            // Wrap the note in two lines.
            val cut = note.lastIndexOf(' ', note.length / 2).coerceAtLeast(1)
            c.drawText(note.substring(0, cut), x, y + 26f, small)
            c.drawText(note.substring(cut + 1), x, y + 37f, small)
            doc.finishPage(page)
        }

        page(context.getString(R.string.pdf_all), null)
        project.circuits.forEach { page(it.name, it.id) }

        // Single-line diagram of the board
        run {
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
            val c = pg.canvas
            c.drawText(context.getString(R.string.schematic_title, project.name), 24f, 34f, title)
            val sch = SchematicRenderer(context)
            val b = sch.bounds(project)
            val area = RectF(24f, 50f, W - 24f, H - 24f)
            val s = minOf(area.width() / b.width(), area.height() / b.height(), 1.6f)
            c.save()
            c.translate(area.left + (area.width() - b.width() * s) / 2f, area.top)
            c.scale(s, s)
            sch.draw(c, project)
            c.restore()
            doc.finishPage(pg)
        }

        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val safe = project.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "plan" }
        val file = File(dir, "$safe.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_pdf)))
    }
}
