@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import id.my.rgmtrv.beryllium.components.AlignType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.shared.ExperimentalReadiumApi

// Instrumented: theme colours go through Compose's Android-backed Color.
@RunWith(AndroidJUnit4::class)
class ReadingSettingsTest {

    @Test
    fun mapsToReadiumPreferences() {
        val prefs = ReadingSettings(
            themeId = "dark", align = AlignType.LEFT_JUSTIFIED, fontFamily = FontFamily.SERIF.name,
            fontSize = 1.25, lineHeight = 1.6, margins = 2.0, scroll = true
        ).toPreferences()

        assertEquals(ReaderThemes.of("dark").backgroundColor.toArgb(), prefs.backgroundColor?.int)
        assertEquals(TextAlign.JUSTIFY, prefs.textAlign)
        assertEquals(FontFamily.SERIF, prefs.fontFamily)
        assertEquals(1.25, prefs.fontSize)
        assertEquals(1.6, prefs.lineHeight)
        assertEquals(2.0, prefs.pageMargins)
        assertEquals(false, prefs.publisherStyles)
        assertEquals(true, prefs.scroll)
    }

    @Test
    fun spreadSetsColumnCount() {
        assertEquals(ColumnCount.ONE, ReadingSettings().toPreferences().columnCount)
        assertEquals(ColumnCount.TWO, ReadingSettings().toPreferences(wide = true).columnCount)
        assertEquals(ColumnCount.ONE, ReadingSettings(spread = Spread.Single).toPreferences(wide = true).columnCount)
        assertEquals(ColumnCount.TWO, ReadingSettings(spread = Spread.Double).toPreferences().columnCount)
    }

    @Test
    fun publisherDefaultsStayUnset() {
        val prefs = ReadingSettings(align = AlignType.UNSET).toPreferences()
        assertNull(prefs.textAlign)
        assertNull(prefs.fontFamily)
        assertNull(prefs.lineHeight)
        assertEquals(true, prefs.publisherStyles)
    }

    @Test
    fun jsonRoundTrip() {
        val s = ReadingSettings("oled", AlignType.UNSET, "OpenDyslexic", 0.9, 1.4, 0.5, true, false, true)
        assertEquals(s, Json.decodeFromString<ReadingSettings>(Json.encodeToString(s)))
    }

    @Test
    fun settingsSavedBeforeM5GetNewDefaults() {
        val old = """{"themeId":"dark","align":"LEFT","fontSize":1.1,"margins":1.0,"scroll":false}"""
        val s = Json.decodeFromString<ReadingSettings>(old)
        assertEquals("dark", s.themeId)
        assertEquals(true, s.keepScreenOn)
        assertEquals(false, s.volumeKeys)
    }

    @Test
    fun customThemesRoundTripAndOldJsonHasNone() {
        val old = """{"themeId":"dark","align":"LEFT","fontSize":1.1,"margins":1.0,"scroll":false,"keepScreenOn":true,"volumeKeys":false}"""
        assertEquals(emptyList<CustomTheme>(), Json.decodeFromString<ReadingSettings>(old).customThemes)

        val s = ReadingSettings(themeId = "custom-1", customThemes = listOf(CustomTheme("custom-1", "Mine", 1, 2, 3)))
        assertEquals(s, Json.decodeFromString<ReadingSettings>(Json.encodeToString(s)))
        assertEquals(s.theme().backgroundColor.toArgb(), s.toPreferences().backgroundColor?.int)
    }
}
