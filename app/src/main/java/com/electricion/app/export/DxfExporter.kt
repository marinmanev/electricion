package com.electricion.app.export

import android.content.Context
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.ui.CabinetRenderer
import com.electricion.app.ui.ConnectionRenderer
import com.electricion.app.ui.PlanRenderer
import com.electricion.app.ui.SchematicRenderer
import com.electricion.app.ui.ViewTransform
import java.io.File

/**
 * Exports everything to one DXF file (millimetres):
 * the floor plan at real size, and to its right the board front view, the single-line diagram
 * and the connection diagram of every point, each on its own layer.
 */
object DxfExporter {
    /** Diagrams are drawn in screen units; this makes them a readable size next to the plan. */
    private const val DIAGRAM_SCALE = 10f

    fun export(context: Context, project: Project): File {
        val c = DxfCanvas()

        // Floor plan in millimetres: 1 m = 1000 units.
        c.layer = "PLAN"
        PlanRenderer(density = 20f, context = context).draw(c, project, ViewTransform(1000f, 0f, 0f), null, showGrid = false, width = 0f, height = 0f)

        val planRight = ((project.rooms.flatMap { r -> r.points.map { it.x } } + project.pins.map { it.x }).maxOrNull() ?: 0f) * 1000f
        val x0 = planRight + 3000f
        var y = 0f

        fun sheet(layer: String, height: Float, draw: () -> Unit) {
            c.layer = layer
            c.save()
            c.translate(x0, y)
            c.scale(DIAGRAM_SCALE, DIAGRAM_SCALE)
            draw()
            c.restore()
            y += height * DIAGRAM_SCALE + 1000f
        }

        val cabinet = CabinetRenderer(context)
        sheet("BOARD_FRONT", cabinet.bounds(project).height()) { cabinet.draw(c, project) }
        val single = SchematicRenderer(context)
        sheet("SINGLE_LINE", single.bounds(project).height()) { single.draw(c, project) }
        val wiring = com.electricion.app.ui.BoardWiringRenderer(context)
        sheet("BOARD_WIRING", wiring.bounds(project).height()) { wiring.draw(c, project) }

        val conn = ConnectionRenderer(context)
        val points = project.pins.filter { it.type != PinType.PANEL && it.circuitId != null }
        c.layer = "CONNECTIONS"
        points.chunked(3).forEach { row ->
            row.forEachIndexed { k, pin ->
                c.save()
                c.translate(x0 + k * (ConnectionRenderer.WIDTH + 40f) * DIAGRAM_SCALE, y)
                c.scale(DIAGRAM_SCALE, DIAGRAM_SCALE)
                conn.draw(c, project, pin)
                c.restore()
            }
            y += (ConnectionRenderer.HEIGHT + 40f) * DIAGRAM_SCALE
        }

        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val file = File(dir, "${PdfExporter.safeName(project)}.dxf")
        file.writeText(c.document())
        return file
    }
}
