package app.velor.feature.login.presentation.ui.checkemail.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.ConfirmEmailVerifiedUseCase
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResendEmailVerificationUseCase
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.CheckEmailScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

internal class CheckEmailViewModel(
    analyticSender: AnalyticSender,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val confirmEmailVerifiedUseCase: ConfirmEmailVerifiedUseCase,
    private val resendEmailVerificationUseCase: ResendEmailVerificationUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val invalidateSessionUseCase: InvalidateSessionUseCase,
    private val syncAccountBestEffortUseCase: SyncAccountBestEffortUseCase,
    private val messenger: Messenger<LoginMessage>,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, CheckEmailScreenAnalytic, asyncTaskUtils),
    UiState<CheckEmailUiState>, CheckEmailIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(CheckEmailUiState())
    override val uiState = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        observeEmail()
    }

    override fun confirm() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.setConfirming(true).setNotVerifiedNote(false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> handleFailure(error, restartsCooldown = false) },
                onCompletion = { _uiState.update { it.setConfirming(false) } },
            ) {
                if (confirmEmailVerifiedUseCase()) {
                    syncAccountBestEffortUseCase()
                } else {
                    _uiState.update { it.setNotVerifiedNote(true) }
                }
            }
        }
    }

    override fun resend() {
        val state = _uiState.value
        if (state.isBusy || state.resendSeconds > 0) return
        _uiState.update { it.setResending(true).setNotVerifiedNote(false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> handleFailure(error) },
                onCompletion = { _uiState.update { it.setResending(false) } },
            ) {
                resendEmailVerificationUseCase()
                startCountdown(RESEND_COOLDOWN_SECONDS)
                messenger.show(LoginMessage.VerificationResent(_uiState.value.email))
            }
        }
    }

    override fun useOtherEmail() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.setLeaving(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onCompletion = { _uiState.update { it.setLeaving(false) } },
            ) {
                signOutUseCase()
            }
        }
    }

    private fun observeEmail() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = observeAuthStateUseCase()) { state ->
                val email = (state as? AuthState.SignedIn)?.user?.email
                if (email != null) _uiState.update { it.setEmail(email) }
            }
        }
    }

    private fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        _uiState.update { it.setResendSeconds(seconds) }
        countdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1.seconds)
                remaining--
                _uiState.update { it.setResendSeconds(remaining) }
            }
        }
    }

    private suspend fun handleFailure(error: Throwable, restartsCooldown: Boolean = true) {
        val message = when (error) {
            is AuthError.InvalidSession -> {
                invalidateSessionUseCase()
                return
            }
            is AuthError.TooManyRequests -> {
                val seconds = error.retryAfterSeconds
                if (restartsCooldown) startCountdown(seconds ?: RESEND_COOLDOWN_SECONDS)
                if (seconds != null) LoginMessage.TooManyRequestsWait(seconds) else LoginMessage.TooManyRequests
            }
            is AuthError.Network -> LoginMessage.NetworkError
            is AuthError.ServiceUnavailable -> LoginMessage.ServiceUnavailable
            else -> LoginMessage.UnknownError
        }
        messenger.show(message)
    }
}
