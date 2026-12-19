package app.velor.feature.login.presentation.ui.signin.viewmodel

internal data class SignInUiState(
    val isLoading: Boolean = false,
    val error: SignInError? = null,
    val notice: SignInNotice? = null,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    fun setError(error: SignInError?) = copy(error = error)

    fun setNotice(notice: SignInNotice?) = copy(notice = notice)
}
