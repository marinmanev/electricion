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
import com.electricion.app.ui.CabinetRenderer
import com.electricion.app.ui.BoardWiringRenderer
import com.electricion.app.ui.ConnectionRenderer
import com.electricion.app.ui.ViewTransform
import com.electricion.app.ui.cableReportLines
import java.io.File
import java.io.OutputStream

/**
 * Exports the project to PDF. Every page fits its drawing to the page size, so any paper works
 * (A4 landscape by default; printing passes the printer's paper size).
 */
object PdfExporter {
    fun export(context: Context, project: Project): File {
        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val file = File(dir, "${safeName(project)}.pdf")
        file.outputStream().use { write(context, project, it) }
        return file
    }

    fun safeName(project: Project) = project.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "plan" }

    /** Writes the PDF with pages of [W] x [H] points (1/72 inch). */
    fun write(context: Context, project: Project, out: OutputStream, W: Int = 842, H: Int = 595) {
        val doc = PdfDocument()
        val renderer = PlanRenderer(density = 0.9f, context = context)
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
            val note = context.getString(R.string.pdf_cable_note, project.cableRunBelowCeilingM, project.cableReservePct)
            // Wrap the note in two lines.
            val cut = note.lastIndexOf(' ', note.length / 2).coerceAtLeast(1)
            c.drawText(note.substring(0, cut), x, y + 26f, small)
            c.drawText(note.substring(cut + 1), x, y + 37f, small)
            doc.finishPage(page)
        }

        page(context.getString(R.string.pdf_all), null)
        project.circuits.forEach { page(it.name, it.id) }

        // Cable lengths, segment by segment, with the summary
        run {
            val lines = project.cableReportLines(context)
            val lineH = 12f
            val perPage = ((H - 70f) / lineH).toInt().coerceAtLeast(10)
            lines.chunked(perPage).forEach { chunk ->
                val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
                val c = pg.canvas
                c.drawText("${project.name} · ${context.getString(R.string.cables_title)}", 24f, 34f, title)
                var y = 56f
                chunk.forEach { (line, isBold) ->
                    c.drawText(line, 24f, y, if (isBold) bold else small)
                    y += lineH
                }
                doc.finishPage(pg)
            }
        }

        // Board front view
        run {
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
            val c = pg.canvas
            c.drawText(project.name, 24f, 34f, title)
            val cab = CabinetRenderer(context)
            val b = cab.bounds(project)
            val area = RectF(24f, 50f, W - 24f, H - 24f)
            val s = minOf(area.width() / b.width(), area.height() / b.height(), 1.5f)
            c.save()
            c.translate(area.left + (area.width() - b.width() * s) / 2f, area.top)
            c.scale(s, s)
            cab.draw(c, project)
            c.restore()
            doc.finishPage(pg)
        }

        // Connection diagram of every point, four per page
        run {
            val conn = ConnectionRenderer(context)
            val points = project.pins.filter { it.type != PinType.PANEL && it.circuitId != null }
            val cellW = (W - 48f) / 2f
            val cellH = (H - 70f) / 2f
            val s = minOf(cellW / ConnectionRenderer.WIDTH, cellH / ConnectionRenderer.HEIGHT)
            points.chunked(4).forEach { group ->
                val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
                val c = pg.canvas
                c.drawText("${project.name} · ${context.getString(R.string.pdf_connections)}", 24f, 34f, title)
                group.forEachIndexed { k, pin ->
                    val x = 24f + (k % 2) * cellW
                    val y = 50f + (k / 2) * cellH
                    val circuitName = project.circuits.find { it.id == pin.circuitId }?.name.orEmpty()
                    c.save()
                    c.translate(x, y)
                    c.scale(s, s)
                    conn.draw(c, project, pin)
                    c.restore()
                    c.drawText(circuitName, x + 4f, y + 12f, small)
                }
                doc.finishPage(pg)
            }
        }

        // Full board wiring schematic
        run {
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo++).create())
            val c = pg.canvas
            c.drawText(project.name, 24f, 34f, title)
            val bw = BoardWiringRenderer(context)
            val b = bw.bounds(project)
            val area = RectF(24f, 44f, W - 24f, H - 20f)
            val s = minOf(area.width() / b.width(), area.height() / b.height(), 1.5f)
            c.save()
            c.translate(area.left + (area.width() - b.width() * s) / 2f, area.top)
            c.scale(s, s)
            bw.draw(c, project)
            c.restore()
            doc.finishPage(pg)
        }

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

        doc.writeTo(out)
        doc.close()
    }

    fun share(context: Context, file: File, mime: String = "application/pdf") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_pdf)))
    }
}
