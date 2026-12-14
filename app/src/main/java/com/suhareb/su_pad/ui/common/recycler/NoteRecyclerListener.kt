package com.suhareb.su_pad.ui.common.recycler

import com.suhareb.su_pad.databinding.LayoutNoteBinding

interface NoteRecyclerListener {
    fun onItemClick(position: Int, viewBinding: LayoutNoteBinding)
    fun onLongClick(position: Int, viewBinding: LayoutNoteBinding): Boolean
}
