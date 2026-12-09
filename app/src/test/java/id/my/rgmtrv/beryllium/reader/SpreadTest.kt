package id.my.rgmtrv.beryllium.reader

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SpreadTest {
    @Test
    fun spreadMapsToColumnCount() {
        // toPreferences() itself needs Android; it's checked in androidTest ReadingSettingsTest.
        assertEquals(1, Spread.Auto.columns(wide = false))
        assertEquals(2, Spread.Auto.columns(wide = true))
        assertEquals(1, Spread.Single.columns(wide = true))
        assertEquals(2, Spread.Double.columns(wide = false))
    }

    @Test
    fun oldJsonWithoutSpreadIsAuto() {
        val old = Json.decodeFromString<ReadingSettings>("""{"themeId":"dark","scroll":false}""")
        assertEquals(Spread.Auto, old.spread)
        assertEquals(Spread.Double, Json.decodeFromString<ReadingSettings>(Json.encodeToString(ReadingSettings(spread = Spread.Double))).spread)
    }
}
