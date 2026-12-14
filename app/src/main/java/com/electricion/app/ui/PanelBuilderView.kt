package com.electricion.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.electricion.app.R
import com.electricion.app.model.DeviceKind
import com.electricion.app.model.PanelDevice
import com.electricion.app.model.PanelLayout
import com.electricion.app.model.Project
import com.electricion.app.model.newDevice
import kotlin.math.min

/**
 * Builds the distribution board by hand: add devices from the catalogue, set ratings, curves, poles
 * and circuits, move them along and between DIN rails. Every change goes through [onChange] (so undo works).
 */
@Composable
fun PanelBuilderView(project: Project, onChange: (PanelLayout) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val renderer = remember { CabinetRenderer(context) }
    val layout = project.effectivePanel(context)
    val currentProject by rememberUpdatedState(project)
    var selectedId by remember { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<PanelDevice?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var fit by remember { mutableFloatStateOf(1f) }

    fun change(devices: List<PanelDevice>, l: PanelLayout = layout) = onChange(l.copy(devices = devices))
    fun update(id: String, f: (PanelDevice) -> PanelDevice) = change(layout.devices.map { if (it.id == id) f(it) else it })
    val selected = layout.devices.find { it.id == selectedId }

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = { catalog = true }) { Text("+ " + stringResource(R.string.add_device)) }
            OutlinedButton(onClick = { onChange(project.autoPanel(context, layout.modulesPerRow)); selectedId = null }) {
                Text(stringResource(R.string.auto_fill))
            }
            Text(stringResource(R.string.rows) + ":", style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = layout.rows > 1, onClick = {
                val last = layout.rows - 1
                onChange(layout.copy(rows = last, devices = layout.devices.map { if (it.row >= last) it.copy(row = last - 1) else it }))
            }) { Text("−") }
            Text("${layout.rows}")
            TextButton(onClick = { onChange(layout.copy(rows = layout.rows + 1)) }) { Text("+") }
            Text(stringResource(R.string.modules_per_row) + ":", style = MaterialTheme.typography.bodySmall)
            listOf(12, 18, 24).forEach { m ->
                FilterChip(selected = layout.modulesPerRow == m, onClick = { onChange(layout.copy(modulesPerRow = m)) }, label = { Text("$m") })
            }
        }
        Text(stringResource(R.string.panel_hint), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)

        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(Color.White)
                .pointerInput(Unit) {
                    detectTransformGestures { _, p, z, _ ->
                        zoom = (zoom * z).coerceIn(0.4f, 6f)
                        pan += p
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { o ->
                        val s = fit * zoom
                        val x = (o.x - pan.x) / s
                        val y = (o.y - pan.y) / s
                        selectedId = renderer.deviceRects(currentProject).firstOrNull { (_, r) -> r.contains(x, y) }?.first
                    }
                },
        ) {
            val b = renderer.bounds(project)
            fit = min(size.width / b.width(), size.height / (b.height() * 0.75f))
            drawIntoCanvas {
                val c = it.nativeCanvas
                c.save()
                c.translate(pan.x, pan.y)
                c.scale(fit * zoom, fit * zoom)
                renderer.draw(c, project, selectedId)
                c.restore()
            }
        }

        if (selected != null) {
            DeviceEditor(
                project = project,
                d = selected,
                rows = layout.rows,
                onUpdate = { f -> update(selected.id, f) },
                onMove = { dir ->
                    // Swap with the neighbour in the same row.
                    val sameRow = layout.devices.filter { it.row == selected.row }
                    val k = sameRow.indexOfFirst { it.id == selected.id }
                    val other = sameRow.getOrNull(k + dir)
                    if (other != null) {
                        val list = layout.devices.toMutableList()
                        val i = list.indexOfFirst { it.id == selected.id }
                        val j = list.indexOfFirst { it.id == other.id }
                        list[i] = other; list[j] = selected
                        change(list)
                    }
                },
                onRow = { dir ->
                    val r = (selected.row + dir).coerceIn(0, layout.rows - 1)
                    // Move to the end of the other row.
                    change(layout.devices.filter { it.id != selected.id } + selected.copy(row = r))
                },
                onRename = { rename = selected },
                onDelete = { change(layout.devices.filter { it.id != selected.id }); selectedId = null },
            )
        }
    }

    if (catalog) {
        AlertDialog(
            onDismissRequest = { catalog = false },
            title = { Text(stringResource(R.string.add_device)) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    DeviceKind.entries.forEach { k ->
                        Text(
                            deviceKindLabel(context, k),
                            Modifier.fillMaxWidth().clickable {
                                val row = selected?.row ?: (layout.rows - 1)
                                val d = k.newDevice(row)
                                // Put a new device right after the selected one, otherwise at the end.
                                val list = layout.devices.toMutableList()
                                val i = list.indexOfFirst { it.id == selectedId }
                                if (i >= 0) list.add(i + 1, d) else list.add(d)
                                change(list)
                                selectedId = d.id
                                catalog = false
                            }.padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { catalog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    rename?.let { d ->
        TextInputDialog(
            title = stringResource(R.string.device_label),
            initial = project.deviceCaption(context, d),
            onDismiss = { rename = null },
            onOk = { s -> update(d.id) { it.copy(label = s) }; rename = null },
        )
    }
}

@Composable
private fun DeviceEditor(
    project: Project,
    d: PanelDevice,
    rows: Int,
    onUpdate: ((PanelDevice) -> PanelDevice) -> Unit,
    onMove: (Int) -> Unit,
    onRow: (Int) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val hasRating = d.kind !in setOf(DeviceKind.N_BAR, DeviceKind.PE_BAR, DeviceKind.BLANK, DeviceKind.PHASE_LAMPS, DeviceKind.BELL_TRANSFORMER)
    val hasCurve = d.kind == DeviceKind.MCB || d.kind == DeviceKind.RCBO
    val hasSens = d.kind == DeviceKind.RCD || d.kind == DeviceKind.RCBO
    val poleChoices = when (d.kind) {
        DeviceKind.MCB -> listOf(1, 2, 3, 4)
        DeviceKind.MAIN_SWITCH, DeviceKind.RCD, DeviceKind.RCBO, DeviceKind.SPD, DeviceKind.ENERGY_METER -> listOf(2, 4)
        else -> emptyList()
    }
    val ratings = when (d.kind) {
        DeviceKind.MAIN_SWITCH, DeviceKind.RCD -> listOf(25, 32, 40, 63, 80, 100)
        DeviceKind.CONTACTOR -> listOf(16, 20, 25, 40, 63)
        DeviceKind.ENERGY_METER -> listOf(40, 63, 80, 100)
        else -> listOf(6, 10, 13, 16, 20, 25, 32, 40, 50, 63)
    }
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(deviceKindLabel(context, d.kind) + " · " + deviceMarking(d) + " · " + polesLabel(d.poles), style = MaterialTheme.typography.titleSmall)
            if (poleChoices.isNotEmpty()) ChipRow(stringResource(R.string.poles)) {
                poleChoices.forEach { n -> FilterChip(selected = d.poles == n, onClick = { onUpdate { it.copy(poles = n) } }, label = { Text(polesLabel(n)) }) }
            }
            if (hasRating) ChipRow(stringResource(R.string.rating)) {
                ratings.forEach { a -> FilterChip(selected = d.ratingA == a, onClick = { onUpdate { it.copy(ratingA = a) } }, label = { Text("${a}A") }) }
            }
            if (hasCurve) ChipRow(stringResource(R.string.curve)) {
                listOf("B", "C", "D").forEach { cv -> FilterChip(selected = d.curve == cv, onClick = { onUpdate { it.copy(curve = cv) } }, label = { Text(cv) }) }
            }
            if (hasSens) ChipRow("IΔn") {
                listOf(10, 30, 100, 300).forEach { ma -> FilterChip(selected = d.sensitivityMa == ma, onClick = { onUpdate { it.copy(sensitivityMa = ma) } }, label = { Text("${ma}mA") }) }
            }
            ChipRow(stringResource(R.string.circuit)) {
                FilterChip(selected = d.circuitId == null, onClick = { onUpdate { it.copy(circuitId = null) } }, label = { Text("—") })
                project.circuits.forEach { c ->
                    FilterChip(selected = d.circuitId == c.id, onClick = { onUpdate { it.copy(circuitId = c.id) } }, label = { Text(c.name) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onMove(-1) }) { Text("◀") }
                OutlinedButton(onClick = { onMove(1) }) { Text("▶") }
                OutlinedButton(enabled = d.row > 0, onClick = { onRow(-1) }) { Text(stringResource(R.string.row_up)) }
                OutlinedButton(enabled = d.row < rows - 1, onClick = { onRow(1) }) { Text(stringResource(R.string.row_down)) }
                OutlinedButton(onClick = onRename) { Text(stringResource(R.string.rename)) }
                OutlinedButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
            }
        }
    }
}

@Composable
private fun ChipRow(label: String, content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label:", style = MaterialTheme.typography.bodySmall)
        content()
    }
}
