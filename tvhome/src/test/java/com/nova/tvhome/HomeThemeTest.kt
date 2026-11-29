package com.nova.tvhome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HomeThemeTest {
    @Test
    fun hasSeveralDistinctBuiltInThemes() {
        assertEquals(5, HomeTheme.entries.size)
        assertNotEquals(HomeTheme.AURORA.backgroundStart, HomeTheme.OCEAN.backgroundStart)
        assertNotEquals(HomeTheme.SUNSET.accent, HomeTheme.FOREST.accent)
    }

    @Test
    fun unknownSavedThemeFallsBackToAurora() {
        assertEquals(HomeTheme.AURORA, HomeTheme.from("not-a-theme"))
    }
}
