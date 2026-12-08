package id.my.rgmtrv.beryllium.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * A small icon representing a paragraph alignment option (Left, Left Justified, Unset),
 * matching the cute rounded tile style of [ThemeIcon].
 */
@Composable
fun AlignIcon(
    alignType: AlignType,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color(0xFFF3E6CE),
    textColor: Color = Color(0xFF4A3B2A),
    accentColor: Color = Color(0xFF8A5A2B),
    elevated: Boolean = false
) {
    val shape = RoundedCornerShape(30)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(if (elevated) 4.dp else 1.dp, shape)
            .background(backgroundColor, shape)
            .border(
                width = if (elevated) 2.dp else 1.dp,
                color = if (elevated) accentColor else textColor.copy(alpha = 0.18f),
                shape = shape
            )
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        val w = maxWidth
        val lineCount = 4
        val lineHeight = w * 0.08f
        val lineSpacing = w * 0.05f

        if (alignType == AlignType.UNSET) {
            Icon(
                imageVector = Icons.Default.Clear,
                contentDescription = "Unset",
                tint = textColor,
                modifier = Modifier.size(maxWidth * 0.45f)
            )
        } else {
            Column(
                modifier = Modifier.padding(horizontal = w * 0.22f),
                verticalArrangement = Arrangement.spacedBy(lineSpacing),
                horizontalAlignment = Alignment.Start
            ) {
                repeat(lineCount) { index ->
                    val lineWidthFraction = when (alignType) {
                        AlignType.LEFT -> {
                            // Left-aligned (ragged right)
                            when (index) {
                                0 -> 0.75f
                                1 -> 0.9f
                                2 -> 0.65f
                                else -> 0.8f
                            }
                        }
                        AlignType.LEFT_JUSTIFIED -> {
                            // Left Justified (full width except last line)
                            when (index) {
                                0 -> 1.0f
                                1 -> 1.0f
                                2 -> 1.0f
                                else -> 0.65f
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(lineWidthFraction)
                            .height(lineHeight)
                            .clip(RoundedCornerShape(50))
                            .background(textColor)
                    )
                }
            }
        }
    }
}

enum class AlignType {
    LEFT,
    LEFT_JUSTIFIED,
    UNSET
}

@Preview(name = "Align icons", showBackground = true)
@Composable
private fun AlignIconPreview() {
    MaterialTheme {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AlignIcon(
                alignType = AlignType.LEFT,
                modifier = Modifier.width(44.dp),
                backgroundColor = Color(0xFFF3E6CE),
                textColor = Color(0xFF4A3B2A),
                accentColor = Color(0xFF8A5A2B)
            )
            AlignIcon(
                alignType = AlignType.LEFT_JUSTIFIED,
                modifier = Modifier.width(44.dp),
                backgroundColor = Color(0xFFF3E6CE),
                textColor = Color(0xFF4A3B2A),
                accentColor = Color(0xFF8A5A2B)
            )
            AlignIcon(
                alignType = AlignType.UNSET,
                modifier = Modifier.width(44.dp),
                backgroundColor = Color(0xFFF3E6CE),
                textColor = Color(0xFF4A3B2A),
                accentColor = Color(0xFF8A5A2B),
                elevated = true
            )
        }
    }
}
