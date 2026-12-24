package com.example

import com.example.util.DeviceMediaExporter
import com.example.util.MediaShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaExportAndShareTest {

    @Test
    fun resolveCombinedMimeType_handlesAllCombinations() {
        assertEquals("image/*", MediaShareHelper.resolveCombinedMimeType(photoCount = 3, voiceCount = 0))
        assertEquals("audio/*", MediaShareHelper.resolveCombinedMimeType(photoCount = 0, voiceCount = 2))
        assertEquals("*/*", MediaShareHelper.resolveCombinedMimeType(photoCount = 2, voiceCount = 1))
        assertEquals("*/*", MediaShareHelper.resolveCombinedMimeType(photoCount = 0, voiceCount = 0))
    }

    @Test
    fun resolveAudioRelativeDir_matchesApiLevel() {
        assertEquals("Music/Adaty", DeviceMediaExporter.resolveAudioRelativeDir(29))
        assertEquals("Music/Adaty", DeviceMediaExporter.resolveAudioRelativeDir(30))
        assertEquals("Recordings/Adaty", DeviceMediaExporter.resolveAudioRelativeDir(31))
        assertEquals("Recordings/Adaty", DeviceMediaExporter.resolveAudioRelativeDir(34))
    }

    @Test
    fun sanitizeFileName_handlesUnsafeCharsExtensionsArabicAndFallbacks() {
        assertEquals(
            "photo_2026_12_24.jpg",
            DeviceMediaExporter.sanitizeFileName("photo/2026:12*24.jpg", "fallback", ".JPG")
        )
        assertEquals(
            "تسجيل صباحي.m4a",
            DeviceMediaExporter.sanitizeFileName("  تسجيل   صباحي  ", "fallback", "m4a")
        )
        assertEquals(
            "adaty_voice.m4a",
            DeviceMediaExporter.sanitizeFileName("   ///...   ", "adaty_voice", "m4a")
        )
        val longName = DeviceMediaExporter.sanitizeFileName("a".repeat(120), "fallback", "jpg")
        assertTrue(longName.endsWith(".jpg"))
        assertFalse(longName.contains("/"))
        assertTrue(longName.length <= 68)
    }
}
