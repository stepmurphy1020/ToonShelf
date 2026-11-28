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
        for (t in listOf(ToonTheme.GREEN_SCREEN, ToonTheme.SCREENTONE)) {
            val c = ThemeChoice(t, matchSystem = true)
            assertEquals(t, c.effective(systemDark = true))
            assertEquals(t, c.effective(systemDark = false))
            assertFalse(c.matchSwitchEnabled)
        }
    }

    @Test fun storedNamesRoundTrip() {
        ToonTheme.entries.forEach { assertEquals(it, ToonTheme.fromName(it.name)) }
        assertEquals(ToonTheme.PASTEL_LIGHT, ToonTheme.fromName("garbage"))
    }
}
