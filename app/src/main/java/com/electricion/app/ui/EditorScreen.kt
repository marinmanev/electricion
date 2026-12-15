package com.electricion.app.ui

import android.graphics.RectF
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateListOf
import com.electricion.app.R
import com.electricion.app.data.ProjectStore
import com.electricion.app.export.DxfExporter
import com.electricion.app.export.PdfExporter
import com.electricion.app.export.PlanPrintAdapter
import com.electricion.app.geo.Geo
import com.electricion.app.geo.cableLength
import com.electricion.app.geo.lightsOf
import com.electricion.app.geo.nearestWall
import com.electricion.app.geo.pointOnWall
import com.electricion.app.model.Opening
import com.electricion.app.model.OpeningType
import com.electricion.app.model.SwitchKind
import com.electricion.app.model.Circuit
import com.electricion.app.model.CircuitPalette
import com.electricion.app.model.Pin
import com.electricion.app.model.PinType
import com.electricion.app.model.Project
import com.electricion.app.model.Pt
import com.electricion.app.model.Room
import com.electricion.app.model.defaultHeight

enum class Tool { SELECT, DRAW, PIN, OPENING, MEASURE, MOVE, DELETE }

/** Which value of a door or window is being edited. */
enum class OpeningField { FROM_START, FROM_END, WIDTH, HEIGHT, SILL }

enum class ViewMode { PLAN, THREE_D, SCHEMATIC, PANEL }

private sealed interface EditorDialog {
    data class NameRoom(val points: List<Pt>) : EditorDialog
    data class RenameRoom(val roomId: String) : EditorDialog
    data class WallLength(val roomId: String, val index: Int) : EditorDialog
    data class MeasureWall(val roomId: String, val index: Int) : EditorDialog
    data class PinHeight(val pinId: String) : EditorDialog
    data class Wiring(val pinId: String) : EditorDialog
    data class EditCircuit(val circuit: Circuit, val isNew: Boolean) : EditorDialog
    data object Circuits : EditorDialog
    data object Cables : EditorDialog
    data object Ceiling : EditorDialog
    data object Calculator : EditorDialog
    data class RenamePin(val pinId: String) : EditorDialog
    data class PinDistance(val pinId: String, val fromEnd: Boolean, val corner: String) : EditorDialog
    data class EditOpening(val roomId: String, val openingId: String, val field: OpeningField, val corner: String = "") : EditorDialog
}

