package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.domain.WorkerResult

internal suspend fun BackgroundWorker.execute(input: String?): WorkerResult =
    when (val result = doWork(BackgroundInputCodec.decode(input))) {
        WorkResult.Success -> WorkerResult.Success()
        WorkResult.Retry -> WorkerResult.Retry(reason = "Worker $key requested a retry")
        is WorkResult.Failure -> WorkerResult.Failure(message = result.message)
    }
