package app.velor.core.analytic.datasource

internal actual fun createNonFatalReporter(): NonFatalReporter = CrashlyticsNonFatalReporter()
