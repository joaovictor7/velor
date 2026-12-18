package app.velor.core.data.background

import dev.brewkits.kmpworkmanager.background.domain.AndroidWorker
import dev.brewkits.kmpworkmanager.background.domain.AndroidWorkerFactory
import org.koin.core.Koin
import org.koin.core.qualifier.named

internal class KoinAndroidWorkerFactory(
    private val koin: Koin,
) : AndroidWorkerFactory {
    override fun createWorker(workerClassName: String): AndroidWorker? =
        koin.getOrNull<BackgroundWorker>(named(workerClassName))?.let(::BackgroundWorkerAdapter)
}
