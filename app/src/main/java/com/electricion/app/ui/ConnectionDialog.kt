package com.electricion.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.electricion.app.R
import com.electricion.app.model.Pin
import com.electricion.app.model.Project

/** Shows how one point is wired. */
@Composable
fun ConnectionDialog(project: Project, pin: Pin, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val renderer = remember { ConnectionRenderer(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f),
        text = {
            Canvas(Modifier.fillMaxWidth().aspectRatio(ConnectionRenderer.WIDTH / ConnectionRenderer.HEIGHT)) {
                val s = size.width / ConnectionRenderer.WIDTH
                drawIntoCanvas {
                    val c = it.nativeCanvas
                    c.save()
                    c.scale(s, s)
                    renderer.draw(c, project, pin)
                    c.restore()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
