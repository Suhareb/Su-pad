package com.suhareb.su_pad.ui.editor

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.export.NoteExport
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.ui.utils.shareNote
import com.suhareb.su_pad.ui.utils.views.BottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.Locale

/**
 * Extra per-note tools for the editor: share variants, PDF/DOCX/image export, statistics,
 * find-in-note, offline speech-to-text and OCR.
 *
 * Must be created while the fragment is being constructed (it registers activity result launchers).
 */
class NoteTools(
    private val fragment: Fragment,
    private val insertText: (String) -> Unit,
) {
    private var pendingWriter: ((OutputStream) -> Unit)? = null
    private var lastQuery: String = ""

    private val createPdf = fragment.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { write(it) }

    private val createDocx = fragment.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { write(it) }

    private val createPng = fragment.registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { write(it) }

    private val speechLauncher = fragment.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) insertText(text)
    }

    private val imagePicker = fragment.registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) runOcr(uri) }

    fun show(note: Note, editText: EditText?) {
        val title = note.title.ifBlank { fragment.getString(R.string.indicator_untitled) }
        BottomSheet.show(title, fragment.parentFragmentManager) {
            action(R.string.action_share, R.drawable.ic_share) { shareNote(fragment.requireContext(), note) }
            action(R.string.tool_copy_text, R.drawable.ic_duplicate) { copyAsText(note) }
            action(R.string.tool_send_email, R.drawable.ic_web) { sendAsEmail(note) }
            action(R.string.tool_export_image, R.drawable.ic_photo) { exportImage(note) }
            action(R.string.tool_export_pdf, R.drawable.ic_file) { exportPdf(note) }
            action(R.string.tool_export_docx, R.drawable.ic_file) { exportDocx(note) }
            action(R.string.tool_note_stats, R.drawable.ic_preview) { showStats(note) }
            if (editText != null && !note.isList) {
                action(R.string.tool_find, R.drawable.ic_search) { findInNote(editText) }
                action(R.string.tool_voice, R.drawable.ic_microphone) { startSpeech() }
                action(R.string.tool_ocr, R.drawable.ic_photo) { imagePicker.launch("image/*") }
            }
        }
    }

    // region sharing

    private fun copyAsText(note: Note) {
        val ctx = fragment.requireContext()
        val clipboard = ctx.getSystemService<ClipboardManager>() ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(note.title, NoteExport.fullText(note)))
        toast(ctx, R.string.msg_copied)
    }

    private fun sendAsEmail(note: Note) {
        val ctx = fragment.requireContext()
        val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, NoteExport.bodyText(note))
        }
        try {
            fragment.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(ctx, R.string.msg_no_email_app)
        }
    }

    // endregion

    // region file exports

    private fun fileName(note: Note, ext: String): String {
        val base = note.title.ifBlank { "note" }.replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_").trim().take(60)
        return "$base.$ext"
    }

    private fun exportPdf(note: Note) {
        pendingWriter = { out -> NoteExport.writePdf(note, out) }
        createPdf.launch(fileName(note, "pdf"))
    }

    private fun exportDocx(note: Note) {
        pendingWriter = { out -> NoteExport.writeDocx(note, out) }
        createDocx.launch(fileName(note, "docx"))
    }

    private fun exportImage(note: Note) {
        val ctx = fragment.requireContext()
        val bitmap = NoteExport.renderImage(ctx, note)
        pendingWriter = { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
        }
        createPng.launch(fileName(note, "png"))
    }

    private fun write(uri: Uri?) {
        val writer = pendingWriter
        pendingWriter = null
        if (uri == null || writer == null) return
        val appContext = fragment.requireContext().applicationContext

        fragment.lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { writer(it) } != null
                }.getOrDefault(false)
            }
            toast(appContext, if (ok) R.string.msg_export_done else R.string.msg_export_failed)
        }
    }

    // endregion

    private fun showStats(note: Note) {
        val s = NoteExport.stats(note)
        val ctx = fragment.requireContext()
        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.tool_note_stats)
            .setMessage(
                ctx.getString(
                    R.string.stats_message,
                    s.words, s.characters, s.charactersNoSpaces, s.lines, s.readMinutes
                )
            )
            .setPositiveButton(R.string.action_done, null)
            .show()
    }

    private fun findInNote(editText: EditText) {
        val ctx = fragment.requireContext()
        val input = EditText(ctx).apply {
            setSingleLine()
            setText(lastQuery)
            setSelection(text.length)
        }
        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.tool_find)
            .setView(input)
            .setPositiveButton(R.string.find_next, null)
            .setNegativeButton(R.string.action_done, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                lastQuery = input.text.toString()
                val count = findNext(editText, lastQuery)
                dialog.setTitle(
                    if (count == 0) ctx.getString(R.string.find_not_found)
                    else ctx.getString(R.string.find_matches, count)
                )
            }
        }
        dialog.show()
        dialog.window?.setGravity(Gravity.BOTTOM)
    }

    /** Selects the next match after the caret (wrapping around). Returns the total number of matches. */
    private fun findNext(editText: EditText, query: String): Int {
        if (query.isEmpty()) return 0
        val text = editText.text.toString()
        val total = Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(text).count()
        if (total == 0) return 0

        val from = editText.selectionEnd.coerceIn(0, text.length)
        var idx = text.indexOf(query, from, ignoreCase = true)
        if (idx < 0) idx = text.indexOf(query, 0, ignoreCase = true)
        if (idx >= 0) {
            editText.requestFocus()
            editText.setSelection(idx, idx + query.length)
        }
        return total
    }

    private fun startSpeech() {
        val ctx = fragment.requireContext()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            toast(ctx, R.string.msg_speech_unavailable)
        }
    }

    private fun runOcr(uri: Uri) {
        val ctx = fragment.context?.applicationContext ?: return
        val image = runCatching { InputImage.fromFilePath(ctx, uri) }.getOrNull()
        if (image == null) {
            toast(ctx, R.string.msg_ocr_failed)
            return
        }
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .addOnSuccessListener { result ->
                if (result.text.isBlank()) toast(ctx, R.string.msg_ocr_empty) else insertText(result.text)
            }
            .addOnFailureListener { toast(ctx, R.string.msg_ocr_failed) }
    }

    private fun toast(context: Context, resId: Int) = Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
}
