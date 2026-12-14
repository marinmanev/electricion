package com.electricion.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.electricion.app.R
import com.electricion.app.model.Circuit
import com.electricion.app.model.CircuitPalette

/** Parses a number typed with either a dot or a comma (Bulgarian keyboards use a comma). */
fun parseNumber(s: String): Float? = s.trim().replace(',', '.').toFloatOrNull()

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    numeric: Boolean = false,
    allowZero: Boolean = false,
    onDismiss: () -> Unit,
    onOk: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val valid = if (numeric) parseNumber(text)?.let { if (allowZero) it >= 0f else it > 0f } == true else text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onOk(text.trim()) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ConfirmDialog(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CircuitDialog(
    initial: Circuit,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (Circuit) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var breaker by remember { mutableStateOf(initial.breakerA.toString()) }
    var cable by remember { mutableStateOf(initial.cable) }
    var color by remember { mutableIntStateOf(initial.color) }
    var rcd by remember { mutableStateOf(initial.rcd) }
    val breakerVal = breaker.trim().toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.add_circuit else R.string.edit_circuit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.circuit_name)) }, singleLine = true)
                OutlinedTextField(
                    breaker, { breaker = it }, label = { Text(stringResource(R.string.breaker_a)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(cable, { cable = it }, label = { Text(stringResource(R.string.cable_type)) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rcd, onCheckedChange = { rcd = it })
                    Text(stringResource(R.string.on_rcd))
                }
                Text(stringResource(R.string.colour))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircuitPalette.forEach { c ->
                        val sel = c == color
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(32.dp)
                                .background(Color(c), CircleShape)
                                .border(if (sel) 3.dp else 0.dp, Color.Black, CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && breakerVal != null,
                onClick = { onSave(initial.copy(name = name.trim(), breakerA = breakerVal ?: 16, cable = cable.trim(), color = color, rcd = rcd)) },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            if (!isNew) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Corner names used on the plan: A, B, C, … */
fun cornerName(i: Int): String = ('A' + i % 26).toString() + if (i >= 26) (i / 26).toString() else ""

/** One step of walking round a room: type the real length of one wall, then go to the next. */
@Composable
fun WallMeasureDialog(
    title: String,
    initial: String,
    isLast: Boolean,
    onDismiss: () -> Unit,
    onNext: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val valid = parseNumber(text)?.let { it > 0f } == true
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.wall_length)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onNext(text.trim()) }) {
                Text(stringResource(if (isLast) R.string.done else R.string.next))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun SettingsDialog(
    ceiling: Float,
    mainSwitchA: Int,
    socketH: Float,
    switchH: Float,
    onDismiss: () -> Unit,
    onOk: (Float, Int, Float, Float, Boolean) -> Unit,
) {
    var ceilingText by remember { mutableStateOf("%.2f".format(ceiling)) }
    var mainText by remember { mutableStateOf(mainSwitchA.toString()) }
    var socketText by remember { mutableStateOf("%.2f".format(socketH)) }
    var switchText by remember { mutableStateOf("%.2f".format(switchH)) }
    var applyAll by remember { mutableStateOf(false) }
    val c = parseNumber(ceilingText)?.takeIf { it > 0f }
    val m = mainText.trim().toIntOrNull()?.takeIf { it > 0 }
    val so = parseNumber(socketText)?.takeIf { it >= 0f }
    val sw = parseNumber(switchText)?.takeIf { it >= 0f }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    ceilingText, { ceilingText = it }, label = { Text(stringResource(R.string.ceiling_height)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    mainText, { mainText = it }, label = { Text(stringResource(R.string.main_switch_a)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    socketText, { socketText = it }, label = { Text(stringResource(R.string.socket_height)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    switchText, { switchText = it }, label = { Text(stringResource(R.string.switch_height)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                    Text(stringResource(R.string.apply_all))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = c != null && m != null && so != null && sw != null,
                onClick = { onOk(c!!, m!!, so!!, sw!!, applyAll) },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
