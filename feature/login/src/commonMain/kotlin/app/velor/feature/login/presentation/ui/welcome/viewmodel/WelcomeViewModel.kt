package app.velor.feature.login.presentation.ui.welcome.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.usecase.SignInWithGoogleUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.auth.usecase.GoogleSignInOutcome
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.provider.GoogleCredentialRequester
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import app.velor.feature.login.presentation.message.LoginMessage
import app.velor.feature.login.presentation.message.toCommonMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class WelcomeViewModel(
    analyticSender: AnalyticSender,
    bffEndpointRepository: BffEndpointRepository,
    googleSignInSupport: GoogleSignInSupport,
    legalDocumentsProvider: LegalDocumentsProvider,
    accountNotices: AccountNoticeRepository,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val messenger: Messenger<LoginMessage>,
    warmUpServer: WarmUpServerUseCase,
    private val keepSignedInRepository: KeepSignedInRepository,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, WelcomeScreenAnalytic, asyncTaskUtils),
    UiState<WelcomeUiState>, UiEvent<WelcomeUiEvent>, WelcomeIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        WelcomeUiState()
            .setShowDevServer(bffEndpointRepository.isOverrideAllowed)
            .setGoogleAvailable(googleSignInSupport.isAvailable)
            .setGoogleNonce(signInWithGoogleUseCase.newNonce())
            .setLegalUrls(legalDocumentsProvider.documents.termsUrl, legalDocumentsProvider.documents.privacyUrl)
            .setKeepSignedInAvailable(keepSignedInRepository.isAvailable)
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<WelcomeUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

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
                val unsent = accountNotices.get().unsentChanges
                _uiState.update { it.setUnsentChanges(unsent) }
            }
        }
    }

    override fun setKeepSignedIn(keep: Boolean) {
        keepSignedInRepository.setKeepSignedIn(keep)
    }

    override fun openSignIn() {
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(SignInNavKey)))
    }

    override fun openSignUp() {
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(SignUpNameNavKey)))
    }

    override fun openDevServer() {
        if (!_uiState.value.showDevServer) return
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(DevServerNavKey)))
    }

    override fun signInWithGoogle(requester: GoogleCredentialRequester) {
        launchGoogleSignIn { signInWithGoogleUseCase(requester) }
    }

    override fun completeGoogleSignIn(credential: GoogleCredentialResult) {
        launchGoogleSignIn { signInWithGoogleUseCase.complete(credential) }
    }

    private fun launchGoogleSignIn(attempt: suspend () -> GoogleSignInOutcome) {
        var started = false
        _uiState.update { state ->
            started = state.googleAvailable && !state.googleLoading
            if (started) state.setGoogleLoading(true) else state
        }
        if (!started) return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error -> messenger.show(error.toGoogleMessage()) },
                onCompletion = {
                    _uiState.update { it.setGoogleLoading(false).setGoogleNonce(signInWithGoogleUseCase.newNonce()) }
                },
            ) {
                val _ = attempt()
            }
        }
    }

    private fun Throwable.toGoogleMessage(): LoginMessage = when (this) {
        is AuthError.NoGoogleAccount -> LoginMessage.GoogleNoAccount
        is AuthError.AccountExistsWithOtherProvider -> LoginMessage.GoogleAccountExists
        is AuthError.GoogleSignInUnavailable -> LoginMessage.GoogleUnavailable
        else -> toCommonMessage() ?: LoginMessage.GoogleFailed
    }
}
