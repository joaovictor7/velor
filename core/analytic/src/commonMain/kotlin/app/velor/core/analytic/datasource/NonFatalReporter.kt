package app.velor.core.analytic.datasource

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.crashlytics.crashlytics

internal fun interface NonFatalReporter {
    fun record(throwable: Throwable)
}

internal object NoOpNonFatalReporter : NonFatalReporter {
    override fun record(throwable: Throwable) = Unit
}

internal class CrashlyticsNonFatalReporter : NonFatalReporter {
    override fun record(throwable: Throwable) {
        Firebase.crashlytics.recordException(throwable)
    }
}

internal expect fun createNonFatalReporter(): NonFatalReporter
