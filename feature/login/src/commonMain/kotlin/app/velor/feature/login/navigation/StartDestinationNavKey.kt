package app.velor.feature.login.navigation

import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.router.navkey.login.CheckEmailNavKey
import app.velor.core.router.navkey.login.ConsentNavKey
import app.velor.core.router.navkey.login.UnavailableNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navkey.root.RootNavKey

fun StartDestination.toNavKey(): NavKey = when (this) {
    StartDestination.LOGIN -> WelcomeNavKey
    StartDestination.CHECK_EMAIL -> CheckEmailNavKey
    StartDestination.CONSENT -> ConsentNavKey
    StartDestination.HOME -> RootNavKey
    StartDestination.UNAVAILABLE -> UnavailableNavKey
}
