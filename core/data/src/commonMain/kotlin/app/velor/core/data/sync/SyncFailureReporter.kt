package app.velor.core.data.sync

internal fun interface SyncFailureReporter {

    /** Reports an unexpected failure of a sync trigger or of the background run; only the types leave the device. */
    suspend fun report(error: Throwable)
}
