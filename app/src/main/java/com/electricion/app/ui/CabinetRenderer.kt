package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.electricion.app.R
import com.electricion.app.model.DeviceKind
import com.electricion.app.model.PanelLayout
import com.electricion.app.model.Project
import com.electricion.app.model.modules
import kotlin.math.max

/**
 * Front view of the distribution board: devices on DIN rails in 18 mm modules,
 * from the panel builder (or generated from the circuits), with a bill of materials below.
 */
class CabinetRenderer(private val context: Context) {
    companion object {
        private const val MOD = 36f
        private const val PAD = 30f
        private const val HEADER = 56f
        private const val ROW_H = 175f
        private const val DEV_H = 110f
        private const val BOM_LINE = 15f
    }

    private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F5.toInt() }
    private val boxLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF546E7A.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f }
    private val rail = Paint().apply { color = 0xFFB0BEC5.toInt() }
    private val dev = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val devLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF37474F.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f }
    private val selLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB300.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f }
    private val overLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f }
    private val toggle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt() }
    private val blankFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E0.toInt() }
    private val strip = Paint()
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 10f; textAlign = Paint.Align.CENTER }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); textSize = 10f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 15f; isFakeBoldText = true }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF455A64.toInt(); textSize = 11f }
    private val warn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt(); textSize = 11f; isFakeBoldText = true }

    private fun rowsOf(layout: PanelLayout) = max(layout.rows, (layout.devices.maxOfOrNull { it.row } ?: 0) + 1)

    private fun width(layout: PanelLayout): Float {
        val widest = (0 until rowsOf(layout)).maxOfOrNull { r -> layout.devices.filter { it.row == r }.sumOf { it.modules() } } ?: 0
        return PAD * 2 + max(layout.modulesPerRow, widest) * MOD
    }

    /** Where each device is drawn, for tapping. */
    fun deviceRects(p: Project): List<Pair<String, RectF>> {
        val layout = p.effectivePanel(context)
        val out = mutableListOf<Pair<String, RectF>>()
        for (r in 0 until rowsOf(layout)) {
            var col = 0
            for (d in layout.devices.filter { it.row == r }) {
                val top = HEADER + r * ROW_H + 10f
                val x = PAD + col * MOD
                out += d.id to RectF(x + 1f, top, x + d.modules() * MOD - 1f, top + DEV_H)
                col += d.modules()
            }
        }
        return out
    }

    fun bounds(p: Project): RectF {
        val layout = p.effectivePanel(context)
        val bomLines = p.billOfMaterials(context).size + 2 + rowsOf(layout)
        return RectF(0f, 0f, width(layout), HEADER + rowsOf(layout) * ROW_H + PAD + bomLines * BOM_LINE + 10f)
    }

    fun draw(c: Canvas, p: Project, selectedId: String? = null) {
        val layout = p.effectivePanel(context)
        val rows = rowsOf(layout)
        val totalMods = layout.devices.sumOf { it.modules() }
        val railRight = PAD + layout.modulesPerRow * MOD
        c.drawText(context.getString(R.string.board_front), PAD, 22f, title)
        c.drawText(context.getString(R.string.board_modules, totalMods, rows * layout.modulesPerRow), PAD, 40f, text)

        val encBottom = HEADER + rows * ROW_H + 2f
        val enc = RectF(PAD - 12f, HEADER - 8f, railRight + 12f, encBottom)
        c.drawRoundRect(enc, 10f, 10f, box)
        c.drawRoundRect(enc, 10f, 10f, boxLine)

        val byId = layout.devices.associateBy { it.id }
        for (r in 0 until rows) {
            val top = HEADER + r * ROW_H + 10f
            c.drawRect(PAD - 4f, top + DEV_H / 2f - 8f, railRight + 4f, top + DEV_H / 2f + 8f, rail)
        }
        for ((id, rect) in deviceRects(p)) {
            val d = byId[id] ?: continue
            if (d.kind == DeviceKind.BLANK) {
                c.drawRoundRect(rect, 4f, 4f, blankFill)
                c.drawRoundRect(rect, 4f, 4f, devLine)
            } else {
                c.drawRoundRect(rect, 4f, 4f, dev)
                c.drawRoundRect(rect, 4f, 4f, devLine)
                c.drawText(deviceMarking(d), rect.centerX(), rect.top + 16f, bold)
                when (d.kind) {
                    DeviceKind.N_BAR, DeviceKind.PE_BAR -> {
                        // Row of terminal screws
                        val n = d.modules() * 3
                        for (k in 0 until n) {
                            val x = rect.left + 6f + k * (rect.width() - 12f) / (n - 1).coerceAtLeast(1)
                            c.drawCircle(x, rect.centerY(), 3.5f, toggle)
                        }
                        strip.color = if (d.kind == DeviceKind.N_BAR) 0xFF1E88E5.toInt() else 0xFF43A047.toInt()
                        c.drawRect(rect.left + 3f, rect.bottom - 12f, rect.right - 3f, rect.bottom - 4f, strip)
                    }
                    DeviceKind.ENERGY_METER -> {
                        c.drawRect(rect.left + 5f, rect.top + 28f, rect.right - 5f, rect.top + 48f, devLine)
                        c.drawText("00000", rect.centerX(), rect.top + 42f, small)
                    }
                    DeviceKind.DIN_SOCKET -> {
                        c.drawCircle(rect.centerX(), rect.top + 60f, 18f, devLine)
                        c.drawCircle(rect.centerX() - 7f, rect.top + 60f, 3f, toggle)
                        c.drawCircle(rect.centerX() + 7f, rect.top + 60f, 3f, toggle)
                    }
                    DeviceKind.PHASE_LAMPS -> {
                        strip.color = 0xFFFF7043.toInt()
                        c.drawCircle(rect.centerX(), rect.top + 55f, 7f, strip)
                    }
                    else -> {
                        // One toggle per pole group
                        val levers = if (d.modules() >= 4) 2 else 1
                        for (k in 0 until levers) {
                            val cx = rect.left + rect.width() * (k + 0.5f) / levers
                            c.drawRoundRect(RectF(cx - 7f, rect.top + 38f, cx + 7f, rect.top + 70f), 3f, 3f, toggle)
                        }
                        if (d.kind == DeviceKind.RCD || d.kind == DeviceKind.RCBO) c.drawText("T", rect.right - 9f, rect.top + 90f, bold)
                    }
                }
                p.circuits.find { it.id == d.circuitId }?.let {
                    strip.color = it.color
                    c.drawRect(rect.left + 3f, rect.bottom - 12f, rect.right - 3f, rect.bottom - 4f, strip)
                }
            }
            if (rect.right > railRight + 2f) c.drawRoundRect(rect, 4f, 4f, overLine)
            if (id == selectedId) c.drawRoundRect(RectF(rect.left - 3f, rect.top - 3f, rect.right + 3f, rect.bottom + 3f), 6f, 6f, selLine)
            // Caption under the device, shortened to fit its width.
            val full = p.deviceCaption(context, d)
            var cap = full
            val maxW = rect.width() + 2f
            while (cap.length > 1 && small.measureText(cap) > maxW) cap = cap.dropLast(1)
            if (cap != full && cap.length > 1) cap = cap.dropLast(1) + "…"
            c.drawText(cap, rect.centerX(), rect.bottom + 14f, small)
        }

        // Rows that are too full
        var y = encBottom + 18f
        for (r in 0 until rows) {
            val used = layout.devices.filter { it.row == r }.sumOf { it.modules() }
            if (used > layout.modulesPerRow) {
                c.drawText(context.getString(R.string.row_overflow, r + 1, used - layout.modulesPerRow), PAD, y, warn)
                y += BOM_LINE
            }
        }
        // Bill of materials
        c.drawText(context.getString(R.string.bom), PAD, y, title); y += BOM_LINE + 2f
        for (line in p.billOfMaterials(context)) {
            c.drawText(line, PAD, y, text); y += BOM_LINE
        }
    }
}
