package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.domain.PageTransitionStyle
import org.solipage.app.domain.ThemeMode

class AppPreferencesMappingTest {
    @Test
    fun enumOrDefaultReturnsValidValueOrFallback() {
        assertEquals(ThemeMode.DARK, AppPreferences.enumOrDefault("DARK", ThemeMode.SYSTEM))
        assertEquals(ThemeMode.SYSTEM, AppPreferences.enumOrDefault("INVALID", ThemeMode.SYSTEM))
        assertEquals(ThemeMode.LIGHT, AppPreferences.enumOrDefault(null, ThemeMode.LIGHT))
        assertEquals(
            PageTransitionStyle.PAGE_CURL,
            AppPreferences.enumOrDefault("PAGE_CURL", PageTransitionStyle.SLIDE)
        )
    }
}
