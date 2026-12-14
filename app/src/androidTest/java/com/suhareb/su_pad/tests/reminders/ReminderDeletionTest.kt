package com.suhareb.su_pad.tests.reminders

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.suhareb.su_pad.data.model.Note
import com.suhareb.su_pad.data.model.Reminder
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.repo.ReminderRepository
import java.time.Instant

class ReminderDeletionTest : KoinComponent {
    val noteRepository: NoteRepository by inject()
    val reminderRepository: ReminderRepository by inject()

    @Test
    @Throws(Exception::class)
    fun deletingANoteShouldAlsoDeleteItsReminders() = runBlocking {
        val note = Note(
            title = "Test Note",
            content = "Sample content"
        )
        val noteId = noteRepository.insertNote(note)

        val reminder = Reminder(
            name = "Test Reminder",
            noteId = noteId,
            date = Instant.now().epochSecond
        )

        reminderRepository.insert(reminder)
        noteRepository.deleteNotes(note.copy(id = noteId))

        assertTrue(reminderRepository.getAll().first().isEmpty())
    }
}
