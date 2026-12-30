package com.example.ui.components

import com.example.data.DocumentEntity

/**
 * Pure validation rules for Word/Docs saving so empty or trivial (< 3 char) drafts
 * never clutter the user's documents list while media-rich documents are preserved.
 */
object DocumentSaveRules {
    const val MIN_MEANINGFUL_CHARS = 3

    private val PLACEHOLDER_TITLES = setOf(
        "Neues Dokument",
        "مستند جديد",
        "Unbenanntes Dokument",
        "مستند بدون عنوان"
    )

    fun effectiveTitle(rawTitle: String): String {
        val trimmed = rawTitle.trim()
        return if (trimmed in PLACEHOLDER_TITLES) "" else trimmed
    }

    fun hasMedia(blocks: List<NoteBlock>): Boolean =
        blocks.any { it.isMedia() && !it.mediaPath.isNullOrBlank() }

    fun meaningfulCharCount(rawTitle: String, blocks: List<NoteBlock>): Int {
        val titleChars = effectiveTitle(rawTitle).count { !it.isWhitespace() }
        var bodyChars = 0
        for (block in blocks) {
            when {
                block.type == NoteBlockType.DIVIDER -> Unit
                block.isMedia() -> {
                    bodyChars += block.mediaCaption.count { !it.isWhitespace() }
                }
                else -> {
                    bodyChars += block.text.count { !it.isWhitespace() }
                }
            }
        }
        return titleChars + bodyChars
    }

    fun isWorthSaving(rawTitle: String, blocks: List<NoteBlock>): Boolean =
        hasMedia(blocks) || meaningfulCharCount(rawTitle, blocks) >= MIN_MEANINGFUL_CHARS

    fun isWorthSaving(doc: DocumentEntity): Boolean {
        val parsed = RichNoteCodec.parse(doc.content)
        return isWorthSaving(doc.title, parsed)
    }

    fun normalizedContentKey(rawTitle: String, blocks: List<NoteBlock>): String =
        "${effectiveTitle(rawTitle)}|${RichNoteCodec.serialize(blocks)}"
}
