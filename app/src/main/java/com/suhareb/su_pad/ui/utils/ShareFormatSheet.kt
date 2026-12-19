package com.suhareb.su_pad.ui.utils

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.export.NoteExport
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.ui.utils.views.BottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ShareFormat(val extension: String, val mime: String) {
    TXT("txt", "text/plain"),
    PDF("pdf", "application/pdf"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
}

/** Asks which format to share the note in, then opens the system share sheet. */
fun Fragment.showShareFormats(note: Note) {
    // The sheet's lambdas have the sheet itself as receiver, so keep a handle on the real fragment
    val owner = this
    val title = note.title.ifBlank { getString(R.string.indicator_untitled) }
    BottomSheet.show(title, parentFragmentManager) {
        action(R.string.share_as_message, R.drawable.ic_share) { shareNote(owner.requireContext(), note) }
        action(R.string.share_as_txt, R.drawable.ic_file) { owner.shareAsFile(note, ShareFormat.TXT) }
        action(R.string.share_as_pdf, R.drawable.ic_file) { owner.shareAsFile(note, ShareFormat.PDF) }
        action(R.string.share_as_docx, R.drawable.ic_file) { owner.shareAsFile(note, ShareFormat.DOCX) }
    }
}

private fun Fragment.shareAsFile(note: Note, format: ShareFormat) {
    val appContext = requireContext().applicationContext
    viewLifecycleOwner.lifecycleScope.launch {
        val file = withContext(Dispatchers.IO) {
            runCatching { writeShareFile(appContext, note, format) }.getOrNull()
        }
        if (file == null) {
            Toast.makeText(appContext, R.string.msg_export_failed, Toast.LENGTH_SHORT).show()
            return@launch
        }

        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = format.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, note.title)
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, appContext.getString(R.string.action_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ContextCompat.startActivity(appContext, chooser, null)
    }
}

private fun writeShareFile(context: Context, note: Note, format: ShareFormat): File {
    val dir = File(context.cacheDir, "shared").also { it.mkdirs() }
    // Keep the cache from growing: remove files from earlier shares
    dir.listFiles()?.forEach { it.delete() }

    val base = note.title.ifBlank { "note" }.replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_").trim().take(60)
    val file = File(dir, "$base.${format.extension}")
    file.outputStream().use { out ->
        when (format) {
            ShareFormat.TXT -> out.write(NoteExport.fullText(note).toByteArray(Charsets.UTF_8))
            ShareFormat.PDF -> NoteExport.writePdf(note, out)
            ShareFormat.DOCX -> NoteExport.writeDocx(note, out)
        }
    }
    return file
}
