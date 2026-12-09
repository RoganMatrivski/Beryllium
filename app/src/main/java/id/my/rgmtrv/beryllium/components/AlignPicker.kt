package id.my.rgmtrv.beryllium.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

data class ReaderAlignOption(
    val id: AlignType,
    val name: String
)

@Composable
fun AlignPicker(
    alignments: List<ReaderAlignOption>,
    selectedAlignId: AlignType,
    onAlignSelected: (ReaderAlignOption) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color(0xFFF3E6CE),
    textColor: Color = Color(0xFF4A3B2A),
    accentColor: Color = Color(0xFF8A5A2B)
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
        alignments.forEach { alignOpt ->
            val isSelected = alignOpt.id == selectedAlignId
            AlignIcon(
                alignType = alignOpt.id,
                modifier = Modifier
                    .width(56.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onAlignSelected(alignOpt) }
                    .clearAndSetSemantics { contentDescription = alignOpt.name; selected = isSelected; role = Role.RadioButton },
                backgroundColor = backgroundColor,
                textColor = textColor,
                accentColor = accentColor,
                elevated = isSelected
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AlignPickerPreview() {
    val sampleAlignments = listOf(
        ReaderAlignOption(AlignType.LEFT, "Left Justified"),
        ReaderAlignOption(AlignType.UNSET, "Unset")
    )
    AlignPicker(
        alignments = sampleAlignments,
        selectedAlignId = AlignType.LEFT,
        onAlignSelected = {},
        backgroundColor = Color(0xFFF3E6CE),
        textColor = Color(0xFF4A3B2A),
        accentColor = Color(0xFF8A5A2B)
    )
}
