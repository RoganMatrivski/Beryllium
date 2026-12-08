package id.my.rgmtrv.beryllium.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderScannerTest {

    @Test
    fun epubByNameAnyCaseOrByMime() {
        assertTrue(isEpub("86 Vol. 1.epub", null))
        assertTrue(isEpub("SHOUTY.EPUB", "application/octet-stream"))
        assertTrue(isEpub("no-extension", "application/epub+zip"))
        assertFalse(isEpub("cover.jpg", "image/jpeg"))
        assertFalse(isEpub("book.epub.part", null))
    }

    @Test
    fun idAndFingerprintFormats() {
        assertEquals("folder:3:primary:Books/a.epub", folderBookId(3, "primary:Books/a.epub"))
        assertEquals("1024:1700000000000", folderFingerprint(1024, 1_700_000_000_000))
    }
}
