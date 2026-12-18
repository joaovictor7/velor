package app.velor.core.data.background

/**
 * Schedules deferrable work that must run outside the screen lifecycle.
 * Platforms without background execution answer [ScheduleResult.UNSUPPORTED].
 */
interface BackgroundScheduler {
    /** Schedules [request]; the outcome, including an unsupported platform, is reported through [ScheduleResult]. */
    suspend fun enqueue(request: BackgroundWorkRequest): ScheduleResult

    /** Cancels the pending or periodic work registered under [id]. Unknown ids are ignored. */
    fun cancel(id: String)
}
