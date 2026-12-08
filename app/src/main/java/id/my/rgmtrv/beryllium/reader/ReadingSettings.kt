@file:OptIn(ExperimentalReadiumApi::class)

package id.my.rgmtrv.beryllium.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import id.my.rgmtrv.beryllium.components.AlignType
import id.my.rgmtrv.beryllium.components.ReaderThemeOption
import kotlinx.serialization.Serializable
import org.readium.navigator.web.reflowable.preferences.ReflowableWebPreferences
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
    val volumeKeys: Boolean = false
)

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

fun ReadingSettings.toPreferences(): ReflowableWebPreferences {
    val theme = ReaderThemes.of(themeId)
    return ReflowableWebPreferences(
        backgroundColor = ReadiumColor(theme.backgroundColor.toArgb()),
        textColor = ReadiumColor(theme.textColor.toArgb()),
        linkColor = ReadiumColor(theme.linkColor.toArgb()),
        overridePublisherColors = true,
        textAlign = when (align) {
            AlignType.LEFT -> TextAlign.START
            AlignType.LEFT_JUSTIFIED -> TextAlign.JUSTIFY
            AlignType.UNSET -> null
        },
        fontFamily = fontFamily?.let(::FontFamily),
        fontSize = fontSize,
        lineHeight = lineHeight,
        minMargins = margins,
        scroll = scroll
    )
}
