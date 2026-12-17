package com.suhareb.su_pad.ui.drawing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View

/** A simple freehand canvas that works with a finger or a stylus. */
class DrawingView(context: Context) : View(context) {

    private class Stroke(val path: Path, val paint: Paint)

    private val strokes = mutableListOf<Stroke>()
    private var current: Stroke? = null
    private var lastX = 0f
    private var lastY = 0f

    var penColor: Int = Color.BLACK
    var penWidth: Float = 8f * resources.displayMetrics.density

    val isEmpty get() = strokes.isEmpty()

    private fun newPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = penColor
        strokeWidth = penWidth
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val path = Path().apply { moveTo(x, y) }
                current = Stroke(path, newPaint())
                lastX = x
                lastY = y
            }
            MotionEvent.ACTION_MOVE -> {
                val stroke = current ?: return true
                for (i in 0 until event.historySize) {
                    smoothTo(stroke.path, event.getHistoricalX(i), event.getHistoricalY(i))
                }
                smoothTo(stroke.path, x, y)
            }
            MotionEvent.ACTION_UP -> {
                current?.let {
                    it.path.lineTo(x, y)
                    strokes.add(it)
                }
                current = null
            }
            MotionEvent.ACTION_CANCEL -> current = null
            else -> return false
        }
        invalidate()
        return true
    }

    private fun smoothTo(path: Path, x: Float, y: Float) {
        path.quadTo(lastX, lastY, (x + lastX) / 2, (y + lastY) / 2)
        lastX = x
        lastY = y
    }

    fun undo() {
        if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
            invalidate()
        }
    }

    fun clear() {
        strokes.clear()
        current = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        strokes.forEach { canvas.drawPath(it.path, it.paint) }
        current?.let { canvas.drawPath(it.path, it.paint) }
    }

    fun renderBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        return bitmap
    }
}
