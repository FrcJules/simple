package app.simple.launcher.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    @Test
    fun blackOnWhiteIs21To1() = assertEquals(21.0, Contrast.ratio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)

    @Test
    fun ratioIsSymmetric() {
        val a = 0xFF0B3D91.toInt()
        val b = 0xFFFFFFFF.toInt()
        assertEquals(Contrast.ratio(a, b), Contrast.ratio(b, a), 1e-9)
    }

    @Test
    fun defaultPaletteMeetsAaa() {
        val t = ThemeConfig.Default
        assertTrue(Contrast.ratio(t.text, t.background) >= 7.0)
        assertTrue(Contrast.ratio(t.text, t.tile) >= 7.0)
        assertTrue(Contrast.ratio(t.text, t.accent) >= 7.0)
        assertTrue(Contrast.ratio(t.onPrimary, t.primary) >= 7.0)
    }

    @Test
    fun achromatopsiaKeepsTheWcagRatio() {
        // Only the luminance is left, and the WCAG ratio already depends on luminance only.
        val a = 0xFF9C3412.toInt()
        val b = 0xFFFFFBF6.toInt()
        assertEquals(Contrast.ratio(a, b), Contrast.ratio(a, b, Contrast.Deficiency.ACHROMATOPSIA), 0.01)
    }

    @Test
    fun redAndGreenOfTheSameLightnessMergeForADeuteranope() {
        val red = 0xFFD03030.toInt()
        val green = 0xFF2E9E2E.toInt()
        // Barely different in luminance already: a pure colour difference is what a deuteranope loses.
        assertTrue(Contrast.ratio(red, green, Contrast.Deficiency.DEUTERANOPIA) < 1.3)
        assertTrue(Contrast.worstRatio(red, green) <= Contrast.ratio(red, green))
    }

    @Test
    fun worstRatioIsNeverAboveTheNormalOne() {
        val pairs = listOf(0xFF000000 to 0xFFFFFFFF, 0xFF0B3D91 to 0xFFE3E8F2, 0xFFFFD60A to 0xFF1C1C1C)
        for ((a, b) in pairs) assertTrue(Contrast.worstRatio(a.toInt(), b.toInt()) <= Contrast.ratio(a.toInt(), b.toInt()) + 1e-9)
    }
}
