package com.suhareb.su_pad.components.export

import android.content.Context
import android.net.Uri
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.repo.NotebookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Exports every (non-deleted) note as a .md file with frontmatter inside a ZIP. */
class NotesBulkExport(
    private val context: Context,
    private val noteRepository: NoteRepository,
    private val notebookRepository: NotebookRepository,
) {
    /** @return number of notes written, or -1 if the destination could not be opened. */
    suspend fun exportMarkdownZip(destination: Uri): Int = withContext(Dispatchers.IO) {
        val notes = noteRepository.getNonDeletedOrArchived().first()
        val notebooks = notebookRepository.getAll().first().associate { it.id to it.name }
        val out = context.contentResolver.openOutputStream(destination) ?: return@withContext -1
        NoteExport.writeMarkdownZip(notes, notebooks, out)
    }
}
