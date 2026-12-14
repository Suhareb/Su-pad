package com.suhareb.su_pad.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.suhareb.su_pad.data.model.IdMapping
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.model.NoteTagJoin
import com.suhareb.su_pad.data.model.Notebook
import com.suhareb.su_pad.data.model.Reminder
import com.suhareb.su_pad.data.model.Tag

@Serializable
@Parcelize
data class Backup(
    val version: Int,
    val notes: Set<Note> = setOf(),
    val notebooks: Set<Notebook> = setOf(),
    val reminders: Set<Reminder> = setOf(),
    val tags: Set<Tag> = setOf(),
    val joins: Set<NoteTagJoin> = setOf(),
    val idMappings: Set<IdMapping> = setOf(),
) : Parcelable {
    fun serialize() = Json.encodeToString(this)

    companion object {
        fun fromString(serialized: String): Backup = Json.decodeFromString(serialized)
    }
}
