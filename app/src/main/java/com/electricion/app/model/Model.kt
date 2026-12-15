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
    /** Fixed: the position and the height can't be changed until unlocked. */
    val locked: Boolean = false,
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
    /** Cable length measured on site, in metres. When set it replaces the estimate. */
    val measuredM: Float? = null,
    /** Extra metres added to the estimate (e.g. inside the board, detours). */
    val extraM: Float = 0f,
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
    /** Reserve added to estimated cable lengths, in percent. */
    val cableReservePct: Int = 10,
    /** How far below the ceiling cables run horizontally, in metres. */
    val cableRunBelowCeilingM: Float = 0.30f,
    val rooms: List<Room> = emptyList(),
    val pins: List<Pin> = emptyList(),
    val circuits: List<Circuit> = emptyList(),
    /** The distribution board as built by hand. Null means it is generated from the circuits. */
    val panel: PanelLayout? = null,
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

/** Modular (DIN-rail) devices that can go into a distribution board. */
@Serializable
enum class DeviceKind {
    MAIN_SWITCH, MCB, RCD, RCBO, SPD, CONTACTOR, IMPULSE_RELAY, STAIR_TIMER, TIME_SWITCH,
    ENERGY_METER, PHASE_LAMPS, DIN_SOCKET, BELL_TRANSFORMER, N_BAR, PE_BAR, BLANK,
}

@Serializable
data class PanelDevice(
    val id: String = newId(),
    val kind: DeviceKind,
    /** Number of poles: 1, 2 (1P+N), 3 or 4 (3P+N). */
    val poles: Int = 1,
    val ratingA: Int = 16,
    /** Tripping curve for breakers: B, C or D. */
    val curve: String = "C",
    /** Residual current sensitivity for RCD/RCBO, in mA. */
    val sensitivityMa: Int = 30,
    val circuitId: String? = null,
    val label: String = "",
    /** DIN rail row, from the top (0). */
    val row: Int = 0,
)

@Serializable
data class PanelLayout(
    val modulesPerRow: Int = 12,
    val rows: Int = 2,
    /** Devices in order; within a row they sit left to right in this order. */
    val devices: List<PanelDevice> = emptyList(),
)

/** Width of a device in 18 mm modules. */
fun PanelDevice.modules(): Int = when (kind) {
    DeviceKind.MCB -> poles.coerceIn(1, 4)
    DeviceKind.MAIN_SWITCH, DeviceKind.RCD, DeviceKind.RCBO, DeviceKind.SPD -> if (poles >= 3) 4 else 2
    DeviceKind.ENERGY_METER -> if (poles >= 3) 4 else 1
    DeviceKind.CONTACTOR, DeviceKind.TIME_SWITCH, DeviceKind.BELL_TRANSFORMER, DeviceKind.N_BAR, DeviceKind.PE_BAR -> 2
    DeviceKind.DIN_SOCKET -> 3
    DeviceKind.IMPULSE_RELAY, DeviceKind.STAIR_TIMER, DeviceKind.PHASE_LAMPS, DeviceKind.BLANK -> 1
}

/** A new device of this kind with typical settings. */
fun DeviceKind.newDevice(row: Int): PanelDevice = when (this) {
    DeviceKind.MAIN_SWITCH -> PanelDevice(kind = this, poles = 2, ratingA = 40, row = row)
    DeviceKind.MCB -> PanelDevice(kind = this, poles = 1, ratingA = 16, curve = "C", row = row)
    DeviceKind.RCD -> PanelDevice(kind = this, poles = 2, ratingA = 40, sensitivityMa = 30, row = row)
    DeviceKind.RCBO -> PanelDevice(kind = this, poles = 2, ratingA = 16, curve = "C", sensitivityMa = 30, row = row)
    DeviceKind.SPD -> PanelDevice(kind = this, poles = 2, ratingA = 20, row = row)
    DeviceKind.CONTACTOR -> PanelDevice(kind = this, poles = 2, ratingA = 25, row = row)
    DeviceKind.IMPULSE_RELAY -> PanelDevice(kind = this, poles = 1, ratingA = 16, row = row)
    DeviceKind.STAIR_TIMER -> PanelDevice(kind = this, poles = 1, ratingA = 16, row = row)
    DeviceKind.TIME_SWITCH -> PanelDevice(kind = this, poles = 1, ratingA = 16, row = row)
    DeviceKind.ENERGY_METER -> PanelDevice(kind = this, poles = 1, ratingA = 63, row = row)
    DeviceKind.PHASE_LAMPS -> PanelDevice(kind = this, poles = 1, ratingA = 0, row = row)
    DeviceKind.DIN_SOCKET -> PanelDevice(kind = this, poles = 1, ratingA = 16, row = row)
    DeviceKind.BELL_TRANSFORMER -> PanelDevice(kind = this, poles = 1, ratingA = 0, row = row)
    DeviceKind.N_BAR, DeviceKind.PE_BAR, DeviceKind.BLANK -> PanelDevice(kind = this, poles = 1, ratingA = 0, row = row)
}
