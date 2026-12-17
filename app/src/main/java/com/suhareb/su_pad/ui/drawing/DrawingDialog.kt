package com.suhareb.su_pad.ui.drawing

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import com.google.android.material.button.MaterialButton
import com.suhareb.su_pad.App
import com.suhareb.su_pad.R
import java.io.File

const val DRAWING_CODE = "DRAWING_CODE"
const val DRAWING_FILE_NAME = "DRAWING_FILE_NAME"

/** Full-screen handwriting / sketch canvas. Saves a PNG in the media folder and reports its file name. */
class DrawingDialog : DialogFragment() {

    private val palette = intArrayOf(
        Color.BLACK, 0xFFD32F2F.toInt(), 0xFF1976D2.toInt(), 0xFF388E3C.toInt(), 0xFFF57C00.toInt(), 0xFF7B1FA2.toInt()
    )
    private val widthsDp = floatArrayOf(3f, 6f, 12f, 20f)
    private var colorIndex = 0
    private var widthIndex = 1

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = requireContext()
        val density = resources.displayMetrics.density

        val drawing = DrawingView(ctx).apply {
            penColor = palette[colorIndex]
            penWidth = widthsDp[widthIndex] * density
        }

        fun button(textRes: Int, onClick: (MaterialButton) -> Unit) = MaterialButton(ctx).apply {
            setText(textRes)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick(this) }
        }

        val colorButton = button(R.string.drawing_color) { b ->
            colorIndex = (colorIndex + 1) % palette.size
            drawing.penColor = palette[colorIndex]
            b.setBackgroundColor(palette[colorIndex])
        }
        colorButton.setBackgroundColor(palette[colorIndex])
        colorButton.setTextColor(Color.WHITE)

        val sizeButton = button(R.string.drawing_size) {
            widthIndex = (widthIndex + 1) % widthsDp.size
            drawing.penWidth = widthsDp[widthIndex] * density
        }

        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFF202124.toInt())
            addView(button(R.string.drawing_cancel) { dismiss() })
            addView(button(R.string.drawing_undo) { drawing.undo() })
            addView(button(R.string.drawing_clear) { drawing.clear() })
            addView(colorButton)
            addView(sizeButton)
            addView(button(R.string.drawing_save) { save(drawing) })
        }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(drawing, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        return Dialog(ctx, android.R.style.Theme_DeviceDefault_NoActionBar).apply {
            setContentView(root)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setCancelable(true)
        }
    }

    private fun save(drawing: DrawingView) {
        if (drawing.isEmpty) {
            dismiss()
            return
        }
        val ctx = requireContext()
        val bitmap = drawing.renderBitmap()
        val dir = File(ctx.filesDir, App.MEDIA_FOLDER).also { it.mkdirs() }
        val name = "drawing_${System.currentTimeMillis()}.png"
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()

        setFragmentResult(DRAWING_CODE, bundleOf(DRAWING_FILE_NAME to name))
        dismiss()
    }
}
