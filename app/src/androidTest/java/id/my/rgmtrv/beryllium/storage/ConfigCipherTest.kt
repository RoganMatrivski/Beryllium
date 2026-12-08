package id.my.rgmtrv.beryllium.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConfigCipherTest {

    @Test
    fun roundTripHidesSecret() {
        val cfg = mapOf("bucket" to "books", "application_key" to "super-secret-value")
        val blob = ConfigCipher.encrypt(cfg)

        assertFalse(String(blob, Charsets.ISO_8859_1).contains("super-secret-value"))
        assertEquals(cfg, ConfigCipher.decrypt(blob))
    }
}
