package id.my.rgmtrv.beryllium.reader

import id.my.rgmtrv.beryllium.epub.withOrnamentScript
import org.junit.Assert.assertEquals
import org.junit.Test

class OrnamentScriptTest {
    private fun inject(html: String) = String(withOrnamentScript(html.toByteArray()))

    @Test fun addsTagBeforeHeadClose() {
        assertEquals(
            "<html><head><title>é</title><script src=\"https://readium_assets/ornaments.js\"></script></head><body/></html>",
            inject("<html><head><title>é</title></head><body/></html>")
        )
    }

    @Test fun matchesUppercaseHead() {
        assert(inject("<HEAD></HEAD>").startsWith("<HEAD><script"))
    }

    @Test fun addsTagOnlyOnce() {
        val once = inject("<head></head>")
        assertEquals(once, String(withOrnamentScript(once.toByteArray())))
    }

    @Test fun leavesFilesWithoutHeadAlone() {
        assertEquals("<p>no head</p>", inject("<p>no head</p>"))
    }
}
