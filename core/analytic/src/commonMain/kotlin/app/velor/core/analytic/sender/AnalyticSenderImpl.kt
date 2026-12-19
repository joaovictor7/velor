package app.velor.core.analytic.sender

import app.velor.core.analytic.event.AnalyticEvent
import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.event.isExpectedAuthError
import app.velor.core.analytic.event.sanitizedForReport
import app.velor.core.analytic.repository.AnalyticsRepository
import app.velor.core.domain.provider.BuildConfigProvider
import kotlin.time.Clock

internal class AnalyticSenderImpl(
    private val analyticsRepository: AnalyticsRepository,
    private val buildConfigProvider: BuildConfigProvider
) : AnalyticSender {

    override suspend fun sendEvent(event: AnalyticEvent) {
        analyticsRepository.logEvent(event.tag, createParams(event))
    }

    override suspend fun sendErrorEvent(event: ErrorAnalyticEvent) {
        if (event.error.isExpectedAuthError()) return
        analyticsRepository.logNonFatalError(event.tag, event.error.sanitizedForReport(), createParams(event))
    }

    private fun createParams(event: AnalyticEvent): Map<String, String> {
        val buildConfig = buildConfigProvider.buildConfig
        return buildMap {
            put(DATE_TIME, Clock.System.now().toString())
            put(APP_VERSION, buildConfig.versionName)
            put(FEATURE, event.feature)
            put(OS_VERSION, buildConfig.osVersion)
            put(PLATFORM, buildConfig.platform)
            event.params.forEach { (key, value) -> put(key, value.toString()) }
            event.screen?.let { put(SCREEN, it) }
        }
    }

    private companion object {
        const val DATE_TIME = "date_time"
        const val APP_VERSION = "app_version"
        const val OS_VERSION = "os_version"
        const val PLATFORM = "platform"
        const val SCREEN = "screen"
        const val FEATURE = "feature"
    }
}
