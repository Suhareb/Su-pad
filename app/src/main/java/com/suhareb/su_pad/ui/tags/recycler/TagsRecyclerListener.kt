package com.suhareb.su_pad.ui.tags.recycler

interface TagsRecyclerListener {
    fun onItemClick(position: Int)
    fun onLongClick(position: Int): Boolean
    fun checkTagOnClick(): Boolean
}
