package app.velor.core.analytic.event

import app.velor.core.analytic.screen.ScreenAnalytic

open class ErrorAnalyticEvent(
    val error: Throwable,
    screenAnalytic: ScreenAnalytic = object : ScreenAnalytic {
        override val feature = "no feature"
        override val screen = null
    }
) : AnalyticEvent, ScreenAnalytic by screenAnalytic {
    final override val tag = "error"
    final override val params = mapOf(
        "message" to (error.sanitizedForReport().message ?: "No error message")
    )
}
