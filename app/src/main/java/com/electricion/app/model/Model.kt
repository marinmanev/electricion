package com.electricion.app.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** A point on the floor plan, in metres. x grows to the right, y grows downwards. */
@Serializable
data class Pt(val x: Float, val y: Float)

@Serializable
data class Room(
    val id: String = newId(),
    val name: String,
    /** Corners of the room, in order. The last corner connects back to the first. */
    val points: List<Pt>,
)

@Serializable
enum class PinType { SOCKET, SWITCH, LIGHT, JUNCTION_BOX, PANEL }

@Serializable
data class Pin(
    val id: String = newId(),
    val type: PinType,
    val x: Float,
    val y: Float,
    /** Mounting height above the finished floor, in metres. */
    val heightM: Float,
    /** The circuit (electrical line) this point belongs to, or null if unassigned. */
    val circuitId: String? = null,
    val note: String = "",
    /** For a switch: the lights it controls. Empty means the nearest light on the same circuit. */
    val controls: List<String> = emptyList(),
)

@Serializable
data class Circuit(
    val id: String = newId(),
    val name: String,
    /** ARGB colour used to draw this circuit. */
    val color: Int,
    val breakerA: Int = 16,
    val cable: String = "3x2.5",
    /** Whether this circuit is protected by the residual current device (RCD, 30 mA). */
    val rcd: Boolean = true,
)

@Serializable
data class Project(
    val id: String = newId(),
    val name: String,
    val ceilingHeightM: Float = 2.6f,
    /** Rating of the board's main switch, in amps. */
    val mainSwitchA: Int = 40,
    val rooms: List<Room> = emptyList(),
    val pins: List<Pin> = emptyList(),
    val circuits: List<Circuit> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

fun newId(): String = UUID.randomUUID().toString()

/** Typical mounting heights used when a new point is placed. */
fun PinType.defaultHeight(ceiling: Float): Float = when (this) {
    PinType.SOCKET -> 0.30f
    PinType.SWITCH -> 1.10f
    PinType.LIGHT -> ceiling
    PinType.JUNCTION_BOX -> ceiling - 0.30f
    PinType.PANEL -> 1.60f
}

/** A palette of well separated colours for circuits. */
val CircuitPalette: List<Int> = listOf(
    0xFFE53935.toInt(), // red
    0xFF1E88E5.toInt(), // blue
    0xFF43A047.toInt(), // green
    0xFFFB8C00.toInt(), // orange
    0xFF8E24AA.toInt(), // purple
    0xFF00ACC1.toInt(), // cyan
    0xFF6D4C41.toInt(), // brown
    0xFFD81B60.toInt(), // pink
    0xFF7CB342.toInt(), // light green
    0xFF3949AB.toInt(), // indigo
)
