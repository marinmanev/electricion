package com.electricion.app.geo

import com.electricion.app.model.Pin
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.model.Pt
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object Geo {
    const val GRID = 0.05f

    fun dist(a: Pt, b: Pt): Float = hypot(a.x - b.x, a.y - b.y)

    fun snap(v: Float, step: Float = GRID): Float = (v / step).roundToInt() * step

    fun snap(p: Pt): Pt = Pt(snap(p.x), snap(p.y))

    /** Snaps to the grid and keeps the new wall horizontal or vertical relative to the previous corner. */
    fun snapOrtho(prev: Pt?, p: Pt): Pt {
        if (prev == null) return snap(p)
        val dx = p.x - prev.x
        val dy = p.y - prev.y
        return if (abs(dx) >= abs(dy)) Pt(prev.x + snap(dx), prev.y) else Pt(prev.x, prev.y + snap(dy))
    }

    fun distToSegment(p: Pt, a: Pt, b: Pt): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val len2 = vx * vx + vy * vy
        if (len2 < 1e-9f) return dist(p, a)
        val t = (((p.x - a.x) * vx + (p.y - a.y) * vy) / len2).coerceIn(0f, 1f)
        return dist(p, Pt(a.x + t * vx, a.y + t * vy))
    }

    fun pointInPolygon(p: Pt, poly: List<Pt>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }

    fun area(poly: List<Pt>): Float {
        var s = 0f
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            s += a.x * b.y - b.x * a.y
        }
        return abs(s) / 2f
    }

    fun perimeter(poly: List<Pt>): Float = poly.indices.sumOf { dist(poly[it], poly[(it + 1) % poly.size]).toDouble() }.toFloat()

    fun centroid(poly: List<Pt>): Pt = Pt(poly.map { it.x }.average().toFloat(), poly.map { it.y }.average().toFloat())

    /**
     * Changes the length of wall [i] (from corner i to corner i+1) to [newLen], like a CAD "stretch":
     * every corner on the far side of the wall's end moves along the wall direction,
     * so walls at right angles stay at right angles.
     */
    fun stretchWall(pts: List<Pt>, i: Int, newLen: Float): List<Pt> {
        val n = pts.size
        val a = pts[i]
        val b = pts[(i + 1) % n]
        val len = dist(a, b)
        if (len < 1e-4f) return pts
        val ux = (b.x - a.x) / len
        val uy = (b.y - a.y) / len
        val d = newLen - len
        val pb = b.x * ux + b.y * uy
        return pts.map { p -> if (p.x * ux + p.y * uy >= pb - 0.001f) Pt(p.x + ux * d, p.y + uy * d) else p }
    }

    /** Rotates a polygon so that its first wall runs along the x axis and moves its first corner to the origin. */
    fun alignFirstWall(pts: List<Pt>): List<Pt> {
        if (pts.size < 2) return pts
        val o = pts[0]
        val ang = atan2(pts[1].y - o.y, pts[1].x - o.x)
        val c = cos(-ang)
        val s = sin(-ang)
        val rotated = pts.map { p ->
            val x = p.x - o.x
            val y = p.y - o.y
            Pt(x * c - y * s, x * s + y * c)
        }
        // Make the room lie below its first wall, like rooms drawn by hand.
        val flip = rotated.map { it.y }.average() < 0
        return if (flip) rotated.map { Pt(it.x, -it.y) } else rotated
    }

    /** Makes walls that are nearly horizontal or vertical exactly so, keeping their lengths. */
    fun straighten(pts: List<Pt>, toleranceDeg: Float = 15f): List<Pt> {
        if (pts.size < 3) return pts
        val out = ArrayList<Pt>(pts.size)
        out += pts[0]
        for (i in 1 until pts.size) {
            val prevOrig = pts[i - 1]
            val cur = pts[i]
            val dx = cur.x - prevOrig.x
            val dy = cur.y - prevOrig.y
            val len = hypot(dx, dy)
            val deg = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
            val base = out[i - 1]
            val snapped = Math.round(deg / 90f) * 90f
            out += if (abs(deg - snapped) <= toleranceDeg) {
                val r = Math.toRadians(snapped.toDouble())
                Pt(base.x + len * cos(r).toFloat(), base.y + len * sin(r).toFloat())
            } else {
                Pt(base.x + dx, base.y + dy)
            }
        }
        return out.map { Pt(snap(it.x, 0.01f), snap(it.y, 0.01f)) }
    }

    fun translate(pts: List<Pt>, dx: Float, dy: Float): List<Pt> = pts.map { Pt(it.x + dx, it.y + dy) }
}

