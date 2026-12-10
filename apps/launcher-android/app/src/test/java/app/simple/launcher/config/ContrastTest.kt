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
    fun redAndGreenOfTheSameLightnessMergeForADeuteranope() {
        val red = 0xFFD03030.toInt()
        val green = 0xFF2E9E2E.toInt()
        // Barely different in luminance already: a pure colour difference is what a deuteranope loses.
        assertTrue(Contrast.ratio(red, green, Contrast.Deficiency.DEUTERANOPIA) < 1.3)
        assertTrue(Contrast.worstRatio(red, green) <= Contrast.ratio(red, green))
    }

    @Test
    fun saturatedBlueWithWhiteTextLosesContrastForATritanope() {
        // Material blue 700 with white text: accepted with normal vision, too weak for a tritanope.
        val blue = 0xFF1976D2.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertTrue(Contrast.ratio(white, blue) >= 4.5)
        assertTrue(Contrast.worstRatio(white, blue) < 4.5)
    }
}
