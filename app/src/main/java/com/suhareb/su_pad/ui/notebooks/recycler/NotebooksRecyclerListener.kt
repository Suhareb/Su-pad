package com.suhareb.su_pad.ui.notebooks.recycler

interface NotebooksRecyclerListener {
    fun onItemClick(position: Int)
    fun onLongClick(position: Int): Boolean
}
