package app.velor.core.analytic.datasource

internal class NoOpAnalyticsDataSource : AnalyticsDataSource {
    override fun logEvent(tag: String, params: Map<String, String>) = Unit

    override fun logNonFatalError(tag: String, throwable: Throwable, params: Map<String, String>) = Unit
}
