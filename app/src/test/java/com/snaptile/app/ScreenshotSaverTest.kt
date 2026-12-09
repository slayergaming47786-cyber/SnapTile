package com.snaptile.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotSaverTest {

    @Test
    fun buildFileName_matchesExpectedPattern() {
        val name = ScreenshotSaver.buildFileName(1700000000000L)
        assertTrue(Regex("^Screenshot_\\d{8}_\\d{6}\\.png$").matches(name))
        assertEquals(30, name.length)
    }

    @Test
    fun isValidPngHeader_validatesMagicBytes() {
        val valid = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00
        )
        val invalid = byteArrayOf(0x00, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertTrue(ScreenshotSaver.isValidPngHeader(valid))
        assertFalse(ScreenshotSaver.isValidPngHeader(invalid))
        assertFalse(ScreenshotSaver.isValidPngHeader(byteArrayOf(0x89.toByte())))
    }

    @Test
    fun defaultPrefsConstants_areExpected() {
        assertEquals(350L, Prefs.DEFAULT_DELAY_MS)
        assertEquals("keyevent", Prefs.ROOT_METHOD_KEYEVENT)
        assertEquals("screencap", Prefs.ROOT_METHOD_SCREENCAP)
    }
}
