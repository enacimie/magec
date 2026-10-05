package com.magec.runtime.plugins.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Render del lienzo a Bitmap/PNG/base64. Se usa para exportar el dibujo
 * (p. ej. enviarlo después a un plugin `http`/IA) y para guardarlo en disco.
 */
object DrawingRenderer {

    fun renderBitmap(state: DrawingState, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        for (stroke in state.strokes.value) {
            drawStroke(canvas, stroke)
        }
        return bitmap
    }

    fun toPngBytes(state: DrawingState, width: Int, height: Int): ByteArray {
        val bitmap = renderBitmap(state, width, height)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    fun toBase64(state: DrawingState, width: Int, height: Int): String =
        Base64.encodeToString(toPngBytes(state, width, height), Base64.NO_WRAP)

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            style = Paint.Style.STROKE
            strokeWidth = stroke.widthPx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when {
            stroke.points.size == 1 -> {
                val point = stroke.points.first()
                canvas.drawCircle(point.x, point.y, stroke.widthPx / 2f, paint.apply { style = Paint.Style.FILL })
            }
            stroke.points.size > 1 -> {
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x, first.y)
                for (point in stroke.points.drop(1)) {
                    path.lineTo(point.x, point.y)
                }
                canvas.drawPath(path, paint)
            }
        }
    }
}
