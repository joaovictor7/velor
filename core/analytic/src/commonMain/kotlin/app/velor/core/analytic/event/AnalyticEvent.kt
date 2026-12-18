package app.velor.core.analytic.event

import app.velor.core.analytic.screen.ScreenAnalytic

interface AnalyticEvent : ScreenAnalytic {
    val tag: String
    val params: Map<String, *>
}