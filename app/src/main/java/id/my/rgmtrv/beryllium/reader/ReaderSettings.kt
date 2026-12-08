package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.my.rgmtrv.beryllium.components.AlignPicker
import id.my.rgmtrv.beryllium.components.AlignType
import id.my.rgmtrv.beryllium.components.ReaderAlignOption
import id.my.rgmtrv.beryllium.components.ReaderThemeOption
import id.my.rgmtrv.beryllium.components.ThemePicker

@Composable
fun ReaderSettings(
    selectedThemeId: String,
    onThemeSelected: (String) -> Unit,
    selectedAlign: AlignType,
    onAlignSelected: (AlignType) -> Unit,
    modifier: Modifier = Modifier
) {
    val sampleThemes = listOf(
        ReaderThemeOption("light", "Light", Color(0xFFFFFDF8), Color(0xFF1B1B1B), Color(0xFF1355A6)),
        ReaderThemeOption("sepia", "Sepia", Color(0xFFF3E6CE), Color(0xFF4A3B2A), Color(0xFF8A5A2B)),
        ReaderThemeOption("dark", "Dark", Color(0xFF1C1B19), Color(0xFFE8E3D8), Color(0xFF8FB8E8)),
        ReaderThemeOption("oled", "OLED Black", Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF62B6CB))
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "Reader theme",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            ThemePicker(
                themes = sampleThemes,
                selectedThemeId = selectedThemeId,
                onThemeSelected = { onThemeSelected(it.id) }
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Alignment",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            val sampleAlignments = listOf(
                ReaderAlignOption(AlignType.LEFT, "Left"),
                ReaderAlignOption(AlignType.LEFT_JUSTIFIED, "Left Justified"),
                ReaderAlignOption(AlignType.UNSET, "Unset")
            )
            val activeTheme = sampleThemes.find { it.id == selectedThemeId } ?: sampleThemes.first()
            AlignPicker(
                alignments = sampleAlignments,
                selectedAlignId = selectedAlign,
                onAlignSelected = { onAlignSelected(it.id) },
                backgroundColor = activeTheme.backgroundColor,
                textColor = activeTheme.textColor,
                accentColor = activeTheme.linkColor
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ReaderSettingsPreview() {
    MaterialTheme {
        var themeId by remember { mutableStateOf("sepia") }
        var align by remember { mutableStateOf(AlignType.LEFT) }

        ReaderSettings(
            selectedThemeId = themeId,
            onThemeSelected = { themeId = it },
            selectedAlign = align,
            onAlignSelected = { align = it }
        )
    }
}
