package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler
import dev.brewkits.kmpworkmanager.background.domain.Constraints
import dev.brewkits.kmpworkmanager.background.domain.ExistingPolicy
import dev.brewkits.kmpworkmanager.background.domain.TaskTrigger
import dev.brewkits.kmpworkmanager.background.domain.ScheduleResult as LibScheduleResult

internal class KmpBackgroundScheduler(
    private val schedulerProvider: () -> BackgroundTaskScheduler,
) : BackgroundScheduler {

    private val scheduler get() = schedulerProvider()

    override suspend fun enqueue(request: BackgroundWorkRequest): ScheduleResult = scheduler.enqueue(
        id = request.id,
        trigger = request.trigger.toTaskTrigger(),
        workerClassName = request.workerKey,
        constraints = request.constraints.toLibConstraints(),
        inputJson = null,
        policy = if (request.trigger is BackgroundTrigger.Once) ExistingPolicy.REPLACE else ExistingPolicy.KEEP,
    ).toScheduleResult()

    override fun cancel(id: String) = scheduler.cancel(id)

    private fun BackgroundTrigger.toTaskTrigger(): TaskTrigger = when (this) {
        BackgroundTrigger.Once -> TaskTrigger.OneTime()
        is BackgroundTrigger.Periodic -> TaskTrigger.Periodic(
            intervalMs = interval.inWholeMilliseconds,
            initialDelayMs = initialDelay.inWholeMilliseconds,
        )
    }

    private fun BackgroundConstraints.toLibConstraints() = Constraints(
        requiresNetwork = requiresNetwork,
    )

    private fun LibScheduleResult.toScheduleResult() = when (this) {
        LibScheduleResult.ACCEPTED -> ScheduleResult.ACCEPTED
        LibScheduleResult.THROTTLED -> ScheduleResult.THROTTLED
        LibScheduleResult.REJECTED_OS_POLICY,
        LibScheduleResult.DEADLINE_ALREADY_PASSED -> ScheduleResult.REJECTED
    }
}
