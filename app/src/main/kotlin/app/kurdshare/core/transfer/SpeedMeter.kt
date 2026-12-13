package app.kurdshare.core.transfer

/** Transfer speed over the last few seconds (a sliding window). The clock is injectable for tests. */
class SpeedMeter(
    private val windowNanos: Long = 3_000_000_000L,
    private val clock: () -> Long = System::nanoTime,
) {
    private val times = ArrayDeque<Long>()
    private val totals = ArrayDeque<Long>()

    /** Records that [totalBytes] have been transferred so far; returns bytes per second (0 until it is known). */
    @Synchronized
    fun record(totalBytes: Long): Long {
        val now = clock()
        times.addLast(now)
        totals.addLast(totalBytes)
        while (times.size > 2 && now - times.first() > windowNanos) {
            times.removeFirst()
            totals.removeFirst()
        }
        val elapsed = now - times.first()
        if (elapsed < MIN_ELAPSED_NANOS) return 0L
        return ((totalBytes - totals.first()) * 1_000_000_000.0 / elapsed).toLong().coerceAtLeast(0L)
    }

    private companion object {
        const val MIN_ELAPSED_NANOS = 100_000_000L // too short a window gives wild numbers
    }
}