@Composable
fun PinType.label(): String = stringResource(
    when (this) {
        PinType.SOCKET -> R.string.pin_socket
        PinType.SWITCH -> R.string.pin_switch
        PinType.LIGHT -> R.string.pin_light
        PinType.JUNCTION_BOX -> R.string.pin_junction
        PinType.PANEL -> R.string.pin_panel
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(store: ProjectStore, projectId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val renderer = remember(density) { PlanRenderer(density, context) }

    var project by remember { mutableStateOf(store.load(projectId) ?: Project(id = projectId, name = "?")) }
    var tool by remember { mutableStateOf(Tool.SELECT) }
    var pinType by remember { mutableStateOf(PinType.SOCKET) }
    var openingType by remember { mutableStateOf(OpeningType.DOOR) }
    var activeCircuit by remember { mutableStateOf(project.circuits.firstOrNull()?.id) }
    var visibleCircuit by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf(listOf<Pt>()) }
    var selection by remember { mutableStateOf<Selection?>(null) }
    var transform by remember { mutableStateOf<ViewTransform?>(null) }
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    var dragTarget by remember { mutableStateOf<Selection?>(null) }
    var measure by remember { mutableStateOf<Pair<Pt, Pt?>?>(null) }
    var view by remember { mutableStateOf(ViewMode.PLAN) }
    var menuOpen by remember { mutableStateOf(false) }
    val undoStack = remember { mutableStateListOf<Project>() }
    val redoStack = remember { mutableStateListOf<Project>() }

    fun pushUndo(old: Project) {
        undoStack.add(old)
        if (undoStack.size > 100) undoStack.removeAt(0)
        redoStack.clear()
    }

    /** Saves a change. With [record] the previous state goes on the undo stack. */
    fun save(p: Project, record: Boolean = true) {
        if (record) pushUndo(project)
        val np = p.copy(updatedAt = System.currentTimeMillis())
        project = np
        store.save(np)
    }

    fun updateRoom(id: String, record: Boolean = true, f: (Room) -> Room) =
        save(project.copy(rooms = project.rooms.map { if (it.id == id) f(it) else it }), record)
    fun updatePin(id: String, record: Boolean = true, f: (Pin) -> Pin) =
        save(project.copy(pins = project.pins.map { if (it.id == id) f(it) else it }), record)

    fun undo() {
        when {
            draft.isNotEmpty() -> draft = draft.dropLast(1)
            undoStack.isNotEmpty() -> {
                redoStack.add(project)
                project = undoStack.removeAt(undoStack.lastIndex)
                store.save(project)
                selection = null
            }
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(project)
        project = redoStack.removeAt(redoStack.lastIndex)
        store.save(project)
        selection = null
    }

    fun newCircuit(): Circuit {
        val n = project.circuits.size
        return Circuit(name = context.getString(R.string.circuit_default, n + 1), color = CircuitPalette[n % CircuitPalette.size])
    }

    fun hitTest(px: Float, py: Float): Selection? {
        val t = transform ?: return null
        val w = t.toWorld(px, py)
        val pinR = 24 * density / t.scale
        project.pins.minByOrNull { Geo.dist(Pt(it.x, it.y), w) }?.let {
            if (Geo.dist(Pt(it.x, it.y), w) < pinR) return Selection.PinSel(it.id)
        }
        // Doors and windows sit on walls, so check them before walls.
        val openR = 16 * density / t.scale
        for (room in project.rooms) {
            val n = room.points.size
            for (o in room.openings) {
                if (o.wall !in 0 until n) continue
                val a = room.points[o.wall]
                val b = room.points[(o.wall + 1) % n]
                val len = Geo.dist(a, b)
                if (len < 1e-4f) continue
                val ux = (b.x - a.x) / len
                val uy = (b.y - a.y) / len
                val along = (w.x - a.x) * ux + (w.y - a.y) * uy
                val off = kotlin.math.abs((w.x - a.x) * (-uy) + (w.y - a.y) * ux)
                if (off < openR && along >= o.offsetM - openR && along <= o.offsetM + o.widthM + openR) {
                    return Selection.OpeningSel(room.id, o.id)
                }
            }
        }
        var best: Selection? = null
        var bestD = 16 * density / t.scale
        for (room in project.rooms) {
            val pts = room.points
            for (i in pts.indices) {
                val d = Geo.distToSegment(w, pts[i], pts[(i + 1) % pts.size])
                if (d < bestD) {
                    bestD = d
                    best = Selection.WallSel(room.id, i)
                }
            }
        }
        if (best != null) return best
        project.rooms.lastOrNull { Geo.pointInPolygon(w, it.points) }?.let { return Selection.RoomSel(it.id) }
        return null
    }

    fun onTap(o: Offset) {
        val t = transform ?: return
        val w = t.toWorld(o.x, o.y)
        when (tool) {
            Tool.SELECT -> selection = hitTest(o.x, o.y)
            Tool.DRAW -> {
                val snapR = 20 * density / t.scale
                if (draft.size >= 3 && Geo.dist(w, draft[0]) < snapR) {
                    dialog = EditorDialog.NameRoom(draft)
                    return
                }
                // Snap to a corner of an existing room so neighbouring rooms share walls.
                val corner = project.rooms.flatMap { it.points }.minByOrNull { Geo.dist(it, w) }?.takeIf { Geo.dist(it, w) < snapR }
                draft = draft + (corner ?: Geo.snapOrtho(draft.lastOrNull(), w))
            }
            Tool.PIN -> {
                val p = Geo.snap(w)
                val pin = Pin(
                    type = pinType, x = p.x, y = p.y,
                    heightM = project.defaultHeight(pinType),
                    circuitId = if (pinType == PinType.PANEL) null else activeCircuit,
                )
                save(project.copy(pins = project.pins + pin))
            }
            Tool.MEASURE -> {
                // Snap to the nearest room corner or electrical point, otherwise to the grid.
                val snapR = 20 * density / t.scale
                val targets = project.rooms.flatMap { it.points } + project.pins.map { Pt(it.x, it.y) }
                val p = targets.minByOrNull { Geo.dist(it, w) }?.takeIf { Geo.dist(it, w) < snapR } ?: Geo.snap(w)
                val m = measure
                measure = if (m == null || m.second != null) p to null else m.first to p
            }
            Tool.OPENING -> {
                val ref = project.nearestWall(w) ?: return
                if (kotlin.math.abs(ref.offset) > 30 * density / t.scale) return
                val isDoor = openingType == OpeningType.DOOR
                val width = if (isDoor) 0.90f else 1.20f
                val offset = Geo.snap((ref.fromStart - width / 2f).coerceIn(0f, (ref.length - width).coerceAtLeast(0f)), 0.01f)
                val opening = Opening(
                    type = openingType, wall = ref.wall, offsetM = offset, widthM = width,
                    heightM = if (isDoor) 2.05f else 1.40f, sillM = if (isDoor) 0f else 0.90f,
                )
                updateRoom(ref.roomId) { it.copy(openings = it.openings + opening) }
                selection = Selection.OpeningSel(ref.roomId, opening.id)
            }
            Tool.DELETE -> when (val hit = hitTest(o.x, o.y)) {
                is Selection.OpeningSel -> updateRoom(hit.roomId) { r -> r.copy(openings = r.openings.filter { it.id != hit.openingId }) }
                is Selection.PinSel -> if (project.pins.find { it.id == hit.pinId }?.locked == true) {
                    Toast.makeText(context, R.string.pin_locked_toast, Toast.LENGTH_SHORT).show()
                } else save(project.copy(pins = project.pins.filter { it.id != hit.pinId }))
                is Selection.WallSel -> save(project.copy(rooms = project.rooms.filter { it.id != hit.roomId }))
                is Selection.RoomSel -> save(project.copy(rooms = project.rooms.filter { it.id != hit.roomId }))
                null -> Unit
            }
            Tool.MOVE -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(project.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                    }
                },
                actions = {
                    TextButton(enabled = draft.isNotEmpty() || undoStack.isNotEmpty(), onClick = { undo() }) {
                        Text("↶", color = Color.White, fontSize = 22.sp)
                    }
                    TextButton(enabled = redoStack.isNotEmpty(), onClick = { redo() }) {
                        Text("↷", color = Color.White, fontSize = 22.sp)
                    }
                    IconButton(onClick = {
                        store.save(project)
                        Toast.makeText(context, R.string.saved, Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Filled.Done, contentDescription = stringResource(R.string.save), tint = Color.White) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more), tint = Color.White)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.circuits)) }, onClick = {
                                menuOpen = false; dialog = EditorDialog.Circuits
                            })
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_pdf)) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    store.save(project)
                                    runCatching { PdfExporter.share(context, PdfExporter.export(context, project)) }
                                        .onFailure { Toast.makeText(context, it.message ?: "PDF", Toast.LENGTH_LONG).show() }
                                },
                            )
                            DropdownMenuItem(text = { Text(stringResource(R.string.cables_title)) }, onClick = {
                                menuOpen = false; dialog = EditorDialog.Cables
                            })
                            DropdownMenuItem(text = { Text("🧮  " + stringResource(R.string.calc_title)) }, onClick = {
                                menuOpen = false; dialog = EditorDialog.Calculator
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.export_dxf)) }, onClick = {
                                menuOpen = false
                                store.save(project)
                                runCatching { PdfExporter.share(context, DxfExporter.export(context, project), "application/dxf") }
                                    .onFailure { Toast.makeText(context, it.message ?: "DXF", Toast.LENGTH_LONG).show() }
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.print)) }, onClick = {
                                menuOpen = false
                                store.save(project)
                                runCatching { PlanPrintAdapter.print(context, project) }
                                    .onFailure { Toast.makeText(context, it.message ?: "Print", Toast.LENGTH_LONG).show() }
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.export_project)) }, onClick = {
                                menuOpen = false
                                store.save(project)
                                runCatching {
                                    val dir = java.io.File(context.cacheDir, "pdf").apply { mkdirs() }
                                    val f = java.io.File(dir, "${PdfExporter.safeName(project)}.electricion.json")
                                    f.writeText(store.toJson(project))
                                    PdfExporter.share(context, f, "application/json")
                                }.onFailure { Toast.makeText(context, it.message ?: "Export", Toast.LENGTH_LONG).show() }
                            })
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings)) },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = { menuOpen = false; dialog = EditorDialog.Ceiling },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Plan, 3D or wiring diagram
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(ViewMode.PLAN, R.string.view_plan, "📐"),
                    Triple(ViewMode.THREE_D, R.string.view_3d, "🧊"),
                    Triple(ViewMode.SCHEMATIC, R.string.view_schematic, "🔌"),
                    Triple(ViewMode.PANEL, R.string.view_panel, "🗄"),
                ).forEach { (v, label, icon) ->
                    FilterChip(
                        selected = view == v,
                        onClick = { view = v },
                        label = { Text(icon + "  " + stringResource(label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            // Tools
            if (view == ViewMode.PLAN) Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(Tool.SELECT, R.string.tool_select, "👆"),
                    Triple(Tool.DRAW, R.string.tool_draw, "✏️"),
                    Triple(Tool.PIN, R.string.tool_pin, "📍"),
                    Triple(Tool.OPENING, R.string.tool_opening, "🚪"),
                    Triple(Tool.MEASURE, R.string.tool_measure, "📏"),
                    Triple(Tool.MOVE, R.string.tool_move, "✋"),
                    Triple(Tool.DELETE, R.string.tool_delete, "🗑"),
                ).forEach { (t, label, icon) ->
                    FilterChip(
                        selected = tool == t,
                        onClick = {
                            tool = t
                            if (t != Tool.DRAW) draft = emptyList()
                            if (t != Tool.SELECT) selection = null
                            if (t != Tool.MEASURE) measure = null
                        },
                        label = { Text(icon + " " + stringResource(label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    )
                }
            }
            }
            }
            HorizontalDivider()

            // Options for the current tool
            if (view == ViewMode.PLAN) when (tool) {
                Tool.DRAW -> Column(Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.draw_hint), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(enabled = draft.isNotEmpty(), onClick = { draft = draft.dropLast(1) }) {
                            Text(stringResource(R.string.undo_point))
                        }
                        OutlinedButton(enabled = draft.size >= 3, onClick = { dialog = EditorDialog.NameRoom(draft) }) {
                            Text(stringResource(R.string.finish_room))
                        }
                    }
                }
                Tool.PIN -> Column(Modifier.padding(horizontal = 8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PinType.entries.forEach { pt ->
                            FilterChip(selected = pinType == pt, onClick = { pinType = pt }, label = { Text(pt.label()) })
                        }
                    }
                    if (pinType != PinType.PANEL) {
                        CircuitChooser(project.circuits, activeCircuit, onChoose = { activeCircuit = it }, onAdd = {
                            dialog = EditorDialog.EditCircuit(newCircuit(), isNew = true)
                        })
                    }
                }
                Tool.MEASURE -> {
                    val m = measure
                    val b = m?.second
                    val text = if (m != null && b != null) {
                        stringResource(R.string.measure_result, Geo.dist(m.first, b), kotlin.math.abs(b.x - m.first.x), kotlin.math.abs(b.y - m.first.y))
                    } else {
                        stringResource(R.string.measure_hint)
                    }
                    Text(text, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium)
                }
                Tool.MOVE -> Text(stringResource(R.string.move_hint), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)
                Tool.OPENING -> Column(Modifier.padding(horizontal = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = openingType == OpeningType.DOOR, onClick = { openingType = OpeningType.DOOR }, label = { Text(stringResource(R.string.door)) })
                        FilterChip(selected = openingType == OpeningType.WINDOW, onClick = { openingType = OpeningType.WINDOW }, label = { Text(stringResource(R.string.window)) })
                    }
                    Text(stringResource(R.string.opening_hint), style = MaterialTheme.typography.bodySmall)
                    selection?.let { sel -> if (sel is Selection.OpeningSel) OpeningPanel(project, sel,
                        onEdit = { f, corner -> dialog = EditorDialog.EditOpening(sel.roomId, sel.openingId, f, corner) },
                        onDelete = { updateRoom(sel.roomId) { r -> r.copy(openings = r.openings.filter { it.id != sel.openingId }) }; selection = null },
                    ) }
                }
                Tool.DELETE -> Text(stringResource(R.string.delete_hint), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)
                Tool.SELECT -> Unit
            }

            // The plan
            if (view == ViewMode.THREE_D) {
                Text(stringResource(R.string.view3d_hint), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)
                Plan3DView(project, visibleCircuit, Modifier.weight(1f).fillMaxWidth())
            } else if (view == ViewMode.PANEL) {
                PanelBuilderView(project, onChange = { save(project.copy(panel = it)) }, modifier = Modifier.weight(1f).fillMaxWidth())
            } else if (view == ViewMode.SCHEMATIC) {
                Text(stringResource(R.string.schematic_hint), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall)
                SchematicView(project, Modifier.weight(1f).fillMaxWidth())
            } else Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .background(Color.White)
                    .onSizeChanged { size ->
                        if (transform == null && size.width > 0) {
                            transform = ViewTransform.fit(project, RectF(0f, 0f, size.width.toFloat(), size.height.toFloat()))
                        }
                    }
                    .pointerInput(tool) {
                        if (tool == Tool.MOVE) {
                            detectDragGestures(
                                onDragStart = { o ->
                                    dragTarget = hitTest(o.x, o.y).let { hit ->
                                        when {
                                            hit is Selection.WallSel -> Selection.RoomSel(hit.roomId)
                                            hit is Selection.PinSel && project.pins.find { it.id == hit.pinId }?.locked == true -> {
                                                Toast.makeText(context, R.string.pin_locked_toast, Toast.LENGTH_SHORT).show()
                                                null
                                            }
                                            else -> hit
                                        }
                                    }
                                    if (dragTarget != null) pushUndo(project)
                                },
                                onDragEnd = {
                                    // Snap the moved item to the 5 cm grid, then save.
                                    when (val d = dragTarget) {
                                        is Selection.PinSel -> updatePin(d.pinId, record = false) { val s = Geo.snap(Pt(it.x, it.y)); it.copy(x = s.x, y = s.y) }
                                        is Selection.RoomSel -> updateRoom(d.roomId, record = false) {
                                            val f = it.points.first()
                                            it.copy(points = Geo.translate(it.points, Geo.snap(f.x) - f.x, Geo.snap(f.y) - f.y))
                                        }
                                        else -> Unit
                                    }
                                    dragTarget = null
                                },
                                onDragCancel = { dragTarget = null; store.save(project) },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val t = transform ?: return@detectDragGestures
                                    val dx = amount.x / t.scale
                                    val dy = amount.y / t.scale
                                    when (val d = dragTarget) {
                                        is Selection.PinSel -> project = project.copy(pins = project.pins.map {
                                            if (it.id == d.pinId) it.copy(x = it.x + dx, y = it.y + dy) else it
                                        })
                                        is Selection.RoomSel -> project = project.copy(rooms = project.rooms.map {
                                            if (it.id == d.roomId) it.copy(points = Geo.translate(it.points, dx, dy)) else it
                                        })
                                        else -> transform = t.pan(amount.x, amount.y)
                                    }
                                },
                            )
                        } else {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                transform = transform?.zoomAt(centroid.x, centroid.y, zoom)?.pan(pan.x, pan.y)
                            }
                        }
                    }
                    .pointerInput(tool) { detectTapGestures(onTap = { onTap(it) }) },
            ) {
                val t = transform ?: return@Canvas
                drawIntoCanvas {
                    renderer.draw(
                        it.nativeCanvas, project, t, visibleCircuit, selection, draft,
                        width = size.width, height = size.height,
                        measure = measure,
                        labelRoomId = when (val d = dialog) {
                            is EditorDialog.MeasureWall -> d.roomId
                            else -> when (val sel = selection) {
                                is Selection.RoomSel -> sel.roomId
                                is Selection.WallSel -> sel.roomId
                                else -> null
                            }
                        },
                    )
                }
            }

            // Details of the selected item
            if (tool == Tool.SELECT && view == ViewMode.PLAN) selection?.let { sel ->
                SelectionPanel(
                    project = project,
                    selection = sel,
                    onEditWall = { r, i -> dialog = EditorDialog.WallLength(r, i) },
                    onRenameRoom = { dialog = EditorDialog.RenameRoom(it) },
                    onMeasureWalls = { dialog = EditorDialog.MeasureWall(it, 0) },
                    onStraighten = { id -> updateRoom(id) { it.copy(points = Geo.straighten(it.points)) } },
                    onDeleteRoom = { id -> save(project.copy(rooms = project.rooms.filter { it.id != id })); selection = null },
                    onPinHeight = { dialog = EditorDialog.PinHeight(it) },
                    onSetHeight = { id, h -> updatePin(id) { it.copy(heightM = h) } },
                    onToggleLock = { id -> updatePin(id) { it.copy(locked = !it.locked) } },
                    onWiring = { dialog = EditorDialog.Wiring(it) },
                    onToggleControl = { swId, lightId ->
                        updatePin(swId) { sw ->
                            val cur = sw.controls.ifEmpty { project.lightsOf(sw).map { it.id } }
                            sw.copy(controls = if (lightId in cur) cur - lightId else cur + lightId)
                        }
                    },
                    onPinCircuit = { id, c -> updatePin(id) { it.copy(circuitId = c) } },
                    onDeletePin = { id -> save(project.copy(pins = project.pins.filter { it.id != id })); selection = null },
                    onAddCircuit = { dialog = EditorDialog.EditCircuit(newCircuit(), isNew = true) },
                    onRenamePin = { dialog = EditorDialog.RenamePin(it) },
                    onPinDistance = { id, fromEnd, corner -> dialog = EditorDialog.PinDistance(id, fromEnd, corner) },
                    onSwitchKind = { id, k -> updatePin(id) { it.copy(switchKind = k) } },
                    onEditOpening = { r, o, f, corner -> dialog = EditorDialog.EditOpening(r, o, f, corner) },
                    onDeleteOpening = { r, o -> updateRoom(r) { room -> room.copy(openings = room.openings.filter { it.id != o }) }; selection = null },
                )
            }

            // Show all circuits, or one at a time
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(selected = visibleCircuit == null, onClick = { visibleCircuit = null }, label = { Text(stringResource(R.string.all_circuits)) })
                project.circuits.forEach { c ->
                    FilterChip(
                        selected = visibleCircuit == c.id,
                        onClick = { visibleCircuit = if (visibleCircuit == c.id) null else c.id },
                        label = { Text(c.name) },
                        leadingIcon = { Box(Modifier.size(12.dp).background(Color(c.color), CircleShape)) },
                    )
                }
                TextButton(onClick = { dialog = EditorDialog.EditCircuit(newCircuit(), isNew = true) }) { Text("+ " + stringResource(R.string.add_circuit)) }
            }
        }
    }

    // ---- Dialogs ----
    when (val d = dialog) {
        null -> Unit
        is EditorDialog.NameRoom -> TextInputDialog(
            title = stringResource(R.string.room_name),
            initial = stringResource(R.string.room_default, project.rooms.size + 1),
            onDismiss = { dialog = null },
            onOk = { name ->
                val room = Room(name = name, points = d.points)
                save(project.copy(rooms = project.rooms + room))
                draft = emptyList()
                selection = Selection.RoomSel(room.id)
                // Walk round the room so each wall gets its real length.
                dialog = EditorDialog.MeasureWall(room.id, 0)
            },
        )
        is EditorDialog.RenameRoom -> TextInputDialog(
            title = stringResource(R.string.rename),
            initial = project.rooms.find { it.id == d.roomId }?.name.orEmpty(),
            onDismiss = { dialog = null },
            onOk = { name -> updateRoom(d.roomId) { it.copy(name = name) }; dialog = null },
        )
        is EditorDialog.WallLength -> {
            val room = project.rooms.find { it.id == d.roomId }
            if (room == null || d.index >= room.points.size) {
                dialog = null
            } else {
                val cur = Geo.dist(room.points[d.index], room.points[(d.index + 1) % room.points.size])
                TextInputDialog(
                    title = stringResource(R.string.wall_length),
                    initial = "%.2f".format(cur),
                    numeric = true,
                    onDismiss = { dialog = null },
                    onOk = { s ->
                        parseNumber(s)?.let { len -> updateRoom(d.roomId) { it.copy(points = Geo.stretchWall(it.points, d.index, len)) } }
                        dialog = null
                    },
                )
            }
        }
        is EditorDialog.MeasureWall -> {
            val room = project.rooms.find { it.id == d.roomId }
            if (room == null || d.index >= room.points.size) {
                dialog = null
            } else {
                val n = room.points.size
                val cur = Geo.dist(room.points[d.index], room.points[(d.index + 1) % n])
                key(d) {
                    WallMeasureDialog(
                        title = stringResource(R.string.measure_wall_title, cornerName(d.index), cornerName((d.index + 1) % n), d.index + 1, n),
                        initial = "%.2f".format(cur),
                        isLast = d.index == n - 1,
                        onDismiss = { dialog = null },
                        onNext = { s ->
                            parseNumber(s)?.let { len ->
                                if (kotlin.math.abs(len - cur) > 0.001f) updateRoom(d.roomId) { it.copy(points = Geo.stretchWall(it.points, d.index, len)) }
                            }
                            dialog = if (d.index + 1 < n) EditorDialog.MeasureWall(d.roomId, d.index + 1) else null
                        },
                    )
                }
            }
        }
        is EditorDialog.Wiring -> {
            val pin = project.pins.find { it.id == d.pinId }
            if (pin == null) dialog = null else ConnectionDialog(project, pin, onDismiss = { dialog = null })
        }
        is EditorDialog.PinHeight -> TextInputDialog(
            title = stringResource(R.string.height_m),
            initial = "%.2f".format(project.pins.find { it.id == d.pinId }?.heightM ?: 0f),
            numeric = true,
            onDismiss = { dialog = null },
            onOk = { s -> parseNumber(s)?.let { h -> updatePin(d.pinId) { it.copy(heightM = h) } }; dialog = null },
        )
        is EditorDialog.Calculator -> Dialog(
            onDismissRequest = { dialog = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { dialog = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                        }
                        Text(stringResource(R.string.calc_title), color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                    CalculatorScreen(Modifier.fillMaxSize())
                }
            }
        }
        is EditorDialog.Ceiling -> SettingsDialog(
            ceiling = project.ceilingHeightM,
            mainSwitchA = project.mainSwitchA,
            socketH = project.socketHeightM,
            switchH = project.switchHeightM,
            onDismiss = { dialog = null },
            onOk = { ceiling, main, sockH, swH, applyAll ->
                save(project.copy(
                    ceilingHeightM = ceiling, mainSwitchA = main, socketHeightM = sockH, switchHeightM = swH,
                    pins = if (!applyAll) project.pins else project.pins.map {
                        if (it.locked) it else when (it.type) {
                            PinType.SOCKET -> it.copy(heightM = sockH)
                            PinType.SWITCH -> it.copy(heightM = swH)
                            else -> it
                        }
                    },
                ))
                dialog = null
            },
        )
        is EditorDialog.RenamePin -> {
            val pin = project.pins.find { it.id == d.pinId }
            TextInputDialog(
                title = stringResource(R.string.name),
                initial = pin?.let { project.labelOf(context, it) }.orEmpty(),
                onDismiss = { dialog = null },
                onOk = { name -> updatePin(d.pinId) { it.copy(name = name) }; dialog = null },
            )
        }
        is EditorDialog.PinDistance -> {
            val pin = project.pins.find { it.id == d.pinId }
            val ref = pin?.let { project.nearestWall(Pt(it.x, it.y)) }
            if (pin == null || ref == null) {
                dialog = null
            } else {
                TextInputDialog(
                    title = stringResource(R.string.dist_from_corner_title, d.corner),
                    initial = "%.2f".format(if (d.fromEnd) ref.fromEnd else ref.fromStart),
                    numeric = true,
                    allowZero = true,
                    onDismiss = { dialog = null },
                    onOk = { s ->
                        parseNumber(s)?.let { v ->
                            val along = (if (d.fromEnd) ref.length - v else v).coerceIn(0f, ref.length)
                            project.pointOnWall(ref.roomId, ref.wall, along, ref.offset)?.let { np ->
                                updatePin(d.pinId) { it.copy(x = np.x, y = np.y) }
                            }
                        }
                        dialog = null
                    },
                )
            }
        }
        is EditorDialog.EditOpening -> {
            val room = project.rooms.find { it.id == d.roomId }
            val o = room?.openings?.find { it.id == d.openingId }
            if (room == null || o == null || o.wall !in room.points.indices) {
                dialog = null
            } else {
                val len = Geo.dist(room.points[o.wall], room.points[(o.wall + 1) % room.points.size])
                val (title, cur) = when (d.field) {
                    OpeningField.FROM_START -> stringResource(R.string.dist_from_corner_title, d.corner) to o.offsetM
                    OpeningField.FROM_END -> stringResource(R.string.dist_from_corner_title, d.corner) to (len - o.offsetM - o.widthM)
                    OpeningField.WIDTH -> stringResource(R.string.width_m) to o.widthM
                    OpeningField.HEIGHT -> stringResource(R.string.height_only) to o.heightM
                    OpeningField.SILL -> stringResource(R.string.sill_m) to o.sillM
                }
                TextInputDialog(
                    title = title,
                    initial = "%.2f".format(cur),
                    numeric = true,
                    allowZero = true,
                    onDismiss = { dialog = null },
                    onOk = { s ->
                        parseNumber(s)?.let { v ->
                            updateRoom(d.roomId) { r ->
                                r.copy(openings = r.openings.map {
                                    if (it.id != o.id) it else when (d.field) {
                                        OpeningField.FROM_START -> it.copy(offsetM = v.coerceIn(0f, len))
                                        OpeningField.FROM_END -> it.copy(offsetM = (len - it.widthM - v).coerceIn(0f, len))
                                        OpeningField.WIDTH -> it.copy(widthM = v.coerceIn(0.1f, len))
                                        OpeningField.HEIGHT -> it.copy(heightM = v.coerceAtLeast(0.1f))
                                        OpeningField.SILL -> it.copy(sillM = v.coerceAtLeast(0f))
                                    }
                                })
                            }
                        }
                        dialog = null
                    },
                )
            }
        }
        is EditorDialog.EditCircuit -> CircuitDialog(
            initial = d.circuit,
            isNew = d.isNew,
            onDismiss = { dialog = null },
            onDelete = {
                save(project.copy(
                    circuits = project.circuits.filter { it.id != d.circuit.id },
                    pins = project.pins.map { if (it.circuitId == d.circuit.id) it.copy(circuitId = null) else it },
                ))
                if (activeCircuit == d.circuit.id) activeCircuit = project.circuits.firstOrNull()?.id
                if (visibleCircuit == d.circuit.id) visibleCircuit = null
                dialog = null
            },
            onSave = { c ->
                save(project.copy(circuits = if (d.isNew) project.circuits + c else project.circuits.map { if (it.id == c.id) c else it }))
                if (d.isNew) activeCircuit = c.id
                dialog = null
            },
        )
        is EditorDialog.Cables -> CableReportDialog(
            project = project,
            onDismiss = { dialog = null },
            onCircuit = { c -> save(project.copy(circuits = project.circuits.map { if (it.id == c.id) c else it })) },
            onSettings = { pct, run -> save(project.copy(cableReservePct = pct.coerceIn(0, 100), cableRunBelowCeilingM = run)) },
        )
        is EditorDialog.Circuits -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.circuits)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (project.pins.none { it.type == PinType.PANEL }) {
                        Text(stringResource(R.string.no_panel_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    project.circuits.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { dialog = EditorDialog.EditCircuit(c, isNew = false) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(16.dp).background(Color(c.color), CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(c.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(
                                        R.string.circuit_summary, c.breakerA, c.cable,
                                        project.pins.count { it.circuitId == c.id }, project.cableLength(c.id),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = EditorDialog.EditCircuit(newCircuit(), isNew = true) }) { Text(stringResource(R.string.add_circuit)) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun CircuitChooser(circuits: List<Circuit>, active: String?, onChoose: (String?) -> Unit, onAdd: () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.circuit) + ":", style = MaterialTheme.typography.bodySmall)
        FilterChip(selected = active == null, onClick = { onChoose(null) }, label = { Text(stringResource(R.string.no_circuit)) })
        circuits.forEach { c ->
            FilterChip(
                selected = active == c.id,
                onClick = { onChoose(c.id) },
                label = { Text(c.name) },
                leadingIcon = { Box(Modifier.size(12.dp).background(Color(c.color), CircleShape)) },
            )
        }
        TextButton(onClick = onAdd) { Text("+") }
    }
}

@Composable
private fun SelectionPanel(
    project: Project,
    selection: Selection,
    onEditWall: (String, Int) -> Unit,
    onRenameRoom: (String) -> Unit,
    onMeasureWalls: (String) -> Unit,
    onStraighten: (String) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onPinHeight: (String) -> Unit,
    onSetHeight: (String, Float) -> Unit,
    onToggleLock: (String) -> Unit,
    onWiring: (String) -> Unit,
    onToggleControl: (String, String) -> Unit,
    onPinCircuit: (String, String?) -> Unit,
    onDeletePin: (String) -> Unit,
    onAddCircuit: () -> Unit,
    onRenamePin: (String) -> Unit,
    onPinDistance: (String, Boolean, String) -> Unit,
    onSwitchKind: (String, SwitchKind) -> Unit,
    onEditOpening: (String, String, OpeningField, String) -> Unit,
    onDeleteOpening: (String, String) -> Unit,
) {
    val context = LocalContext.current
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            when (selection) {
                is Selection.WallSel -> {
                    val room = project.rooms.find { it.id == selection.roomId } ?: return@Column
                    if (selection.index >= room.points.size) return@Column
                    val len = Geo.dist(room.points[selection.index], room.points[(selection.index + 1) % room.points.size])
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cornerName(selection.index) + "→" + cornerName((selection.index + 1) % room.points.size) + "  " + stringResource(R.string.wall_info, len), Modifier.weight(1f))
                        Button(onClick = { onEditWall(room.id, selection.index) }) { Text(stringResource(R.string.edit_length)) }
                    }
                }
                is Selection.RoomSel -> {
                    val room = project.rooms.find { it.id == selection.roomId } ?: return@Column
                    Text(stringResource(R.string.room_info, room.name, Geo.area(room.points), Geo.perimeter(room.points)))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { onMeasureWalls(room.id) }) { Text(stringResource(R.string.measure_walls)) }
                        OutlinedButton(onClick = { onRenameRoom(room.id) }) { Text(stringResource(R.string.rename)) }
                        OutlinedButton(onClick = { onStraighten(room.id) }) { Text(stringResource(R.string.straighten)) }
                        OutlinedButton(onClick = { onDeleteRoom(room.id) }) { Text(stringResource(R.string.delete)) }
                    }
                }
                is Selection.OpeningSel -> OpeningPanel(
                    project, selection,
                    onEdit = { f, corner -> onEditOpening(selection.roomId, selection.openingId, f, corner) },
                    onDelete = { onDeleteOpening(selection.roomId, selection.openingId) },
                )
                is Selection.PinSel -> {
                    val pin = project.pins.find { it.id == selection.pinId } ?: return@Column
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            project.labelOf(context, pin) + " · " + stringResource(R.string.pin_info, pin.type.label(), pin.heightM),
                            Modifier.weight(1f),
                        )
                        Button(onClick = { onWiring(pin.id) }) { Text(stringResource(R.string.connection_diagram)) }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(onClick = { onToggleLock(pin.id) }) {
                            Text(if (pin.locked) "🔒 " + stringResource(R.string.unlock_position) else "🔓 " + stringResource(R.string.lock_position))
                        }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(onClick = { onDeletePin(pin.id) }, enabled = !pin.locked) { Text(stringResource(R.string.delete)) }
                    }
                    if (pin.locked) {
                        Text(stringResource(R.string.pin_locked_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    // Mounting height: quick presets plus an exact value
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.height_label_m), style = MaterialTheme.typography.bodySmall)
                        val presets = (listOf(0.30f, 0.40f, 0.90f, 1.10f, 1.20f, 1.50f, 2.20f) + project.ceilingHeightM).distinct()
                        for (h in presets) {
                            FilterChip(
                                selected = kotlin.math.abs(pin.heightM - h) < 0.005f,
                                onClick = { onSetHeight(pin.id, h) },
                                enabled = !pin.locked,
                                label = { Text("%.2f".format(h)) },
                            )
                        }
                        OutlinedButton(onClick = { onPinHeight(pin.id) }, enabled = !pin.locked) { Text(stringResource(R.string.height_custom)) }
                    }
                    // Distance along the nearest wall from both of its corners
                    project.nearestWall(Pt(pin.x, pin.y))?.let { ref ->
                        val room = project.rooms.find { it.id == ref.roomId }
                        if (room != null) {
                            val a = cornerName(ref.wall)
                            val b = cornerName((ref.wall + 1) % room.points.size)
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(onClick = { onPinDistance(pin.id, false, a) }, enabled = !pin.locked) { Text(stringResource(R.string.from_corner, a, ref.fromStart)) }
                                OutlinedButton(onClick = { onPinDistance(pin.id, true, b) }, enabled = !pin.locked) { Text(stringResource(R.string.from_corner, b, ref.fromEnd)) }
                                Text(stringResource(R.string.off_wall, kotlin.math.abs(ref.offset)), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onRenamePin(pin.id) }) { Text(stringResource(R.string.rename)) }
                    }
                    if (pin.type != PinType.PANEL) {
                        CircuitChooser(project.circuits, pin.circuitId, onChoose = { onPinCircuit(pin.id, it) }, onAdd = onAddCircuit)
                    }
                    if (pin.type == PinType.SWITCH) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.switch_kind), style = MaterialTheme.typography.bodySmall)
                            SwitchKind.entries.forEach { k ->
                                FilterChip(selected = pin.switchKind == k, onClick = { onSwitchKind(pin.id, k) }, label = { Text(switchKindLabel(context, k)) })
                            }
                        }
                        val lights = project.pins.filter { it.type == PinType.LIGHT }
                        val controlled = project.lightsOf(pin).map { it.id }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.controls), style = MaterialTheme.typography.bodySmall)
                            lights.forEachIndexed { i, l ->
                                val room = project.rooms.firstOrNull { Geo.pointInPolygon(Pt(l.x, l.y), it.points) }?.name
                                FilterChip(
                                    selected = l.id in controlled,
                                    onClick = { onToggleControl(pin.id, l.id) },
                                    label = { Text(project.labelOf(context, l) + (room?.let { " · $it" } ?: "")) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Details of a door or window: distances from both corners of its wall, and its size. */
@Composable
private fun OpeningPanel(
    project: Project,
    sel: Selection.OpeningSel,
    onEdit: (OpeningField, String) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val room = project.rooms.find { it.id == sel.roomId } ?: return
    val o = room.openings.find { it.id == sel.openingId } ?: return
    if (o.wall !in room.points.indices) return
    val n = room.points.size
    val len = Geo.dist(room.points[o.wall], room.points[(o.wall + 1) % n])
    val a = cornerName(o.wall)
    val b = cornerName((o.wall + 1) % n)
    Column {
        Text(stringResource(R.string.opening_info, openingLabel(context, o.type), o.widthM, o.heightM))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onEdit(OpeningField.FROM_START, a) }) { Text(stringResource(R.string.from_corner, a, o.offsetM)) }
            OutlinedButton(onClick = { onEdit(OpeningField.FROM_END, b) }) { Text(stringResource(R.string.from_corner, b, len - o.offsetM - o.widthM)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onEdit(OpeningField.WIDTH, "") }) { Text(stringResource(R.string.width_short) + " %.2f".format(o.widthM)) }
            OutlinedButton(onClick = { onEdit(OpeningField.HEIGHT, "") }) { Text(stringResource(R.string.height_short) + " %.2f".format(o.heightM)) }
            if (o.type == OpeningType.WINDOW) {
                OutlinedButton(onClick = { onEdit(OpeningField.SILL, "") }) { Text(stringResource(R.string.sill_short) + " %.2f".format(o.sillM)) }
            }
            OutlinedButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
        }
    }
}
