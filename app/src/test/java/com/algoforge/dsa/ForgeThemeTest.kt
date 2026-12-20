package com.algoforge.dsa

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ForgeThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance() + 0.05f
        val second = b.luminance() + 0.05f
        return maxOf(first,second) / minOf(first,second)
    }

    @Test fun bothThemesKeepForegroundLegible() {
        for (p in listOf(DayColors,NightColors)) {
            for (surface in listOf(p.cream,p.paper,p.mint,p.yellow,p.lavender,p.pink,p.coral,p.inlineCode)) {
                assertTrue(contrast(p.ink,surface) >= 4.5f)
                if (p == NightColors) assertTrue(contrast(p.muted,surface) >= 4.5f)
            }
            assertTrue(contrast(p.success,p.paper) >= 3f)
            assertTrue(contrast(p.outline,p.paper) >= 3f)
            assertTrue(contrast(p.outline,p.cream) >= 3f)
        }
        assertTrue(contrast(DayColors.ink,DayColors.yellow) >= 4.5f)
    }
}
