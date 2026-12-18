package app.velor.core.data.background

import app.velor.core.common.application.ApplicationRunner
import dev.brewkits.kmpworkmanager.KmpWorkManager
import org.koin.mp.KoinPlatform

/**
 * Initializes the background engine; run it from app startup, after Koin starts and before any work is scheduled.
 *
 * Swift must still register the BGTask handlers in `didFinishLaunchingWithOptions`:
 * - `kmp_master_dispatcher_task`: `IosBackgroundTaskHandler.shared.handleMasterDispatcherTask`
 *   (task, dispatcher, scheduler)
 * - `kmp_chain_executor_task`: `IosBackgroundTaskHandler.shared.handleChainExecutorTask`
 *   (task, chainExecutor)
 *
 * The dispatcher, scheduler and chainExecutor come from `KmpWorkManager.shared.getInstance()`.
 * The ids go in `BGTaskSchedulerPermittedIdentifiers`,
 * `UIBackgroundModes` needs `processing` and `fetch`, and the framework must export kmpworkmanager.
 */
internal class BackgroundApplicationRunner : ApplicationRunner {
    override fun onCreate() {
        KmpWorkManager.initialize(workerFactory = KoinIosWorkerFactory(KoinPlatform.getKoin()))
    }
}
