package id.my.rgmtrv.beryllium.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * A small, cute theme swatch: rounded tile, bold "Aa" in the body text color,
 * and a little pill in the link color. Designed to stay readable at ~36-50dp.
 * Everything scales from the width you give it. Pass colors directly.
 */
@Composable
fun ThemeIcon(
    backgroundColor: Color,
    textColor: Color,
    linkColor: Color,
    modifier: Modifier = Modifier,
    elevated: Boolean = false
) {
    val shape = RoundedCornerShape(30)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(if (elevated) 4.dp else 1.dp, shape)
            .background(backgroundColor, shape)
            // Soft outline keeps light themes visible on light dialogs;
            // selected (elevated) state gets a link-colored ring.
            .border(
                width = if (elevated) 2.dp else 1.dp,
                color = if (elevated) linkColor else textColor.copy(alpha = 0.18f),
                shape = shape
            )
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        val w = maxWidth
        val fontSize = with(LocalDensity.current) { (w * 0.42f).toSp() }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Aa",
                color = textColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                lineHeight = fontSize,
                maxLines = 1
            )
            Spacer(Modifier.height(w * 0.06f))
            // The "link": a chunky rounded pill, readable even when tiny.
            Box(
                Modifier
                    .width(w * 0.38f)
                    .height(w * 0.09f)
                    .clip(CircleShape)
                    .background(linkColor)
            )
        }
    }
}

@Preview(name = "Theme icons", showBackground = true)
@Composable
private fun ThemeIconPreview() {
    MaterialTheme {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ThemeIcon(
                backgroundColor = Color(0xFFFFFDF8),
                textColor = Color(0xFF1B1B1B),
                linkColor = Color(0xFF1355A6),
                modifier = Modifier.width(44.dp)
            )
            ThemeIcon(
                backgroundColor = Color(0xFFF3E6CE),
                textColor = Color(0xFF4A3B2A),
                linkColor = Color(0xFF8A5A2B),
                modifier = Modifier.width(44.dp),
                elevated = true
            )
            ThemeIcon(
                backgroundColor = Color(0xFF1C1B19),
                textColor = Color(0xFFE8E3D8),
                linkColor = Color(0xFF8FB8E8),
                modifier = Modifier.width(44.dp)
            )
        }
    }
}