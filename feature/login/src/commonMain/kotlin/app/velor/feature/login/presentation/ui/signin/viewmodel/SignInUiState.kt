package app.velor.feature.login.presentation.ui.signin.viewmodel

internal data class SignInUiState(
    val isLoading: Boolean = false,
    val error: SignInError? = null,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    fun setError(error: SignInError?) = copy(error = error)
}
