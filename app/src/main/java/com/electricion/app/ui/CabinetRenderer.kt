package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.electricion.app.R
import com.electricion.app.model.Project
import kotlin.math.ceil
import kotlin.math.max

/**
 * Front view of the distribution board: devices on DIN rails, 12 modules per row.
 * Main switch and RCD take 2 modules each, each circuit breaker takes 1.
 */
class CabinetRenderer(private val context: Context) {
    companion object {
        private const val MOD = 36f
        private const val PER_ROW = 12
        private const val PAD = 30f
        private const val HEADER = 56f
        private const val ROW_H = 175f
        private const val DEV_H = 110f
    }

    private class Device(val modules: Int, val top: String, val caption: String, val color: Int?)

    private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F5.toInt() }
    private val boxLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF546E7A.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f }
    private val rail = Paint().apply { color = 0xFFB0BEC5.toInt() }
    private val dev = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val devLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF37474F.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val toggle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt() }
    private val strip = Paint()
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 10f; textAlign = Paint.Align.CENTER }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); textSize = 11f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 15f; isFakeBoldText = true }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF455A64.toInt(); textSize = 11f }

    private fun devices(p: Project): List<Device> {
        val list = mutableListOf(Device(2, "${p.mainSwitchA}A", context.getString(R.string.main_switch, p.mainSwitchA), null))
        p.circuits.filter { !it.rcd }.forEach { list += Device(1, "C${it.breakerA}", it.name, it.color) }
        val rcd = p.circuits.filter { it.rcd }
        if (rcd.isNotEmpty()) {
            list += Device(2, "30mA", context.getString(R.string.rcd_label, p.mainSwitchA), null)
            rcd.forEach { list += Device(1, "C${it.breakerA}", it.name, it.color) }
        }
        return list
    }

    private fun modules(p: Project) = devices(p).sumOf { it.modules }

    fun bounds(p: Project): RectF {
        val rows = max(1, ceil(modules(p) / PER_ROW.toFloat()).toInt())
        return RectF(0f, 0f, PAD * 2 + PER_ROW * MOD, HEADER + rows * ROW_H + PAD)
    }

    fun draw(c: Canvas, p: Project) {
        val b = bounds(p)
        val mods = modules(p)
        val rows = max(1, ceil(mods / PER_ROW.toFloat()).toInt())
        c.drawText(context.getString(R.string.board_front), PAD, 22f, title)
        c.drawText(context.getString(R.string.board_modules, mods, rows * PER_ROW), PAD, 40f, text)

        val enc = RectF(PAD - 12f, HEADER - 8f, b.right - PAD + 12f, b.bottom - PAD + 12f)
        c.drawRoundRect(enc, 10f, 10f, box)
        c.drawRoundRect(enc, 10f, 10f, boxLine)

        // Lay devices out row by row; a device never splits across rows.
        var row = 0
        var col = 0
        for (d in devices(p)) {
            if (col + d.modules > PER_ROW) { row++; col = 0 }
            val top = HEADER + row * ROW_H + 10f
            if (col == 0) c.drawRect(PAD - 4f, top + DEV_H / 2f - 8f, b.right - PAD + 4f, top + DEV_H / 2f + 8f, rail)
            val x = PAD + col * MOD
            val r = RectF(x + 1f, top, x + d.modules * MOD - 1f, top + DEV_H)
            c.drawRoundRect(r, 4f, 4f, dev)
            c.drawRoundRect(r, 4f, 4f, devLine)
            c.drawText(d.top, r.centerX(), top + 16f, bold)
            // Toggle lever
            c.drawRoundRect(RectF(r.centerX() - 7f, top + 38f, r.centerX() + 7f, top + 70f), 3f, 3f, toggle)
            d.color?.let {
                strip.color = it
                c.drawRect(r.left + 3f, r.bottom - 12f, r.right - 3f, r.bottom - 4f, strip)
            }
            // Caption under the device, shortened to fit its width.
            var cap = d.caption
            val maxW = d.modules * MOD - 2f
            while (cap.length > 1 && small.measureText(cap) > maxW) cap = cap.dropLast(1)
            if (cap != d.caption && cap.length > 1) cap = cap.dropLast(1) + "…"
            c.drawText(cap, r.centerX(), r.bottom + 14f, small)
            col += d.modules
        }
    }
}
