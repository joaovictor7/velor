package app.velor.shared

import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.domain.provider.BuildConfigProvider
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

private var initialized = false
private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Configures the logger and runs every [ApplicationRunner] once; later calls do nothing.
 * Koin must already be started and the call must come from the main thread.
 */
fun initApp() {
    if (initialized) return
    val koin = KoinPlatform.getKoin()
    initialized = true
    val buildConfig = koin.get<BuildConfigProvider>().buildConfig
    Logger.setMinSeverity(if (buildConfig.isRelease) Severity.Warn else Severity.Debug)
    val analyticSender = koin.get<AnalyticSender>()
    koin.getAll<ApplicationRunner>().forEach { runner ->
        runCatching { runner.onCreate() }.onFailure { error ->
            Logger.e(error, "ApplicationModules") { error.message.orEmpty() }
            initScope.launch { analyticSender.sendErrorEvent(ErrorAnalyticEvent(error)) }
        }
    }
}
