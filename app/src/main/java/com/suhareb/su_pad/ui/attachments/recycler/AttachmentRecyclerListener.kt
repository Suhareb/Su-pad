package com.suhareb.su_pad.ui.attachments.recycler

import com.suhareb.su_pad.databinding.LayoutAttachmentBinding

interface AttachmentRecyclerListener {
    fun onItemClick(position: Int, viewBinding: LayoutAttachmentBinding)
    fun onLongClick(position: Int, viewBinding: LayoutAttachmentBinding): Boolean
}
