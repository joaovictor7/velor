package app.velor.feature.login.analytic.screen

import app.velor.feature.login.analytic.LoginModuleAnalytic

internal object SignInScreenAnalytic : LoginModuleAnalytic() {
    private const val SCREEN = "sign_in"
    override val screen = SCREEN
}
