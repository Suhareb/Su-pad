package com.suhareb.su_pad.ui.common.recycler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.Note

/**
 * Draws "Pinned" and "Others" section labels above the notes list, with extra space between the two
 * sections. Works purely as a decoration so selection and diffing in the adapter stay untouched.
 * Notes are already ordered pinned-first by the database queries.
 */
class PinnedSectionDecoration(
    context: Context,
    private val adapterProvider: () -> NoteRecyclerAdapter?,
) : RecyclerView.ItemDecoration() {

    private val density = context.resources.displayMetrics.density
    private val headerHeight = (34 * density).toInt()
    private val sectionGap = (14 * density).toInt()
    private val sidePadding = (8 * density)

    private val pinnedLabel = context.getString(R.string.section_pinned)
    private val othersLabel = context.getString(R.string.section_others)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13 * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val ta = context.theme.obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
        color = ta.getColor(0, 0xFF888888.toInt())
        ta.recycle()
    }

    private var cachedList: List<Note>? = null
    private var othersStart = -1
    private var hasPinned = false

    private fun refresh(list: List<Note>) {
        if (list === cachedList) return
        cachedList = list
        hasPinned = list.isNotEmpty() && list[0].isPinned
        othersStart = if (hasPinned) list.indexOfFirst { !it.isPinned } else -1
    }

    private fun spanCount(parent: RecyclerView): Int =
        (parent.layoutManager as? StaggeredGridLayoutManager)?.spanCount ?: 1

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = adapterProvider() ?: return
        refresh(adapter.currentList)
        if (!hasPinned) return

        val pos = parent.getChildAdapterPosition(view)
        if (pos == RecyclerView.NO_POSITION) return
        val span = spanCount(parent)

        if (pos < span && pos < (if (othersStart >= 0) othersStart else adapter.itemCount)) {
            outRect.top += headerHeight
        }
        if (othersStart >= 0 && pos >= othersStart && pos < othersStart + span) {
            outRect.top += headerHeight + sectionGap
        }
    }

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val adapter = adapterProvider() ?: return
        refresh(adapter.currentList)
        if (!hasPinned) return

        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            val pos = parent.getChildAdapterPosition(child)
            val label = when {
                pos == 0 -> pinnedLabel
                othersStart >= 0 && pos == othersStart -> othersLabel
                else -> continue
            }
            val baseline = child.top + child.translationY - 12 * density
            c.drawText(label, parent.paddingLeft + sidePadding, baseline - paint.descent(), paint)
        }
    }
}
