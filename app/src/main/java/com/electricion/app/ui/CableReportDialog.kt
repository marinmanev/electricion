package com.electricion.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.electricion.app.R
import com.electricion.app.geo.cableLength
import com.electricion.app.geo.cableSegments
import com.electricion.app.geo.cableTotalsByType
import com.electricion.app.geo.estimatedCableLength
import com.electricion.app.model.Circuit
import com.electricion.app.model.Project

/** Text lines of the cable report, shared by the dialog and the PDF. */
fun Project.cableReportLines(context: Context): List<Pair<String, Boolean>> {
    val out = mutableListOf<Pair<String, Boolean>>() // text, bold
    out += context.getString(R.string.cable_settings, cableReservePct, cableRunBelowCeilingM) to false
    for (c in circuits) {
        out += "" to false
        out += "${c.name} · ${c.cable} · C${c.breakerA}" to true
        val segs = cableSegments(c.id)
        if (segs.size == 0) out += context.getString(R.string.no_segments) to false
        segs.forEach { s ->
            out += "  ${labelOf(context, s.from)} → ${labelOf(context, s.to)}:  %.2f + %.2f = %.2f m".format(s.horizontalM, s.verticalM, s.totalM) to false
        }
        val route = segs.sumOf { it.totalM.toDouble() }.toFloat()
        out += ("  " + context.getString(R.string.cable_route) + " %.2f m · ".format(route) +
            context.getString(R.string.cable_reserve, cableReservePct) + " · +%.2f m".format(c.extraM)) to false
        val tag = context.getString(if (c.measuredM != null) R.string.measured_tag else R.string.estimated_tag)
        out += "  ${context.getString(R.string.cable_total)}: %.1f m ($tag)".format(cableLength(c.id)) to true
    }
    out += "" to false
    out += context.getString(R.string.summary_by_cable) to true
    cableTotalsByType().forEach { (type, m) -> out += "  $type: %.1f m".format(m) to false }
    out += "${context.getString(R.string.all_cables)}: %.1f m".format(circuits.sumOf { cableLength(it.id).toDouble() }) to true
    return out
}

/**
 * Cable length of every circuit, segment by segment, with the measured length / extra metres
 * the user entered, and totals per cable type.
 */
@Composable
fun CableReportDialog(
    project: Project,
    onDismiss: () -> Unit,
    onCircuit: (Circuit) -> Unit,
    onSettings: (reservePct: Int, runBelow: Float) -> Unit,
) {
    val context = LocalContext.current
    var edit by remember { mutableStateOf<Pair<String, String>?>(null) } // circuitId, field
    var settings by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f),
        title = { Text(stringResource(R.string.cables_title)) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { settings = "reserve" }) { Text(stringResource(R.string.reserve_pct) + ": ${project.cableReservePct}") }
                    OutlinedButton(onClick = { settings = "run" }) {
                        Text(stringResource(R.string.run_below_ceiling) + ": %.2f".format(project.cableRunBelowCeilingM))
                    }
                }
                project.circuits.forEach { c ->
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).background(Color(c.color), CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text("${c.name} · ${c.cable} · C${c.breakerA}", fontWeight = FontWeight.Bold)
                    }
                    val segs = project.cableSegments(c.id)
                    if (segs.isEmpty()) Text(stringResource(R.string.no_segments), style = MaterialTheme.typography.bodySmall)
                    segs.forEach { s ->
                        Text(
                            "${project.labelOf(context, s.from)} → ${project.labelOf(context, s.to)}:  " +
                                "%.2f + %.2f = %.2f m".format(s.horizontalM, s.verticalM, s.totalM),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val route = segs.sumOf { it.totalM.toDouble() }.toFloat()
                    Text(
                        stringResource(R.string.cable_route) + " %.2f m · ".format(route) +
                            stringResource(R.string.cable_reserve, project.cableReservePct) + " · +%.2f m".format(c.extraM) +
                            " → %.1f m".format(project.estimatedCableLength(c.id)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val tag = stringResource(if (c.measuredM != null) R.string.measured_tag else R.string.estimated_tag)
                    Text(stringResource(R.string.cable_total) + ": %.1f m ($tag)".format(project.cableLength(c.id)), fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { edit = c.id to "measured" }) { Text(stringResource(R.string.measured_m)) }
                        OutlinedButton(onClick = { edit = c.id to "extra" }) { Text(stringResource(R.string.extra_m)) }
                        if (c.measuredM != null) {
                            TextButton(onClick = { onCircuit(c.copy(measuredM = null)) }) { Text(stringResource(R.string.use_estimate)) }
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.summary_by_cable), fontWeight = FontWeight.Bold)
                project.cableTotalsByType().forEach { (type, m) -> Text("$type: %.1f m".format(m)) }
                Text(
                    stringResource(R.string.all_cables) + ": %.1f m".format(project.circuits.sumOf { project.cableLength(it.id).toDouble() }),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )

    edit?.let { (id, field) ->
        val c = project.circuits.find { it.id == id }
        if (c == null) {
            edit = null
        } else {
            TextInputDialog(
                title = stringResource(if (field == "measured") R.string.measured_m else R.string.extra_m),
                initial = "%.2f".format(if (field == "measured") (c.measuredM ?: project.cableLength(c.id)) else c.extraM),
                numeric = true,
                allowZero = true,
                onDismiss = { edit = null },
                onOk = { s ->
                    parseNumber(s)?.let { v -> onCircuit(if (field == "measured") c.copy(measuredM = v) else c.copy(extraM = v)) }
                    edit = null
                },
            )
        }
    }
    settings?.let { which ->
        TextInputDialog(
            title = stringResource(if (which == "reserve") R.string.reserve_pct else R.string.run_below_ceiling),
            initial = if (which == "reserve") project.cableReservePct.toString() else "%.2f".format(project.cableRunBelowCeilingM),
            numeric = true,
            allowZero = true,
            onDismiss = { settings = null },
            onOk = { s ->
                parseNumber(s)?.let { v ->
                    if (which == "reserve") onSettings(v.toInt(), project.cableRunBelowCeilingM) else onSettings(project.cableReservePct, v)
                }
                settings = null
            },
        )
    }
}
