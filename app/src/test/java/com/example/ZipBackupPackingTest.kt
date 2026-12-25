package com.example

import com.example.export.ExportBackupManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipBackupPackingTest {

    @Test
    fun isAlreadyCompressedMedia_classifiesMediaAndTextCorrectly() {
        assertTrue(ExportBackupManager.isAlreadyCompressedMedia("photos/day_1.JPG"))
        assertTrue(ExportBackupManager.isAlreadyCompressedMedia("audio/note_1.m4a"))
        assertTrue(ExportBackupManager.isAlreadyCompressedMedia("alarm_media/bg.webp"))
        assertTrue(ExportBackupManager.isAlreadyCompressedMedia("alarm_media/ring.mp3"))
        assertFalse(ExportBackupManager.isAlreadyCompressedMedia("backup.json"))
        assertFalse(ExportBackupManager.isAlreadyCompressedMedia("entries.csv"))
        assertFalse(ExportBackupManager.isAlreadyCompressedMedia("report.md"))
    }

    @Test
    fun writeZipFile_storesMediaWithoutRecompressingAndDeflatesText() {
        val tempDir = Files.createTempDirectory("adaty_zip_test").toFile()
        try {
            val jpgFile = File(tempDir, "sample.jpg").apply {
                writeBytes(ByteArray(2048) { (it * 31 % 256).toByte() })
            }
            val txtFile = File(tempDir, "notes.txt").apply {
                writeText("Adaty ".repeat(400))
            }

            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                ExportBackupManager.writeZipFile(zos, "photos/sample.jpg", jpgFile)
                ExportBackupManager.writeZipFile(zos, "notes.txt", txtFile)
            }

            val methods = mutableMapOf<String, Int>()
            val extracted = mutableMapOf<String, ByteArray>()
            ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    methods[entry.name] = entry.method
                    extracted[entry.name] = zis.readBytes()
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            assertEquals(ZipEntry.STORED, methods["photos/sample.jpg"])
            assertEquals(ZipEntry.DEFLATED, methods["notes.txt"])
            assertArrayEquals(jpgFile.readBytes(), extracted["photos/sample.jpg"])
            assertArrayEquals(txtFile.readBytes(), extracted["notes.txt"])
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun resolveSafeRestoreFile_blocksTraversalAndAllowsDoubleDotInFilenames() {
        val tempDir = Files.createTempDirectory("adaty_safe_restore").toFile()
        try {
            val normal = ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/rec_1.m4a")
            assertNotNull(normal)
            assertEquals("rec_1.m4a", normal!!.name)

            val doubleDotName = ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/note..1.m4a")
            assertNotNull(doubleDotName)
            assertEquals("note..1.m4a", doubleDotName!!.name)

            val traversal = ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/../../evil.sh")
            assertNotNull(traversal)
            assertTrue(traversal!!.canonicalPath.startsWith(tempDir.canonicalPath + File.separator))
            assertEquals("evil.sh", traversal.name)

            assertNull(ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/.."))
            assertNull(ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/."))
            assertNull(ExportBackupManager.resolveSafeRestoreFile(tempDir, "audio/   "))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
