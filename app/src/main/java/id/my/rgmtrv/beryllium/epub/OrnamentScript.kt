package id.my.rgmtrv.beryllium.epub

import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.resource.Resource
import org.readium.r2.shared.util.resource.map

/** Served from app assets (see the reader's `servedAssets`); recolors ornament images to the theme. */
const val ORNAMENT_SCRIPT_ASSET = "ornaments.js"

private val TAG = "<script src=\"https://readium_assets/$ORNAMENT_SCRIPT_ASSET\"></script>".toByteArray()
private val HEAD_CLOSE = "</head>".toByteArray()
private val CHAPTER = Regex("\\.x?html?$", RegexOption.IGNORE_CASE)

/** Readium entry transformer: adds the ornament script to every chapter as it's read. */
fun injectOrnamentScript(url: Url, resource: Resource): Resource =
    if (url.path?.let(CHAPTER::containsMatchIn) == true) resource.map { Try.success(withOrnamentScript(it)) }
    else resource

/**
 * Inserts the script tag before `</head>`. Matches bytes, so it works for any ASCII-compatible
 * encoding (UTF-8, which EPUB requires in practice); anything else is returned unchanged.
 */
fun withOrnamentScript(html: ByteArray): ByteArray {
    // Readium 3.4 runs open()'s onCreatePublication twice, wrapping the container twice.
    if (indexOfIgnoreCase(html, TAG) >= 0) return html
    val at = indexOfIgnoreCase(html, HEAD_CLOSE)
    if (at < 0) return html
    return html.copyOfRange(0, at) + TAG + html.copyOfRange(at, html.size)
}

private fun indexOfIgnoreCase(haystack: ByteArray, needle: ByteArray): Int {
    outer@ for (i in 0..haystack.size - needle.size) {
        for (j in needle.indices) {
            val b = haystack[i + j].toInt()
            val lower = if (b in 'A'.code..'Z'.code) b + 32 else b
            if (lower != needle[j].toInt()) continue@outer
        }
        return i
    }
    return -1
}
