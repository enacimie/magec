package com.magec.runtime.plugins.arcade

import android.graphics.Paint
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sprite arena: renders the board, runs the game loop and maps taps.
 *
 * The loop is lifecycle-tied (it stops when leaving the arena, so it never
 * drains the battery in the background). `tickMs` (50..1000, default 100)
 * and `background` come from the screen `params:`; out-of-range values are
 * coerced and the applied value is shown in the header.
 */
@Composable
fun ArcadeArenaScreen(
    navController: NavController,
    board: ArcadeBoard,
    channels: ArcadeChannels,
    params: Map<String, String>,
) {
    val tickMs = params["tickMs"]?.trim()?.toLongOrNull()?.coerceIn(50L, 1000L) ?: 100L
    val background = ArcadeColors.parseArgb(params["background"]) ?: 0xFFFFFFFF.toInt()
    val snap by board.snapshot.collectAsState()
    var arenaPx by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(board, tickMs) {
        var last = SystemClock.uptimeMillis()
        while (true) {
            delay(tickMs)
            val now = SystemClock.uptimeMillis()
            val dt = ((now - last).coerceAtMost(tickMs * 3)) / 1000.0
            last = now
            val result = board.tick(dt)
            for (hit in result.collides) {
                channels.collide.tryEmit(
                    mapOf("a" to hit.a, "b" to hit.b, "tagA" to hit.tagA, "tagB" to hit.tagB)
                )
            }
            for (goal in result.goals) {
                channels.goal.tryEmit(
                    mapOf("goal" to goal.goal, "by" to goal.by, "tag" to goal.tag)
                )
            }
            channels.tick.tryEmit(mapOf("t" to now, "sprites" to board.snapshot.value.sprites.size))
        }
    }

    val memory = snap.memory
    val status = when {
        memory == null -> "${snap.sprites.size} elementos · tick ${tickMs} ms"
        else -> "Parejas ${memory.matches}/${memory.pairs} · intentos ${memory.moves} · tick ${tickMs} ms"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .semantics { contentDescription = "Arena de juego. $status" },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Arena",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .background(Color(background))
                .onSizeChanged { arenaPx = it }
                .pointerInput(board, arenaPx) {
                    detectTapGestures { offset ->
                        if (arenaPx.width <= 0 || arenaPx.height <= 0) return@detectTapGestures
                        val ux = offset.x / arenaPx.width * ARENA_SIZE
                        val uy = offset.y / arenaPx.height * ARENA_SIZE
                        scope.launch {
                            when (val hit = board.tap(ux, uy)) {
                                is TapHit.Card -> board.flipAndSettle(hit.id) { event, payload ->
                                    when (event) {
                                        "match" -> channels.match.tryEmit(payload)
                                        "mismatch" -> channels.mismatch.tryEmit(payload)
                                        "win" -> channels.win.tryEmit(payload)
                                    }
                                }
                                is TapHit.Touch -> channels.touch.tryEmit(
                                    mapOf("sprite" to hit.sprite, "x" to hit.x, "y" to hit.y)
                                )
                            }
                        }
                    }
                }
                .semantics { contentDescription = "Tablero. Toca un elemento para interactuar." },
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            for (sprite in snap.sprites.values) {
                if (!sprite.visible) continue
                drawSprite(sprite, size)
            }
        }
    }
}

private fun DrawScope.drawSprite(sprite: Sprite, canvasSize: Size) {
    val sx = canvasSize.width / ARENA_SIZE.toFloat()
    val sy = canvasSize.height / ARENA_SIZE.toFloat()
    val left = sprite.x.toFloat() * sx
    val top = sprite.y.toFloat() * sy
    val width = sprite.w.toFloat() * sx
    val height = sprite.h.toFloat() * sy
    val alpha = if (sprite.matched) 0.55f else 1f
    drawRoundRect(
        color = Color(sprite.colorArgb).copy(alpha = alpha),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(8f, 8f),
    )
    if (sprite.label.isNotEmpty()) {
        drawContext.canvas.nativeCanvas.apply {
            val paint = Paint().apply {
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
                textSize = (height * 0.22f).coerceAtLeast(12f)
                color = android.graphics.Color.BLACK
            }
            drawText(
                sprite.label,
                left + width / 2f,
                top + height / 2f - (paint.descent() + paint.ascent()) / 2f,
                paint,
            )
        }
    }
}
