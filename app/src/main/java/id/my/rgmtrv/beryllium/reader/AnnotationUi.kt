package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.my.rgmtrv.beryllium.data.AnnotationEntity
import org.readium.r2.shared.publication.Locator
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** The open book's annotations plus what the reader can do with them; defaults do nothing (previews). */
class AnnotationState(
    val list: List<Annotation> = emptyList(),
    val toggleBookmark: (Locator, String?) -> Unit = { _, _ -> },
    val addHighlight: suspend (Locator, String, String?) -> Long? = { _, _, _ -> null },
    val update: (AnnotationEntity) -> Unit = {},
    val delete: (Long) -> Unit = {},
    val export: suspend () -> File? = { null }
)

/** Edit one highlight: colour, note, delete. The note is saved when the sheet closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationSheet(annotation: AnnotationEntity, onSave: (AnnotationEntity) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var note by remember(annotation.id) { mutableStateOf(annotation.note.orEmpty()) }
    var color by remember(annotation.id) { mutableStateOf(annotation.color ?: HighlightColors.DEFAULT) }
    val close = {
        if (note != annotation.note.orEmpty() || color != annotation.color) {
            onSave(annotation.copy(note = note.ifBlank { null }, color = color))
        }
        onDismiss()
    }
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(
                "“${annotation.text.orEmpty().trim()}”",
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HighlightColors.all.forEach { (id, argb) ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(Color(argb), CircleShape)
                            .then(if (id == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { color = id }
                            .semantics { contentDescription = "Colour $id"; selected = id == color }
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete") }
                TextButton(onClick = close) { Text("Done") }
            }
        }
    }
}

/** Bookmarks or highlights for the drawer tabs. */
@Composable
fun AnnotationList(items: List<Annotation>, empty: String, onOpen: (Annotation) -> Unit, onDelete: (Annotation) -> Unit) {
    if (items.isEmpty()) {
        Text(empty, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    LazyColumn {
        items(items, key = { it.entity.id }) { a ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(a) }.padding(start = 24.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (a.isHighlight) {
                    Box(Modifier.size(12.dp).background(Color(HighlightColors.argb(a.entity.color)), CircleShape))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    val where = listOfNotNull(
                        a.entity.chapter,
                        a.entity.progression?.let { "${(it * 100).roundToInt()}%" }
                    ).joinToString(" · ")
                    Text(where, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (a.isHighlight) {
                        Text(a.entity.text.orEmpty().trim(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        a.entity.note?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(a.entity.createdAt)))
                    }
                }
                IconButton(onClick = { onDelete(a) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                }
            }
        }
    }
}
