package com.electricion.app.ui

import android.content.Context
import com.electricion.app.R
import com.electricion.app.model.DeviceKind
import com.electricion.app.model.PanelDevice
import com.electricion.app.model.PanelLayout
import com.electricion.app.model.Project
import com.electricion.app.model.modules
import com.electricion.app.model.newDevice

fun deviceKindLabel(context: Context, k: DeviceKind): String = context.getString(
    when (k) {
        DeviceKind.MAIN_SWITCH -> R.string.dev_main_switch
        DeviceKind.MCB -> R.string.dev_mcb
        DeviceKind.RCD -> R.string.dev_rcd
        DeviceKind.RCBO -> R.string.dev_rcbo
        DeviceKind.SPD -> R.string.dev_spd
        DeviceKind.CONTACTOR -> R.string.dev_contactor
        DeviceKind.IMPULSE_RELAY -> R.string.dev_impulse_relay
        DeviceKind.STAIR_TIMER -> R.string.dev_stair_timer
        DeviceKind.TIME_SWITCH -> R.string.dev_time_switch
        DeviceKind.ENERGY_METER -> R.string.dev_energy_meter
        DeviceKind.PHASE_LAMPS -> R.string.dev_phase_lamps
        DeviceKind.DIN_SOCKET -> R.string.dev_din_socket
        DeviceKind.BELL_TRANSFORMER -> R.string.dev_bell_transformer
        DeviceKind.N_BAR -> R.string.dev_n_bar
        DeviceKind.PE_BAR -> R.string.dev_pe_bar
        DeviceKind.BLANK -> R.string.dev_blank
    },
)

fun polesLabel(poles: Int) = when (poles) {
    2 -> "1P+N"
    4 -> "3P+N"
    else -> "${poles}P"
}

/** Short marking printed on the front of the device. */
fun deviceMarking(d: PanelDevice): String = when (d.kind) {
    DeviceKind.MCB -> "${d.curve}${d.ratingA}"
    DeviceKind.MAIN_SWITCH -> "${d.ratingA}A"
    DeviceKind.RCD -> "${d.ratingA}A ${d.sensitivityMa}mA"
    DeviceKind.RCBO -> "${d.curve}${d.ratingA} ${d.sensitivityMa}mA"
    DeviceKind.SPD -> "SPD"
    DeviceKind.CONTACTOR -> "KM ${d.ratingA}A"
    DeviceKind.IMPULSE_RELAY -> "IR"
    DeviceKind.STAIR_TIMER -> "T"
    DeviceKind.TIME_SWITCH -> "TS"
    DeviceKind.ENERGY_METER -> "kWh"
    DeviceKind.PHASE_LAMPS -> "L"
    DeviceKind.DIN_SOCKET -> "230V"
    DeviceKind.BELL_TRANSFORMER -> "8-12V"
    DeviceKind.N_BAR -> "N"
    DeviceKind.PE_BAR -> "PE"
    DeviceKind.BLANK -> ""
}

/** Text under the device: its own label, else its circuit's name, else the kind. */
fun Project.deviceCaption(context: Context, d: PanelDevice): String =
    d.label.ifBlank { circuits.find { it.id == d.circuitId }?.name ?: deviceKindLabel(context, d.kind) }

/** The panel as built by hand, or one generated from the circuits. */
fun Project.effectivePanel(context: Context): PanelLayout = panel ?: autoPanel(context)

/**
 * A panel generated from the circuits: main switch, circuits without RCD,
 * RCD with its circuits, then N and PE bars. Devices wrap onto the next rail when a row is full.
 */
fun Project.autoPanel(context: Context, modulesPerRow: Int = panel?.modulesPerRow ?: 12): PanelLayout {
    val list = mutableListOf<PanelDevice>()
    list += DeviceKind.MAIN_SWITCH.newDevice(0).copy(ratingA = mainSwitchA)
    circuits.filter { !it.rcd }.forEach { list += DeviceKind.MCB.newDevice(0).copy(ratingA = it.breakerA, circuitId = it.id) }
    val rcd = circuits.filter { it.rcd }
    if (rcd.isNotEmpty()) {
        list += DeviceKind.RCD.newDevice(0).copy(ratingA = mainSwitchA)
        rcd.forEach { list += DeviceKind.MCB.newDevice(0).copy(ratingA = it.breakerA, circuitId = it.id) }
    }
    list += DeviceKind.N_BAR.newDevice(0)
    list += DeviceKind.PE_BAR.newDevice(0)
    // Assign rows so no row is over-full.
    var row = 0
    var used = 0
    val placed = list.map { d ->
        if (used + d.modules() > modulesPerRow) { row++; used = 0 }
        used += d.modules()
        d.copy(row = row)
    }
    return PanelLayout(modulesPerRow = modulesPerRow, rows = maxOf(row + 1, 1), devices = placed)
}

/** Bill of materials: one line per kind of device, with the count. */
fun Project.billOfMaterials(context: Context): List<String> {
    val layout = effectivePanel(context)
    return layout.devices
        .groupBy { listOf(it.kind, it.poles, it.ratingA, it.curve, it.sensitivityMa) }
        .map { (_, group) ->
            val d = group.first()
            val spec = buildList {
                if (d.kind in setOf(DeviceKind.MCB, DeviceKind.MAIN_SWITCH, DeviceKind.RCD, DeviceKind.RCBO, DeviceKind.SPD, DeviceKind.CONTACTOR, DeviceKind.ENERGY_METER)) {
                    add(polesLabel(d.poles))
                }
                if (d.kind == DeviceKind.MCB || d.kind == DeviceKind.RCBO) add("${d.curve}${d.ratingA}") else if (d.ratingA > 0) add("${d.ratingA}A")
                if (d.kind == DeviceKind.RCD || d.kind == DeviceKind.RCBO) add("${d.sensitivityMa}mA")
                add("${d.modules()} mod")
            }.joinToString(", ")
            "${group.size} × ${deviceKindLabel(context, d.kind)} ($spec)"
        }
}
