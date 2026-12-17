package com.suhareb.su_pad.ui.utils

import android.content.Context
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.NoteColor

fun NoteColor.displayName(context: Context): String = context.getString(
    when (this) {
        NoteColor.Default -> R.string.default_string
        NoteColor.Red -> R.string.preferences_color_scheme_red
        NoteColor.Orange -> R.string.preferences_color_scheme_orange
        NoteColor.Yellow -> R.string.preferences_color_scheme_yellow
        NoteColor.Green -> R.string.preferences_color_scheme_green
        NoteColor.Teal -> R.string.preferences_color_scheme_teal
        NoteColor.Cyan -> R.string.preferences_color_scheme_cyan
        NoteColor.Blue -> R.string.preferences_color_scheme_blue
        NoteColor.Purple -> R.string.preferences_color_scheme_purple
        NoteColor.Pink -> R.string.preferences_color_scheme_pink
        NoteColor.Brown -> R.string.preferences_color_scheme_brown
        NoteColor.Gray -> R.string.preferences_color_scheme_gray
        NoteColor.Lime -> R.string.note_color_lime
        NoteColor.Indigo -> R.string.note_color_indigo
        NoteColor.Rose -> R.string.note_color_rose
        NoteColor.Mint -> R.string.note_color_mint
        NoteColor.Sand -> R.string.note_color_sand
        NoteColor.Slate -> R.string.note_color_slate
    }
)
