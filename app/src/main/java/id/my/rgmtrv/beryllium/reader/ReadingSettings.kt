@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import id.my.rgmtrv.beryllium.components.AlignType
import id.my.rgmtrv.beryllium.components.ReaderThemeOption
import kotlinx.serialization.Serializable
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.navigator.preferences.Color as ReadiumColor

/**
 * Everything the reader settings sheet controls, saved as one JSON value.
 * null [fontFamily] / [lineHeight] mean "keep the publisher's".
 */
@Serializable
data class ReadingSettings(
    val themeId: String = "sepia",
    val align: AlignType = AlignType.LEFT,
    val fontFamily: String? = null,
    val fontSize: Double = 1.0,
    val lineHeight: Double? = null,
    val margins: Double = 1.0,
    val scroll: Boolean = false,
    // New fields go last, with defaults, so older saved JSON still decodes.
    val keepScreenOn: Boolean = true,
    val volumeKeys: Boolean = false,
    val customThemes: List<CustomTheme> = emptyList(),
    val spread: Spread = Spread.Auto
)

/** Pages side by side in paged mode. Auto is two on a wide landscape window, else one. */
@Serializable
enum class Spread(val label: String) {
    Auto("Auto"), Single("One"), Double("Two");

    // Readium's own default (null) stays at one column even on a 1280dp tablet, so Auto decides here.
    fun columns(wide: Boolean): Int = when (this) { Auto -> if (wide) 2 else 1; Single -> 1; Double -> 2 }
}

/** A theme made in the editor; colours are ARGB ints because Compose Color isn't serializable. */
@Serializable
data class CustomTheme(val id: String, val name: String, val background: Int, val text: Int, val link: Int) {
    fun toOption() = ReaderThemeOption(id, name, Color(background), Color(text), Color(link))
}

/** Built-in themes first, then the user's. */
fun ReadingSettings.allThemes(): List<ReaderThemeOption> = ReaderThemes.all + customThemes.map { it.toOption() }

/** The selected theme; an unknown or deleted id falls back to Sepia. */
fun ReadingSettings.theme(): ReaderThemeOption =
    customThemes.find { it.id == themeId }?.toOption() ?: ReaderThemes.of(themeId)

/** The one theme list: the picker shows these and toPreferences() applies them. */
object ReaderThemes {
    val all = listOf(
        ReaderThemeOption("light", "Light", Color(0xFFFFFDF8), Color(0xFF1B1B1B), Color(0xFF1355A6)),
        ReaderThemeOption("sepia", "Sepia", Color(0xFFF3E6CE), Color(0xFF4A3B2A), Color(0xFF8A5A2B)),
        ReaderThemeOption("dark", "Dark", Color(0xFF1C1B19), Color(0xFFE8E3D8), Color(0xFF8FB8E8)),
        ReaderThemeOption("oled", "OLED Black", Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF62B6CB))
    )

    fun of(id: String): ReaderThemeOption = all.find { it.id == id } ?: all[1]
}

/** Label to Readium family name; null keeps the book's own font. The last two ship with Readium. */
val ReaderFonts: List<Pair<String, String?>> = listOf(
    "Publisher" to null,
    "Serif" to FontFamily.SERIF.name,
    "Sans" to FontFamily.SANS_SERIF.name,
    "Mono" to FontFamily.MONOSPACE.name,
    "OpenDyslexic" to FontFamily.OPEN_DYSLEXIC.name,
    "AccessibleDfA" to FontFamily.ACCESSIBLE_DFA.name
)

/** [wide]: the window is a wide landscape one (>= 840dp), where Auto spread shows two pages. */
fun ReadingSettings.toPreferences(wide: Boolean = false): EpubPreferences {
    val theme = theme()
    val textAlign = when (align) {
        AlignType.LEFT -> TextAlign.START
        AlignType.LEFT_JUSTIFIED -> TextAlign.JUSTIFY
        AlignType.UNSET -> null
    }
    return EpubPreferences(
        backgroundColor = ReadiumColor(theme.backgroundColor.toArgb()),
        textColor = ReadiumColor(theme.textColor.toArgb()),
        textAlign = textAlign,
        fontFamily = fontFamily?.let(::FontFamily),
        fontSize = fontSize,
        lineHeight = lineHeight,
        // Readium only applies alignment and line height with the publisher's styles off.
        publisherStyles = textAlign == null && lineHeight == null,
        pageMargins = margins,
        scroll = scroll,
        columnCount = if (spread.columns(wide) == 2) ColumnCount.TWO else ColumnCount.ONE
    )
}
