package com.suhareb.su_pad

import org.junit.Assert.assertEquals
import org.junit.Test
import com.suhareb.su_pad.data.model.Attachment
import com.suhareb.su_pad.data.model.Note

class NoteUnitTests {
    @Test
    fun defaultNoteShouldBeEmpty() {
        assertEquals(Note().isEmpty(), true)
    }

    @Test
    fun noteWithAttachmentsShouldNotBeEmpty() {
        assertEquals(Note(attachments = listOf(Attachment())).isEmpty(), false)
    }
}
