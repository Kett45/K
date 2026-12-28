package com.example.ui.components

import androidx.compose.runtime.Immutable
import java.io.File
import java.util.UUID

enum class NoteBlockType {
    H1,
    H2,
    H3,
    BODY,
    QUOTE,
    DIVIDER,
    BULLET,
    NUMBERED,
    TASK,
    IMAGE,
    AUDIO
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
    val underline: Boolean = false,
    val strike: Boolean = false,
    val fontFamily: String = FONT_SANS, // SANS | SERIF | MONO | CURSIVE
    val textColor: String? = null, // #RRGGBB
    val highlightColor: String? = null, // #RRGGBB
    val align: String = ALIGN_START, // START | CENTER | END
    val mediaPath: String? = null,
    val mediaDurationMs: Long = 0L,
    val mediaCaption: String = ""
) {
    companion object {
        const val FONT_SANS = "SANS"
        const val FONT_SERIF = "SERIF"
        const val FONT_MONO = "MONO"
        const val FONT_CURSIVE = "CURSIVE"

        const val ALIGN_START = "START"
        const val ALIGN_CENTER = "CENTER"
        const val ALIGN_END = "END"

        val ALL_FONTS = listOf(FONT_SANS, FONT_SERIF, FONT_MONO, FONT_CURSIVE)
        val ALL_ALIGNS = listOf(ALIGN_START, ALIGN_CENTER, ALIGN_END)
    }

    fun isMedia(): Boolean = type == NoteBlockType.IMAGE || type == NoteBlockType.AUDIO
}

/**
 * Lossless, human-readable Markdown-compatible codec for rich notes & Google Docs–style documents
 * stored inside String columns (`DayNoteEntity.text` and `DocumentEntity.content`).
 *
 * Fully backward-compatible with legacy notes while supporting:
 * - Headings (`#`, `##`, `###`), Quotes (`> `), Dividers (`---`)
 * - Lists (`• `, `1. `), Interactive Checklists (`- [ ] `, `- [x] `)
 * - Inline style tag tokens: `[b,i,u,st,s:+2,f:serif,c:#2563EB,h:#FEF08A,a:center] `
 * - Inline embedded Image blocks: `![caption](path)`
 * - Inline embedded Audio blocks: `@audio[caption|durationMs](path)`
 */
object RichNoteCodec {

    private const val STYLE_TOKEN_PATTERN =
        """(?:[biu]|st|s:[+-]?\d|f:[a-z]+|c:#[0-9a-fA-F]{6}|h:#[0-9a-fA-F]{6}|a:[a-z]+)"""
    private val STYLE_TAG_REGEX =
        Regex("""^\[$STYLE_TOKEN_PATTERN(?:,$STYLE_TOKEN_PATTERN)*]\s""")

    private val TASK_REGEX = Regex("""^-\s\[([ xX])]\s?(.*)$""")
    private val NUMBERED_REGEX = Regex("""^\d+\.\s(.*)$""")
    private val BULLET_REGEX = Regex("""^[•*]\s(.*)$""")
    private val H3_REGEX = Regex("""^###\s(.*)$""")
    private val H2_REGEX = Regex("""^##\s(.*)$""")
    private val H1_REGEX = Regex("""^#\s(.*)$""")
    private val QUOTE_REGEX = Regex("""^>\s?(.*)$""")
    private val DIVIDER_REGEX = Regex("""^-{3,}$""")
    private val IMAGE_REGEX = Regex("""^!\[(.*)]\((.+)\)$""")
    private val AUDIO_REGEX = Regex("""^@audio\[(.*)\|(\d+)]\((.+)\)$""")
    private val AUDIO_LEGACY_REGEX = Regex("""^@audio\[(.*)]\((.+)\)$""")

    fun parse(raw: String): List<NoteBlock> {
        if (raw.isEmpty()) return listOf(NoteBlock(type = NoteBlockType.BODY, text = ""))
        return raw.split("\n").map(::parseLine)
    }

    private fun unescapeBracketText(raw: String): String =
        raw.replace("\\]", "]").replace("\\|", "|").replace("\\n", " ")

