package com.suhareb.su_pad.ui.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.widget.TextView
import androidx.core.content.edit
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.Note
import java.io.File

/** Font choices (global and per note) and cover image storage helpers. */
object NoteFonts {
    private const val PREFS = "font_prefs"
    private const val KEY_GLOBAL_FAMILY = "global_family"

    /** Index 0 means "default" (global font for a note, system look for the global setting). */
    val familyLabels = listOf(
        R.string.font_default,
        R.string.font_sans,
        R.string.font_serif,
        R.string.font_mono,
        R.string.font_casual,
    )

    /** Per-note sizes in sp; 0 means default. */
    val sizes = listOf(0, 12, 14, 16, 18, 20, 24, 28)

    private const val BASE_SIZE_SP = 14f

    private fun typefaceFor(index: Int, style: Int): Typeface? = when (index) {
        1 -> Typeface.create("sans-serif", style)
        2 -> Typeface.create("serif", style)
        3 -> Typeface.create("monospace", style)
        4 -> Typeface.create("casual", style)
        else -> null
    }

    fun globalFamily(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_GLOBAL_FAMILY, 0)

    fun setGlobalFamily(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(KEY_GLOBAL_FAMILY, index) }
    }

    fun effectiveFamily(context: Context, note: Note): Int =
        if (note.fontStyle != 0) note.fontStyle else globalFamily(context)

    /**
     * Applies the note's font to a card text view. [baseSizePx] and [baseTypeface] are what the view had
     * before any customisation, so recycled holders can be reset.
     */
    fun apply(context: Context, note: Note, view: TextView, baseSizePx: Float, baseTypeface: Typeface?) {
        val family = effectiveFamily(context, note)
        val style = baseTypeface?.style ?: Typeface.NORMAL
        view.typeface = typefaceFor(family, style) ?: baseTypeface

        val scale = if (note.fontSize > 0) note.fontSize / BASE_SIZE_SP else 1f
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, baseSizePx * scale)
    }

    /** Applies font family (and per-note size, if any) to an editor text view. Returns without touching size when default. */
    fun applyToEditor(context: Context, note: Note, view: TextView, baseTypeface: Typeface?) {
        val family = effectiveFamily(context, note)
        val style = baseTypeface?.style ?: Typeface.NORMAL
        view.typeface = typefaceFor(family, style) ?: baseTypeface
        if (note.fontSize > 0) view.textSize = note.fontSize.toFloat()
    }

    // region cover images

    private fun coverDir(context: Context) = File(context.filesDir, "covers")

    fun coverFile(context: Context, name: String?): File? =
        name?.takeIf { it.isNotBlank() }?.let { File(coverDir(context), it) }?.takeIf { it.exists() }

    /** Copies (downscaled) the picked image into app storage. Returns the stored file name or null on failure. */
    fun saveCover(context: Context, uri: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1280) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null

        val dir = coverDir(context).also { it.mkdirs() }
        val name = "cover_${System.currentTimeMillis()}.jpg"
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        name
    }.getOrNull()

    fun deleteCover(context: Context, name: String?) {
        coverFile(context, name)?.delete()
    }

    // endregion
}
