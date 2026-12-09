package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import android.view.ViewParent
import id.my.rgmtrv.beryllium.ui.isDark
import androidx.compose.ui.graphics.toArgb
import java.util.UUID
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.my.rgmtrv.beryllium.components.AlignPicker
import id.my.rgmtrv.beryllium.components.AlignType
import id.my.rgmtrv.beryllium.components.ReaderAlignOption
import id.my.rgmtrv.beryllium.components.ThemePicker
import kotlin.math.roundToInt

private val alignOptions = listOf(
    ReaderAlignOption(AlignType.LEFT, "Left"),
    ReaderAlignOption(AlignType.LEFT_JUSTIFIED, "Left Justified"),
    ReaderAlignOption(AlignType.UNSET, "Unset")
)

/** Settings sheet content. [onChange] receives a transform so updates apply atomically. */
@Composable
fun ReaderSettings(
    settings: ReadingSettings,
    onChange: ((ReadingSettings) -> ReadingSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = settings.theme()
    // The theme open in the editor, and whether it's already saved (so it can be deleted).
    var editing by remember { mutableStateOf<Pair<CustomTheme, Boolean>?>(null) }
    val selectedCustom = settings.customThemes.find { it.id == settings.themeId }

    // The sheet's own window sets its status-bar icons only when it opens; follow theme changes made in it.
    val view = LocalView.current
    val dark = theme.isDark()
    SideEffect {
        generateSequence(view as ViewParent?) { it.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window?.let {
            WindowCompat.getInsetsController(it, it.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        SectionTitle("Reader theme")
        ThemePicker(
            themes = settings.allThemes(),
            selectedThemeId = settings.themeId,
            onThemeSelected = { t -> onChange { it.copy(themeId = t.id) } },
            onAdd = {
                editing = CustomTheme(
                    id = "custom-" + UUID.randomUUID(),
                    name = "Custom ${settings.customThemes.size + 1}",
                    background = theme.backgroundColor.toArgb(),
                    text = theme.textColor.toArgb(),
                    link = theme.linkColor.toArgb()
                ) to false
            }
        )
        if (selectedCustom != null) {
            TextButton(onClick = { editing = selectedCustom to true }) { Text("Edit ${selectedCustom.name}") }
        }
        editing?.let { (t, saved) ->
            ThemeEditor(
                initial = t,
                onSave = { new ->
                    onChange { s ->
                        val list = if (s.customThemes.any { it.id == new.id }) s.customThemes.map { if (it.id == new.id) new else it }
                        else s.customThemes + new
                        s.copy(customThemes = list, themeId = new.id)
                    }
                    editing = null
                },
                onDelete = if (saved) ({
                    onChange { s ->
                        s.copy(
                            customThemes = s.customThemes.filterNot { it.id == t.id },
                            themeId = if (s.themeId == t.id) "sepia" else s.themeId
                        )
                    }
                    editing = null
                }) else null,
                onDismiss = { editing = null }
            )
        }

        SectionTitle("Alignment")
        AlignPicker(
            alignments = alignOptions,
            selectedAlignId = settings.align,
            onAlignSelected = { a -> onChange { it.copy(align = a.id) } },
            backgroundColor = theme.backgroundColor,
            textColor = theme.textColor,
            accentColor = theme.linkColor
        )

        SectionTitle("Font")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReaderFonts.forEach { (label, family) ->
                FilterChip(
                    selected = settings.fontFamily == family,
                    onClick = { onChange { it.copy(fontFamily = family) } },
                    label = { Text(label) }
                )
            }
        }

        SettingSlider(
            title = "Size",
            value = settings.fontSize,
            range = 0.75f..2f,
            steps = 24,
            format = { "${(it * 100).roundToInt()}%" },
            onDone = { v -> onChange { it.copy(fontSize = v) } }
        )

        SectionTitle("Line spacing")
        FilterChip(
            selected = settings.lineHeight == null,
            onClick = { onChange { it.copy(lineHeight = null) } },
            label = { Text("Publisher") }
        )
        // Always shown: dragging it is how you leave the book's own spacing.
        SettingSlider(
            title = null,
            label = "Line spacing",
            value = settings.lineHeight ?: 1.5,
            range = 1f..2f,
            steps = 19,
            format = { "%.2f".format(it) },
            unsetText = if (settings.lineHeight == null) "Publisher" else null,
            onDone = { v -> onChange { it.copy(lineHeight = v) } }
        )

        SettingSlider(
            title = "Margins",
            value = settings.margins,
            range = 0f..4f,
            steps = 15,
            format = { "%.2f".format(it) },
            onDone = { v -> onChange { it.copy(margins = v) } }
        )

        SectionTitle("Layout")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Paged" to false, "Scroll" to true).forEachIndexed { i, (label, scroll) ->
                SegmentedButton(
                    selected = settings.scroll == scroll,
                    onClick = { onChange { it.copy(scroll = scroll) } },
                    shape = SegmentedButtonDefaults.itemShape(i, 2)
                ) { Text(label) }
            }
        }
        if (!settings.scroll) {
            SectionTitle("Pages per screen")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Spread.entries.forEachIndexed { i, spread ->
                    SegmentedButton(
                        selected = settings.spread == spread,
                        onClick = { onChange { it.copy(spread = spread) } },
                        shape = SegmentedButtonDefaults.itemShape(i, Spread.entries.size)
                    ) { Text(spread.label) }
                }
            }
        }

        SectionTitle("Reading")
        SwitchRow("Keep screen on", settings.keepScreenOn) { v -> onChange { it.copy(keepScreenOn = v) } }
        SwitchRow("Volume keys turn pages (paged layout)",settings.volumeKeys) { v -> onChange { it.copy(volumeKeys = v) } }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(8.dp))
}

/** Holds the value locally while dragging and saves once on release. */
@Composable
private fun SettingSlider(
    title: String?,
    label: String = title.orEmpty(),
    value: Double,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Double) -> String,
    /** Shown instead of the number until the slider is moved, when the setting is unset. */
    unsetText: String? = null,
    onDone: (Double) -> Unit
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = if (unsetText != null && current == value.toFloat()) unsetText else format(current.toDouble())
    if (title != null) SectionTitle(title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onDone((current * 100).roundToInt() / 100.0) },
            valueRange = range,
            steps = steps,
            // TalkBack reads "Size, 120%" instead of a bare range percentage.
            modifier = Modifier.weight(1f).semantics { contentDescription = label; stateDescription = shown }
        )
        Text(shown, Modifier.padding(start = 12.dp).clearAndSetSemantics {})
    }
}

@Preview(showBackground = true)
@Composable
fun ReaderSettingsPreview() {
    MaterialTheme {
        var settings by remember { mutableStateOf(ReadingSettings(lineHeight = 1.5)) }
        ReaderSettings(settings = settings, onChange = { settings = it(settings) })
    }
}
