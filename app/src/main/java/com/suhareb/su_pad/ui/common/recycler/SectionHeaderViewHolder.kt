package com.suhareb.su_pad.ui.common.recycler

import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.Note

const val HEADER_PINNED_ID = -1001L
const val HEADER_OTHERS_ID = -1002L
const val HEADER_SUMMARY_ID = -1003L

/** Section headers ("Pinned", "Others", the summary line) are fake notes with a reserved negative id. */
val Note.isSectionHeader: Boolean get() = id <= HEADER_PINNED_ID

class SectionHeaderViewHolder(
    private val textView: TextView,
    fullSpan: Boolean,
) : RecyclerView.ViewHolder(textView) {

    init {
        if (fullSpan) {
            (textView.layoutParams as? StaggeredGridLayoutManager.LayoutParams)?.isFullSpan = true
        }
    }

    fun bind(header: Note) {
        val context = textView.context
        val density = context.resources.displayMetrics.density
        when (header.id) {
            HEADER_PINNED_ID -> {
                textView.text = context.getString(R.string.section_pinned)
                textView.setPadding(textView.paddingLeft, (8 * density).toInt(), textView.paddingRight, textView.paddingBottom)
            }
            HEADER_OTHERS_ID -> {
                textView.text = context.getString(R.string.section_others)
                // Extra space between the pinned notes and this section
                textView.setPadding(textView.paddingLeft, (28 * density).toInt(), textView.paddingRight, textView.paddingBottom)
            }
            else -> {
                textView.text = header.title
                textView.setPadding(textView.paddingLeft, (8 * density).toInt(), textView.paddingRight, textView.paddingBottom)
            }
        }
    }
}
