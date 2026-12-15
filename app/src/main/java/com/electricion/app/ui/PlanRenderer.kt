package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.electricion.app.geo.Geo
import com.electricion.app.geo.routeOf
import com.electricion.app.geo.nearestWall
import com.electricion.app.geo.pointOnWall
import com.electricion.app.model.Opening
import com.electricion.app.model.OpeningType
import com.electricion.app.model.SwitchKind
import com.electricion.app.model.Pin
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.model.Pt
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Maps metres on the plan to pixels on screen (or points in a PDF). */
data class ViewTransform(val scale: Float, val offX: Float, val offY: Float) {
    fun sx(x: Float) = x * scale + offX
    fun sy(y: Float) = y * scale + offY
    fun toWorld(px: Float, py: Float) = Pt((px - offX) / scale, (py - offY) / scale)

    fun zoomAt(cx: Float, cy: Float, zoom: Float): ViewTransform {
        val ns = (scale * zoom).coerceIn(5f, 2000f)
        val z = ns / scale
        return ViewTransform(ns, cx - (cx - offX) * z, cy - (cy - offY) * z)
    }

    fun pan(dx: Float, dy: Float) = copy(offX = offX + dx, offY = offY + dy)

    companion object {
        /** A transform that fits the whole project into the given rectangle. */
        fun fit(project: Project, rect: RectF): ViewTransform {
            val xs = project.rooms.flatMap { r -> r.points.map { it.x } } + project.pins.map { it.x }
            val ys = project.rooms.flatMap { r -> r.points.map { it.y } } + project.pins.map { it.y }
            if (xs.isEmpty()) return ViewTransform(min(rect.width(), rect.height()) / 10f, rect.left + 20f, rect.top + 20f)
            val minX = xs.min() - 0.5f
            val maxX = xs.max() + 0.5f
            val minY = ys.min() - 0.5f
            val maxY = ys.max() + 0.5f
            val s = min(rect.width() / (maxX - minX), rect.height() / (maxY - minY))
            val offX = rect.left + (rect.width() - (maxX - minX) * s) / 2f - minX * s
            val offY = rect.top + (rect.height() - (maxY - minY) * s) / 2f - minY * s
            return ViewTransform(s, offX, offY)
        }
    }
}

sealed interface Selection {
    data class RoomSel(val roomId: String) : Selection
    data class WallSel(val roomId: String, val index: Int) : Selection
    data class PinSel(val pinId: String) : Selection
    data class OpeningSel(val roomId: String, val openingId: String) : Selection
}

/**
 * Draws a floor plan with walls, dimensions, electrical points and cable routes on an Android canvas.
 * The same code draws the screen and the PDF pages.
 */
class PlanRenderer(private val density: Float, private val context: Context? = null) {
    private fun dp(v: Float) = v * density

