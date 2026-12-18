package app.velor.core.analytic.datasource

internal interface AnalyticsDataSource {
    fun logEvent(tag: String, params: Map<String, String>)

    fun logNonFatalError(tag: String, throwable: Throwable, params: Map<String, String>)
}
