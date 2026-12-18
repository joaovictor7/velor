package app.velor.core.data.background

import android.content.Context
import app.velor.core.common.application.ApplicationRunner
import dev.brewkits.kmpworkmanager.KmpWorkManager
import org.koin.mp.KoinPlatform

// Must run before anything touches WorkManager; the androidx.startup initializer is removed in the manifest.
internal class BackgroundApplicationRunner(
    private val context: Context,
) : ApplicationRunner {
    override fun onCreate() {
        KmpWorkManager.initialize(
            context = context,
            workerFactory = KoinAndroidWorkerFactory(KoinPlatform.getKoin()),
        )
    }
}
