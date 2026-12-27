package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.domain.WorkerResult

internal suspend fun BackgroundWorker.execute(): WorkerResult =
    when (val result = doWork()) {
        WorkResult.Success -> WorkerResult.Success()
        WorkResult.Retry -> WorkerResult.Retry(reason = "Worker $key requested a retry")
    }
