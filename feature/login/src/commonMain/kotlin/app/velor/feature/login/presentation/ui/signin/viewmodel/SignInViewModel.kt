package app.velor.feature.login.presentation.ui.signin.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.util.isValidEmail
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SignInViewModel(
    analyticSender: AnalyticSender,
    private val signInUseCase: SignInUseCase,
    private val sendPasswordResetUseCase: SendPasswordResetUseCase,
    private val accountNotices: AccountNoticeRepository,
    private val messenger: Messenger<LoginMessage>,
    warmUpServer: WarmUpServerUseCase,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, SignInScreenAnalytic, asyncTaskUtils),
    UiState<SignInUiState>, SignInIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(SignInUiState())
    override val uiState = _uiState.asStateFlow()

    init {
        warmUpServer()
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                val notices = accountNotices.get()
                val notice = when {
                    notices.accountGone -> SignInNotice.AccountGone
                    notices.passwordChanged -> SignInNotice.PasswordChanged
                    notices.passwordMaybeChanged -> SignInNotice.PasswordMaybeChanged
                    notices.pendingEmailChange != null -> SignInNotice.EmailChangePending
                    else -> null
                }
                _uiState.update { it.setNotice(notice) }
            }
        }
    }

    override fun signIn(email: String, password: String) {
        if (_uiState.value.isBusy || !email.isValidEmail() || password.isEmpty()) return
        _uiState.update { it.setLoading(true).setError(null) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> _uiState.update { it.setError(error.toSignInError()) } },
                onCompletion = { _uiState.update { it.setLoading(false) } },
            ) {
                signInUseCase(email, password)
            }
        }
    }

    override fun forgotPassword(email: String) {
        if (_uiState.value.isBusy) return
        if (!email.isValidEmail()) {
            viewModelScope.launch { messenger.show(LoginMessage.EnterEmail) }
            return
        }
        _uiState.update { it.setSendingReset(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> messenger.show(error.toResetFailureMessage()) },
                onCompletion = { _uiState.update { it.setSendingReset(false) } },
            ) {
                sendPasswordResetUseCase(email)
                messenger.show(LoginMessage.ResetSent(email.trim()))
            }
        }
    }

    override fun clearError() {
        if (_uiState.value.error != null) _uiState.update { it.setError(null) }
    }

    private fun Throwable.toSignInError(): SignInError = when (this) {
        is AuthError.InvalidCredentials -> SignInError.InvalidCredentials
        is AuthError.Network -> SignInError.Network
        is AuthError.EndpointNotConfigured -> SignInError.EndpointNotConfigured
        is AuthError.TooManyRequests -> SignInError.TooManyRequests(retryAfterSeconds)
        is AuthError.ServiceUnavailable -> SignInError.ServiceUnavailable
        else -> SignInError.Unknown
    }

    private fun Throwable.toResetFailureMessage() = when (this) {
        is AuthError.Network -> LoginMessage.NetworkError
        is AuthError.ServiceUnavailable -> LoginMessage.ServiceUnavailable
        else -> LoginMessage.UnknownError
    }
}
