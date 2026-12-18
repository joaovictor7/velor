package app.velor.core.data.background

internal class UnsupportedBackgroundScheduler : BackgroundScheduler {

    override suspend fun enqueue(request: BackgroundWorkRequest) = ScheduleResult.UNSUPPORTED

    override fun cancel(id: String) = Unit
}
