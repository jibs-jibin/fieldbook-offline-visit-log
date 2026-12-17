package dev.fieldbook

/** Retry indefinitely with a capped delay. Times are milliseconds. */
object SyncPolicy {
    fun delayAfterFailure(attempt: Int): Long =
        5_000L * (1L shl (attempt - 1).coerceIn(0, 6))

    fun nextAttemptAt(now: Long, attempt: Int): Long = now + delayAfterFailure(attempt)
}

interface SyncQueue {
    fun due(now: Long): List<Visit>
    fun failed(visit: Visit, now: Long)
    fun deliver(visit: Visit)
}

class SyncRunner(private val queue: SyncQueue) {
    /** Returns whether any queued visit was processed. */
    fun runOnce(now: Long): Boolean {
        val due = queue.due(now)
        for (visit in due) {
            try { queue.deliver(visit) }
            catch (_: Exception) { queue.failed(visit, now) }
        }
        return due.isNotEmpty()
    }
}
