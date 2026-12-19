package app.velor.feature.profile.presentation.ui.profile.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.DeleteUserAccountUseCase
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.util.passwordRequirements
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.PendingEmailChange
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.util.isValidDisplayName
import app.velor.core.domain.util.isValidEmail
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.settings.ExportDataNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.profile.analytic.screen.ProfileScreenAnalytic
import app.velor.feature.profile.presentation.message.ProfileMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ProfileViewModel(
    private val analyticSender: AnalyticSender,
    private val authRepository: AuthRepository,
    private val accounts: AccountRepository,
    private val notices: AccountNoticeRepository,
    private val sendPasswordReset: SendPasswordResetUseCase,
    private val deleteUserAccount: DeleteUserAccountUseCase,
    private val messenger: Messenger<ProfileMessage>,
    exportAvailable: Boolean,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<ProfileUiState>, UiEvent<ProfileUiEvent>, ProfileIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(ProfileUiState(exportAvailable = exportAvailable))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<ProfileUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        observeUser()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(ProfileScreenAnalytic))
            }
        }
    }

    override fun openSheet(sheet: ProfileSheet) {
        _uiState.update {
            val needsPassword = sheet != ProfileSheet.Name && sheet != ProfileSheet.Delete
            val allowed = it.loaded && !it.submitting && (!needsPassword || it.hasPassword)
            if (allowed) it.copy(sheet = sheet, error = null, deleteConfirmVisible = false) else it
        }
    }

    override fun closeSheet() {
        _uiState.update {
            if (it.submitting) it else it.copy(sheet = null, error = null, deleteConfirmVisible = false)
        }
    }

    override fun clearError() {
        _uiState.update { if (it.error == null) it else it.copy(error = null) }
    }

    override fun saveName(name: String) {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Name || state.submitting) return
        val value = name.trim()
        when {
            !value.isValidDisplayName() -> fail(ProfileError.InvalidName)
            value == state.displayName -> closeSheet()
            else -> submit(ProfileSheet.Name, FailureKind.General) {
                accounts.updateDisplayName(value)
                messenger.show(ProfileMessage.NameChanged)
            }
        }
    }

    override fun submitEmail(newEmail: String, currentPassword: String) {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Email || state.submitting || currentPassword.isEmpty()) return
        val email = newEmail.trim()
        when {
            !email.isValidEmail() -> fail(ProfileError.InvalidEmail)
            email.equals(state.email, ignoreCase = true) -> fail(ProfileError.SameEmail)
            else -> submit(ProfileSheet.Email, FailureKind.General) {
                accounts.changeEmail(email, currentPassword)
                currentUserId()?.let { notices.savePendingEmailChange(PendingEmailChange(it, email)) }
                reloadPending()
                messenger.show(ProfileMessage.EmailRequested)
            }
        }
    }

    override fun submitPassword(currentPassword: String, newPassword: String) {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Password || state.submitting || currentPassword.isEmpty()) return
        when {
            !passwordRequirements(newPassword).allMet || newPassword.length > MAX_PASSWORD_LENGTH ->
                fail(ProfileError.WeakPassword)
            newPassword == currentPassword -> fail(ProfileError.SamePassword)
            else -> submit(ProfileSheet.Password, FailureKind.Password) {
                accounts.changePassword(currentPassword, newPassword)
                messenger.show(ProfileMessage.PasswordChanged)
            }
        }
    }

    override fun submitReset() {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Reset || state.submitting || state.email.isEmpty()) return
        submit(ProfileSheet.Reset, FailureKind.General) {
            sendPasswordReset(state.email)
            messenger.show(ProfileMessage.ResetSent)
        }
    }

    override fun submitDelete(currentPassword: String?) {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Delete || state.submitting) return
        if (state.hasPassword) {
            if (currentPassword.isNullOrEmpty()) return
            submit(ProfileSheet.Delete, FailureKind.Delete) { deleteUserAccount(currentPassword) }
        } else {
            _uiState.update { it.copy(deleteConfirmVisible = true) }
        }
    }

    override fun confirmDelete() {
        val state = _uiState.value
        if (state.sheet != ProfileSheet.Delete || state.hasPassword || !state.deleteConfirmVisible) return
        submit(ProfileSheet.Delete, FailureKind.Delete) { deleteUserAccount(null) }
    }

    override fun dismissDeleteConfirm() {
        _uiState.update { if (it.submitting) it else it.copy(deleteConfirmVisible = false) }
    }

    override fun dismissPendingEmail() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                notices.clearPendingEmailChange()
                reloadPending()
            }
        }
    }

    override fun openExport() {
        val state = _uiState.value
        if (!state.exportAvailable || state.submitting) return
        _uiState.update { it.copy(sheet = null, error = null, deleteConfirmVisible = false) }
        _uiEvent.emitEvent(ProfileUiEvent.NavigateTo(NavigationModel(ExportDataNavKey)))
    }

    private fun fail(error: ProfileError) {
        _uiState.update { it.copy(error = error) }
    }

    private fun submit(sheet: ProfileSheet, kind: FailureKind, block: suspend () -> Unit) {
        var started = false
        _uiState.update {
            started = it.sheet == sheet && !it.submitting
            if (started) it.copy(submitting = true, error = null, deleteConfirmVisible = false) else it
        }
        if (!started) return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { error ->
                    if (error !is AuthError.AccountNotFound) {
                        _uiState.update { it.copy(error = error.toProfileError(kind)) }
                    }
                },
                onCompletion = { _uiState.update { it.copy(submitting = false) } },
            ) {
                block()
                _uiState.update { it.copy(sheet = null, error = null) }
            }
        }
    }

    private fun observeUser() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                reloadPending()
                authRepository.authState.collect { state ->
                    (state as? AuthState.SignedIn)?.let { signedIn -> _uiState.update { it.withUser(signedIn.user) } }
                }
            }
        }
    }

    private fun currentUserId() = (authRepository.authState.value as? AuthState.SignedIn)?.user?.userId

    private suspend fun reloadPending() {
        val userId = currentUserId()
        val pending = notices.get().pendingEmailChange?.takeIf { it.userId == userId }
        _uiState.update { it.copy(pendingEmail = pending?.newEmail) }
    }

    private companion object {
        const val MAX_PASSWORD_LENGTH = 256
    }

    private enum class FailureKind { General, Password, Delete }

    private fun Throwable.toProfileError(kind: FailureKind): ProfileError = when (this) {
        is AuthError.CurrentPasswordIncorrect -> ProfileError.CurrentPasswordIncorrect
        is AuthError.PasswordNotSet -> ProfileError.PasswordNotSet
        is AuthError.WeakPassword -> ProfileError.WeakPassword
        is AuthError.TooManyRequests -> ProfileError.TooManyRequests(retryAfterSeconds)
        is AuthError.EndpointNotConfigured -> ProfileError.EndpointNotConfigured
        else -> when (kind) {
            FailureKind.Password -> ProfileError.PasswordChangeUnconfirmed
            FailureKind.Delete -> ProfileError.DeleteUnconfirmed
            FailureKind.General -> when (this) {
                is AuthError.Network -> ProfileError.Network
                is AuthError.ServiceUnavailable -> ProfileError.Unavailable
                else -> ProfileError.Unknown
            }
        }
    }
}
