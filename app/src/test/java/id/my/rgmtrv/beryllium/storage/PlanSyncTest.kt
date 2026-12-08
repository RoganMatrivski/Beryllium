package id.my.rgmtrv.beryllium.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class PlanSyncTest {

    @Test
    fun fetchesNewAndChangedDeletesGone() {
        val listing = mapOf("new" to "1", "changed" to "2b", "same" to "3", "unfingerprinted" to "4")
        val existing = mapOf("changed" to "2a", "same" to "3", "gone" to "5", "unfingerprinted" to null)

        val plan = planSync(listing, existing)

        assertEquals(setOf("new", "changed", "unfingerprinted"), plan.toFetch.toSet())
        assertEquals(listOf("gone"), plan.toDelete)
    }

    @Test
    fun secondSyncOfUnchangedBucketDoesNothing() {
        val listing = mapOf("a" to "1", "b" to "2")
        assertEquals(SyncPlan(emptyList(), emptyList()), planSync(listing, listing))
    }
}
