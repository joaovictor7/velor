package app.velor.core.data.sync

import app.velor.core.data.background.BackgroundConstraints
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.BackgroundTrigger
import app.velor.core.data.background.BackgroundWorkPolicy
import app.velor.core.data.background.BackgroundWorkRequest
import app.velor.core.data.background.ScheduleResult
import kotlin.time.Duration.Companion.hours

internal const val SYNC_WORKER_KEY = "velor_sync_worker"
internal const val SYNC_TASK_ID = "velor_sync_periodic"

/**
 * The periodic background run of the synchronization: every [INTERVAL], with network, the first one only after a full
 * interval because the app has just synchronized in the foreground when it schedules.
 */
internal class SyncBackgroundSchedule(private val scheduler: BackgroundScheduler) {

    suspend fun schedule(): ScheduleResult = scheduler.enqueue(
        BackgroundWorkRequest(
            id = SYNC_TASK_ID,
            workerKey = SYNC_WORKER_KEY,
            trigger = BackgroundTrigger.Periodic(INTERVAL, initialDelay = INTERVAL),
            constraints = BackgroundConstraints(requiresNetwork = true),
            policy = BackgroundWorkPolicy.KEEP,
        ),
    )

    fun cancel() = scheduler.cancel(SYNC_TASK_ID)

    companion object {
        val INTERVAL = 8.hours
    }
}
