package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import com.electricion.app.R
import com.electricion.app.geo.cableLength
import com.electricion.app.model.Circuit
import com.electricion.app.model.PinType
import com.electricion.app.model.Project

/**
 * Full wiring schematic of the distribution board with L, N and PE drawn separately:
 * supply → 2-pole main switch → L and N buses → (2-pole RCD → its own L and N buses) →
 * one breaker per circuit on L → outgoing terminals L/N/PE, with the names of the points each circuit feeds.
 */
class BoardWiringRenderer(private val context: Context) {
    companion object {
        private const val COL = 120f
        private const val L_BUS = 140f
        private const val N_BUS = 160f
        private const val MCB1_TOP = 200f
        private const val RCD_TOP = 190f
        private const val RCD_L_BUS = 290f
        private const val RCD_N_BUS = 310f
        private const val MCB2_TOP = 340f
        private const val MCB_H = 50f
        private const val PE_BAR = 440f
        private const val TERM_Y = 480f
        private const val LABEL_Y = 505f
        private const val LINE = 14f
    }

    private val lPaint = wire(ConnectionRenderer.L)
    private val nPaint = wire(ConnectionRenderer.N)
    private val pePaint = wire(ConnectionRenderer.PE)
    private val peStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0xFFFDD835.toInt(); pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = 0xFF263238.toInt() }
    private val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0xFF263238.toInt(); pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 11f }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 12f; isFakeBoldText = true }
    private val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 11f; textAlign = Paint.Align.CENTER }
    private val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); textSize = 12f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 15f; isFakeBoldText = true }

    private fun wire(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 2.5f; style = Paint.Style.STROKE }

    private fun direct(p: Project) = p.circuits.filter { !it.rcd }
    private fun onRcd(p: Project) = p.circuits.filter { it.rcd }

    private fun pointNames(p: Project, c: Circuit): List<String> =
        p.pins.filter { it.circuitId == c.id && it.type != PinType.PANEL }.map { p.labelOf(context, it) }

    private fun layout(p: Project): Triple<List<Float>, Float?, List<Float>> {
        var x = 170f
        val d = direct(p).map { val v = x; x += COL; v }
        val r = onRcd(p)
        if (r.isEmpty()) return Triple(d, null, emptyList())
        val rcdX = x
        x += 70f
        val rc = r.map { val v = x; x += COL; v }
        return Triple(d, rcdX, rc)
    }

    fun bounds(p: Project): RectF {
        val (d, _, rc) = layout(p)
        val right = ((d + rc).maxOrNull() ?: 170f) + COL
        val names = p.circuits.maxOfOrNull { pointNames(p, it).size } ?: 0
        // Names are listed three per line under each circuit.
        val lines = 3 + (names + 2) / 3
        return RectF(0f, 0f, maxOf(right, 520f), LABEL_Y + lines * LINE + 20f)
    }

    fun draw(c: Canvas, p: Project) {
        val b = bounds(p)
        val (dXs, rcdX, rXs) = layout(p)
        val busEnd = b.right - 30f

        c.drawText(context.getString(R.string.board_wiring), 20f, 22f, title)
        c.drawText(context.getString(R.string.supply), 20f, 40f, text)

        // Supply: L, N, PE coming in at the left.
        val lx = 40f
        val nx = 60f
        val pex = 80f
        c.drawLine(lx, 50f, lx, 70f, lPaint)
        c.drawLine(nx, 50f, nx, 70f, nPaint)
        drawPe(c, pex, 50f, pex, PE_BAR)
        c.drawText("L", lx - 4f, 48f, text); c.drawText("N", nx - 4f, 48f, text); c.drawText("PE", pex - 6f, 48f, text)

        // 2-pole main switch
        contact(c, lx, 70f, 110f, lPaint)
        contact(c, nx, 70f, 110f, nPaint)
        c.drawLine(lx - 8f, 88f, nx + 4f, 88f, dash)
        c.drawText(context.getString(R.string.main_switch, p.mainSwitchA), pex + 14f, 95f, bold)
        c.drawLine(lx, 110f, lx, L_BUS, lPaint)
        c.drawLine(nx, 110f, nx, N_BUS, nPaint)
        val directEnd = if (rcdX != null) rcdX + 14f else (dXs.maxOrNull()?.plus(20f) ?: 200f)
        c.drawLine(lx, L_BUS, directEnd, L_BUS, lPaint)
        c.drawLine(nx, N_BUS, directEnd + 14f, N_BUS, nPaint)
        c.drawText(context.getString(R.string.n_bar), nx + 4f, N_BUS + 12f, text)

        // PE bar along the bottom
        drawPe(c, pex, PE_BAR, busEnd, PE_BAR)
        c.drawText(context.getString(R.string.pe_bar), pex + 4f, PE_BAR - 6f, text)

        if (p.circuits.isEmpty()) {
            c.drawText(context.getString(R.string.no_circuits_yet), 170f, 250f, text)
            return
        }

        direct(p).forEachIndexed { i, circuit -> outgoing(c, p, circuit, dXs[i], L_BUS, N_BUS, MCB1_TOP) }

        if (rcdX != null) {
            // 2-pole RCD fed from the main buses, with its own L and N buses.
            c.drawCircle(rcdX, L_BUS, 3.5f, dot)
            c.drawCircle(rcdX + 14f, N_BUS, 3.5f, dot)
            c.drawLine(rcdX, L_BUS, rcdX, RCD_TOP, lPaint)
            c.drawLine(rcdX + 14f, N_BUS, rcdX + 14f, RCD_TOP, nPaint)
            val box = RectF(rcdX - 14f, RCD_TOP, rcdX + 28f, RCD_TOP + 70f)
            c.drawRect(box, fill)
            c.drawRect(box, outline)
            contact(c, rcdX, RCD_TOP + 6f, RCD_TOP + 40f, lPaint)
            contact(c, rcdX + 14f, RCD_TOP + 6f, RCD_TOP + 40f, nPaint)
            c.drawOval(RectF(rcdX - 8f, RCD_TOP + 46f, rcdX + 22f, RCD_TOP + 60f), outline)
            c.drawText("ΔI 30mA", rcdX + 32f, RCD_TOP + 40f, bold)
            c.drawText(context.getString(R.string.rcd_label, p.mainSwitchA), rcdX + 32f, RCD_TOP + 56f, text)
            c.drawLine(rcdX, RCD_TOP + 70f, rcdX, RCD_L_BUS, lPaint)
            c.drawLine(rcdX + 14f, RCD_TOP + 70f, rcdX + 14f, RCD_N_BUS, nPaint)
            val end = (rXs.maxOrNull() ?: rcdX) + 20f
            c.drawLine(rcdX, RCD_L_BUS, end, RCD_L_BUS, lPaint)
            c.drawLine(rcdX + 14f, RCD_N_BUS, end + 14f, RCD_N_BUS, nPaint)
            onRcd(p).forEachIndexed { i, circuit -> outgoing(c, p, circuit, rXs[i], RCD_L_BUS, RCD_N_BUS, MCB2_TOP) }
        }
    }

    /** One circuit: breaker on L, then L, N and PE to the outgoing terminals, and its labels. */
    private fun outgoing(c: Canvas, p: Project, circuit: Circuit, x: Float, lBus: Float, nBus: Float, mcbTop: Float) {
        val nX = x + 16f
        val peX = x + 32f
        c.drawCircle(x, lBus, 3.5f, dot)
        c.drawCircle(nX, nBus, 3.5f, dot)
        c.drawLine(x, lBus, x, mcbTop, lPaint)
        // Breaker: contact with a cross, in a box
        val box = RectF(x - 10f, mcbTop, x + 10f, mcbTop + MCB_H)
        c.drawRect(box, fill)
        c.drawRect(box, outline)
        contact(c, x, mcbTop + 4f, mcbTop + MCB_H - 4f, lPaint)
        c.drawLine(x - 4f, mcbTop + 12f, x + 4f, mcbTop + 20f, outline)
        c.drawLine(x - 4f, mcbTop + 20f, x + 4f, mcbTop + 12f, outline)
        c.drawText("C${circuit.breakerA}", x - 12f, mcbTop - 4f, bold)
        c.drawLine(x, mcbTop + MCB_H, x, TERM_Y, lPaint)
        c.drawLine(nX, nBus, nX, TERM_Y, nPaint)
        c.drawCircle(peX, PE_BAR, 3.5f, dot)
        drawPe(c, peX, PE_BAR, peX, TERM_Y)
        // Outgoing terminals
        for ((tx, lab) in listOf(x to "L", nX to "N", peX to "PE")) {
            c.drawCircle(tx, TERM_Y, 5f, fill)
            c.drawCircle(tx, TERM_Y, 5f, outline)
            c.drawText(lab, tx, TERM_Y + 17f, center)
        }
        // Colour mark and labels
        val mid = x + 16f
        val mark = Paint().apply { color = circuit.color }
        c.drawRect(mid - 40f, TERM_Y + 22f, mid + 40f, TERM_Y + 26f, mark)
        var y = LABEL_Y + 22f
        c.drawText(circuit.name, mid, y, centerBold); y += LINE
        c.drawText("${circuit.cable} · ~%.1f m".format(p.cableLength(circuit.id)), mid, y, center); y += LINE
        pointNames(p, circuit).chunked(3).forEach { row ->
            c.drawText(row.joinToString(", "), mid, y, center); y += LINE
        }
    }

    /** Open switch contact on a vertical conductor. */
    private fun contact(c: Canvas, x: Float, y1: Float, y2: Float, paint: Paint) {
        val top = y1 + 8f
        val bottom = y2 - 6f
        c.drawLine(x, y1, x, top, paint)
        c.drawLine(x, bottom, x, y2, paint)
        c.drawLine(x, bottom, x - 9f, top + 2f, paint)
        c.drawLine(x - 4f, top, x + 4f, top, paint)
    }

    private fun drawPe(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
        c.drawLine(x1, y1, x2, y2, pePaint)
        c.drawLine(x1, y1, x2, y2, peStripe)
    }
}
