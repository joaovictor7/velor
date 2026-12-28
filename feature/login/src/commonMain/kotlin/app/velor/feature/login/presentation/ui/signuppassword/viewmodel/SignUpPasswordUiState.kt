package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

internal data class SignUpPasswordUiState(
    val isLoading: Boolean = false,
    val error: SignUpPasswordError? = null,
    val termsUrl: String? = null,
    val privacyUrl: String? = null,
    val keepSignedInAvailable: Boolean = false,
    val keepSignedIn: Boolean = false,
    val keepSignedInLocked: Boolean = false,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    fun setError(error: SignUpPasswordError?) = copy(error = error)

    fun setKeepSignedIn(keep: Boolean) = copy(keepSignedIn = keep)

    fun setKeepSignedInLocked(locked: Boolean) = copy(keepSignedInLocked = locked)
}
