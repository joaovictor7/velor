package app.velor.feature.login.analytic.screen

import app.velor.feature.login.analytic.LoginModuleAnalytic

internal object UnavailableScreenAnalytic : LoginModuleAnalytic() {
    private const val SCREEN = "unavailable"
    override val screen = SCREEN
}
