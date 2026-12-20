package app.velor.core.data.database

internal fun interface UnreadRecordsReporter {
    suspend fun report(errorTypes: Collection<String>)
}
