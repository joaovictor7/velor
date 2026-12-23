package app.velor.feature.login.analytic.screen

import app.velor.feature.login.analytic.LoginModuleAnalytic

internal object DevServerScreenAnalytic : LoginModuleAnalytic() {
    private const val SCREEN = "dev_server"
    override val screen = SCREEN
}
