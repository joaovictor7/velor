package app.velor.feature.login.presentation.ui.consent.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.AcceptConsentsUseCase
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.ConsentScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val GOOGLE_GLYPH = "G"

internal class ConsentViewModel(
    analyticSender: AnalyticSender,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val acceptConsentsUseCase: AcceptConsentsUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val invalidateSessionUseCase: InvalidateSessionUseCase,
    private val legalDocumentsProvider: LegalDocumentsProvider,
    private val messenger: Messenger<LoginMessage>,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, ConsentScreenAnalytic, asyncTaskUtils),
    UiState<ConsentUiState>, ConsentIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(ConsentUiState())
    override val uiState = _uiState.asStateFlow()

    init {
        observeUser()
    }

    override fun accept() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.setAccepting(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> handleFailure(error) },
                onCompletion = { _uiState.update { it.setAccepting(false) } },
            ) {
                acceptConsentsUseCase()
            }
        }
    }

    override fun cancel() {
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

    private fun observeUser() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = observeAuthStateUseCase()) { state ->
                val user = (state as? AuthState.SignedIn)?.user ?: return@runFlowTask
                val email = user.email.orEmpty()
                val name = user.displayName?.takeIf { it.isNotBlank() } ?: email
                _uiState.update { it.setIdentity(user.glyph(name), name, email) }
                val pending = user.consent?.pending.orEmpty()
                if (pending.isNotEmpty()) {
                    val legal = legalDocumentsProvider.documents
                    val rows = pending.map { item -> ConsentDocumentRow(item.document, legal.url(item.document)) }
                    _uiState.update { it.setDocuments(rows) }
                }
            }
        }
    }

    private fun AuthUser.glyph(name: String) =
        if (AuthProvider.GOOGLE in providers) GOOGLE_GLYPH else name.trim().take(1).uppercase()

    private suspend fun handleFailure(error: Throwable) {
        val message = when (error) {
            is AuthError.InvalidSession -> {
                invalidateSessionUseCase()
                return
            }
            is AuthError.ConsentVersionMismatch -> LoginMessage.ConsentOutdated
            is AuthError.TooManyRequests ->
                error.retryAfterSeconds?.let { LoginMessage.TooManyRequestsWait(it) } ?: LoginMessage.TooManyRequests
            is AuthError.Network -> LoginMessage.NetworkError
            else -> LoginMessage.UnknownError
        }
        messenger.show(message)
    }
}
