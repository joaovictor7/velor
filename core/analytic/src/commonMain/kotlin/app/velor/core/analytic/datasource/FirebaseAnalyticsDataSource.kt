package app.velor.core.analytic.datasource

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.analytics.analytics

internal class FirebaseAnalyticsDataSource(
    private val nonFatalReporter: NonFatalReporter,
) : AnalyticsDataSource {

    override fun logEvent(tag: String, params: Map<String, String>) {
        Firebase.analytics.logEvent(tag, params)
    }

    override fun logNonFatalError(tag: String, throwable: Throwable, params: Map<String, String>) {
        Firebase.analytics.logEvent(tag, params)
        nonFatalReporter.record(throwable)
    }
}
