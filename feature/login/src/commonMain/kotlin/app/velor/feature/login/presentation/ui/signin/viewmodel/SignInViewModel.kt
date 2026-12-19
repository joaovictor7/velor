package app.velor.feature.login.presentation.ui.signin.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.util.isValidEmail
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_toast_enter_email
import app.velor.feature.login.resources.login_toast_network_error
import app.velor.feature.login.resources.login_toast_reset_sent
import app.velor.feature.login.resources.login_toast_unknown_error
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SignInViewModel(
    analyticSender: AnalyticSender,
    private val signInUseCase: SignInUseCase,
    private val sendPasswordResetUseCase: SendPasswordResetUseCase,
    private val accountNotices: AccountNoticeRepository,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, SignInScreenAnalytic, asyncTaskUtils),
    UiState<SignInUiState>, UiEvent<SignInUiEvent>, SignInIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(SignInUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SignInUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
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
        if (_uiState.value.isLoading || !email.isValidEmail() || password.isEmpty()) return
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
        if (!email.isValidEmail()) {
            _uiEvent.emitEvent(SignInUiEvent.ShowToast(Res.string.login_toast_enter_email))
            return
        }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> _uiEvent.emit(error.toResetFailureToast()) },
            ) {
                sendPasswordResetUseCase(email)
                _uiEvent.emit(SignInUiEvent.ShowToast(Res.string.login_toast_reset_sent, listOf(email.trim())))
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
        else -> SignInError.Unknown
    }

    private fun Throwable.toResetFailureToast() = SignInUiEvent.ShowToast(
        message = if (this is AuthError.Network) {
            Res.string.login_toast_network_error
        } else {
            Res.string.login_toast_unknown_error
        },
        kind = ToastKind.Error,
    )
}
