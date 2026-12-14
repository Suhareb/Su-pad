package com.suhareb.su_pad.ui.editor

import com.suhareb.su_pad.ui.editor.markdown.ListRenumbering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListRenumberingTest {

    private fun renumber(text: String, atLine: String): String {
        val edits = ListRenumbering.renumberEdits(text, text.indexOf(atLine))
        var result = text
        for (edit in edits.asReversed()) {
            result = result.substring(0, edit.start) + edit.replacement + result.substring(edit.end)
        }
        return result
    }

    @Test
    fun insertedItemPushesTheRestDown() {
        val text = "1. a\n2. b\n3. new\n3. c\n4. d\n\n9. other"
        assertEquals("1. a\n2. b\n3. new\n4. c\n5. d\n\n9. other", renumber(text, "3. new"))
    }

    @Test
    fun letteredListsAreRenumbered() {
        val text = "a. x\nb. y\nc. ins\nc. z\nd. w"
        assertEquals("a. x\nb. y\nc. ins\nd. z\ne. w", renumber(text, "c. ins"))
    }

    @Test
    fun deletedItemClosesTheGap() {
        assertEquals("1. a\n2. b\n3. c", renumber("1. a\n2. b\n4. c", "4. c"))
    }

    @Test
    fun nestedItemsAreSkipped() {
        val text = "1. a\n   1. n1\n   2. n2\n2. b\n2. c"
        assertEquals("1. a\n   1. n1\n   2. n2\n2. b\n3. c", renumber(text, "2. b"))
    }

    @Test
    fun firstItemDecidesTheStart() {
        assertEquals("5. a\n6. b", renumber("5. a\n5. b", "5. a"))
    }

    @Test
    fun nextMarkerKeepsIndentAndDelimiter() {
        val marker = ListRenumbering.parse("  b) text")!!
        assertEquals("  c) ", ListRenumbering.nextMarkerText(marker))
        assertNull(ListRenumbering.nextMarkerText(ListRenumbering.parse("z. last")!!))
    }

    @Test
    fun plainTextIsNotAList() {
        assertNull(ListRenumbering.parse("Hello world"))
        assertNull(ListRenumbering.parse("2024 was a year"))
    }
}
