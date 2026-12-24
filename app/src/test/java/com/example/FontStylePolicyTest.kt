package com.example

import com.example.data.AppFontStyle
import com.example.data.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class FontStylePolicyTest {

    @Test
    fun appSettings_defaultsToArtisticFontStyle() {
        val defaults = AppSettings()
        assertEquals(AppFontStyle.ARTISTIC, defaults.fontStyle)
    }

    @Test
    fun appFontStyle_fromName_parsesValidAndFallsBackSafely() {
        assertEquals(AppFontStyle.ARTISTIC, AppFontStyle.fromName("ARTISTIC"))
        assertEquals(AppFontStyle.ARTISTIC, AppFontStyle.fromName("artistic"))
        assertEquals(AppFontStyle.CLASSIC, AppFontStyle.fromName("CLASSIC"))
        assertEquals(AppFontStyle.CLASSIC, AppFontStyle.fromName("  classic  "))
        assertEquals(AppFontStyle.ARTISTIC, AppFontStyle.fromName(null))
        assertEquals(AppFontStyle.ARTISTIC, AppFontStyle.fromName(""))
        assertEquals(AppFontStyle.ARTISTIC, AppFontStyle.fromName("UNKNOWN_STYLE"))
    }
}