    private val gridPaint = Paint().apply { color = 0xFFE6E9EF.toInt(); strokeWidth = 1f }
    private val gridMajorPaint = Paint().apply { color = 0xFFCDD3DD.toInt(); strokeWidth = 1f }
    private val roomFill = Paint().apply { color = 0xFFF5F2EA.toInt(); style = Paint.Style.FILL }
    private val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); style = Paint.Style.STROKE; strokeJoin = Paint.Join.MITER
    }
    private val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB300.toInt(); style = Paint.Style.STROKE }
    private val dimText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF37474F.toInt(); textAlign = Paint.Align.CENTER }
    private val dimBg = Paint().apply { color = 0xEEFFFFFF.toInt() }
    private val roomText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF546E7A.toInt(); textAlign = Paint.Align.CENTER }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val pinStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pinFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD81B60.toInt(); style = Paint.Style.STROKE }
    private val cornerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E3A5F.toInt() }
    private val cornerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true; textSize = 11f * 2f
    }
    private val gapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE }
    private val doorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6D4C41.toInt(); style = Paint.Style.STROKE }
    private val windowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E88E5.toInt(); style = Paint.Style.STROKE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); isFakeBoldText = true }
    private val refPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00897B.toInt(); style = Paint.Style.STROKE }
    private val draftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E88E5.toInt(); style = Paint.Style.STROKE }

    fun draw(
        c: Canvas,
        p: Project,
        t: ViewTransform,
        /** null shows every circuit; otherwise only that circuit is highlighted. */
        visibleCircuit: String?,
        selection: Selection? = null,
        draft: List<Pt> = emptyList(),
        showGrid: Boolean = true,
        width: Float = c.width.toFloat(),
        height: Float = c.height.toFloat(),
        /** A point-to-point measurement: start, and end once the second point is tapped. */
        measure: Pair<Pt, Pt?>? = null,
        /** Room whose corners get letters (A, B, C…), e.g. while its walls are being measured. */
        labelRoomId: String? = null,
    ) {
        if (showGrid) drawGrid(c, t, width, height)

        wallPaint.strokeWidth = max(dp(3f), 0.10f * t.scale).coerceAtMost(dp(10f))
        dimText.textSize = dp(11f)
        roomText.textSize = dp(13f)
        cornerText.textSize = dp(11f)
        labelPaint.textSize = dp(10f)

        // Rooms
        for (room in p.rooms) {
            if (room.points.size < 2) continue
            val path = polyPath(room.points, t, close = true)
            c.drawPath(path, roomFill)
            c.drawPath(path, wallPaint)
        }
        // Doors and windows
        for (room in p.rooms) for (o in room.openings) {
            drawOpening(c, t, room, o, selection is Selection.OpeningSel && selection.openingId == o.id)
        }
        // Room names and areas
        for (room in p.rooms) {
            if (room.points.size < 3) continue
            val ce = Geo.centroid(room.points)
            c.drawText(room.name, t.sx(ce.x), t.sy(ce.y), roomText)
            c.drawText("%.2f m²".format(Geo.area(room.points)), t.sx(ce.x), t.sy(ce.y) + dp(15f), roomText)
        }
        // Wall dimensions
        for (room in p.rooms) {
            val pts = room.points
            for (i in pts.indices) {
                val a = pts[i]
                val b = pts[(i + 1) % pts.size]
                drawDim(c, t, a, b)
            }
        }
        // Selection highlight
        when (selection) {
            is Selection.RoomSel -> p.rooms.find { it.id == selection.roomId }?.let {
                selPaint.strokeWidth = dp(4f); c.drawPath(polyPath(it.points, t, true), selPaint)
            }
            is Selection.WallSel -> p.rooms.find { it.id == selection.roomId }?.let {
                if (selection.index < it.points.size) {
                    val a = it.points[selection.index]
                    val b = it.points[(selection.index + 1) % it.points.size]
                    selPaint.strokeWidth = dp(6f)
                    c.drawLine(t.sx(a.x), t.sy(a.y), t.sx(b.x), t.sy(b.y), selPaint)
                }
            }
            else -> {}
        }

        // Cable routes
        val colors = p.circuits.associate { it.id to it.color }
        routePaint.strokeWidth = dp(2.5f)
        for (circuit in p.circuits) {
            val dim = visibleCircuit != null && visibleCircuit != circuit.id
            if (dim) continue
            val route = p.routeOf(circuit.id)
            if (route.size < 2) continue
            routePaint.color = circuit.color
            val path = Path()
            path.moveTo(t.sx(route[0].x), t.sy(route[0].y))
            for (k in 1 until route.size) {
                val prev = route[k - 1]
                val cur = route[k]
                // Cables run at right angles, like they are laid in walls.
                path.lineTo(t.sx(cur.x), t.sy(prev.y))
                path.lineTo(t.sx(cur.x), t.sy(cur.y))
            }
            c.drawPath(path, routePaint)
        }

        // Electrical points
        for (pin in p.pins) {
            val col = pin.circuitId?.let { colors[it] } ?: 0xFF607D8B.toInt()
            val faded = visibleCircuit != null && pin.circuitId != visibleCircuit && pin.type != PinType.PANEL
            val selected = selection is Selection.PinSel && selection.pinId == pin.id
            drawPin(c, t, pin, col, if (faded) 50 else 255, selected)
            if (context != null && !faded) {
                val label = p.labelOf(context, pin) + " h%.2f".format(pin.heightM) + if (pin.locked) " 🔒" else ""
                c.drawText(label, t.sx(pin.x) + dp(11f), t.sy(pin.y) + dp(16f), labelPaint)
            }
        }
        // Distances of the selected point from the corners of the nearest wall
        if (selection is Selection.PinSel) p.pins.find { it.id == selection.pinId }?.let { pin ->
            p.nearestWall(Pt(pin.x, pin.y))?.let { ref ->
                val foot = p.pointOnWall(ref.roomId, ref.wall, ref.fromStart, 0f)
                val room = p.rooms.find { it.id == ref.roomId }
                if (foot != null && room != null) {
                    val a = room.points[ref.wall]
                    val b = room.points[(ref.wall + 1) % room.points.size]
                    refPaint.strokeWidth = dp(2f)
                    refPaint.pathEffect = DashPathEffect(floatArrayOf(dp(6f), dp(4f)), 0f)
                    c.drawLine(t.sx(pin.x), t.sy(pin.y), t.sx(foot.x), t.sy(foot.y), refPaint)
                    drawDim(c, t, a, foot)
                    drawDim(c, t, foot, b)
                }
            }
        }

        // Corner letters
        for (room in p.rooms) {
            val ce = Geo.centroid(room.points)
            room.points.forEachIndexed { i, pt ->
                // Put the letter just outside the corner.
                val dx = pt.x - ce.x
                val dy = pt.y - ce.y
                val l = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
                val lx = t.sx(pt.x) + dx / l * dp(14f)
                val ly = t.sy(pt.y) + dy / l * dp(14f)
                c.drawCircle(lx, ly - dp(4f), dp(9f), cornerBg)
                c.drawText(com.electricion.app.ui.cornerName(i), lx, ly, cornerText)
            }
        }

        // Point-to-point measurement
        measure?.let { (a, b) ->
            measurePaint.strokeWidth = dp(2.5f)
            measurePaint.pathEffect = DashPathEffect(floatArrayOf(dp(8f), dp(5f)), 0f)
            pinFill.color = 0xFFD81B60.toInt(); pinFill.alpha = 255
            c.drawCircle(t.sx(a.x), t.sy(a.y), dp(5f), pinFill)
            if (b != null) {
                c.drawLine(t.sx(a.x), t.sy(a.y), t.sx(b.x), t.sy(b.y), measurePaint)
                c.drawCircle(t.sx(b.x), t.sy(b.y), dp(5f), pinFill)
                dimText.textSize = dp(14f)
                drawDim(c, t, a, b)
                dimText.textSize = dp(11f)
            }
        }

        // Room being drawn
        if (draft.isNotEmpty()) {
            draftPaint.strokeWidth = dp(3f)
            draftPaint.pathEffect = null
            if (draft.size > 1) c.drawPath(polyPath(draft, t, close = false), draftPaint)
            for (i in 0 until draft.size - 1) drawDim(c, t, draft[i], draft[i + 1])
            pinFill.color = 0xFF1E88E5.toInt(); pinFill.alpha = 255
            for (pt in draft) c.drawCircle(t.sx(pt.x), t.sy(pt.y), dp(5f), pinFill)
            if (draft.size >= 3) {
                draftPaint.pathEffect = DashPathEffect(floatArrayOf(dp(6f), dp(6f)), 0f)
                val a = draft.last(); val b = draft.first()
                c.drawLine(t.sx(a.x), t.sy(a.y), t.sx(b.x), t.sy(b.y), draftPaint)
                draftPaint.pathEffect = null
            }
        }
    }

    private fun drawOpening(c: Canvas, t: ViewTransform, room: com.electricion.app.model.Room, o: Opening, selected: Boolean) {
        val n = room.points.size
        if (o.wall !in 0 until n) return
        val a = room.points[o.wall]
        val b = room.points[(o.wall + 1) % n]
        val len = Geo.dist(a, b)
        if (len < 1e-4f) return
        val ux = (b.x - a.x) / len
        val uy = (b.y - a.y) / len
        val s0 = o.offsetM.coerceIn(0f, len)
        val e0 = (o.offsetM + o.widthM).coerceIn(0f, len)
        val p1 = Pt(a.x + ux * s0, a.y + uy * s0)
        val p2 = Pt(a.x + ux * e0, a.y + uy * e0)
        // Normal pointing into the room
        val ce = Geo.centroid(room.points)
        var nx = -uy
        var ny = ux
        if ((ce.x - p1.x) * nx + (ce.y - p1.y) * ny < 0) { nx = -nx; ny = -ny }

        gapPaint.strokeWidth = wallPaint.strokeWidth + 2f
        c.drawLine(t.sx(p1.x), t.sy(p1.y), t.sx(p2.x), t.sy(p2.y), gapPaint)
        val half = wallPaint.strokeWidth / 2f
        if (o.type == OpeningType.WINDOW) {
            windowPaint.strokeWidth = dp(1.5f)
            for (k in listOf(-half, 0f, half)) {
                c.drawLine(t.sx(p1.x) + nx * k, t.sy(p1.y) + ny * k, t.sx(p2.x) + nx * k, t.sy(p2.y) + ny * k, windowPaint)
            }
            c.drawLine(t.sx(p1.x) - nx * half, t.sy(p1.y) - ny * half, t.sx(p1.x) + nx * half, t.sy(p1.y) + ny * half, windowPaint)
            c.drawLine(t.sx(p2.x) - nx * half, t.sy(p2.y) - ny * half, t.sx(p2.x) + nx * half, t.sy(p2.y) + ny * half, windowPaint)
        } else {
            // Door leaf hinged at p1, opening into the room, with its swing arc.
            doorPaint.strokeWidth = dp(1.5f)
            val w = e0 - s0
            val leaf = Pt(p1.x + nx * w, p1.y + ny * w)
            c.drawLine(t.sx(p1.x), t.sy(p1.y), t.sx(leaf.x), t.sy(leaf.y), doorPaint)
            val r = w * t.scale
            val angN = Math.toDegrees(kotlin.math.atan2(ny, nx).toDouble()).toFloat()
            val angU = Math.toDegrees(kotlin.math.atan2(uy, ux).toDouble()).toFloat()
            var sweep = angU - angN
            while (sweep > 180f) sweep -= 360f
            while (sweep < -180f) sweep += 360f
            c.drawArc(RectF(t.sx(p1.x) - r, t.sy(p1.y) - r, t.sx(p1.x) + r, t.sy(p1.y) + r), angN, sweep, false, doorPaint)
        }
        // Width label just inside the room
        val mx = (t.sx(p1.x) + t.sx(p2.x)) / 2f + nx * dp(16f)
        val my = (t.sy(p1.y) + t.sy(p2.y)) / 2f + ny * dp(16f)
        c.drawText("%.2f".format(e0 - s0), mx, my + dp(4f), if (o.type == OpeningType.DOOR) dimText else dimText)
        if (selected) {
            selPaint.strokeWidth = dp(5f)
            c.drawLine(t.sx(p1.x), t.sy(p1.y), t.sx(p2.x), t.sy(p2.y), selPaint)
            // Distances from both corners
            drawDim(c, t, a, p1)
            drawDim(c, t, p2, b)
        }
    }

    private fun drawGrid(c: Canvas, t: ViewTransform, w: Float, h: Float) {
        val tl = t.toWorld(0f, 0f)
        val br = t.toWorld(w, h)
        val step = if (t.scale > 60f) 0.5f else 1f
        var x = floor(tl.x / step) * step
        while (x <= br.x) {
            val major = (Math.round(x * 100) % 100 == 0)
            c.drawLine(t.sx(x), 0f, t.sx(x), h, if (major) gridMajorPaint else gridPaint)
            x += step
        }
        var y = floor(tl.y / step) * step
        while (y <= br.y) {
            val major = (Math.round(y * 100) % 100 == 0)
            c.drawLine(0f, t.sy(y), w, t.sy(y), if (major) gridMajorPaint else gridPaint)
            y += step
        }
    }

    private fun polyPath(pts: List<Pt>, t: ViewTransform, close: Boolean): Path {
        val path = Path()
        pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(t.sx(p.x), t.sy(p.y)) else path.lineTo(t.sx(p.x), t.sy(p.y)) }
        if (close) path.close()
        return path
    }

    private fun drawDim(c: Canvas, t: ViewTransform, a: Pt, b: Pt) {
        val len = Geo.dist(a, b)
        if (len < 0.01f) return
        val label = "%.2f".format(len)
        val mx = (t.sx(a.x) + t.sx(b.x)) / 2f
        val my = (t.sy(a.y) + t.sy(b.y)) / 2f
        val w = dimText.measureText(label) / 2f + dp(3f)
        c.drawRect(mx - w, my - dp(9f), mx + w, my + dp(5f), dimBg)
        c.drawText(label, mx, my + dp(2f), dimText)
    }

    private fun drawPin(c: Canvas, t: ViewTransform, pin: Pin, color: Int, alpha: Int, selected: Boolean) {
        val x = t.sx(pin.x)
        val y = t.sy(pin.y)
        val r = dp(9f)
        pinStroke.color = color; pinStroke.alpha = alpha; pinStroke.strokeWidth = dp(2f)
        pinFill.color = color; pinFill.alpha = alpha
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFFFFFFF.toInt(); this.alpha = alpha }
        if (selected) {
            selPaint.strokeWidth = dp(3f)
            c.drawCircle(x, y, r + dp(5f), selPaint)
        }
        when (pin.type) {
            PinType.SOCKET -> {
                // Circle with the lower half filled: a socket outlet.
                c.drawCircle(x, y, r, white)
                c.drawArc(RectF(x - r, y - r, x + r, y + r), 0f, 180f, true, pinFill)
                c.drawCircle(x, y, r, pinStroke)
                c.drawLine(x - r, y, x + r, y, pinStroke)
            }
            PinType.SWITCH -> {
                // Small circle with levers; the number and direction of levers shows the kind of switch.
                val rr = r * 0.6f
                c.drawCircle(x, y, rr, white)
                c.drawCircle(x, y, rr, pinStroke)
                fun lever(dx: Float, dy: Float) {
                    c.drawLine(x + dx * rr, y + dy * rr, x + dx * r * 2.1f, y + dy * r * 2.1f, pinStroke)
                    // small tick at the end, turned 90°
                    c.drawLine(x + dx * r * 2.1f, y + dy * r * 2.1f, x + dx * r * 2.1f - dy * r * 0.5f, y + dy * r * 2.1f + dx * r * 0.5f, pinStroke)
                }
                val d = 0.707f
                when (pin.switchKind) {
                    SwitchKind.ONE_WAY -> lever(d, -d)
                    SwitchKind.DOUBLE -> { lever(d, -d); lever(0.26f, -0.97f) }
                    SwitchKind.TWO_WAY -> { lever(d, -d); lever(-d, d) }
                    SwitchKind.INTERMEDIATE -> { lever(d, -d); lever(-d, d); lever(-d, -d); lever(d, d) }
                    SwitchKind.DIMMER -> {
                        lever(d, -d)
                        // arrow through the symbol
                        c.drawLine(x - r, y + r, x + r * 0.4f, y - r * 0.4f, pinStroke)
                        c.drawLine(x + r * 0.4f, y - r * 0.4f, x - r * 0.1f, y - r * 0.4f, pinStroke)
                        c.drawLine(x + r * 0.4f, y - r * 0.4f, x + r * 0.4f, y + r * 0.1f, pinStroke)
                    }
                    SwitchKind.PUSH_BUTTON -> c.drawCircle(x, y, rr * 0.45f, pinFill)
                }
            }
            PinType.LIGHT -> {
                // Circle with a cross: a light point.
                c.drawCircle(x, y, r, white)
                c.drawCircle(x, y, r, pinStroke)
                val d = r * 0.707f
                c.drawLine(x - d, y - d, x + d, y + d, pinStroke)
                c.drawLine(x - d, y + d, x + d, y - d, pinStroke)
            }
            PinType.JUNCTION_BOX -> {
                val s = r * 0.7f
                c.drawRect(x - s, y - s, x + s, y + s, white)
                c.drawRect(x - s, y - s, x + s, y + s, pinStroke)
                c.drawCircle(x, y, s * 0.35f, pinFill)
            }
            PinType.PANEL -> {
                val w = r * 1.6f
                val h = r * 0.9f
                val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFF263238.toInt(); this.alpha = alpha }
                c.drawRect(x - w, y - h, x + w, y + h, dark)
                val bolt = Path().apply {
                    moveTo(x + h * 0.2f, y - h * 0.8f); lineTo(x - h * 0.5f, y + h * 0.1f); lineTo(x, y + h * 0.1f)
                    lineTo(x - h * 0.2f, y + h * 0.8f); lineTo(x + h * 0.5f, y - h * 0.1f); lineTo(x, y - h * 0.1f); close()
                }
                c.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFFFC107.toInt(); this.alpha = alpha })
            }
        }
    }
}
