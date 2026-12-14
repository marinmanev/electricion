package com.electricion.app.export

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * A Canvas that records drawing as DXF entities (lines, circles, text) instead of pixels.
 * The same renderers that draw the screen and the PDF draw into it, so every view can be exported to CAD.
 * Y is flipped because DXF's Y axis points up.
 */
class DxfCanvas : Canvas() {
    private val out = StringBuilder()
    private var matrix = Matrix()
    private val stack = ArrayDeque<Matrix>()

    /** Layer that new entities go on. */
    var layer: String = "0"
    val layers = linkedSetOf("0")

    private fun map(x: Float, y: Float): Pair<Float, Float> {
        val p = floatArrayOf(x, y)
        matrix.mapPoints(p)
        return p[0] to p[1]
    }

    private fun scaleOf(): Float = matrix.mapRadius(1f)

    // ---- transforms ----
    override fun save(): Int {
        stack.addLast(Matrix(matrix)); return stack.size
    }

    override fun restore() {
        stack.removeLastOrNull()?.let { matrix = it }
    }

    override fun translate(dx: Float, dy: Float) {
        matrix.preTranslate(dx, dy)
    }

    override fun scale(sx: Float, sy: Float) {
        matrix.preScale(sx, sy)
    }

    override fun clipRect(rect: RectF): Boolean = true
    override fun clipRect(left: Float, top: Float, right: Float, bottom: Float): Boolean = true

    // ---- entities ----
    /** Light filled shapes are backgrounds (room fill, label boxes); CAD doesn't need them. */
    private fun skip(paint: Paint): Boolean {
        val c = paint.color
        val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
        // White strokes are erasers (e.g. the gap a door makes in a wall).
        if (r > 240 && g > 240 && b > 240) return true
        if (paint.style != Paint.Style.FILL) return false
        return (r > 200 && g > 200 && b > 200) || ((c ushr 24) and 0xFF) < 40
    }

    private fun header(type: String, paint: Paint) {
        layers += layer
        out.append("0\n").append(type).append("\n8\n").append(layer).append("\n62\n").append(aci(paint.color)).append("\n")
    }

    private fun num(code: Int, v: Float) {
        out.append(code).append("\n").append("%.4f".format(java.util.Locale.US, v)).append("\n")
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float, paint: Paint) {
        if (skip(paint)) return
        val (ax, ay) = map(x1, y1)
        val (bx, by) = map(x2, y2)
        if (abs(ax - bx) < 1e-4f && abs(ay - by) < 1e-4f) return
        header("LINE", paint)
        num(10, ax); num(20, -ay); num(30, 0f)
        num(11, bx); num(21, -by); num(31, 0f)
    }

    override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) = line(startX, startY, stopX, stopY, paint)

    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        line(left, top, right, top, paint); line(right, top, right, bottom, paint)
        line(right, bottom, left, bottom, paint); line(left, bottom, left, top, paint)
    }

    override fun drawRect(r: RectF, paint: Paint) = drawRect(r.left, r.top, r.right, r.bottom, paint)

    override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) = drawRect(rect, paint)

    override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
        if (skip(paint)) return
        val (x, y) = map(cx, cy)
        header("CIRCLE", paint)
        num(10, x); num(20, -y); num(30, 0f); num(40, radius * scaleOf())
    }

    override fun drawOval(oval: RectF, paint: Paint) {
        // Approximate the ellipse with short lines.
        val cx = oval.centerX(); val cy = oval.centerY()
        val rx = oval.width() / 2f; val ry = oval.height() / 2f
        val n = 24
        for (i in 0 until n) {
            val a0 = 2 * Math.PI * i / n
            val a1 = 2 * Math.PI * (i + 1) / n
            line(cx + rx * cos(a0).toFloat(), cy + ry * sin(a0).toFloat(), cx + rx * cos(a1).toFloat(), cy + ry * sin(a1).toFloat(), paint)
        }
    }

    override fun drawArc(oval: RectF, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) {
        val cx = oval.centerX(); val cy = oval.centerY()
        val rx = oval.width() / 2f; val ry = oval.height() / 2f
        val n = 12
        for (i in 0 until n) {
            val a0 = Math.toRadians((startAngle + sweepAngle * i / n).toDouble())
            val a1 = Math.toRadians((startAngle + sweepAngle * (i + 1) / n).toDouble())
            line(cx + rx * cos(a0).toFloat(), cy + ry * sin(a0).toFloat(), cx + rx * cos(a1).toFloat(), cy + ry * sin(a1).toFloat(), paint)
        }
    }

    override fun drawPath(path: Path, paint: Paint) {
        // Path.approximate gives (fraction, x, y) triples; equal fractions mark a jump (moveTo).
        val pts = path.approximate(0.5f)
        var i = 3
        while (i + 2 < pts.size) {
            if (pts[i] != pts[i - 3]) line(pts[i - 2], pts[i - 1], pts[i + 1], pts[i + 2], paint)
            i += 3
        }
    }

    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        if (text.isBlank()) return
        val w = paint.measureText(text)
        val left = when (paint.textAlign) {
            Paint.Align.CENTER -> x - w / 2f
            Paint.Align.RIGHT -> x - w
            else -> x
        }
        val (px, py) = map(left, y)
        header("TEXT", paint)
        num(10, px); num(20, -py); num(30, 0f)
        num(40, paint.textSize * 0.75f * scaleOf())
        out.append("1\n").append(text.replace("\n", " ")).append("\n")
    }

    /** The complete DXF (AutoCAD R12 ASCII) document. */
    fun document(): String {
        val sb = StringBuilder()
        sb.append("0\nSECTION\n2\nHEADER\n9\n\$ACADVER\n1\nAC1009\n9\n\$INSUNITS\n70\n4\n0\nENDSEC\n")
        sb.append("0\nSECTION\n2\nTABLES\n0\nTABLE\n2\nLAYER\n70\n").append(layers.size).append("\n")
        for (l in layers) sb.append("0\nLAYER\n2\n").append(l).append("\n70\n0\n62\n7\n6\nCONTINUOUS\n")
        sb.append("0\nENDTAB\n0\nENDSEC\n")
        sb.append("0\nSECTION\n2\nENTITIES\n").append(out).append("0\nENDSEC\n0\nEOF\n")
        return sb.toString()
    }

    private companion object {
        /** A few AutoCAD colour indexes and their RGB, to pick the nearest. */
        val ACI = listOf(
            1 to 0xFF0000, 2 to 0xFFFF00, 3 to 0x00FF00, 4 to 0x00FFFF, 5 to 0x0000FF, 6 to 0xFF00FF,
            7 to 0x000000, 8 to 0x808080, 9 to 0xC0C0C0, 30 to 0xFF7F00, 34 to 0x7F3F00, 150 to 0x0080FF,
            94 to 0x008000, 230 to 0xFF007F, 200 to 0x7F00FF, 42 to 0x7F7F00,
        )

        fun aci(argb: Int): Int {
            val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
            // Very light colours (fills, backgrounds) become grey so they stay visible on white paper.
            if (r > 200 && g > 200 && b > 200) return 9
            return ACI.minBy { (_, c) ->
                val dr = r - ((c shr 16) and 0xFF); val dg = g - ((c shr 8) and 0xFF); val db = b - (c and 0xFF)
                dr * dr + dg * dg + db * db
            }.first
        }
    }
}
