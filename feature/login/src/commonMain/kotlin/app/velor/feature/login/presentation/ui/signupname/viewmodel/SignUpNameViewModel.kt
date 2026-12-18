package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpPasswordNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignUpNameScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.util.isValidDisplayName
import app.velor.feature.login.presentation.util.isValidEmail
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

internal class SignUpNameViewModel(
    analyticSender: AnalyticSender,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, SignUpNameScreenAnalytic, asyncTaskUtils),
    UiEvent<SignUpNameUiEvent>, SignUpNameIntentReceiver {

    override val intentReceiver = this

    private val _uiEvent = MutableSharedFlow<SignUpNameUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    override fun continueToPassword(displayName: String, email: String) {
        if (!displayName.isValidDisplayName() || !email.isValidEmail()) return
        _uiEvent.emitEvent(
            SignUpNameUiEvent.NavigateTo(NavigationModel(SignUpPasswordNavKey(displayName.trim(), email.trim())))
        )
    }

    override fun openSignIn() {
        _uiEvent.emitEvent(
            SignUpNameUiEvent.NavigateTo(NavigationModel(SignInNavKey, NavigationMode.REMOVE_CURRENT_SCREEN))
        )
    }
}
