package id.my.rgmtrv.beryllium.reader

import id.my.rgmtrv.beryllium.data.AnnotationEntity
import id.my.rgmtrv.beryllium.data.AnnotationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnnotationsTest {

    @Test
    fun bookmarkMatchesSamePosition() {
        val marks = listOf("a" to Spot("ch1.xhtml", 5, 0.1), "b" to Spot("ch2.xhtml", 9, 0.0))
        assertEquals("b", bookmarkAt(marks, Spot("ch2.xhtml", 9, 0.3)))
        assertNull(bookmarkAt(marks, Spot("ch2.xhtml", 10, 0.5)))
    }

    @Test
    fun withoutPositionsHrefAndProgressionMustMatch() {
        val marks = listOf("a" to Spot("ch1.xhtml", null, 0.25))
        assertEquals("a", bookmarkAt(marks, Spot("ch1.xhtml", null, 0.25)))
        assertNull(bookmarkAt(marks, Spot("ch1.xhtml", null, 0.5)))
    }

    @Test
    fun unknownColourFallsBackToYellow() {
        assertEquals(HighlightColors.argb("yellow"), HighlightColors.argb("purple"))
        assertEquals(HighlightColors.argb("yellow"), HighlightColors.argb(null))
    }

    private fun a(kind: AnnotationKind, chapter: String, progression: Double, text: String? = null, note: String? = null) =
        AnnotationEntity(
            bookIdentity = "b", kind = kind, locatorJson = "{}", text = text, note = note,
            chapter = chapter, progression = progression, createdAt = 0, updatedAt = 0
        )

    @Test
    fun markdownGroupsByChapterInOrder() {
        val md = annotationsMarkdown(
            "86", "Asato Asato",
            listOf(
                a(AnnotationKind.BOOKMARK, "Chapter 1", 0.123),
                a(AnnotationKind.HIGHLIGHT, "Chapter 1", 0.2, text = "Juggernauts\nfought", note = "drones *only*"),
                a(AnnotationKind.HIGHLIGHT, "Chapter 2", 0.5, text = "Fuckin' glory")
            )
        )
        assertEquals(
            """
            # 86

            Asato Asato

            ## Chapter 1

            - 🔖 Bookmark (12%)

            > Juggernauts
            > fought

            drones *only*

            ## Chapter 2

            > Fuckin' glory

            """.trimIndent(),
            md
        )
    }
}
