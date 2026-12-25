package app.velor.feature.profile.presentation.ui.profile.viewmodel

import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthUser

internal enum class ProfileSheet { Name, Email, Password, Reset, Delete }

internal sealed interface ProfileError {
    data object InvalidName : ProfileError
    data object InvalidEmail : ProfileError
    data object SameEmail : ProfileError
    data object WeakPassword : ProfileError
    data object SamePassword : ProfileError
    data object CurrentPasswordIncorrect : ProfileError
    data object PasswordNotSet : ProfileError
    data class TooManyRequests(val retryAfterSeconds: Int?) : ProfileError
    data object Network : ProfileError
    data object EndpointNotConfigured : ProfileError
    data object Unavailable : ProfileError
    data object PasswordChangeUnconfirmed : ProfileError
    data object DeleteUnconfirmed : ProfileError
    data object Unknown : ProfileError
}

internal data class ProfileUiState(
    val loaded: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    val providers: List<AuthProvider> = emptyList(),
    val pendingEmail: String? = null,
    val sheet: ProfileSheet? = null,
    val submitting: Boolean = false,
    val error: ProfileError? = null,
    val deleteConfirmVisible: Boolean = false,
    val exportAvailable: Boolean = false,
    val dataOnDevice: Boolean = true,
) {
    val hasPassword get() = AuthProvider.PASSWORD in providers

    fun withUser(user: AuthUser) = copy(
        loaded = true,
        displayName = user.displayName.orEmpty(),
        email = user.email.orEmpty(),
        emailVerified = user.emailVerified,
        providers = user.providers,
    )

    override fun toString() = "ProfileUiState"
}
