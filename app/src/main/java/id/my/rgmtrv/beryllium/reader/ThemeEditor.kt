package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import id.my.rgmtrv.beryllium.components.ThemeIcon
import id.my.rgmtrv.beryllium.ui.contrast
import android.graphics.Color as AndroidColor

private val slots = listOf("Page", "Text", "Link")

/** "#RRGGBB" for an ARGB int, and back; null for anything that isn't 6 hex digits. */
fun toHex(argb: Int) = "#%06X".format(argb and 0xFFFFFF)
fun parseHex(s: String): Int? =
    s.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }

private fun hsvOf(argb: Int) = FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }.toList()

/**
 * Edits a custom theme's name and 3 colours. [onDelete] null hides Delete (a new theme).
 */
@Composable
fun ThemeEditor(
    initial: CustomTheme,
    onSave: (CustomTheme) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    val colors = remember { mutableStateListOf(initial.background, initial.text, initial.link) }
    var slot by remember { mutableIntStateOf(0) }
    // HSV is kept apart from the colour so hue survives grey or black (where it can't be recovered).
    var hsv by remember(slot) { mutableStateOf(hsvOf(colors[slot])) }
    var hex by remember(slot) { mutableStateOf(toHex(colors[slot])) }
    fun setHsv(i: Int, v: Float) {
        hsv = hsv.toMutableList().also { it[i] = v }
        colors[slot] = AndroidColor.HSVToColor(hsv.toFloatArray())
        hex = toHex(colors[slot])
    }
    val bg = Color(colors[0]); val fg = Color(colors[1]); val link = Color(colors[2])

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (onDelete == null) "New theme" else "Edit theme") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(
                    Modifier.padding(vertical = 12.dp).fillMaxWidth()
                        .background(bg, RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeIcon(backgroundColor = bg, textColor = fg, linkColor = link, modifier = Modifier.width(44.dp))
                    Text(
                        buildAnnotatedString {
                            append("The quick brown fox reads a ")
                            withStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline)) { append("link") }
                            append(".")
                        },
                        color = fg
                    )
                }
                if (contrast(bg, fg) < 4.5f) {
                    Text("Low contrast: text may be hard to read.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                }

                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    slots.forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = slot == i, onClick = { slot = i },
                            shape = SegmentedButtonDefaults.itemShape(i, slots.size)
                        ) { Text(label) }
                    }
                }
                Text("Hue", Modifier.padding(top = 8.dp))
                Slider(hsv[0], { setHsv(0, it) }, Modifier.semantics { contentDescription = "Hue" }, valueRange = 0f..360f)
                Text("Saturation")
                Slider(hsv[1], { setHsv(1, it) }, Modifier.semantics { contentDescription = "Saturation" })
                Text("Brightness")
                Slider(hsv[2], { setHsv(2, it) }, Modifier.semantics { contentDescription = "Brightness" })
                OutlinedTextField(
                    hex,
                    { v -> hex = v; parseHex(v)?.let { colors[slot] = it; hsv = hsvOf(it) } },
                    label = { Text("${slots[slot]} hex") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(initial.copy(name = name.ifBlank { initial.name }, background = colors[0], text = colors[1], link = colors[2]))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
