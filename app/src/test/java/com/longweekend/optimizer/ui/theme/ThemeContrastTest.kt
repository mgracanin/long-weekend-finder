package com.longweekend.optimizer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.longweekend.optimizer.ui.screens.findbreak.DayCoast
import com.longweekend.optimizer.ui.screens.findbreak.EveningCoast
import com.longweekend.optimizer.ui.screens.findbreak.MidnightCoast
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun readable(text: Color, fill: Color) {
        val a = text.luminance()
        val b = fill.luminance()
        val contrast = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("Contrast $contrast for $text on $fill", contrast >= 4.5f)
    }

    @Test
    fun discoverTextAndActionsRemainReadable() {
        for (c in listOf(DayCoast, EveningCoast, MidnightCoast)) {
            readable(c.ink, c.sky)
            readable(c.buttonInk, c.button)
        }
    }

    @Test
    fun oledKeepsLargeSurfacesBlack() {
        with(OledAppColors) {
            for (surface in listOf(surfaceBg, surfaceLowest, surfaceContainerLow, MidnightCoast.sky)) {
                org.junit.Assert.assertEquals(Color.Black, surface)
            }
        }
    }

    @Test
    fun nightSurfacesKeepTextContrast() {
        for (c in listOf(DarkAppColors, OledAppColors)) {
            readable(c.textOnSurface, c.surfaceLowest)
            readable(c.textOnSurfaceVariant, c.surfaceContainerHighest)
            readable(c.tealPrimary, c.surfaceBg)
            readable(c.onSelectedFill, c.tealPrimaryFixedDim)
            readable(c.onSelectedFill, c.selectedFill)
            readable(c.onHighlightFillMuted, c.highlightFill)
            readable(c.amberOnSecondaryContainer, c.amberSecondaryContainer)
            readable(c.amberOnSecondaryFixed, c.amberSecondaryFixed)
        }
    }
}