    private fun escapeBracketText(raw: String): String =
        raw.replace("\n", " ").replace("]", "\\]").replace("|", "\\|")

    private fun parseLine(rawLine: String): NoteBlock {
        // Count leading 2-space indentation units (max 3 levels)
        var spaces = 0
        while (spaces < rawLine.length && rawLine[spaces] == ' ') spaces++
        val indent = (spaces / 2).coerceIn(0, 3)
        val trimmed = rawLine.drop(indent * 2)

        // Standalone structural media / divider lines
        if (DIVIDER_REGEX.matchEntire(trimmed.trim()) != null) {
            return NoteBlock(type = NoteBlockType.DIVIDER, indent = indent)
        }
        IMAGE_REGEX.matchEntire(trimmed)?.let { m ->
            val caption = unescapeBracketText(m.groupValues[1])
            val path = m.groupValues[2].trim()
            return NoteBlock(
                type = NoteBlockType.IMAGE,
                indent = indent,
                mediaPath = path,
                mediaCaption = caption,
                text = caption
            )
        }
        AUDIO_REGEX.matchEntire(trimmed)?.let { m ->
            val caption = unescapeBracketText(m.groupValues[1])
            val durationMs = m.groupValues[2].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val path = m.groupValues[3].trim()
            return NoteBlock(
                type = NoteBlockType.AUDIO,
                indent = indent,
                mediaPath = path,
                mediaDurationMs = durationMs,
                mediaCaption = caption,
                text = caption
            )
        }
        AUDIO_LEGACY_REGEX.matchEntire(trimmed)?.let { m ->
            val caption = unescapeBracketText(m.groupValues[1])
            val path = m.groupValues[2].trim()
            return NoteBlock(
                type = NoteBlockType.AUDIO,
                indent = indent,
                mediaPath = path,
                mediaDurationMs = 0L,
                mediaCaption = caption,
                text = caption
            )
        }

        // Text structural prefix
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
            QUOTE_REGEX.matchEntire(trimmed) != null -> {
                QUOTE_REGEX.matchEntire(trimmed)?.let { m ->
                    type = NoteBlockType.QUOTE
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

        // Parse optional style tag `[b,i,u,st,s:+2,f:serif,c:#2563EB,h:#FEF08A,a:center] `
        var bold = false
        var italic = false
        var underline = false
        var strike = false
        var fontScale = 0
        var fontFamily = NoteBlock.FONT_SANS
        var textColor: String? = null
        var highlightColor: String? = null
        var align = NoteBlock.ALIGN_START

        val styleMatch = STYLE_TAG_REGEX.find(content)
        if (styleMatch != null) {
            val tagBody = styleMatch.value.trim().removePrefix("[").removeSuffix("]")
            tagBody.split(",").forEach { token ->
                when {
                    token == "b" -> bold = true
                    token == "i" -> italic = true
                    token == "u" -> underline = true
                    token == "st" -> strike = true
                    token.startsWith("s:") -> {
                        fontScale = token.removePrefix("s:").toIntOrNull()?.coerceIn(-2, 4) ?: 0
                    }
                    token.startsWith("f:") -> {
                        val candidate = token.removePrefix("f:").uppercase()
                        if (candidate in NoteBlock.ALL_FONTS) fontFamily = candidate
                    }
                    token.startsWith("c:") -> {
                        textColor = token.removePrefix("c:").uppercase()
                    }
                    token.startsWith("h:") -> {
                        highlightColor = token.removePrefix("h:").uppercase()
                    }
                    token.startsWith("a:") -> {
                        val candidate = token.removePrefix("a:").uppercase()
                        if (candidate in NoteBlock.ALL_ALIGNS) align = candidate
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
            underline = underline,
            strike = strike,
            fontFamily = fontFamily,
            textColor = textColor,
            highlightColor = highlightColor,
            align = align
        )
    }

    fun serialize(blocks: List<NoteBlock>): String {
        if (blocks.isEmpty()) return ""
        if (blocks.size == 1 &&
            blocks[0].type == NoteBlockType.BODY &&
            blocks[0].text.isEmpty() &&
            !blocks[0].bold && !blocks[0].italic && !blocks[0].underline && !blocks[0].strike &&
            blocks[0].fontScale == 0 && blocks[0].indent == 0 &&
            blocks[0].fontFamily == NoteBlock.FONT_SANS &&
            blocks[0].textColor == null && blocks[0].highlightColor == null &&
            blocks[0].align == NoteBlock.ALIGN_START
        ) {
            return ""
        }

        var numberedCounter = 0
        return blocks.joinToString("\n") { block ->
            if (block.type == NoteBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
            val indentStr = "  ".repeat(block.indent.coerceIn(0, 3))

            when (block.type) {
                NoteBlockType.DIVIDER -> "${indentStr}---"
                NoteBlockType.IMAGE -> {
                    val caption = escapeBracketText(block.mediaCaption.ifBlank { block.text })
                    val path = block.mediaPath.orEmpty().trim()
                    "${indentStr}![$caption]($path)"
                }
                NoteBlockType.AUDIO -> {
                    val caption = escapeBracketText(block.mediaCaption.ifBlank { block.text })
                    val path = block.mediaPath.orEmpty().trim()
                    val dur = block.mediaDurationMs.coerceAtLeast(0L)
                    "${indentStr}@audio[$caption|$dur]($path)"
                }
                else -> {
                    val styleTokens = buildList {
                        if (block.bold) add("b")
                        if (block.italic) add("i")
                        if (block.underline) add("u")
                        if (block.strike) add("st")
                        if (block.fontScale != 0) {
                            val sign = if (block.fontScale > 0) "+" else ""
                            add("s:$sign${block.fontScale}")
                        }
                        if (block.fontFamily != NoteBlock.FONT_SANS) {
                            add("f:${block.fontFamily.lowercase()}")
                        }
                        block.textColor?.takeIf { it.matches(Regex("^#[0-9a-fA-F]{6}$")) }?.let {
                            add("c:${it.uppercase()}")
                        }
                        block.highlightColor?.takeIf { it.matches(Regex("^#[0-9a-fA-F]{6}$")) }?.let {
                            add("h:${it.uppercase()}")
                        }
                        if (block.align != NoteBlock.ALIGN_START) {
                            add("a:${block.align.lowercase()}")
                        }
                    }
                    val stylePrefix = if (styleTokens.isNotEmpty()) "[${styleTokens.joinToString(",")}] " else ""

                    val structuralPrefix = when (block.type) {
                        NoteBlockType.H1 -> "# "
                        NoteBlockType.H2 -> "## "
                        NoteBlockType.H3 -> "### "
                        NoteBlockType.QUOTE -> "> "
                        NoteBlockType.BODY -> ""
                        NoteBlockType.BULLET -> "• "
                        NoteBlockType.NUMBERED -> "$numberedCounter. "
                        NoteBlockType.TASK -> if (block.checked) "- [x] " else "- [ ] "
                        NoteBlockType.DIVIDER, NoteBlockType.IMAGE, NoteBlockType.AUDIO -> ""
                    }
                    "$indentStr$structuralPrefix$stylePrefix${block.text}"
                }
            }
        }
    }

    /**
     * Converts serialized rich syntax into clean plain readable text (stripping style tags)
     * for raw AI exports, TXT exports, CSV logs, and compact previews.
     */
    fun toPlainReadableText(raw: String, mediaPathMap: Map<String, String> = emptyMap()): String {
        if (raw.isBlank()) return ""
        val blocks = parse(raw)
        var numberedCounter = 0
        return blocks.joinToString("\n") { block ->
            if (block.type == NoteBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
            val indentStr = "  ".repeat(block.indent.coerceIn(0, 3))
            when (block.type) {
                NoteBlockType.DIVIDER -> "$indentStr──────────"
                NoteBlockType.IMAGE -> {
                    val p = block.mediaPath.orEmpty()
                    val ref = mediaPathMap[p] ?: File(p).name
                    val cap = block.mediaCaption.ifBlank { block.text }.trim()
                    val label = if (cap.isNotEmpty()) "$cap ($ref)" else ref
                    "$indentStr[Image: $label]"
                }
                NoteBlockType.AUDIO -> {
                    val p = block.mediaPath.orEmpty()
                    val ref = mediaPathMap[p] ?: File(p).name
                    val dur = formatDurationShort(block.mediaDurationMs)
                    val cap = block.mediaCaption.ifBlank { block.text }.trim()
                    val label = if (cap.isNotEmpty()) "$cap ($dur, $ref)" else "$dur ($ref)"
                    "$indentStr[Audio: $label]"
                }
                else -> {
                    val prefix = when (block.type) {
                        NoteBlockType.H1 -> "# "
                        NoteBlockType.H2 -> "## "
                        NoteBlockType.H3 -> "### "
                        NoteBlockType.QUOTE -> "> "
                        NoteBlockType.BODY -> ""
                        NoteBlockType.BULLET -> "• "
                        NoteBlockType.NUMBERED -> "$numberedCounter. "
                        NoteBlockType.TASK -> if (block.checked) "[✓] " else "[ ] "
                        NoteBlockType.DIVIDER, NoteBlockType.IMAGE, NoteBlockType.AUDIO -> ""
                    }
                    "$indentStr$prefix${block.text}"
                }
            }
        }
    }

    fun formatDurationShort(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return "%02d:%02d".format(min, sec)
    }

    /** Extracts all non-blank embedded media file paths (images + audio) referenced in `raw`. */
    fun extractMediaPaths(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return parse(raw).mapNotNull { b ->
            if (b.isMedia()) b.mediaPath?.takeIf { it.isNotBlank() } else null
        }.distinct()
    }

    /** Rewrites embedded media paths (used during backup packing & restore across devices). */
    fun remapMediaPaths(raw: String, pathMap: Map<String, String>): String {
        if (raw.isBlank() || pathMap.isEmpty()) return raw
        var changed = false
        val updated = parse(raw).map { b ->
            val oldPath = b.mediaPath
            if (b.isMedia() && oldPath != null && oldPath in pathMap) {
                changed = true
                b.copy(mediaPath = pathMap.getValue(oldPath))
            } else b
        }
        return if (changed) serialize(updated) else raw
    }

    /** Returns the first existing image path embedded inside a document, if any. */
    fun firstImagePath(raw: String): String? {
        if (raw.isBlank()) return null
        return parse(raw).firstOrNull {
            it.type == NoteBlockType.IMAGE && !it.mediaPath.isNullOrBlank()
        }?.mediaPath
    }

    /** Returns Pair(imageCount, audioCount) for library badges. */
    fun countMedia(blocks: List<NoteBlock>): Pair<Int, Int> {
        var images = 0
        var audio = 0
        for (b in blocks) {
            when (b.type) {
                NoteBlockType.IMAGE -> images++
                NoteBlockType.AUDIO -> audio++
                else -> Unit
            }
        }
        return images to audio
    }

    fun countMedia(raw: String): Pair<Int, Int> {
        if (raw.isBlank()) return 0 to 0
        return countMedia(parse(raw))
    }

    /** Returns (wordCount, charCount) across text blocks only. */
    fun countWordsAndChars(blocks: List<NoteBlock>): Pair<Int, Int> {
        var words = 0
        var chars = 0
        for (b in blocks) {
            if (b.type == NoteBlockType.DIVIDER || b.isMedia()) continue
            val t = b.text.trim()
            if (t.isNotEmpty()) {
                chars += t.length
                words += t.split(Regex("""\s+""")).count { it.isNotBlank() }
            }
        }
        return words to chars
    }

    /** Returns effective text size in `sp` for a given block type + user fontScale offset. */
    fun fontSizeSp(block: NoteBlock): Float {
        val base = when (block.type) {
            NoteBlockType.H1 -> 24f
            NoteBlockType.H2 -> 19.5f
            NoteBlockType.H3 -> 17f
            NoteBlockType.QUOTE -> 15.5f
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
        return (base + delta).coerceIn(11f, 36f)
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
