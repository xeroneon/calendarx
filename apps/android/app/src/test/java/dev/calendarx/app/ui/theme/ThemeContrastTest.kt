package dev.calendarx.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * WCAG contrast invariants from design §2.1: a palette tweak cannot silently drop below AA.
 * Uses the real Compose Color values so the test follows the shipped tokens.
 */
class ThemeContrastTest {

    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertContrast(name: String, fg: Color, bg: Color, minimum: Double) {
        val actual = ratio(fg, bg)
        assertTrue("$name contrast $actual is below $minimum", actual >= minimum)
    }

    @Test
    fun lightPaletteMeetsDesignContrastTargets() {
        assertContrast("text/surface", CxLight.text, CxLight.surface, 15.0)
        assertContrast("textMuted/surface", CxLight.textMuted, CxLight.surface, 4.5)
        assertContrast("textSubtle/surface", CxLight.textSubtle, CxLight.surface, 4.5)
        assertContrast("accentOnSoft/accentSoft", CxLight.accentOnSoft, CxLight.accentSoft, 4.5)
        assertContrast("onAccent/accentFill", CxLight.onAccent, CxLight.accentFill, 4.5)
        assertContrast("dangerText/surface", CxLight.dangerText, CxLight.surface, 4.5)
        assertContrast("warningText/bannerBg", CxLight.warningText, CxLight.bannerBg, 4.5)
        assertContrast("text/bannerBg", CxLight.text, CxLight.bannerBg, 7.0)
        assertContrast("textSubtle/bannerBg", CxLight.textSubtle, CxLight.bannerBg, 4.5)
        assertContrast("amber/bannerBg icon", CxLight.amber, CxLight.bannerBg, 3.0)
        assertContrast("accentFill/surface boundary", CxLight.accentFill, CxLight.surface, 3.0)
        assertContrast("accent/surface", CxLight.accent, CxLight.surface, 4.5)
        // textFaint is decorative only: it deliberately fails as body text.
        assertTrue(ratio(CxLight.textFaint, CxLight.surface) < 4.5)
    }

    @Test
    fun darkPaletteMeetsDesignContrastTargets() {
        assertContrast("text/surface", CxDark.text, CxDark.surface, 15.0)
        assertContrast("textMuted/surface", CxDark.textMuted, CxDark.surface, 4.5)
        assertContrast("textSubtle/surface", CxDark.textSubtle, CxDark.surface, 4.5)
        assertContrast("accentOnSoft/accentSoft", CxDark.accentOnSoft, CxDark.accentSoft, 4.5)
        assertContrast("onAccent/accentFill", CxDark.onAccent, CxDark.accentFill, 4.5)
        assertContrast("dangerText/surface", CxDark.dangerText, CxDark.surface, 4.5)
        assertContrast("warningText/bannerBg", CxDark.warningText, CxDark.bannerBg, 4.5)
        assertContrast("text/bannerBg", CxDark.text, CxDark.bannerBg, 7.0)
        assertContrast("textSubtle/bannerBg", CxDark.textSubtle, CxDark.bannerBg, 4.5)
        assertContrast("amber/bannerBg icon", CxDark.amber, CxDark.bannerBg, 3.0)
        assertContrast("accentFill/surface boundary", CxDark.accentFill, CxDark.surface, 3.0)
        assertContrast("accent/surface", CxDark.accent, CxDark.surface, 4.5)
        assertTrue(ratio(CxDark.textFaint, CxDark.surface) < 4.5)
    }

    @Test
    fun contrastDrivenPaletteLiftsArePinned() {
        // Paper is the warm light theme; Carbon is the dark carbon-paper theme with inverted lime slabs.
        assertEquals(PaperInk, CxLight.accent)
        assertEquals(PaperInk, CxLight.accentFill)
        assertEquals(PaperLime, CxDark.accent)
        assertEquals(PaperLime, CxDark.accentFill)
        assertEquals(Color(0xFFD64512), CxLight.amber)
        assertEquals(Color(0xFFFFB020), CxDark.amber)
        assertEquals(Color(0xFFD63B21), CxLight.dangerFill)
        assertEquals(Color(0xFFC93A20), CxDark.dangerFill)
    }

    @Test
    fun lightAndDarkSurfaceTokensMatchTheDesignTable() {
        assertEquals(Paper, CxLight.bg)
        assertEquals(Paper, CxLight.surface)
        assertEquals(PaperInk, CxLight.text)
        assertEquals(Color(0xFF11120E), CxDark.bg)
        assertEquals(Color(0xFF11120E), CxDark.surface)
        assertEquals(Color(0xFFF2F0E7), CxDark.text)
        assertEquals(Color(0xFFFBE6DD), CxLight.bannerBg)
        assertEquals(Color(0xFF2A1C14), CxDark.bannerBg)
    }
}
