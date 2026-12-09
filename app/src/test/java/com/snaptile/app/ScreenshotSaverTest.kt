package com.snaptile.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotSaverTest {

    @Test
    fun buildFileName_matchesExpectedPattern() {
        val name = ScreenshotSaver.buildFileName(1700000000000L)
        assertTrue(name.startsWith("Screenshot_"))
        assertTrue(name.endsWith(".png"))
        assertEquals(26, name.length)
    }

    @Test
    fun defaultShadeDelay_isReasonable() {
        assertEquals(350L, Prefs.DEFAULT_DELAY_MS)
    }
}
