package id.my.rgmtrv.beryllium.ui

import androidx.compose.ui.graphics.luminance
import id.my.rgmtrv.beryllium.reader.CustomTheme
import id.my.rgmtrv.beryllium.reader.ReaderThemes
import id.my.rgmtrv.beryllium.reader.ReadingSettings
import id.my.rgmtrv.beryllium.reader.allThemes
import id.my.rgmtrv.beryllium.reader.parseHex
import id.my.rgmtrv.beryllium.reader.theme
import id.my.rgmtrv.beryllium.reader.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemesTest {
    private val mine = CustomTheme("custom-1", "Mine", 0xFF203040.toInt(), 0xFFEEEEEE.toInt(), 0xFFFFAA00.toInt())

    @Test
    fun findsBuiltInAndCustomAndFallsBackToSepia() {
        val s = ReadingSettings(customThemes = listOf(mine))
        assertEquals("dark", s.copy(themeId = "dark").theme().id)
        assertEquals("Mine", s.copy(themeId = "custom-1").theme().name)
        assertEquals("sepia", s.copy(themeId = "custom-gone").theme().id)
        assertEquals(ReaderThemes.all.size + 1, s.allThemes().size)
    }

    @Test
    fun schemeFollowsTheme() {
        val oled = ReaderThemes.of("oled")
        val dark = appColorScheme(oled)
        assertTrue(oled.isDark())
        assertEquals(oled.backgroundColor, dark.background)
        assertEquals(oled.linkColor, dark.primary)
        // Raised surfaces sit between page and text.
        val l = dark.surfaceContainerHigh.luminance()
        assertTrue(l > oled.backgroundColor.luminance() && l < oled.textColor.luminance())
        assertTrue(contrast(dark.primary, dark.onPrimary) >= 4.5f)

        val light = ReaderThemes.of("light")
        assertTrue(!light.isDark())
        assertTrue(contrast(appColorScheme(light).primary, appColorScheme(light).onPrimary) >= 4.5f)
    }

    @Test
    fun hexRoundTripsAndRejectsJunk() {
        assertEquals("#203040", toHex(mine.background))
        assertEquals(mine.background, parseHex("#203040"))
        assertEquals(mine.background, parseHex("203040"))
        assertNull(parseHex("#2030"))
        assertNull(parseHex("zzzzzz"))
    }
}