/** Pins of a circuit in route order: from the distribution board, then in the order they were placed. */
fun Project.routeOf(circuitId: String): List<Pin> {
    val panel = pins.firstOrNull { it.type == PinType.PANEL }
    return listOfNotNull(panel) + pins.filter { it.circuitId == circuitId && it.type != PinType.PANEL }
}

/** One piece of a circuit's cable: from one point to the next. */
data class CableSegment(val from: Pin, val to: Pin, val horizontalM: Float, val verticalM: Float) {
    val totalM get() = horizontalM + verticalM
}

/**
 * The cable of a circuit split into segments. Cable runs horizontally at right angles,
 * [Project.cableRunBelowCeilingM] below the ceiling, and drops vertically to each point.
 */
fun Project.cableSegments(circuitId: String): List<CableSegment> {
    val route = routeOf(circuitId)
    val runH = ceilingHeightM - cableRunBelowCeilingM
    return (0 until route.size - 1).map { k ->
        val a = route[k]
        val b = route[k + 1]
        CableSegment(a, b, abs(a.x - b.x) + abs(a.y - b.y), abs(a.heightM - runH) + abs(b.heightM - runH))
    }
}

/** Estimated length: route plus reserve plus extra metres. */
fun Project.estimatedCableLength(circuitId: String): Float {
    val route = cableSegments(circuitId).sumOf { it.totalM.toDouble() }.toFloat()
    val extra = circuits.find { it.id == circuitId }?.extraM ?: 0f
    return route * (1f + cableReservePct / 100f) + extra
}

/** The cable length used everywhere: measured on site if entered, otherwise estimated. */
fun Project.cableLength(circuitId: String): Float =
    circuits.find { it.id == circuitId }?.measuredM ?: estimatedCableLength(circuitId)

/** Total cable per cable type (e.g. "3x2.5" to 84.2 m), largest first. */
fun Project.cableTotalsByType(): List<Pair<String, Float>> =
    circuits.groupBy { it.cable.trim().ifBlank { "?" } }
        .map { (type, list) -> type to list.sumOf { cableLength(it.id).toDouble() }.toFloat() }
        .sortedByDescending { it.second }

/** Lights a switch controls: the ones chosen by the user, or else the nearest light on the same circuit. */
fun Project.lightsOf(switch: Pin): List<Pin> {
    val lights = pins.filter { it.type == PinType.LIGHT }
    if (switch.controls.isNotEmpty()) return lights.filter { it.id in switch.controls }
    return lights.filter { it.circuitId != null && it.circuitId == switch.circuitId }
        .minByOrNull { Geo.dist(Pt(it.x, it.y), Pt(switch.x, switch.y)) }
        ?.let { listOf(it) } ?: emptyList()
}

/** The switch that controls a light, if any. */
fun Project.switchOf(light: Pin): Pin? =
    pins.filter { it.type == PinType.SWITCH }.firstOrNull { sw -> lightsOf(sw).any { it.id == light.id } }

/** Where a point sits relative to the nearest wall: which wall, how far along it from each corner, and how far from it. */
data class WallRef(
    val roomId: String,
    val wall: Int,
    /** Distance along the wall from its first corner (index [wall]). */
    val fromStart: Float,
    /** Distance along the wall from its second corner (index [wall]+1). */
    val fromEnd: Float,
    /** Signed distance from the wall line (positive to the left of the wall direction). */
    val offset: Float,
    val length: Float,
)

fun Project.nearestWall(p: Pt): WallRef? {
    var best: WallRef? = null
    var bestD = Float.MAX_VALUE
    for (room in rooms) {
        val pts = room.points
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val len = Geo.dist(a, b)
            if (len < 1e-4f) continue
            val d = Geo.distToSegment(p, a, b)
            if (d < bestD) {
                bestD = d
                val ux = (b.x - a.x) / len
                val uy = (b.y - a.y) / len
                val along = ((p.x - a.x) * ux + (p.y - a.y) * uy).coerceIn(0f, len)
                val off = (p.x - a.x) * (-uy) + (p.y - a.y) * ux
                best = WallRef(room.id, i, along, len - along, off, len)
            }
        }
    }
    return best
}

/** The point at distance [along] from the wall's first corner, [offset] away from the wall line. */
fun Project.pointOnWall(roomId: String, wall: Int, along: Float, offset: Float): Pt? {
    val room = rooms.find { it.id == roomId } ?: return null
    if (wall !in room.points.indices) return null
    val a = room.points[wall]
    val b = room.points[(wall + 1) % room.points.size]
    val len = Geo.dist(a, b)
    if (len < 1e-4f) return null
    val ux = (b.x - a.x) / len
    val uy = (b.y - a.y) / len
    return Pt(a.x + ux * along - uy * offset, a.y + uy * along + ux * offset)
}
