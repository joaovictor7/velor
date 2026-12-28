package app.velor.feature.login.presentation.ui.signin.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.domain.util.isValidEmail
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import app.velor.feature.login.presentation.message.toFormMessage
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
    private val keepSignedInRepository: KeepSignedInRepository,
    asyncTaskUtils: AsyncTaskUtils,
    dataOnDevice: Boolean = true,
) : LoginBaseViewModel(analyticSender, SignInScreenAnalytic, asyncTaskUtils),
    UiState<SignInUiState>, SignInIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        SignInUiState(dataOnDevice = dataOnDevice, keepSignedInAvailable = keepSignedInRepository.isAvailable),
    )
    override val uiState = _uiState.asStateFlow()

    init {
        warmUpServer()
        viewModelScope.launch {
            keepSignedInRepository.keepSignedIn.collect { keep -> _uiState.update { it.setKeepSignedIn(keep) } }
        }
        viewModelScope.launch {
            keepSignedInRepository.isLocked.collect { locked -> _uiState.update { it.setKeepSignedInLocked(locked) } }
        }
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
                _uiState.update { it.setNotice(notice).setUnsentChanges(notices.unsentChanges) }
            }
        }
    }

    override fun signIn(email: String, password: String) {
        if (_uiState.value.isBusy || !email.isValidEmail() || password.isEmpty()) return
        _uiState.update { it.setLoading(true).setError(null) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error ->
                    if (error is AuthError.InvalidCredentials) {
                        _uiState.update { it.setError(SignInError.InvalidCredentials) }
                    } else {
                        messenger.show(error.toFormMessage())
                    }
                },
                onCompletion = { _uiState.update { it.setLoading(false) } },
            ) {
                signInUseCase(email, password)
            }
        }
    }

    override fun forgotPassword(email: String) {
        if (_uiState.value.isBusy) return
        clearError()
        if (!email.isValidEmail()) {
            viewModelScope.launch { messenger.show(LoginMessage.EnterEmail) }
            return
        }
        _uiState.update { it.setSendingReset(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> messenger.show(error.toFormMessage()) },
                onCompletion = { _uiState.update { it.setSendingReset(false) } },
            ) {
                sendPasswordResetUseCase(email)
                messenger.show(LoginMessage.ResetSent(email.trim()))
            }
        }
    }

    override fun setKeepSignedIn(keep: Boolean) {
        keepSignedInRepository.setKeepSignedIn(keep)
    }

    override fun clearError() {
        if (_uiState.value.error != null) _uiState.update { it.setError(null) }
    }
}
