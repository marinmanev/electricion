package com.electricion.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.electricion.app.model.Project
import kotlin.math.min

/** Shows the generated single-line diagram, with pan and zoom. */
@Composable
fun SchematicView(project: Project, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val renderer = remember { SchematicRenderer(context) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier
            .clipToBounds()
            .background(Color.White)
            .pointerInput(Unit) {
                detectTransformGestures { _, p, z, _ ->
                    zoom = (zoom * z).coerceIn(0.3f, 8f)
                    pan += p
                }
            },
    ) {
        val b = renderer.bounds(project)
        val fit = min(size.width / b.width(), size.height / b.height())
        drawIntoCanvas {
            val c = it.nativeCanvas
            c.save()
            c.translate(pan.x, pan.y)
            c.scale(fit * zoom, fit * zoom)
            renderer.draw(c, project)
            c.restore()
        }
    }
}
