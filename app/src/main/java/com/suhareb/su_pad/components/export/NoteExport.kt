package com.suhareb.su_pad.components.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.suhareb.su_pad.data.model.Note
import java.io.OutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil

/** Pure helpers that turn a [Note] into text, Markdown, PDF, DOCX or a bitmap. */
object NoteExport {

    data class Stats(
        val words: Int,
        val characters: Int,
        val charactersNoSpaces: Int,
        val lines: Int,
        val readMinutes: Int,
    )

    fun bodyText(note: Note): String =
        if (note.isList) note.taskListToString(withCheckmarks = true) else note.content

    fun fullText(note: Note): String =
        listOf(note.title.trim(), bodyText(note).trim()).filter { it.isNotEmpty() }.joinToString("\n\n")

    fun stats(note: Note): Stats {
        val text = fullText(note)
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        return Stats(
            words = words,
            characters = text.length,
            charactersNoSpaces = text.count { !it.isWhitespace() },
            lines = if (text.isEmpty()) 0 else text.lines().size,
            readMinutes = if (words == 0) 0 else ceil(words / 200.0).toInt().coerceAtLeast(1),
        )
    }

    fun markdownWithFrontmatter(note: Note, notebookName: String?): String {
        val sb = StringBuilder()
        sb.append("---\n")
        sb.append("title: ").append(quote(note.title)).append('\n')
        sb.append("tags: [").append(note.tags.joinToString(", ") { quote(it.name) }).append("]\n")
        sb.append("notebook: ").append(quote(notebookName ?: "")).append('\n')
        sb.append("created: ").append(Instant.ofEpochSecond(note.creationDate)).append('\n')
        sb.append("modified: ").append(Instant.ofEpochSecond(note.modifiedDate)).append('\n')
        sb.append("---\n\n")
        sb.append(if (note.isList) note.taskListToMd() else note.content)
        sb.append('\n')
        return sb.toString()
    }

    private fun quote(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ") + "\""

    private fun safeFileName(title: String): String {
        val cleaned = title.replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_").trim().take(80)
        return cleaned.ifBlank { "untitled" }
    }

    /** Writes every note as a .md file (with frontmatter) into a ZIP. Returns the number of notes written. */
    fun writeMarkdownZip(notes: List<Note>, notebookNames: Map<Long, String>, out: OutputStream): Int {
        val used = mutableSetOf<String>()
        var count = 0
        ZipOutputStream(out).use { zip ->
            for (note in notes) {
                val base = safeFileName(note.title)
                var name = "$base.md"
                var i = 2
                while (!used.add(name.lowercase())) name = "$base ($i).md".also { i++ }

                zip.putNextEntry(ZipEntry(name))
                zip.write(markdownWithFrontmatter(note, note.notebookId?.let { notebookNames[it] }).toByteArray())
                zip.closeEntry()
                count++
            }
        }
        return count
    }

    fun writePdf(note: Note, out: OutputStream) {
        val pageW = 595
        val pageH = 842
        val margin = 40
        val width = pageW - margin * 2
        val usableH = pageH - margin * 2

        val text = SpannableStringBuilder()
        if (note.title.isNotBlank()) {
            val start = text.length
            text.append(note.title.trim()).append("\n\n")
            text.setSpan(StyleSpan(Typeface.BOLD), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(RelativeSizeSpan(1.5f), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text.append(bodyText(note))

        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .build()

        val doc = PdfDocument()
        try {
            var line = 0
            var pageNo = 1
            do {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                val canvas = page.canvas
                val startTop = layout.getLineTop(line)
                var end = line
                while (end < layout.lineCount && layout.getLineBottom(end) - startTop <= usableH) end++
                if (end == line) end = line + 1

                canvas.save()
                canvas.translate(margin.toFloat(), (margin - startTop).toFloat())
                canvas.clipRect(0f, startTop.toFloat(), width.toFloat(), layout.getLineBottom(end - 1).toFloat())
                layout.draw(canvas)
                canvas.restore()

                doc.finishPage(page)
                line = end
                pageNo++
            } while (line < layout.lineCount)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    fun writeDocx(note: Note, out: OutputStream) {
        fun esc(s: String) = s
            .filter { it == '\n' || it == '\t' || it.code >= 0x20 }
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        fun paragraph(text: String, bold: Boolean = false, sizeHalfPts: Int = 24): String {
            val rPr = "<w:rPr>${if (bold) "<w:b/>" else ""}<w:sz w:val=\"$sizeHalfPts\"/></w:rPr>"
            return "<w:p><w:r>$rPr<w:t xml:space=\"preserve\">${esc(text)}</w:t></w:r></w:p>"
        }

        val body = StringBuilder()
        if (note.title.isNotBlank()) body.append(paragraph(note.title.trim(), bold = true, sizeHalfPts = 36))
        bodyText(note).lines().forEach { body.append(paragraph(it)) }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>"""
        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$body</w:body></w:document>"""

        ZipOutputStream(out).use { zip ->
            fun put(name: String, data: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("word/document.xml", document)
        }
    }

    /** Renders the note into a bitmap by drawing a view hierarchy with [View.draw]. */
    fun renderImage(context: Context, note: Note, widthPx: Int = 1080): Bitmap {
        fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, context.resources.displayMetrics)
        val pad = (widthPx * 0.06f).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(pad, pad, pad, pad)
        }
        if (note.title.isNotBlank()) {
            root.addView(TextView(context).apply {
                text = note.title.trim()
                setTextColor(Color.BLACK)
                setTypeface(typeface, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(26f))
                setPadding(0, 0, 0, pad / 2)
            })
        }
        root.addView(TextView(context).apply {
            text = bodyText(note)
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
        })

        root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val height = root.measuredHeight.coerceIn(1, 8000)
        root.layout(0, 0, widthPx, height)

        val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        return bitmap
    }
}
