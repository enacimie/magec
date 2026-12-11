package com.magec.runtime.plugins.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawScopeStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import java.io.File

/**
 * Pantalla de dibujo libre: paleta, grosores, deshacer, limpiar y exportar
 * (PNG a fichero o base64 al portapapeles).
 */
@Composable
fun CanvasDrawScreen(navController: NavController, state: DrawingState) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val strokes by state.strokes.collectAsState()
    val currentStroke by state.currentStroke.collectAsState()
    val selectedColor by state.colorArgb.collectAsState()
    val selectedWidth by state.widthPx.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .semantics { contentDescription = "Lienzo de dibujo" },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Dibujo",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )

        // Paleta
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (argb in CanvasColors.palette) {
                val selected = selectedColor == argb
                Surface(
                    onClick = { state.setColor(argb) },
                    shape = CircleShape,
                    color = Color(argb),
                    border = if (selected) {
                        androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .semantics {
                            contentDescription =
                                "Color ${CanvasColors.formatArgb(argb)}" + if (selected) ", seleccionado" else ""
                        },
                ) {}
            }
        }

        // Grosores + acciones
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val widths = listOf(4f to "Fino", 10f to "Medio", 20f to "Grueso")
            for ((width, label) in widths) {
                FilterChip(
                    selected = selectedWidth == width,
                    onClick = { state.setWidth(width) },
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Grosor $label" },
                )
            }
            OutlinedButton(
                onClick = { state.undo() },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Deshacer último trazo" },
            ) {
                Text("Deshacer")
            }
            OutlinedButton(
                onClick = { state.clear() },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Limpiar lienzo" },
            ) {
                Text("Limpiar")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val viewport = state.viewport.value
                    message = if (viewport == null) {
                        "El lienzo todavía no está medido"
                    } else {
                        val file = File(context.filesDir, "canvas/drawing-${System.currentTimeMillis()}.png")
                        file.parentFile?.mkdirs()
                        file.writeBytes(DrawingRenderer.toPngBytes(state, viewport.first, viewport.second))
                        "PNG guardado en ${file.absolutePath}"
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Guardar dibujo como PNG" },
            ) {
                Text("Guardar PNG")
            }
            OutlinedButton(
                onClick = {
                    val viewport = state.viewport.value
                    message = if (viewport == null) {
                        "El lienzo todavía no está medido"
                    } else {
                        val base64 = DrawingRenderer.toBase64(state, viewport.first, viewport.second)
                        clipboard.setText(AnnotatedString(base64))
                        // P11: publica el resultado para `resultField` (igual
                        // que camera/capture): navegar de vuelta entrega el
                        // base64 al campo del llamante.
                        com.magec.runtime.plugin.PluginResults.put("canvas/draw", base64)
                        "PNG en base64 copiado al portapapeles (${base64.length} caracteres)"
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Copiar dibujo en base64" },
            ) {
                Text("Copiar base64")
            }
        }

        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Lienzo
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .background(Color.White)
                .onSizeChanged { state.setViewport(it.width, it.height) }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset -> state.beginStroke(offset.x, offset.y) },
                        onDrag = { change, _ -> state.extendStroke(change.position.x, change.position.y) },
                        onDragEnd = { state.endStroke() },
                        onDragCancel = { state.endStroke() },
                    )
                }
                .semantics { contentDescription = "Lienzo para dibujar con el dedo" },
        ) {
            for (stroke in strokes) {
                drawStrokePath(stroke)
            }
            currentStroke?.let { drawStrokePath(it) }
        }
    }
}

private fun DrawScope.drawStrokePath(stroke: Stroke) {
    if (stroke.points.isEmpty()) return
    val color = Color(stroke.colorArgb)
    val width = stroke.widthPx
    when {
        stroke.points.size == 1 -> {
            drawCircle(color = color, radius = width / 2f, center = Offset(stroke.points[0].x, stroke.points[0].y))
        }
        else -> {
            val path = Path()
            val first = stroke.points.first()
            path.moveTo(first.x, first.y)
            for (point in stroke.points.drop(1)) {
                path.lineTo(point.x, point.y)
            }
            drawPath(
                path = path,
                color = color,
                style = DrawScopeStroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
