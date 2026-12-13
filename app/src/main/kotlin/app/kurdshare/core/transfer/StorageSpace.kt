package app.kurdshare.core.transfer

/** Free-space rule for receiving a file. Pure function. */
object StorageSpace {
    /** Keep some space free so the phone does not run out completely. */
    const val DEFAULT_RESERVE_BYTES = 50L * 1024 * 1024

    fun hasEnough(freeBytes: Long, neededBytes: Long, reserveBytes: Long = DEFAULT_RESERVE_BYTES): Boolean =
        neededBytes >= 0 && freeBytes - reserveBytes >= neededBytes
}
