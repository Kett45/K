package com.example.ui.components

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class NoteBlockType {
    H1,
    H2,
    H3,
    BODY,
    BULLET,
    NUMBERED,
    TASK
}

@Immutable
data class NoteBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: NoteBlockType = NoteBlockType.BODY,
    val text: String = "",
    val checked: Boolean = false,
    val indent: Int = 0,
    val fontScale: Int = 0, // -2..+4 step adjustment
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false
)

/**
 * Lossless, human-readable Markdown-compatible codec for rich notes stored inside
 * the existing `DayNoteEntity.text` String column (no database migration needed).
 *
 * Syntax examples:
 *   # Heading 1
 *   ## [s:+1] Larger Heading 2
 *   - [ ] Parent task
 *     - [x] Nested child task
 *   • Bullet point
 *   1. Numbered point
 *   [b,i,u,s:+2] Styled paragraph
 */
object RichNoteCodec {

    private val STYLE_TAG_REGEX = Regex("""^\[([biu]|s:[+-]?\d)(?:,([biu]|s:[+-]?\d))*]\s""")
    private val TASK_REGEX = Regex("""^-\s\[([ xX])]\s?(.*)$""")
    private val NUMBERED_REGEX = Regex("""^\d+\.\s(.*)$""")
    private val BULLET_REGEX = Regex("""^[•*]\s(.*)$""")
    private val H3_REGEX = Regex("""^###\s(.*)$""")
    private val H2_REGEX = Regex("""^##\s(.*)$""")
    private val H1_REGEX = Regex("""^#\s(.*)$""")

    fun parse(raw: String): List<NoteBlock> {
        if (raw.isEmpty()) return listOf(NoteBlock(type = NoteBlockType.BODY, text = ""))
        val lines = raw.split("\n")
        return lines.map { line -> parseLine(line) }
    }

