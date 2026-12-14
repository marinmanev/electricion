package com.electricion.app.ui

import android.content.Context
import com.electricion.app.R
import com.electricion.app.model.OpeningType
import com.electricion.app.model.Pin
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.model.SwitchKind

fun pinPrefix(context: Context, type: PinType): String = context.getString(
    when (type) {
        PinType.SOCKET -> R.string.prefix_socket
        PinType.SWITCH -> R.string.prefix_switch
        PinType.LIGHT -> R.string.prefix_light
        PinType.JUNCTION_BOX -> R.string.prefix_junction
        PinType.PANEL -> R.string.prefix_panel
    },
)

/**
 * The point's name: its own name if it has one, otherwise an automatic one from the circuit number,
 * type and order, e.g. "S2.3" = third socket on circuit 2.
 */
fun Project.labelOf(context: Context, pin: Pin): String {
    if (pin.name.isNotBlank()) return pin.name
    val prefix = pinPrefix(context, pin.type)
    if (pin.type == PinType.PANEL) return prefix + (pins.filter { it.type == PinType.PANEL }.indexOfFirst { it.id == pin.id } + 1)
    val ci = circuits.indexOfFirst { it.id == pin.circuitId }
    val n = pins.filter { it.type == pin.type && it.circuitId == pin.circuitId }.indexOfFirst { it.id == pin.id } + 1
    return if (ci >= 0) "$prefix${ci + 1}.$n" else "$prefix-$n"
}

fun switchKindLabel(context: Context, kind: SwitchKind): String = context.getString(
    when (kind) {
        SwitchKind.ONE_WAY -> R.string.sw_one_way
        SwitchKind.DOUBLE -> R.string.sw_double
        SwitchKind.TWO_WAY -> R.string.sw_two_way
        SwitchKind.INTERMEDIATE -> R.string.sw_intermediate
        SwitchKind.DIMMER -> R.string.sw_dimmer
        SwitchKind.PUSH_BUTTON -> R.string.sw_push
    },
)

fun openingLabel(context: Context, type: OpeningType): String =
    context.getString(if (type == OpeningType.DOOR) R.string.door else R.string.window)
