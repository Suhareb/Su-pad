package com.suhareb.su_pad.ui.common.recycler

import android.annotation.SuppressLint
import android.content.Context
import android.view.ContextThemeWrapper
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.noties.markwon.Markwon
import org.commonmark.node.Code
import com.suhareb.su_pad.R
import com.suhareb.su_pad.data.model.Attachment
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.model.NoteColor
import com.suhareb.su_pad.data.model.Tag
import com.suhareb.su_pad.databinding.LayoutNoteBinding
import com.suhareb.su_pad.ui.attachments.recycler.AttachmentViewHolder
import com.suhareb.su_pad.ui.attachments.recycler.AttachmentsAdapter
import com.suhareb.su_pad.ui.attachments.recycler.AttachmentsPreviewGridManager
import com.suhareb.su_pad.ui.editor.markdown.applyTo
import com.suhareb.su_pad.ui.tasks.TasksAdapter
import com.suhareb.su_pad.ui.utils.dp
import com.suhareb.su_pad.ui.utils.ellipsize
import com.suhareb.su_pad.ui.utils.NoteFonts
import com.suhareb.su_pad.ui.utils.resId
import coil.load

class NoteViewHolder(
    private val binding: LayoutNoteBinding,
    listener: NoteRecyclerListener?,
    private val context: Context,
    private val searchMode: Boolean,
    private val markwon: Markwon,
    tasksViewPool: RecyclerView.RecycledViewPool,
    attachmentsViewPool: RecyclerView.RecycledViewPool,
) : RecyclerView.ViewHolder(binding.root), SelectableViewHolder {

    private val tasksAdapter = TasksAdapter(true, null, markwon)
    private val attachmentsAdapter = AttachmentsAdapter(null, true)

    private val baseTitleSize = binding.textViewTitle.textSize
    private val baseContentSize = binding.textViewContent.textSize
    private val baseTitleTypeface = binding.textViewTitle.typeface
    private val baseContentTypeface = binding.textViewContent.typeface

    private val defaultStrokeWidth = 1.dp(context)
    private val selectedStrokeWidth = 2.dp(context)

    init {
        binding.recyclerAttachments.apply {
            layoutManager = AttachmentsPreviewGridManager(context, 2)
            adapter = attachmentsAdapter
            setRecycledViewPool(attachmentsViewPool)
        }

        binding.recyclerTasks.apply {
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false)
            adapter = tasksAdapter
            setRecycledViewPool(tasksViewPool)
        }

        if (listener != null) {
            itemView.setOnClickListener { listener.onItemClick(bindingAdapterPosition, binding) }
            itemView.setOnLongClickListener { listener.onLongClick(bindingAdapterPosition, binding) }
        }
    }

    private fun updateBackgroundColor(color: NoteColor) {
        color.resId(context)?.let { resId ->
            binding.root.setCardBackgroundColor(resId)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updateTags(tags: List<Tag>) {
        binding.containerTags.isVisible = tags.isNotEmpty()

        if (tags.isEmpty()) {
            if (binding.containerTags.isNotEmpty()) binding.containerTags.removeAllViews()
            return
        }

        val count = tags.size
        val needed = if (count > 1) 2 else 1

        // Re-use existing views to avoid unnecessary allocations and layout passes
        while (binding.containerTags.childCount > needed) {
            binding.containerTags.removeViewAt(binding.containerTags.childCount - 1)
        }

        while (binding.containerTags.childCount < needed) {
            val tagView = TextView(ContextThemeWrapper(context, R.style.TagChip))
            binding.containerTags.addView(tagView)
        }

        (binding.containerTags.getChildAt(0) as TextView).text = "# ${tags[0].name}"

        if (needed > 1) {
            (binding.containerTags.getChildAt(1) as TextView).text = "+${count - 1}"
        }
    }

    private fun updateIndicatorIcons(note: Note, hasReminders: Boolean) = with(binding) {
        indicatorNoteHidden.isVisible = note.isHidden && !searchMode
        indicatorPinned.isVisible = note.isPinned && !searchMode
        indicatorHasReminder.isVisible = hasReminders
        indicatorDeleted.isVisible = note.isDeleted && searchMode
        indicatorArchived.isVisible = note.isArchived && searchMode
        indicatorLocked.isVisible = note.isLocked
    }

    private fun updateSyncIcon(status: SyncStatus) = with(binding.indicatorSync) {
        val (icon, description) = when (status) {
            SyncStatus.SYNCED -> R.drawable.ic_sync_done to R.string.sync_status_synced
            SyncStatus.PENDING -> R.drawable.ic_sync_pending to R.string.sync_status_pending
            SyncStatus.NOT_UPLOADED -> R.drawable.ic_sync_not_uploaded to R.string.sync_status_not_uploaded
            SyncStatus.LOCAL_ONLY -> R.drawable.ic_sync_local_only to R.string.sync_status_local_only
            SyncStatus.NONE -> null to null
        }
        isVisible = icon != null
        if (icon != null && description != null) {
            setImageResource(icon)
            contentDescription = context.getString(description)
        }
    }

    private fun updateCover(note: Note) = with(binding.imageCover) {
        val file = NoteFonts.coverFile(context, note.coverImage)
        isVisible = file != null
        if (file != null) load(file)
    }

    private fun applyFont(note: Note) = with(binding) {
        NoteFonts.apply(context, note, textViewTitle, baseTitleSize, baseTitleTypeface)
        NoteFonts.apply(context, note, textViewContent, baseContentSize, baseContentTypeface)
    }

    private fun setTitle(note: Note) {
        if (note.title.isEmpty()) {
            binding.textViewTitle.isVisible = false
        } else {
            binding.textViewTitle.isVisible = true
            binding.textViewTitle.text = note.title
        }
    }

    private fun setTextContent(note: Note) = with(binding) {
        if (note.isLocked) {
            textViewContent.isVisible = true
            textViewContent.text = context.getString(R.string.note_locked_preview)
            return@with
        }
        val showContent = !note.isList && note.content.isNotEmpty() && !note.isCompactPreview
        textViewContent.isVisible = showContent

        if (showContent) {
            textViewContent.ellipsize()

            if (note.isMarkdownEnabled && note.content.isNotBlank()) {
                try {
                    markwon.applyTo(textViewContent, note.content) {
                        maximumTableColumns = 4
                        tableReplacement = { Code(context.getString(R.string.message_cannot_preview_table)) }
                    }
                } catch (e: Throwable) {
                    textViewContent.text = ""
                }
            } else {
                textViewContent.text = note.content
            }
        }
    }

    private fun setTasks(note: Note, useDiff: Boolean = true) = with(binding) {
        val showTasks = note.isList && note.taskList.isNotEmpty() && !note.isCompactPreview && !note.isLocked
        recyclerTasks.isVisible = showTasks
        indicatorMoreTasks.isVisible = false

        if (showTasks) {
            val taskList = note.taskList.takeIf { it.size <= 8 } ?: note.taskList.subList(0, 8).also {
                val moreItems = note.taskList.size - 8
                val showMoreIndicator = moreItems > 0
                indicatorMoreTasks.isVisible = showMoreIndicator
                if (showMoreIndicator) {
                    indicatorMoreTasks.text =
                        context.resources.getQuantityString(R.plurals.more_items, moreItems, moreItems)
                }
            }
            tasksAdapter.submitList(taskList, useDiff)
        }
    }

    private fun setupAttachments(note: Note) = with(binding) {
        val showAttachments = note.attachments.isNotEmpty() && !note.isCompactPreview && !note.isLocked
        recyclerAttachments.isVisible = showAttachments
        if (!showAttachments) return@with

        val layoutManager = recyclerAttachments.layoutManager as AttachmentsPreviewGridManager

        val list = note.attachments.take(note.attachments.size.coerceAtMost(4))
        val remaining = note.attachments.size - list.size
        layoutManager.allocateSpans(list.size)
        attachmentsAdapter.submitList(list)

        if (remaining > 0) {
            recyclerAttachments.doOnPreDraw {
                (recyclerAttachments.findViewHolderForAdapterPosition(3) as? AttachmentViewHolder)
                    ?.showMoreAttachmentsIndicator(remaining)
            }
        }
    }

    fun runPayloads(note: Note, payloads: Set<NoteRecyclerAdapter.Payload>, syncStatus: SyncStatus) {
        if (NoteRecyclerAdapter.Payload.TitleChanged in payloads) setTitle(note)
        if (NoteRecyclerAdapter.Payload.ContentChanged in payloads ||
            NoteRecyclerAdapter.Payload.MarkdownChanged in payloads ||
            NoteRecyclerAdapter.Payload.LockChanged in payloads
        ) setTextContent(note)
        if (NoteRecyclerAdapter.Payload.TasksChanged in payloads ||
            NoteRecyclerAdapter.Payload.LockChanged in payloads
        ) setTasks(note, useDiff = true)
        if (NoteRecyclerAdapter.Payload.CoverChanged in payloads) updateCover(note)
        if (NoteRecyclerAdapter.Payload.FontChanged in payloads) applyFont(note)
        if (NoteRecyclerAdapter.Payload.SyncChanged in payloads) updateSyncIcon(syncStatus)
        if (NoteRecyclerAdapter.Payload.ColorChanged in payloads) updateBackgroundColor(note.color)
        if (NoteRecyclerAdapter.Payload.TagsChanged in payloads) updateTags(note.tags)
        if (NoteRecyclerAdapter.Payload.AttachmentsChanged in payloads ||
            NoteRecyclerAdapter.Payload.LockChanged in payloads
        ) setupAttachments(note)

        if (NoteRecyclerAdapter.Payload.PinChanged in payloads ||
            NoteRecyclerAdapter.Payload.HiddenChanged in payloads ||
            NoteRecyclerAdapter.Payload.ArchivedChanged in payloads ||
            NoteRecyclerAdapter.Payload.DeletedChanged in payloads ||
            NoteRecyclerAdapter.Payload.RemindersChanged in payloads ||
            NoteRecyclerAdapter.Payload.LockChanged in payloads
        ) {
            updateIndicatorIcons(note, note.reminders.isNotEmpty())
        }
    }

    fun bind(note: Note, syncStatus: SyncStatus = SyncStatus.NONE) {
        setTextContent(note)
        applyFont(note)
        updateCover(note)
        updateSyncIcon(syncStatus)
        setTasks(note, useDiff = false)
        setTitle(note)
        updateBackgroundColor(note.color)
        updateIndicatorIcons(note, note.reminders.isNotEmpty())
        updateTags(note.tags)
        setupAttachments(note)

        ViewCompat.setTransitionName(binding.root, "editor_${note.id}")
    }

    override fun onSelectedStatusChanged(isSelected: Boolean) {
        binding.root.isChecked = isSelected
        binding.root.strokeWidth = if (isSelected) selectedStrokeWidth else defaultStrokeWidth
    }
}
