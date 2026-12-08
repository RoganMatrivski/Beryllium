package id.my.rgmtrv.beryllium.coretest

import androidx.test.ext.junit.runners.AndroidJUnit4
import id.my.rgmtrv.beryllium.core.BerylliumCore
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BerylliumCoreTest {

    // Proves the .so loads and a bad config throws instead of panicking across FFI.
    @Test
    fun invalidSchemeThrows() {
        assertThrows(Exception::class.java) {
            BerylliumCore("not-a-scheme", emptyMap()).close()
        }
    }
}
