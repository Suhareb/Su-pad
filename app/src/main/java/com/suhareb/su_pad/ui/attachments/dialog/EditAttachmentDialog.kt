package com.suhareb.su_pad.ui.attachments.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.suhareb.su_pad.R
import com.suhareb.su_pad.databinding.DialogEditAttachmentBinding
import com.suhareb.su_pad.ui.common.BaseDialog
import com.suhareb.su_pad.ui.utils.collect
import com.suhareb.su_pad.ui.utils.requestFocusAndKeyboard

class EditAttachmentDialog : BaseDialog<DialogEditAttachmentBinding>() {
    private val model: AttachmentDialogViewModel by viewModel()

    private var path: String? = null
    private var noteId: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        path = arguments?.getString(ATTACHMENT_PATH)
        noteId = arguments?.getLong(NOTE_ID)
    }

    override fun createBinding(inflater: LayoutInflater) = DialogEditAttachmentBinding.inflate(layoutInflater)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val noteId = noteId ?: return
        val path = path ?: return

        dialog.apply {
            setTitle(getString(R.string.attachments_edit_description))
            setButton(AlertDialog.BUTTON_POSITIVE, getString(R.string.action_save)) { _, _ ->
                model.updateAttachmentDescription(
                    noteId,
                    path,
                    binding.editTextDescription.text.toString()
                )
                dismiss()
            }
        }

        model.getAttachment(noteId, path).collect(this) {
            if (it == null) return@collect
            binding.editTextDescription.setText(it.description)
            if (it.description.isEmpty()) binding.editTextDescription.requestFocusAndKeyboard()
        }
    }

    companion object {
        private const val ATTACHMENT_PATH = "ATTACHMENT_PATH"
        private const val NOTE_ID = "NOTE_ID"

        fun build(noteId: Long, attachmentPath: String): EditAttachmentDialog {
            return EditAttachmentDialog().apply {
                arguments = bundleOf(
                    ATTACHMENT_PATH to attachmentPath,
                    NOTE_ID to noteId
                )
            }
        }
    }
}
