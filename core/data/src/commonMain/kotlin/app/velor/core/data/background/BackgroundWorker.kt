package app.velor.core.data.background

/**
 * Unit of background work, resolved by [key] when a scheduled [BackgroundWorkRequest] fires.
 * A worker is created for every execution and must not keep state between runs.
 */
interface BackgroundWorker {
    val key: String

    suspend fun doWork(input: Map<String, String>): WorkResult
}

sealed interface WorkResult {
    data object Success : WorkResult

    data object Retry : WorkResult

    data class Failure(val message: String) : WorkResult
}
