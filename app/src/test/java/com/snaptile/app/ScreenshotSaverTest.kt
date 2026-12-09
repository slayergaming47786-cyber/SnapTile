package com.snaptile.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotSaverTest {

    @Test
    fun buildFileName_matchesExpectedFormats() {
        val png = ScreenshotSaver.buildFileName(1700000000000L, Prefs.FORMAT_PNG)
        val jpg = ScreenshotSaver.buildFileName(1700000000000L, Prefs.FORMAT_JPEG)
        val webp = ScreenshotSaver.buildFileName(1700000000000L, Prefs.FORMAT_WEBP)
        assertTrue(Regex("^Screenshot_\\d{8}_\\d{6}\\.png$").matches(png))
        assertTrue(Regex("^Screenshot_\\d{8}_\\d{6}\\.jpg$").matches(jpg))
        assertTrue(Regex("^Screenshot_\\d{8}_\\d{6}\\.webp$").matches(webp))
        assertEquals(30, png.length)
        assertEquals(30, jpg.length)
        assertEquals(31, webp.length)
    }

    @Test
    fun formatSpec_returnsExpectedMimeAndExtension() {
        assertEquals(ScreenshotSaver.FormatSpec("png", "image/png"), ScreenshotSaver.formatSpec(Prefs.FORMAT_PNG))
        assertEquals(ScreenshotSaver.FormatSpec("jpg", "image/jpeg"), ScreenshotSaver.formatSpec(Prefs.FORMAT_JPEG))
        assertEquals(ScreenshotSaver.FormatSpec("webp", "image/webp"), ScreenshotSaver.formatSpec(Prefs.FORMAT_WEBP))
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
    fun rootSleepFormatter_formatsSecondsWithDecimal() {
        assertEquals("0.35", RootHelper.formatSleepSeconds(350L))
        assertEquals("0.10", RootHelper.formatSleepSeconds(50L))
        assertEquals("0.55", RootHelper.formatSleepSeconds(550L))
    }
}
