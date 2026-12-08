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
import androidx.compose.material3.Text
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
    val theme = ReaderThemes.of(settings.themeId)

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        SectionTitle("Reader theme")
        ThemePicker(
            themes = ReaderThemes.all,
            selectedThemeId = settings.themeId,
            onThemeSelected = { t -> onChange { it.copy(themeId = t.id) } }
        )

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

        SectionTitle("Line height")
        FilterChip(
            selected = settings.lineHeight == null,
            onClick = { onChange { it.copy(lineHeight = if (it.lineHeight == null) 1.5 else null) } },
            label = { Text("Publisher") }
        )
        settings.lineHeight?.let { lh ->
            SettingSlider(
                title = null,
                value = lh,
                range = 1f..2f,
                steps = 19,
                format = { "%.2f".format(it) },
                onDone = { v -> onChange { it.copy(lineHeight = v) } }
            )
        }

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
    value: Double,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Double) -> String,
    onDone: (Double) -> Unit
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    if (title != null) SectionTitle(title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onDone((current * 100).roundToInt() / 100.0) },
            valueRange = range,
            steps = steps,
            modifier = Modifier.weight(1f)
        )
        Text(format(current.toDouble()), Modifier.padding(start = 12.dp))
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
