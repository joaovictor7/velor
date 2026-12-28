package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.usecase.SignUpUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignUpPasswordScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import app.velor.feature.login.presentation.message.toFormMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SignUpPasswordViewModel(
    analyticSender: AnalyticSender,
    private val signUpUseCase: SignUpUseCase,
    legalDocumentsProvider: LegalDocumentsProvider,
    private val messenger: Messenger<LoginMessage>,
    warmUpServer: WarmUpServerUseCase,
    private val keepSignedInRepository: KeepSignedInRepository,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, SignUpPasswordScreenAnalytic, asyncTaskUtils),
    UiState<SignUpPasswordUiState>, UiEvent<SignUpPasswordUiEvent>, SignUpPasswordIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        SignUpPasswordUiState(
            termsUrl = legalDocumentsProvider.documents.termsUrl,
            privacyUrl = legalDocumentsProvider.documents.privacyUrl,
            keepSignedInAvailable = keepSignedInRepository.isAvailable,
        )
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SignUpPasswordUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        warmUpServer()
        viewModelScope.launch {
            keepSignedInRepository.keepSignedIn.collect { keep -> _uiState.update { it.setKeepSignedIn(keep) } }
        }
        viewModelScope.launch {
            keepSignedInRepository.isLocked.collect { locked -> _uiState.update { it.setKeepSignedInLocked(locked) } }
        }
    }

    override fun signUp(displayName: String, email: String, password: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.setLoading(true).setError(null) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error ->
                    val fieldError = error.toSignUpError()
                    if (fieldError != null) {
                        _uiState.update { it.setError(fieldError) }
                    } else {
                        messenger.show(error.toFormMessage())
                    }
                },
                onCompletion = { _uiState.update { it.setLoading(false) } },
            ) {
                signUpUseCase(displayName, email, password)
            }
        }
    }

    override fun setKeepSignedIn(keep: Boolean) {
        keepSignedInRepository.setKeepSignedIn(keep)
    }

    override fun clearError() {
        if (_uiState.value.error != null) _uiState.update { it.setError(null) }
    }

    override fun openSignIn() {
        _uiEvent.emitEvent(
            SignUpPasswordUiEvent.NavigateTo(NavigationModel(SignInNavKey, NavigationMode.REMOVE_CURRENT_SCREEN))
        )
    }

    private fun Throwable.toSignUpError(): SignUpPasswordError? = when (this) {
        is AuthError.EmailAlreadyInUse -> SignUpPasswordError.EmailAlreadyInUse
        is AuthError.WeakPassword -> SignUpPasswordError.WeakPassword
        else -> null
    }
}
