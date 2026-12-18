package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.data.IosWorker
import dev.brewkits.kmpworkmanager.background.data.IosWorkerFactory
import org.koin.core.Koin
import org.koin.core.qualifier.named

internal class KoinIosWorkerFactory(
    private val koin: Koin,
) : IosWorkerFactory {
    override fun createWorker(workerClassName: String): IosWorker? =
        koin.getOrNull<BackgroundWorker>(named(workerClassName))?.let(::BackgroundWorkerAdapter)
}
