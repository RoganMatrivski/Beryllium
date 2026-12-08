package id.my.rgmtrv.beryllium.reader

import id.my.rgmtrv.beryllium.data.AnnotationEntity
import id.my.rgmtrv.beryllium.data.AnnotationKind
import org.readium.r2.shared.publication.Locator
import kotlin.math.roundToInt

/** The highlight palette: id (stored) to ARGB. Unknown ids show as yellow. */
object HighlightColors {
    val all: List<Pair<String, Int>> = listOf(
        "yellow" to 0xFFFFD54F.toInt(),
        "green" to 0xFF81C784.toInt(),
        "blue" to 0xFF64B5F6.toInt(),
        "pink" to 0xFFF48FB1.toInt()
    )
    const val DEFAULT = "yellow"
    fun argb(id: String?): Int = all.firstOrNull { it.first == id }?.second ?: all.first().second
}

/** Where a locator points, in plain values so "same page" can be decided without Readium. */
data class Spot(val href: String, val position: Int?, val progression: Double?)

fun Locator.spot() = Spot(href.toString(), locations.position, locations.progression)

/** A saved annotation with its locator parsed. */
data class Annotation(val entity: AnnotationEntity, val locator: Locator) {
    val isHighlight get() = entity.kind == AnnotationKind.HIGHLIGHT
}

/**
 * The bookmark on the page at [here], if any. Readium positions are page-sized chunks, so a
 * shared position means the same page; without positions, fall back to an exact href + progression.
 */
fun <T> bookmarkAt(bookmarks: List<Pair<T, Spot>>, here: Spot): T? = bookmarks.firstOrNull { (_, s) ->
    if (s.position != null && here.position != null) s.position == here.position
    else s.href == here.href && s.progression == here.progression
}?.first

/** Annotations as Markdown, grouped by chapter in reading order (the list comes sorted). */
fun annotationsMarkdown(title: String, author: String?, annotations: List<AnnotationEntity>): String = buildString {
    append("# ").append(title).append("\n\n")
    if (!author.isNullOrBlank()) append(author).append("\n\n")
    annotations.forEachIndexed { i, a ->
        if (i == 0 || a.chapter != annotations[i - 1].chapter) append("## ").append(a.chapter ?: "Untitled").append("\n\n")
        when (a.kind) {
            AnnotationKind.BOOKMARK -> {
                append("- 🔖 Bookmark")
                a.progression?.let { append(" (").append((it * 100).roundToInt()).append("%)") }
            }
            AnnotationKind.HIGHLIGHT -> {
                append(a.text.orEmpty().trim().lines().joinToString("\n") { "> $it" })
                if (!a.note.isNullOrBlank()) append("\n\n").append(a.note.trim())
            }
        }
        append("\n\n")
    }
}.trimEnd() + "\n"
