package com.snaptile.app

import org.junit.Assert.assertEquals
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
    fun defaultShadeDelay_isReasonable() {
        assertEquals(350L, Prefs.DEFAULT_DELAY_MS)
    }
}
