package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.data.IosWorker
import dev.brewkits.kmpworkmanager.background.domain.WorkerEnvironment
import dev.brewkits.kmpworkmanager.background.domain.WorkerResult

internal class BackgroundWorkerAdapter(
    private val worker: BackgroundWorker,
) : IosWorker {
    override suspend fun doWork(input: String?, env: WorkerEnvironment): WorkerResult =
        worker.execute(input)
}
