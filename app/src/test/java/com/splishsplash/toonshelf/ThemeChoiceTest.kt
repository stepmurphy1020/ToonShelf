package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.ui.theme.ThemeChoice
import com.splishsplash.toonshelf.ui.theme.ToonTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeChoiceTest {
    @Test fun firstLaunchIsPastelMatchingThePhone() {
        val c = ThemeChoice()
        assertTrue(c.matchSystem)
        assertEquals(ToonTheme.PASTEL_LIGHT, c.effective(systemDark = false))
        assertEquals(ToonTheme.PASTEL_DARK, c.effective(systemDark = true))
    }

    @Test fun pastelLightWithMatchFollowsDarkMode() {
        val c = ThemeChoice(ToonTheme.PASTEL_LIGHT, matchSystem = true)
        assertEquals(ToonTheme.PASTEL_DARK, c.effective(systemDark = true))
    }

    @Test fun paperIgnoresThePhoneAndGreysOutTheSwitch() {
        val c = ThemeChoice(ToonTheme.PAPER, matchSystem = true)
        assertEquals(ToonTheme.PAPER, c.effective(systemDark = true))
        assertEquals(ToonTheme.PAPER, c.effective(systemDark = false))
        assertFalse(c.matchSwitchEnabled)
    }

    @Test fun pickedPastelWithoutMatchStaysPut() {
        assertEquals(ToonTheme.PASTEL_DARK, ThemeChoice(ToonTheme.PASTEL_DARK, false).effective(systemDark = false))
        assertEquals(ToonTheme.PASTEL_LIGHT, ThemeChoice(ToonTheme.PASTEL_LIGHT, false).effective(systemDark = true))
    }

    @Test fun retroArcadeIsOneLook() {
        val c = ThemeChoice(ToonTheme.RETRO, matchSystem = true)
        assertEquals(ToonTheme.RETRO, c.effective(systemDark = true))
        assertEquals(ToonTheme.RETRO, c.effective(systemDark = false))
        assertFalse(c.matchSwitchEnabled)
    }

    @Test fun greenScreenAndScreentoneAreOneLookEach() {
        for (t in listOf(ToonTheme.GREEN_SCREEN, ToonTheme.SCREENTONE, ToonTheme.SCANNER)) {
            val c = ThemeChoice(t, matchSystem = true)
            assertEquals(t, c.effective(systemDark = true))
            assertEquals(t, c.effective(systemDark = false))
            assertFalse(c.matchSwitchEnabled)
        }
    }

    @Test fun greenTintKeepsMostOfTheColour() {
        val m = com.splishsplash.toonshelf.ui.theme.phosphorMatrix(0.25f)
        // Pure red keeps 75% of its red and picks up a little green.
        val red = floatArrayOf(m[0], m[5], m[10])
        assertEquals(0.75f + 0.25f * 0.12f * 0.299f, red[0], 1e-5f)
        assertEquals(0.25f * 1.05f * 0.299f, red[1], 1e-5f)
        assertEquals(1f, m[18], 0f)
        // At full strength red is gone: it's all brightness-as-green.
        assertEquals(0.12f * 0.299f, com.splishsplash.toonshelf.ui.theme.phosphorMatrix(1f)[0], 1e-5f)
    }

    @Test fun storedNamesRoundTrip() {
        ToonTheme.entries.forEach { assertEquals(it, ToonTheme.fromName(it.name)) }
        assertEquals(ToonTheme.PASTEL_LIGHT, ToonTheme.fromName("garbage"))
    }
}
