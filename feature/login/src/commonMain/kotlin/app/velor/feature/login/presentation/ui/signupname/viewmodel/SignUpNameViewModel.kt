package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.domain.util.isValidDisplayName
import app.velor.core.domain.util.isValidEmail
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.SignUpPasswordNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignUpNameScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

internal class SignUpNameViewModel(
    analyticSender: AnalyticSender,
    warmUpServer: WarmUpServerUseCase,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, SignUpNameScreenAnalytic, asyncTaskUtils),
    UiEvent<SignUpNameUiEvent>, SignUpNameIntentReceiver {

    override val intentReceiver = this

    private val _uiEvent = MutableSharedFlow<SignUpNameUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        warmUpServer()
    }

    override fun continueToPassword(displayName: String, email: String) {
        if (!displayName.isValidDisplayName() || !email.isValidEmail()) return
        _uiEvent.emitEvent(
            SignUpNameUiEvent.NavigateTo(NavigationModel(SignUpPasswordNavKey(displayName.trim(), email.trim())))
        )
    }
}
