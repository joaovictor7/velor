package app.velor.core.data.alert

import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.BackgroundTrigger
import app.velor.core.data.background.BackgroundWorkRequest
import app.velor.core.data.background.ScheduleResult

internal const val ALERT_REPLAN_WORKER_KEY = "velor_alert_replan_worker"
internal const val ALERT_REPLAN_TASK_ID = "velor_alert_replan"

internal class AlertReplanSchedule(private val scheduler: BackgroundScheduler) {

    suspend fun schedule(): ScheduleResult = scheduler.enqueue(
        BackgroundWorkRequest(
            id = ALERT_REPLAN_TASK_ID,
            workerKey = ALERT_REPLAN_WORKER_KEY,
            trigger = BackgroundTrigger.Once,
        ),
    )
}
