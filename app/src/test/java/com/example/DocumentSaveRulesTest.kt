package com.example

import com.example.data.DocumentEntity
import com.example.ui.components.DocumentSaveRules
import com.example.ui.components.NoteBlock
import com.example.ui.components.NoteBlockType
import com.example.ui.components.RichNoteCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSaveRulesTest {

    @Test
    fun isWorthSaving_rejectsEmptyPlaceholderAndShortText() {
        val emptyBlocks = listOf(NoteBlock(type = NoteBlockType.BODY, text = ""))
        assertFalse(DocumentSaveRules.isWorthSaving("", emptyBlocks))
        assertFalse(DocumentSaveRules.isWorthSaving("   ", emptyBlocks))
        assertFalse(DocumentSaveRules.isWorthSaving("مستند جديد", emptyBlocks))
        assertFalse(DocumentSaveRules.isWorthSaving("Neues Dokument", emptyBlocks))
        assertFalse(DocumentSaveRules.isWorthSaving("ab", emptyBlocks))
        assertFalse(
            DocumentSaveRules.isWorthSaving(
                "a",
                listOf(NoteBlock(type = NoteBlockType.BODY, text = " b "))
            )
        )
        // Formatting divider alone should not count as meaningful text
        assertFalse(
            DocumentSaveRules.isWorthSaving(
                "",
                listOf(NoteBlock(type = NoteBlockType.DIVIDER, text = ""))
            )
        )
    }

    @Test
    fun isWorthSaving_acceptsThreeOrMoreMeaningfulCharsOrMedia() {
        assertTrue(
            DocumentSaveRules.isWorthSaving(
                "",
                listOf(NoteBlock(type = NoteBlockType.BODY, text = "abc"))
            )
        )
        assertTrue(
            DocumentSaveRules.isWorthSaving(
                "اب",
                listOf(NoteBlock(type = NoteBlockType.BODY, text = "ج"))
            )
        )
        assertTrue(
            DocumentSaveRules.isWorthSaving(
                "يومي",
                listOf(NoteBlock(type = NoteBlockType.BODY, text = ""))
            )
        )
        assertTrue(
            DocumentSaveRules.isWorthSaving(
                "",
                listOf(NoteBlock(type = NoteBlockType.IMAGE, mediaPath = "/data/user/0/app/img.jpg"))
            )
        )
        assertTrue(
            DocumentSaveRules.isWorthSaving(
                "",
                listOf(NoteBlock(type = NoteBlockType.AUDIO, mediaPath = "/data/user/0/app/rec.m4a"))
            )
        )
    }

    @Test
    fun isWorthSaving_entityParsesRichContentAccurately() {
        val shortDoc = DocumentEntity(
            title = "مستند جديد",
            content = RichNoteCodec.serialize(listOf(NoteBlock(type = NoteBlockType.H1, text = "hi")))
        )
        val validDoc = DocumentEntity(
            title = "",
            content = RichNoteCodec.serialize(listOf(NoteBlock(type = NoteBlockType.H1, text = "مرحبا")))
        )
        assertFalse(DocumentSaveRules.isWorthSaving(shortDoc))
        assertTrue(DocumentSaveRules.isWorthSaving(validDoc))
        assertEquals("", DocumentSaveRules.effectiveTitle("Unbenanntes Dokument"))
        assertEquals("ملاحظاتي", DocumentSaveRules.effectiveTitle("  ملاحظاتي  "))
    }
}
