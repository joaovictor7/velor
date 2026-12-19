package app.velor.core.analytic.event

internal actual fun Throwable.copyStackTo(target: SanitizedException) {
    target.stackTrace = stackTrace
}
