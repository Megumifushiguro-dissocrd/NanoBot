package com.nanobot.ui.markdown

/** Inline text style span produced by [MarkdownParser]. */
data class MdSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false
)

/** A renderable markdown block. */
sealed interface MdBlock {
    data class Paragraph(val spans: List<MdSpan>) : MdBlock
    data class Heading(val level: Int, val spans: List<MdSpan>) : MdBlock
    data class Bullet(val spans: List<MdSpan>) : MdBlock
    data class Numbered(val marker: String, val spans: List<MdSpan>) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
}

/**
 * Tiny, dependency-free markdown parser tuned for chat replies:
 * fenced code blocks, headings, bullet/numbered lists, **bold**, *italic*
 * and `inline code`. Pure Kotlin so it runs in JVM unit tests too.
 */
object MarkdownParser {

    private val INLINE_REGEX = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\*([^*\\n]+?)\\*")
    private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.*)$")
    private val BULLET_REGEX = Regex("^\\s*[-*•]\\s+(.*)$")
    private val NUMBERED_REGEX = Regex("^\\s*(\\d+)[.)]\\s+(.*)$")

    fun parse(input: String): List<MdBlock> {
        val text = input.replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return emptyList()
        val blocks = mutableListOf<MdBlock>()
        val lines = text.split('\n')
        val paragraph = mutableListOf<String>()
        var i = 0

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks += MdBlock.Paragraph(parseInline(paragraph.joinToString("\n")))
                paragraph.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.startsWith("```")) {
                flushParagraph()
                val language = trimmed.removePrefix("```").trim()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i])
                    i++
                }
                blocks += MdBlock.CodeBlock(language, code.toString())
                i++ // skip closing fence (or move past end)
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            val heading = HEADING_REGEX.matchEntire(trimmed)
            if (heading != null) {
                flushParagraph()
                blocks += MdBlock.Heading(
                    level = heading.groupValues[1].length,
                    spans = parseInline(heading.groupValues[2].trim())
                )
                i++
                continue
            }

            val bullet = BULLET_REGEX.matchEntire(line)
            if (bullet != null) {
                flushParagraph()
                blocks += MdBlock.Bullet(parseInline(bullet.groupValues[1].trim()))
                i++
                continue
            }

            val numbered = NUMBERED_REGEX.matchEntire(line)
            if (numbered != null) {
                flushParagraph()
                blocks += MdBlock.Numbered(
                    marker = numbered.groupValues[1],
                    spans = parseInline(numbered.groupValues[2].trim())
                )
                i++
                continue
            }

            paragraph += trimmed
            i++
        }
        flushParagraph()
        return blocks
    }

    fun parseInline(text: String): List<MdSpan> {
        if (text.isEmpty()) return listOf(MdSpan(""))
        val spans = mutableListOf<MdSpan>()
        var last = 0
        INLINE_REGEX.findAll(text).forEach { match ->
            if (match.range.first > last) {
                spans += MdSpan(text.substring(last, match.range.first))
            }
            val bold = match.groups[1]?.value
            val code = match.groups[2]?.value
            val italic = match.groups[3]?.value
            when {
                bold != null -> spans += MdSpan(bold, bold = true)
                code != null -> spans += MdSpan(code, code = true)
                italic != null -> spans += MdSpan(italic, italic = true)
            }
            last = match.range.last + 1
        }
        if (last < text.length) spans += MdSpan(text.substring(last))
        if (spans.isEmpty()) spans += MdSpan(text)
        return spans
    }
}
