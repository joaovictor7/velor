package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

internal data class SignUpPasswordUiState(
    val isLoading: Boolean = false,
    val error: SignUpPasswordError? = null,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    fun setError(error: SignUpPasswordError?) = copy(error = error)
}
