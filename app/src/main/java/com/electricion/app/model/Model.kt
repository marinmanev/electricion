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
    /** Doors and windows in this room's walls. */
    val openings: List<Opening> = emptyList(),
)

@Serializable
enum class OpeningType { DOOR, WINDOW }

/** A door or window in one wall of a room. */
@Serializable
data class Opening(
    val id: String = newId(),
    val type: OpeningType,
    /** Index of the wall: from corner [wall] to corner [wall]+1. */
    val wall: Int,
    /** Distance from the wall's first corner to the near edge of the opening, in metres. */
    val offsetM: Float,
    val widthM: Float,
    val heightM: Float,
    /** Height of the window sill above the floor (0 for doors). */
    val sillM: Float = 0f,
)

@Serializable
enum class SwitchKind { ONE_WAY, DOUBLE, TWO_WAY, INTERMEDIATE, DIMMER, PUSH_BUTTON }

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
    /** Own name, e.g. "K1.3". Blank means an automatic name from the circuit and type. */
    val name: String = "",
    /** Kind of switch (only for switches). */
    val switchKind: SwitchKind = SwitchKind.ONE_WAY,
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
    /** Default mounting heights for new points, in metres. */
    val socketHeightM: Float = 0.30f,
    val switchHeightM: Float = 1.10f,
    val rooms: List<Room> = emptyList(),
    val pins: List<Pin> = emptyList(),
    val circuits: List<Circuit> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

fun newId(): String = UUID.randomUUID().toString()

/** Mounting height used when a new point is placed. */
fun Project.defaultHeight(type: PinType): Float = when (type) {
    PinType.SOCKET -> socketHeightM
    PinType.SWITCH -> switchHeightM
    PinType.LIGHT -> ceilingHeightM
    PinType.JUNCTION_BOX -> ceilingHeightM - 0.30f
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
