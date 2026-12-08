package id.my.rgmtrv.beryllium.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageSchemeTest {

    @Test
    fun b2KeysMatchOpenDal() {
        assertEquals(
            listOf("bucket", "bucket_id", "application_key_id", "application_key", "root"),
            StorageScheme.B2.allFields.map { it.key }
        )
    }

    @Test
    fun missingListsBlankRequiredFields() {
        val cfg = mapOf("endpoint" to "https://dav.example", "root" to " ")
        assertEquals(listOf("Folder"), StorageScheme.WEBDAV.missing(cfg))
    }

    @Test
    fun toConfigTrimsAndDropsBlanksAndUnknownKeys() {
        val cfg = mapOf("bucket" to " b ", "endpoint" to "", "other" to "x")
        assertEquals(mapOf("bucket" to "b"), StorageScheme.S3.toConfig(cfg))
    }
}
