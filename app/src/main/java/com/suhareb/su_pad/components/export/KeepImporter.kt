package com.suhareb.su_pad.components.export

import android.content.Context
import android.net.Uri
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.model.NoteColor
import com.suhareb.su_pad.data.model.NoteTask
import com.suhareb.su_pad.data.model.Tag
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.repo.TagRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.zip.ZipInputStream

/** Imports notes from a Google Keep Takeout (.zip or a single note .json). */
class KeepImporter(
    private val context: Context,
    private val noteRepository: NoteRepository,
    private val tagRepository: TagRepository,
) {

    /** @return the number of imported notes. */
    suspend fun import(uri: Uri): Int = withContext(Dispatchers.IO) {
        val jsonDocs = mutableListOf<String>()
        val resolver = context.contentResolver

        resolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            if (bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                ZipInputStream(bytes.inputStream()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                            jsonDocs.add(zip.readBytes().toString(Charsets.UTF_8))
                        }
                        entry = zip.nextEntry
                    }
                }
            } else {
                jsonDocs.add(bytes.toString(Charsets.UTF_8))
            }
        }

        var imported = 0
        for (doc in jsonDocs) {
            val json = runCatching { JSONObject(doc) }.getOrNull() ?: continue
            // Skip JSON files that are not Keep notes (e.g. Takeout metadata).
            if (!json.has("textContent") && !json.has("listContent") && !json.has("title")) continue
            if (json.optBoolean("isTrashed", false)) continue

            val tasks = mutableListOf<NoteTask>()
            json.optJSONArray("listContent")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    tasks.add(NoteTask(i.toLong(), item.optString("text"), item.optBoolean("isChecked", false)))
                }
            }
            val isList = tasks.isNotEmpty()

            val now = System.currentTimeMillis() / 1000
            val created = json.optLong("createdTimestampUsec", 0L).let { if (it > 0) it / 1_000_000 else now }
            val modified = json.optLong("userEditedTimestampUsec", 0L).let { if (it > 0) it / 1_000_000 else created }

            val note = Note(
                title = json.optString("title"),
                content = if (isList) "" else json.optString("textContent"),
                isList = isList,
                taskList = tasks,
                isArchived = json.optBoolean("isArchived", false),
                isPinned = json.optBoolean("isPinned", false),
                color = mapColor(json.optString("color")),
                creationDate = created,
                modifiedDate = modified,
            )
            val noteId = noteRepository.insertNote(note, sync = false)

            json.optJSONArray("labels")?.let { labels ->
                for (i in 0 until labels.length()) {
                    val name = labels.optJSONObject(i)?.optString("name").orEmpty().trim()
                    if (name.isEmpty()) continue
                    val tagId = tagRepository.getByName(name).first()?.id ?: tagRepository.insert(Tag(name))
                    tagRepository.addTagToNote(tagId, noteId, shouldSync = false)
                }
            }
            imported++
        }
        imported
    }

    private fun mapColor(keep: String): NoteColor = when (keep.uppercase()) {
        "RED" -> NoteColor.Red
        "ORANGE" -> NoteColor.Orange
        "YELLOW" -> NoteColor.Yellow
        "GREEN" -> NoteColor.Green
        "TEAL" -> NoteColor.Teal
        "BLUE" -> NoteColor.Blue
        "CERULEAN" -> NoteColor.Cyan
        "PURPLE" -> NoteColor.Purple
        "PINK" -> NoteColor.Pink
        "BROWN" -> NoteColor.Brown
        "GRAY" -> NoteColor.Gray
        else -> NoteColor.Default
    }
}
