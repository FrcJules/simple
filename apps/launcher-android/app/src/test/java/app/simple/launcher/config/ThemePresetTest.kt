package app.simple.launcher.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePresetTest {
    private fun json(t: ThemeConfig) = UiConfigJson.write(UiConfig(t, HomeConfig.Default))

    @Test
    fun everyPresetPassesTheParserWithEveryColourVision() {
        // The parser checks the worst case over normal vision and each simulated deficiency.
        for (p in ThemePreset.entries) {
            val r = UiConfigParser.parse(json(p.theme))
            assertTrue("${p.name}: $r", r is ParseResult.Ok)
        }
    }

    @Test
    fun everyPresetKeepsTextAtAaaForEveryColourVision() {
        for (p in ThemePreset.entries) {
            val t = p.theme
            listOf(t.text to t.background, t.text to t.tile, t.text to t.accent).forEach { (a, b) ->
                assertTrue("${p.name}: text", Contrast.worstRatio(a, b) >= 7.0)
            }
            assertTrue("${p.name}: button", Contrast.worstRatio(t.onPrimary, t.primary) >= 6.0)
            assertTrue("${p.name}: main colour on background", Contrast.worstRatio(t.primary, t.background) >= 4.5)
            assertTrue("${p.name}: main colour on tile", Contrast.worstRatio(t.primary, t.tile) >= 4.5)
        }
    }

    @Test
    fun defaultIsChestnutAndMatchesTheBundledFile() {
        assertEquals(ThemePreset.CHESTNUT.theme, ThemeConfig.Default)
        val bundled = java.io.File("src/main/assets/ui-config.default.json").readText()
        val parsed = UiConfigParser.parse(bundled) as ParseResult.Ok
        assertEquals(ThemeConfig.Default, parsed.config.theme)
    }

    @Test
    fun matchesIgnoresTheTextSize() {
        val bigger = ThemePreset.FIR.theme.copy(fontScale = 1.4f)
        assertEquals(ThemePreset.FIR, ThemePreset.entries.single { it.matches(bigger) })
        assertTrue(ThemePreset.entries.none { it.matches(bigger.copy(primary = 0xFF000000.toInt())) })
    }

    @Test
    fun withPresetKeepsTilesAndTextSize() {
        val tiles = HomeConfig(columns = 1, tiles = HomeConfig.Default.tiles.take(2))
        val before = UiConfig(ThemePreset.NIGHT_BLUE.theme.copy(fontScale = 1.3f), tiles)
        val after = before.withPreset(ThemePreset.HIGH_CONTRAST)
        assertEquals(tiles, after.home)
        assertEquals(1.3f, after.theme.fontScale)
        assertTrue(ThemePreset.HIGH_CONTRAST.matches(after.theme))
    }
}
