package app.velor.core.analytic.repository

import app.velor.core.analytic.datasource.AnalyticsDataSource

internal class AnalyticsRepository(
    private val analyticsDataSource: AnalyticsDataSource
) {

    fun logEvent(tag: String, params: Map<String, String>) {
        analyticsDataSource.logEvent(tag, params)
    }

    fun logNonFatalError(tag: String, throwable: Throwable, params: Map<String, String>) {
        analyticsDataSource.logNonFatalError(tag, throwable, params)
    }
}
