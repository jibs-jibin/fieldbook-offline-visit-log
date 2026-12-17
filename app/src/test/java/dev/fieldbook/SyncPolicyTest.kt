package dev.fieldbook

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncPolicyTest {
    @Test fun failedDeliveryRetriesWhenDue() {
        var visit = Visit("id", "Shop", "Interested", "", 0, false, 0, 0)
        val queue = object : SyncQueue {
            override fun due(now: Long) = listOf(visit).filter { !it.synced && it.nextAt <= now }
            override fun failed(visit: Visit, now: Long) {
                updateFailure(now)
            }
            private fun updateFailure(now: Long) {
                val attempts = visit.attempts + 1
                visit = visit.copy(attempts = attempts, nextAt = SyncPolicy.nextAttemptAt(now, attempts))
            }
            override fun deliver(visit: Visit) {
                if (visit.attempts == 0) throw java.io.IOException()
                markSynced()
            }
            private fun markSynced() { visit = visit.copy(synced = true) }
        }
        val runner = SyncRunner(queue)
        org.junit.Assert.assertTrue(runner.runOnce(0))
        org.junit.Assert.assertFalse(visit.synced)
        org.junit.Assert.assertFalse(runner.runOnce(4_999))
        org.junit.Assert.assertTrue(runner.runOnce(5_000))
        org.junit.Assert.assertTrue(visit.synced)
    }
    @Test fun retriesWithCappedExponentialDelay() {
        assertEquals(5_000L, SyncPolicy.delayAfterFailure(1))
        assertEquals(10_000L, SyncPolicy.delayAfterFailure(2))
        assertEquals(320_000L, SyncPolicy.delayAfterFailure(7))
        assertEquals(320_000L, SyncPolicy.delayAfterFailure(100))
    }
    @Test fun schedulesFromFailureTime() {
        assertEquals(15_000L, SyncPolicy.nextAttemptAt(10_000L, 1))
    }
}
