package com.electricion.app.ar

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PointF
import android.view.View

/** Draws the aiming cross, measured corners and wall lengths over the camera image. */
class MeasureOverlay(context: Context) : View(context) {
    private val d = resources.displayMetrics.density

    @Volatile private var corners: List<PointF?> = emptyList()
    @Volatile private var lengths: List<Float> = emptyList()
    @Volatile private var aim: PointF? = null
    @Volatile private var aimOnSurface = false

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt(); strokeWidth = 4 * d; style = Paint.Style.STROKE }
    private val live = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); strokeWidth = 3 * d; style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10 * d, 8 * d), 0f)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 16 * d; textAlign = Paint.Align.CENTER; isFakeBoldText = true
        setShadowLayer(4 * d, 0f, 0f, 0xFF000000.toInt())
    }
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3 * d; style = Paint.Style.STROKE }

    fun update(corners: List<PointF?>, lengths: List<Float>, aim: PointF?, aimOnSurface: Boolean) {
        this.corners = corners
        this.lengths = lengths
        this.aim = aim
        this.aimOnSurface = aimOnSurface
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val cs = corners
        val ls = lengths
        for (i in 0 until cs.size - 1) {
            val a = cs[i] ?: continue
            val b = cs[i + 1] ?: continue
            canvas.drawLine(a.x, a.y, b.x, b.y, line)
            ls.getOrNull(i)?.let { canvas.drawText("%.2f m".format(it), (a.x + b.x) / 2, (a.y + b.y) / 2 - 8 * d, text) }
        }
        cs.forEach { p -> p?.let { canvas.drawCircle(it.x, it.y, 7 * d, dot) } }
        val last = cs.lastOrNull()
        val a = aim
        if (last != null && a != null) canvas.drawLine(last.x, last.y, a.x, a.y, live)

        val cx = width / 2f
        val cy = height / 2f
        val r = 18 * d
        cross.color = if (aimOnSurface) 0xFF4CAF50.toInt() else 0xFFF44336.toInt()
        canvas.drawCircle(cx, cy, r, cross)
        canvas.drawLine(cx - r * 1.6f, cy, cx + r * 1.6f, cy, cross)
        canvas.drawLine(cx, cy - r * 1.6f, cx, cy + r * 1.6f, cross)
    }
}