    private fun parseLine(rawLine: String): NoteBlock {
        // Count leading 2-space indentation units (max 3 levels)
        var spaces = 0
        while (spaces < rawLine.length && rawLine[spaces] == ' ') spaces++
        val indent = (spaces / 2).coerceIn(0, 3)
        val trimmed = rawLine.drop(indent * 2)

        // Check structural prefix first
        var type = NoteBlockType.BODY
        var checked = false
        var content = trimmed

        when {
            TASK_REGEX.matchEntire(trimmed) != null -> {
                TASK_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.TASK
                    checked = m.groupValues[1].equals("x", ignoreCase = true)
                    content = m.groupValues[2]
                }
            }
            H3_REGEX.matchEntire(trimmed) != null -> {
                H3_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.H3
                    content = m.groupValues[1]
                }
            }
            H2_REGEX.matchEntire(trimmed) != null -> {
                H2_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.H2
                    content = m.groupValues[1]
                }
            }
            H1_REGEX.matchEntire(trimmed) != null -> {
                H1_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.H1
                    content = m.groupValues[1]
                }
            }
            NUMBERED_REGEX.matchEntire(trimmed) != null -> {
                NUMBERED_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.NUMBERED
                    content = m.groupValues[1]
                }
            }
            BULLET_REGEX.matchEntire(trimmed) != null -> {
                BULLET_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.BULLET
                    content = m.groupValues[1]
                }
            }
        }

        // Check optional style tag `[b,i,u,s:+2] `
        var bold = false
        var italic = false
        var underline = false
        var fontScale = 0

        val styleMatch = STYLE_TAG_REGEX.find(content)
        if (styleMatch != null) {
            val tagBody = styleMatch.value.trim().removePrefix("[").removeSuffix("]")
            tagBody.split(",").forEach { token ->
                when {
                    token == "b" -> bold = true
                    token == "i" -> italic = true
                    token == "u" -> underline = true
                    token.startsWith("s:") -> {
                        fontScale = token.removePrefix("s:").toIntOrNull()?.coerceIn(-2, 4) ?: 0
                    }
                }
            }
            content = content.removeRange(styleMatch.range)
        }

        return NoteBlock(
            type = type,
            text = content,
            checked = checked,
            indent = indent,
            fontScale = fontScale,
            bold = bold,
            italic = italic,
            underline = underline
        )
    }

    fun serialize(blocks: List<NoteBlock>): String {
        if (blocks.isEmpty()) return ""
        // Treat a single completely empty unstyled body block as empty note so Room deletes empty row
        if (blocks.size == 1 &&
            blocks[0].type == NoteBlockType.BODY &&
            blocks[0].text.isEmpty() &&
            !blocks[0].bold && !blocks[0].italic && !blocks[0].underline &&
            blocks[0].fontScale == 0 && blocks[0].indent == 0
        ) {
            return ""
        }

        var numberedCounter = 0
        return blocks.joinToString("\n") { block ->
            if (block.type == NoteBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
            val indentStr = "  ".repeat(block.indent.coerceIn(0, 3))

            val styleTokens = buildList {
                if (block.bold) add("b")
                if (block.italic) add("i")
                if (block.underline) add("u")
                if (block.fontScale != 0) {
                    val sign = if (block.fontScale > 0) "+" else ""
                    add("s:$sign${block.fontScale}")
                }
            }
            val stylePrefix = if (styleTokens.isNotEmpty()) "[${styleTokens.joinToString(",")}] " else ""

            val structuralPrefix = when (block.type) {
                NoteBlockType.H1 -> "# "
                NoteBlockType.H2 -> "## "
                NoteBlockType.H3 -> "### "
                NoteBlockType.BODY -> ""
                NoteBlockType.BULLET -> "• "
                NoteBlockType.NUMBERED -> "$numberedCounter. "
                NoteBlockType.TASK -> if (block.checked) "- [x] " else "- [ ] "
            }
            "$indentStr$structuralPrefix$stylePrefix${block.text}"
        }
    }

    /**
     * Converts serialized rich note syntax into clean readable text (stripping inline style tags)
     * for AI exports, CSV logs, and compact previews.
     */
    fun toPlainReadableText(raw: String): String {
        if (raw.isBlank()) return ""
        val blocks = parse(raw)
        var numberedCounter = 0
        return blocks.joinToString("\n") { block ->
            if (block.type == NoteBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
            val indentStr = "  ".repeat(block.indent.coerceIn(0, 3))
            val prefix = when (block.type) {
                NoteBlockType.H1 -> "# "
                NoteBlockType.H2 -> "## "
                NoteBlockType.H3 -> "### "
                NoteBlockType.BODY -> ""
                NoteBlockType.BULLET -> "• "
                NoteBlockType.NUMBERED -> "$numberedCounter. "
                NoteBlockType.TASK -> if (block.checked) "[✓] " else "[ ] "
            }
            "$indentStr$prefix${block.text}"
        }
    }

    /** Returns effective text size in `sp` for a given block type + user fontScale offset. */
    fun fontSizeSp(block: NoteBlock): Float {
        val base = when (block.type) {
            NoteBlockType.H1 -> 22f
            NoteBlockType.H2 -> 18.5f
            NoteBlockType.H3 -> 16.5f
            else -> 15f
        }
        val delta = when (block.fontScale.coerceIn(-2, 4)) {
            -2 -> -3f
            -1 -> -1.5f
            0 -> 0f
            1 -> 2f
            2 -> 4f
            3 -> 7f
            4 -> 10f
            else -> 0f
        }
        return (base + delta).coerceIn(11f, 34f)
    }

    fun countTasks(blocks: List<NoteBlock>): Pair<Int, Int> {
        var total = 0
        var done = 0
        for (b in blocks) {
            if (b.type == NoteBlockType.TASK) {
                total++
                if (b.checked) done++
            }
        }
        return done to total
    }
}
