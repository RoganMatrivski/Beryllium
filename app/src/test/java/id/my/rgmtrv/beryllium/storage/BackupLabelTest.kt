package id.my.rgmtrv.beryllium.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupLabelTest {
    @Test
    fun readableDateOrFileName() {
        assertEquals("2026-12-08 18:01:02", backupLabel(".beryllium/backups/backup-20261208-180102.json"))
        assertEquals("mine.json", backupLabel(".beryllium/backups/mine.json"))
    }
}
