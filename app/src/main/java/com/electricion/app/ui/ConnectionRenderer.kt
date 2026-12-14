package com.electricion.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import com.electricion.app.R
import com.electricion.app.geo.lightsOf
import com.electricion.app.geo.routeOf
import com.electricion.app.geo.switchOf
import com.electricion.app.model.Pin
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.model.SwitchKind

fun pinTypeLabel(context: Context, t: PinType): String = context.getString(
    when (t) {
        PinType.SOCKET -> R.string.pin_socket
        PinType.SWITCH -> R.string.pin_switch
        PinType.LIGHT -> R.string.pin_light
        PinType.JUNCTION_BOX -> R.string.pin_junction
        PinType.PANEL -> R.string.pin_panel
    },
)

/**
 * Draws how one electrical point is connected: incoming and outgoing cables with their cores,
 * connectors (e.g. lever connectors in the box) and the device's terminals, in standard wire colours.
 * Drawing units: [WIDTH] x [HEIGHT].
 */
class ConnectionRenderer(private val context: Context) {
    companion object {
        const val WIDTH = 440f
        const val HEIGHT = 330f
        private const val CONN_Y = 165f
        private const val TERM_Y = 245f

        val L = 0xFF795548.toInt()
        val N = 0xFF1E88E5.toInt()
        val PE = 0xFF43A047.toInt()
        val L1 = 0xFF212121.toInt()

        val GREY = 0xFF9E9E9E.toInt()

        fun coreColor(core: String) = when (core) {
            "L" -> L
            "N" -> N
            "PE" -> PE
            "L2", "T2" -> GREY
            else -> L1
        }
    }

