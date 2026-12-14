package com.electricion.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.electricion.app.geo.routeOf
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A point in 3D, in metres: x = plan x, y = height above the floor, z = plan y. */
private data class V3(val x: Float, val y: Float, val z: Float)

private class Wall(val corners: List<Offset>, val depth: Float)

/** A projected point: screen position and distance from the camera. */
private data class P2(val o: Offset, val depth: Float)

/**
 * A simple 3D view of the apartment: floors, walls raised to the ceiling height,
 * electrical points at their mounting height and cable runs. Drag to orbit, pinch to zoom.
 */
@Composable
fun Plan3DView(project: Project, visibleCircuit: String?, modifier: Modifier = Modifier) {
    var yaw by remember { mutableFloatStateOf(0.6f) }
    var pitch by remember { mutableFloatStateOf(0.75f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    val allPts = project.rooms.flatMap { it.points } + project.pins.map { com.electricion.app.model.Pt(it.x, it.y) }
    val minX = allPts.minOfOrNull { it.x } ?: 0f
    val maxX = allPts.maxOfOrNull { it.x } ?: 5f
    val minY = allPts.minOfOrNull { it.y } ?: 0f
    val maxY = allPts.maxOfOrNull { it.y } ?: 5f
    val h = project.ceilingHeightM
    val center = V3((minX + maxX) / 2f, h / 2f, (minY + maxY) / 2f)
    val extent = max(max(maxX - minX, maxY - minY), h).coerceAtLeast(1f)

    Canvas(
        modifier
            .clipToBounds()
            .background(Color(0xFFF4F6F9))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, z, _ ->
                    yaw += pan.x * 0.008f
                    pitch = (pitch + pan.y * 0.008f).coerceIn(0.05f, 1.55f)
                    zoom = (zoom * z).coerceIn(0.3f, 6f)
                }
            },
    ) {
        val w = this.size.width
        val hh = this.size.height
        val dist = extent * 2.2f / zoom
        val focal = min(w, hh) * 1.1f
        val cy = cos(yaw); val sy = sin(yaw)
        val cp = cos(pitch); val sp = sin(pitch)

        fun proj(v: V3): P2? {
            val x0 = v.x - center.x
            val y0 = v.y - center.y
            val z0 = v.z - center.z
            // Turn around the vertical axis, then tilt so we look down from above.
            val x1 = x0 * cy - z0 * sy
            val z1 = x0 * sy + z0 * cy
            val y2 = y0 * cp + z1 * sp
            val z2 = -y0 * sp + z1 * cp + dist
            if (z2 < 0.1f) return null
            return P2(Offset(w / 2f + focal * x1 / z2, hh / 2f - focal * y2 / z2), z2)
        }

        fun polyPath(pts: List<Offset>) = Path().apply {
            pts.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            close()
        }

        // Floors
        for (room in project.rooms) {
            val pts = room.points.mapNotNull { proj(V3(it.x, 0f, it.y)) }
            if (pts.size < 3) continue
            val path = polyPath(pts.map { it.o })
            drawPath(path, Color(0xFFE9E2D0))
            drawPath(path, Color(0xFF8D8574), style = Stroke(width = 2f))
        }

        // Walls, far ones first so near ones cover them.
        val walls = mutableListOf<Wall>()
        for (room in project.rooms) {
            val n = room.points.size
            for (i in 0 until n) {
                val a = room.points[i]
                val b = room.points[(i + 1) % n]
                val q = listOf(V3(a.x, 0f, a.y), V3(b.x, 0f, b.y), V3(b.x, h, b.y), V3(a.x, h, a.y)).map { proj(it) }
                if (q.any { it == null }) continue
                walls += Wall(q.map { it!!.o }, q.sumOf { it!!.depth.toDouble() }.toFloat() / 4f)
            }
        }
        walls.sortedByDescending { it.depth }.forEach { wall ->
            val path = polyPath(wall.corners)
            drawPath(path, Color(0x66B0BEC5))
            drawPath(path, Color(0xFF455A64), style = Stroke(width = 2.5f))
        }

        // Doors and windows drawn on their walls
        for (room in project.rooms) {
            val n = room.points.size
            for (o in room.openings) {
                if (o.wall !in 0 until n) continue
                val a = room.points[o.wall]
                val b = room.points[(o.wall + 1) % n]
                val len = kotlin.math.hypot(b.x - a.x, b.y - a.y)
                if (len < 1e-4f) continue
                val ux = (b.x - a.x) / len
                val uz = (b.y - a.y) / len
                val s0 = o.offsetM.coerceIn(0f, len)
                val e0 = (o.offsetM + o.widthM).coerceIn(0f, len)
                val bottom = o.sillM
                val top = (o.sillM + o.heightM).coerceAtMost(h)
                val q = listOf(
                    V3(a.x + ux * s0, bottom, a.y + uz * s0), V3(a.x + ux * e0, bottom, a.y + uz * e0),
                    V3(a.x + ux * e0, top, a.y + uz * e0), V3(a.x + ux * s0, top, a.y + uz * s0),
                ).map { proj(it) }
                if (q.any { it == null }) continue
                val path = polyPath(q.map { it!!.o })
                val isDoor = o.type == com.electricion.app.model.OpeningType.DOOR
                drawPath(path, if (isDoor) Color(0x99A1887F) else Color(0x8890CAF9))
                drawPath(path, if (isDoor) Color(0xFF6D4C41) else Color(0xFF1E88E5), style = Stroke(width = 3f))
            }
        }

        // Cable runs: up from each point to 30 cm under the ceiling, across at right angles, down to the next.
        val runH = h - 0.30f
        for (circuit in project.circuits) {
            if (visibleCircuit != null && visibleCircuit != circuit.id) continue
            val route = project.routeOf(circuit.id)
            if (route.size < 2) continue
            val color = Color(circuit.color)
            for (k in 0 until route.size - 1) {
                val a = route[k]
                val b = route[k + 1]
                val line = listOf(
                    V3(a.x, a.heightM, a.y), V3(a.x, runH, a.y), V3(b.x, runH, a.y), V3(b.x, runH, b.y), V3(b.x, b.heightM, b.y),
                ).map { proj(it) }
                for (j in 0 until line.size - 1) {
                    val p0 = line[j] ?: continue
                    val p1 = line[j + 1] ?: continue
                    drawLine(color, p0.o, p1.o, strokeWidth = 5f)
                }
            }
        }

        // Electrical points
        val colors = project.circuits.associate { it.id to it.color }
        project.pins
            .mapNotNull { pin -> proj(V3(pin.x, pin.heightM, pin.y))?.let { pin to it } }
            .sortedByDescending { it.second.depth }
            .forEach { (pin, pp) ->
                val faded = visibleCircuit != null && pin.circuitId != visibleCircuit && pin.type != PinType.PANEL
                val base = if (pin.type == PinType.PANEL) Color(0xFF263238) else Color(pin.circuitId?.let { colors[it] } ?: 0xFF607D8B.toInt())
                val col = if (faded) base.copy(alpha = 0.2f) else base
                val r = (focal * 0.06f / pp.depth).coerceIn(4f, 30f)
                when (pin.type) {
                    PinType.PANEL, PinType.JUNCTION_BOX ->
                        drawRect(col, topLeft = Offset(pp.o.x - r, pp.o.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r))
                    else -> {
                        drawCircle(Color.White.copy(alpha = col.alpha), r, pp.o)
                        drawCircle(col, r, pp.o, style = Stroke(width = r * 0.35f))
                    }
                }
            }
    }
}
