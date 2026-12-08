package id.my.rgmtrv.beryllium.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

data class ReaderThemeOption(
    val id: String,
    val name: String,
    val backgroundColor: Color,
    val textColor: Color,
    val linkColor: Color
)

@Composable
fun ThemePicker(
    themes: List<ReaderThemeOption>,
    selectedThemeId: String,
    onThemeSelected: (ReaderThemeOption) -> Unit,
    modifier: Modifier = Modifier,
    onAdd: (() -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val fadeColor = Color.Black.copy(alpha = 0.15f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val canScrollLeft = scrollState.canScrollBackward
                val canScrollRight = scrollState.canScrollForward

                if (canScrollLeft) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(fadeColor, Color.Transparent),
                            startX = 0f,
                            endX = 16.dp.toPx()
                        )
                    )
                }
                if (canScrollRight) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, fadeColor),
                            startX = size.width - 16.dp.toPx(),
                            endX = size.width
                        )
                    )
                }
            }
            .horizontalScroll(scrollState)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        themes.forEach { theme ->
            val isSelected = theme.id == selectedThemeId
            ThemeIcon(
                backgroundColor = theme.backgroundColor,
                textColor = theme.textColor,
                linkColor = theme.linkColor,
                elevated = isSelected,
                modifier = Modifier
                    .width(56.dp)
                    .semantics { contentDescription = theme.name; selected = isSelected }
                    .clickable { onThemeSelected(theme) }
            )
        }
        if (onAdd != null) {
            Box(
                Modifier
                    .size(56.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(30))
                    .clickable(onClickLabel = "New theme", onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New theme")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ThemePickerPreview() {
    val sampleThemes = listOf(
        ReaderThemeOption("light", "Light", Color(0xFFFFFDF8), Color(0xFF1B1B1B), Color(0xFF1355A6)),
        ReaderThemeOption("sepia", "Sepia", Color(0xFFF3E6CE), Color(0xFF4A3B2A), Color(0xFF8A5A2B)),
        ReaderThemeOption("dark", "Dark", Color(0xFF1C1B19), Color(0xFFE8E3D8), Color(0xFF8FB8E8)),
        ReaderThemeOption("oled", "OLED Black", Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF62B6CB)),
        ReaderThemeOption("blue", "Ocean", Color(0xFF0F172A), Color(0xFF93C5FD), Color(0xFF38BDF8))
    )
    ThemePicker(
        themes = sampleThemes,
        selectedThemeId = "sepia",
        onThemeSelected = {}
    )
}