    private enum class Side { LEFT, RIGHT, TOP }
    private class Cable(val label: String, val cores: List<String>, val side: Side)
    private class Node(val id: String, val label: String, val terminal: Boolean, var x: Float = 0f, var y: Float = 0f)
    private class Wire(val cable: Int, val core: String, val node: String)
    private class Link(val from: String, val to: String, val core: String)

    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; strokeJoin = Paint.Join.ROUND }
    private val peStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f; color = 0xFFFDD835.toInt(); pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0xFF37474F.toInt() }
    private val sheath = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCFD8DC.toInt() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val deviceFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFECEFF1.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 12f }
    private val centerText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF263238.toInt(); textSize = 12f; textAlign = Paint.Align.CENTER }
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF263238.toInt(); textSize = 14f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }

    fun draw(c: Canvas, p: Project, pin: Pin) {
        c.drawRect(0f, 0f, WIDTH, HEIGHT, fill)
        val name = p.labelOf(context, pin) + " · " + pinTypeLabel(context, pin.type) +
            if (pin.type == PinType.SWITCH) " (" + switchKindLabel(context, pin.switchKind) + ")" else ""
        if (pin.type == PinType.PANEL) {
            c.drawText(context.getString(R.string.conn_panel), WIDTH / 2f, HEIGHT / 2f, centerText)
            return
        }
        val circuitId = pin.circuitId
        if (circuitId == null) {
            c.drawText(name, WIDTH / 2f, 40f, title)
            c.drawText(context.getString(R.string.conn_no_circuit), WIDTH / 2f, HEIGHT / 2f, centerText)
            return
        }

        val route = p.routeOf(circuitId)
        val idx = route.indexOfFirst { it.id == pin.id }
        val prev = route.getOrNull(idx - 1)
        val next = route.getOrNull(idx + 1)
        val inLabel = if (prev == null || prev.type == PinType.PANEL) context.getString(R.string.conn_from_board)
        else context.getString(R.string.conn_from, p.labelOf(context, prev))
        val outLabel = next?.let { context.getString(R.string.conn_to, p.labelOf(context, it)) }

        val cables = mutableListOf<Cable>()
        val nodes = mutableListOf<Node>()
        val wires = mutableListOf<Wire>()
        val links = mutableListOf<Link>()
        val three = listOf("L", "N", "PE")

        fun feed(): Int { cables += Cable(inLabel, three, Side.LEFT); return cables.lastIndex }
        fun onward(): Int? = outLabel?.let { cables += Cable(it, three, Side.RIGHT); cables.lastIndex }

        when (pin.type) {
            PinType.SOCKET -> {
                three.forEach { nodes += Node("t$it", it, terminal = true) }
                val i = feed()
                val o = onward()
                three.forEach { core -> wires += Wire(i, core, "t$core"); if (o != null) wires += Wire(o, core, "t$core") }
            }
            PinType.JUNCTION_BOX -> {
                three.forEach { nodes += Node("c$it", it, terminal = false) }
                val i = feed()
                val o = onward()
                three.forEach { core -> wires += Wire(i, core, "c$core"); if (o != null) wires += Wire(o, core, "c$core") }
            }
            PinType.LIGHT -> {
                val sw = p.switchOf(pin)
                three.forEach { nodes += Node("c$it", it, terminal = false) }
                three.forEach { nodes += Node("t$it", it, terminal = true) }
                val i = feed()
                val o = onward()
                three.forEach { core -> wires += Wire(i, core, "c$core"); if (o != null) wires += Wire(o, core, "c$core") }
                links += Link("cN", "tN", "N")
                links += Link("cPE", "tPE", "PE")
                if (sw != null) {
                    // Switch loop: permanent L goes down to the switch, switched L comes back to the lamp.
                    // A double switch drives its second light with L2.
                    val back = if (sw.switchKind == SwitchKind.DOUBLE && p.lightsOf(sw).indexOfFirst { it.id == pin.id } == 1) "L2" else "L1"
                    cables += Cable(context.getString(R.string.conn_switch_loop, p.labelOf(context, sw)), listOf("L", back), Side.TOP)
                    val t = cables.lastIndex
                    wires += Wire(t, "L", "cL")
                    wires += Wire(t, back, "tL")
                } else {
                    links += Link("cL", "tL", "L")
                }
            }
            PinType.SWITCH -> {
                val lights = p.lightsOf(pin)
                val lightName = lights.firstOrNull()?.let { p.labelOf(context, it) }
                // Switches that control the same light, in the order they were placed (for two-way / intermediate).
                val group = if (lights.isEmpty()) listOf(pin) else p.pins.filter { s ->
                    s.type == PinType.SWITCH && p.lightsOf(s).any { l -> lights.any { it.id == l.id } }
                }
                val pos = group.indexOfFirst { it.id == pin.id }
                val prevSw = group.getOrNull(pos - 1)
                val nextSw = group.getOrNull(pos + 1)
                fun travellers(other: Pin?) = context.getString(R.string.conn_travellers, other?.let { p.labelOf(context, it) } ?: "?")
                when (pin.switchKind) {
                    SwitchKind.DOUBLE -> {
                        nodes += Node("tCOM", "L", terminal = true)
                        nodes += Node("tL1", "L1", terminal = true)
                        nodes += Node("tL2", "L2", terminal = true)
                        cables += Cable(context.getString(R.string.conn_from, lightName ?: "?"), listOf("L", "L1", "L2"), Side.LEFT)
                        wires += Wire(0, "L", "tCOM"); wires += Wire(0, "L1", "tL1"); wires += Wire(0, "L2", "tL2")
                    }
                    SwitchKind.TWO_WAY -> {
                        nodes += Node("tCOM", "COM", terminal = true)
                        nodes += Node("tT1", "T1", terminal = true)
                        nodes += Node("tT2", "T2", terminal = true)
                        if (prevSw == null) {
                            // First switch: permanent L in, travellers out to the other switch.
                            cables += Cable(context.getString(R.string.conn_from, lightName ?: "?"), listOf("L"), Side.LEFT)
                            wires += Wire(0, "L", "tCOM")
                            cables += Cable(travellers(nextSw), listOf("T1", "T2"), Side.RIGHT)
                            wires += Wire(1, "T1", "tT1"); wires += Wire(1, "T2", "tT2")
                        } else {
                            // Last switch: travellers in, switched L back to the light.
                            cables += Cable(travellers(prevSw), listOf("T1", "T2"), Side.LEFT)
                            wires += Wire(0, "T1", "tT1"); wires += Wire(0, "T2", "tT2")
                            cables += Cable(context.getString(R.string.conn_to, lightName ?: "?"), listOf("L1"), Side.RIGHT)
                            wires += Wire(1, "L1", "tCOM")
                        }
                    }
                    SwitchKind.INTERMEDIATE -> {
                        nodes += Node("tA1", "T1", terminal = true)
                        nodes += Node("tA2", "T2", terminal = true)
                        nodes += Node("tB1", "T1'", terminal = true)
                        nodes += Node("tB2", "T2'", terminal = true)
                        cables += Cable(travellers(prevSw), listOf("T1", "T2"), Side.LEFT)
                        cables += Cable(travellers(nextSw), listOf("T1", "T2"), Side.RIGHT)
                        wires += Wire(0, "T1", "tA1"); wires += Wire(0, "T2", "tA2")
                        wires += Wire(1, "T1", "tB1"); wires += Wire(1, "T2", "tB2")
                    }
                    else -> {
                        // One-way, dimmer, push-button: permanent L in, switched L out.
                        nodes += Node("tCOM", "L", terminal = true)
                        nodes += Node("tL1", "L1", terminal = true)
                        if (lightName != null) {
                            cables += Cable(context.getString(R.string.conn_from, lightName), listOf("L", "L1"), Side.LEFT)
                            wires += Wire(0, "L", "tCOM")
                            wires += Wire(0, "L1", "tL1")
                        } else {
                            val i = feed()
                            wires += Wire(i, "L", "tCOM")
                        }
                    }
                }
            }
            PinType.PANEL -> Unit
        }

        // Positions: connectors in one row, device terminals in a row on top of the device.
        fun place(list: List<Node>, y: Float) {
            val n = list.size
            list.forEachIndexed { k, node ->
                node.x = 150f + (k + 0.5f) * (160f / n)
                node.y = y
            }
        }
        place(nodes.filter { !it.terminal }, CONN_Y)
        place(nodes.filter { it.terminal }, TERM_Y)
        val byId = nodes.associateBy { it.id }

        fun coreEnd(cable: Int, core: String): Pair<Float, Float> {
            val cb = cables[cable]
            val k = cb.cores.indexOf(core)
            return when (cb.side) {
                Side.LEFT -> 70f to (70f + k * 26f)
                Side.RIGHT -> (WIDTH - 70f) to (70f + k * 26f)
                Side.TOP -> (200f + k * 30f) to 60f
            }
        }

        c.drawText(context.getString(R.string.conn_title, name), WIDTH / 2f, 22f, title)

        // Device body
        val terms = nodes.filter { it.terminal }
        if (terms.isNotEmpty()) {
            val body = RectF(140f, TERM_Y - 12f, 320f, TERM_Y + 50f)
            c.drawRoundRect(body, 8f, 8f, deviceFill)
            c.drawRoundRect(body, 8f, 8f, outline)
            c.drawText(name, body.centerX(), body.bottom - 10f, centerText)
        }

        // Cables: grey sheath with the label
        cables.forEachIndexed { ci, cb ->
            when (cb.side) {
                Side.LEFT -> {
                    c.drawRoundRect(RectF(8f, 58f, 40f, 70f + (cb.cores.size - 1) * 26f + 12f), 6f, 6f, sheath)
                    c.drawText(cb.label, 8f, 48f, text)
                }
                Side.RIGHT -> {
                    c.drawRoundRect(RectF(WIDTH - 40f, 58f, WIDTH - 8f, 70f + (cb.cores.size - 1) * 26f + 12f), 6f, 6f, sheath)
                    val w = text.measureText(cb.label)
                    c.drawText(cb.label, WIDTH - 8f - w, 48f, text)
                }
                Side.TOP -> {
                    c.drawRoundRect(RectF(188f, 30f, 200f + (cb.cores.size - 1) * 30f + 12f, 44f), 6f, 6f, sheath)
                    c.drawText(cb.label, 200f + cb.cores.size * 30f, 42f, text)
                }
            }
            cb.cores.forEach { core ->
                val (x, y) = coreEnd(ci, core)
                val (sx, sy) = when (cb.side) {
                    Side.LEFT -> 40f to y
                    Side.RIGHT -> (WIDTH - 40f) to y
                    Side.TOP -> x to 44f
                }
                drawWire(c, core, floatArrayOf(sx, sy, x, y))
                c.drawText(if (core == "L1") "L↑" else core, if (cb.side == Side.RIGHT) x + 4f else x - 22f, y - 4f, text)
            }
        }

        // Wires from cable cores to connectors/terminals: across, then down.
        for (w in wires) {
            val node = byId[w.node] ?: continue
            val (x, y) = coreEnd(w.cable, w.core)
            val pts = if (cables[w.cable].side == Side.TOP) {
                floatArrayOf(x, y, x, CONN_Y - 30f, node.x, CONN_Y - 30f, node.x, node.y)
            } else {
                floatArrayOf(x, y, node.x, y, node.x, node.y)
            }
            drawWire(c, w.core, pts)
        }
        for (l in links) {
            val a = byId[l.from] ?: continue
            val b = byId[l.to] ?: continue
            drawWire(c, l.core, floatArrayOf(a.x, a.y, b.x, b.y))
        }

        // Nodes on top of the wires
        for (node in nodes) {
            if (node.terminal) {
                c.drawCircle(node.x, node.y, 8f, fill)
                c.drawCircle(node.x, node.y, 8f, outline)
                c.drawLine(node.x - 5f, node.y + 5f, node.x + 5f, node.y - 5f, outline)
                c.drawText(node.label, node.x, node.y + 24f, centerText)
            } else {
                val r = RectF(node.x - 14f, node.y - 9f, node.x + 14f, node.y + 9f)
                c.drawRoundRect(r, 4f, 4f, fill)
                c.drawRoundRect(r, 4f, 4f, outline)
                c.drawText(node.label, node.x, node.y + 4f, centerText)
            }
        }
        if (nodes.any { !it.terminal }) c.drawText(context.getString(R.string.conn_connector), 330f, CONN_Y + 4f, text)

        c.drawText(context.getString(R.string.conn_legend), WIDTH / 2f, HEIGHT - 10f, centerText)
    }

    private fun drawWire(c: Canvas, core: String, pts: FloatArray) {
        wire.color = coreColor(core)
        val path = android.graphics.Path()
        path.moveTo(pts[0], pts[1])
        var k = 2
        while (k < pts.size) { path.lineTo(pts[k], pts[k + 1]); k += 2 }
        c.drawPath(path, wire)
        if (core == "PE") c.drawPath(path, peStripe)
    }
}
