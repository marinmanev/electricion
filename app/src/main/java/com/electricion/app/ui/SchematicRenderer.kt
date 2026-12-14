package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.electricion.app.R
import com.electricion.app.geo.cableLength
import com.electricion.app.model.Circuit
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import kotlin.math.max

/**
 * Draws a single-line diagram of the distribution board, made from the project's circuits:
 * supply → main switch → busbar → (RCD → sub-busbar) → one breaker and outgoing cable per circuit.
 * Sizes are in drawing units; the caller scales the canvas to fit.
 */
class SchematicRenderer(private val context: Context) {
    companion object {
        private const val COL = 130f
        private const val LEFT = 40f
        private const val TOP_TEXT = 30f
        private const val MAIN_Y1 = 60f
        private const val MAIN_Y2 = 110f
        private const val BUS_Y = 140f
        private const val RCD_Y1 = 170f
        private const val RCD_Y2 = 220f
        private const val SUB_BUS_Y = 260f
        private const val MCB_Y1 = 290f
        private const val MCB_Y2 = 340f
        private const val CABLE_END = 420f
        private const val LABEL_Y = 440f
    }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); strokeWidth = 2f; style = Paint.Style.STROKE }
    private val bus = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); strokeWidth = 5f }
    private val cable = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3f }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 12f }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 13f; isFakeBoldText = true }
    private val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 12f; textAlign = Paint.Align.CENTER }
    private val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); textSize = 13f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }

    private fun direct(p: Project) = p.circuits.filter { !it.rcd }
    private fun onRcd(p: Project) = p.circuits.filter { it.rcd }

    /** The drawing's size in drawing units. */
    fun bounds(p: Project): RectF {
        val cols = max(p.circuits.size, 1) + if (onRcd(p).isNotEmpty() && direct(p).isNotEmpty()) 1 else 0
        return RectF(0f, 0f, LEFT * 2 + max(cols, 3) * COL, LABEL_Y + 90f)
    }

    fun draw(c: Canvas, p: Project) {
        val b = bounds(p)
        val busStart = LEFT
        val busEnd = b.right - LEFT
        val mainX = LEFT + COL / 2f

        // Supply and main switch
        c.drawText(context.getString(R.string.supply), mainX + 14f, TOP_TEXT, bold)
        c.drawLine(mainX, TOP_TEXT + 6f, mainX, MAIN_Y1, line)
        switchSymbol(c, mainX, MAIN_Y1, MAIN_Y2, breaker = false)
        c.drawText(context.getString(R.string.main_switch, p.mainSwitchA), mainX + 18f, (MAIN_Y1 + MAIN_Y2) / 2f + 4f, text)
        c.drawLine(mainX, MAIN_Y2, mainX, BUS_Y, line)
        c.drawLine(busStart, BUS_Y, busEnd, BUS_Y, bus)

        if (p.circuits.isEmpty()) {
            c.drawText(context.getString(R.string.no_circuits_yet), busStart, BUS_Y + 40f, text)
            return
        }

        var x = LEFT + COL / 2f
        // Circuits fed straight from the busbar
        for (circuit in direct(p)) {
            c.drawLine(x, BUS_Y, x, MCB_Y1, line)
            outgoing(c, p, circuit, x)
            x += COL
        }
        // Circuits behind the RCD
        val rcdList = onRcd(p)
        if (rcdList.isNotEmpty()) {
            if (direct(p).isNotEmpty()) x += COL / 2f
            val first = x
            val last = x + (rcdList.size - 1) * COL
            val rcdX = (first + last) / 2f
            c.drawLine(rcdX, BUS_Y, rcdX, RCD_Y1, line)
            switchSymbol(c, rcdX, RCD_Y1, RCD_Y2, breaker = false)
            // Residual current sensor: a ring round the conductor.
            c.drawOval(RectF(rcdX - 14f, RCD_Y2 + 4f, rcdX + 14f, RCD_Y2 + 16f), line)
            c.drawText(context.getString(R.string.rcd_label, p.mainSwitchA), rcdX + 18f, (RCD_Y1 + RCD_Y2) / 2f + 4f, text)
            c.drawText("ΔI", rcdX + 18f, RCD_Y2 + 15f, text)
            c.drawLine(rcdX, RCD_Y2, rcdX, SUB_BUS_Y, line)
            c.drawLine(first - 20f, SUB_BUS_Y, last + 20f, SUB_BUS_Y, bus)
            for (circuit in rcdList) {
                c.drawLine(x, SUB_BUS_Y, x, MCB_Y1, line)
                outgoing(c, p, circuit, x)
                x += COL
            }
        }
    }

    /** Breaker, outgoing cable with conductor ticks, and the circuit's labels. */
    private fun outgoing(c: Canvas, p: Project, circuit: Circuit, x: Float) {
        switchSymbol(c, x, MCB_Y1, MCB_Y2, breaker = true)
        c.drawText("C${circuit.breakerA}", x + 14f, (MCB_Y1 + MCB_Y2) / 2f + 4f, bold)
        cable.color = circuit.color
        c.drawLine(x, MCB_Y2, x, CABLE_END, cable)
        // Number of conductors as short ticks across the cable (single-line convention).
        val conductors = circuit.cable.trim().takeWhile { it.isDigit() }.toIntOrNull()?.coerceIn(1, 5) ?: 3
        val midY = (MCB_Y2 + CABLE_END) / 2f
        for (k in 0 until conductors) {
            val y = midY - (conductors - 1) * 4f + k * 8f
            c.drawLine(x - 7f, y + 4f, x + 7f, y - 4f, line)
        }
        // Arrow to the load
        c.drawLine(x, CABLE_END, x - 6f, CABLE_END - 9f, cable)
        c.drawLine(x, CABLE_END, x + 6f, CABLE_END - 9f, cable)

        val count = { t: PinType -> p.pins.count { it.circuitId == circuit.id && it.type == t } }
        var y = LABEL_Y
        c.drawText(circuit.name, x, y, centerBold); y += 15f
        c.drawText(circuit.cable, x, y, center); y += 14f
        c.drawText("~%.1f m".format(p.cableLength(circuit.id)), x, y, center); y += 14f
        val counts = context.getString(R.string.counts_short, count(PinType.SOCKET), count(PinType.SWITCH), count(PinType.LIGHT))
        // Split the counts in two lines so columns don't overlap.
        val parts = counts.split(", ")
        c.drawText(parts.take(2).joinToString(", "), x, y, center); y += 14f
        if (parts.size > 2) c.drawText(parts.drop(2).joinToString(", "), x, y, center)
    }

    /** Switch contact: an open blade between two terminals. With [breaker] a cross marks it as a circuit breaker. */
    private fun switchSymbol(c: Canvas, x: Float, y1: Float, y2: Float, breaker: Boolean) {
        val top = y1 + 10f
        val bottom = y2 - 6f
        c.drawLine(x, y1, x, top, line)
        c.drawLine(x, bottom, x, y2, line)
        c.drawLine(x, bottom, x - 13f, top + 2f, line)
        if (breaker) {
            c.drawLine(x - 5f, top - 5f, x + 5f, top + 5f, line)
            c.drawLine(x - 5f, top + 5f, x + 5f, top - 5f, line)
        } else {
            c.drawLine(x - 6f, top, x + 6f, top, line)
        }
    }
}
