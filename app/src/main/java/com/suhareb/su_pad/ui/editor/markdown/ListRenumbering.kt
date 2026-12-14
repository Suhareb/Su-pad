package com.suhareb.su_pad.ui.editor.markdown

/**
 * Pure helpers (no Android dependencies) for numbered ("1.", "2)") and lettered ("a.", "B)") list items.
 *
 * A "run" is a group of sibling items: consecutive lines with the same indentation, the same kind
 * (digits / lowercase / uppercase) and the same delimiter. Lines that are indented deeper than the run
 * (nested lists or wrapped content) are skipped over; blank lines and everything else end the run.
 *
 * When something is added, removed or retyped inside a run, [renumberEdits] returns the edits that make
 * the whole run sequential again, starting from the number/letter of its first item.
 */
object ListRenumbering {

    enum class Kind(val max: Int) {
        NUMBER(999),
        LOWER(26),
        UPPER(26),
    }

    data class Marker(
        val indent: String,
        val kind: Kind,
        val value: Int,
        val delimiter: Char,
        val spacing: String,
        val content: String,
        /** Offsets of the number/letter inside the line. */
        val numberStart: Int,
        val numberEnd: Int,
    )

    /** Replaces `[start, end)` of the text with [replacement]. */
    data class Edit(val start: Int, val end: Int, val replacement: String)

    private data class Item(val lineStart: Int, val marker: Marker)

    private val itemRegex = Regex("""^([ \t]*)(\d{1,3}|[A-Za-z])([.)])([ \t]+)(.*)$""")

    fun parse(line: String): Marker? {
        val match = itemRegex.matchEntire(line) ?: return null
        val token = match.groupValues[2]
        val first = token[0]

        val kind: Kind
        val value: Int
        when {
            first.isDigit() -> {
                kind = Kind.NUMBER
                value = token.toIntOrNull() ?: return null
                if (value < 1) return null
            }
            first.isLowerCase() -> {
                kind = Kind.LOWER
                value = first - 'a' + 1
            }
            else -> {
                kind = Kind.UPPER
                value = first - 'A' + 1
            }
        }

        val tokenRange = match.groups[2]!!.range
        return Marker(
            indent = match.groupValues[1],
            kind = kind,
            value = value,
            delimiter = match.groupValues[3][0],
            spacing = match.groupValues[4],
            content = match.groupValues[5],
            numberStart = tokenRange.first,
            numberEnd = tokenRange.last + 1,
        )
    }

    fun format(kind: Kind, value: Int): String = when (kind) {
        Kind.NUMBER -> value.toString()
        Kind.LOWER -> ('a' + (value - 1)).toString()
        Kind.UPPER -> ('A' + (value - 1)).toString()
    }

    /**
     * The text that starts the line following [marker] (indentation included), e.g. `"3. "` after `"2. "`.
     * Returns null when the sequence cannot continue (after "z" or "Z", or past 999).
     */
    fun nextMarkerText(marker: Marker): String? {
        val next = marker.value + 1
        if (next > marker.kind.max) return null
        return marker.indent + format(marker.kind, next) + marker.delimiter + marker.spacing
    }

    /**
     * Computes the edits (in ascending order, offsets relative to [text]) that renumber the run of list items
     * containing the line at [position]. Returns an empty list if that line is not an ordered list item or the
     * run is already sequential.
     */
    fun renumberEdits(text: CharSequence, position: Int): List<Edit> {
        val pos = position.coerceIn(0, text.length)
        val currentStart = lineStart(text, pos)
        val currentEnd = lineEnd(text, pos)
        val current = parse(text.substring(currentStart, currentEnd)) ?: return emptyList()

        val items = ArrayDeque<Item>()
        items.addLast(Item(currentStart, current))

        // Walk up through the previous siblings.
        var start = currentStart
        while (start > 0) {
            val previousStart = lineStart(text, start - 1)
            val line = text.substring(previousStart, start - 1)
            val marker = parse(line)
            if (marker != null && isSibling(marker, current)) {
                items.addFirst(Item(previousStart, marker))
            } else if (!isNestedContent(line, current)) {
                break
            }
            start = previousStart
        }

        // Walk down through the following siblings.
        var end = currentEnd
        while (end < text.length) {
            val nextStart = end + 1
            val nextEnd = lineEnd(text, nextStart)
            val line = text.substring(nextStart, nextEnd)
            val marker = parse(line)
            if (marker != null && isSibling(marker, current)) {
                items.addLast(Item(nextStart, marker))
            } else if (!isNestedContent(line, current)) {
                break
            }
            end = nextEnd
        }

        val base = items.first().marker.value
        val edits = mutableListOf<Edit>()
        items.forEachIndexed { index, item ->
            val expected = base + index
            if (expected > item.marker.kind.max) return@forEachIndexed
            if (item.marker.value != expected) {
                edits.add(
                    Edit(
                        start = item.lineStart + item.marker.numberStart,
                        end = item.lineStart + item.marker.numberEnd,
                        replacement = format(item.marker.kind, expected),
                    )
                )
            }
        }
        return edits
    }

    /** Moves [caret] so it stays at the same logical place after [edit] is applied. */
    fun adjustCaret(caret: Int, edit: Edit): Int = when {
        caret >= edit.end -> caret + edit.replacement.length - (edit.end - edit.start)
        caret > edit.start -> edit.start + edit.replacement.length
        else -> caret
    }

    private fun isSibling(candidate: Marker, reference: Marker) =
        candidate.indent == reference.indent &&
            candidate.kind == reference.kind &&
            candidate.delimiter == reference.delimiter

    private fun isNestedContent(line: String, reference: Marker): Boolean {
        if (line.isBlank()) return false
        val leading = line.takeWhile { it == ' ' || it == '\t' }.length
        return leading > reference.indent.length
    }

    private fun lineStart(text: CharSequence, pos: Int): Int {
        var i = pos
        while (i > 0 && text[i - 1] != '\n') i--
        return i
    }

    private fun lineEnd(text: CharSequence, pos: Int): Int {
        var i = pos
        while (i < text.length && text[i] != '\n') i++
        return i
    }
}
