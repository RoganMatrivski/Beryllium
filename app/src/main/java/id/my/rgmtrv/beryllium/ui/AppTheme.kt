package id.my.rgmtrv.beryllium.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import id.my.rgmtrv.beryllium.components.ReaderThemeOption
import kotlin.math.max
import kotlin.math.min

/** WCAG contrast ratio (1..21). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance(); val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

fun ReaderThemeOption.isDark() = backgroundColor.luminance() < 0.5f

/**
 * The app's Material colours, built from the reader theme so the whole app matches the page.
 * Surfaces are the page colour with a little text colour mixed in, the accent is the link colour.
 */
fun appColorScheme(theme: ReaderThemeOption): ColorScheme {
    val bg = theme.backgroundColor
    val fg = theme.textColor
    val accent = theme.linkColor
    fun tone(f: Float) = lerp(bg, fg, f)
    fun onColor(c: Color) = if (contrast(c, Color.Black) >= contrast(c, Color.White)) Color.Black else Color.White
    val container = lerp(bg, accent, 0.25f)
    val base = if (theme.isDark()) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = onColor(accent),
        primaryContainer = container, onPrimaryContainer = fg,
        secondary = accent, onSecondary = onColor(accent),
        secondaryContainer = container, onSecondaryContainer = fg,
        tertiary = accent, onTertiary = onColor(accent),
        tertiaryContainer = container, onTertiaryContainer = fg,
        background = bg, onBackground = fg,
        surface = bg, onSurface = fg,
        surfaceVariant = tone(0.12f), onSurfaceVariant = tone(0.75f),
        surfaceTint = accent,
        inverseSurface = fg, inverseOnSurface = bg, inversePrimary = lerp(accent, bg, 0.4f),
        outline = tone(0.45f), outlineVariant = tone(0.2f),
        surfaceBright = tone(0.06f), surfaceDim = bg,
        surfaceContainerLowest = tone(0.02f),
        surfaceContainerLow = tone(0.04f),
        surfaceContainer = tone(0.06f),
        surfaceContainerHigh = tone(0.09f),
        surfaceContainerHighest = tone(0.12f)
    )
}
