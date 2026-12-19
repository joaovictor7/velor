package app.velor.feature.root.analytic.event

import app.velor.core.analytic.event.AnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.feature.root.analytic.screen.RootScreenAnalytic

internal sealed class RootEventAnalytic : AnalyticEvent, ScreenAnalytic by RootScreenAnalytic {
    data class NavigateToTab(private val tabName: String) : RootEventAnalytic() {
        override val tag = "navigate_to_tab"
        override val params: Map<String, Any> = mapOf("tab_name" to tabName.lowercase())
    }
}
