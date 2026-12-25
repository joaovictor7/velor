package app.velor.feature.login.presentation.ui.signin.viewmodel

internal data class SignInUiState(
    val isLoading: Boolean = false,
    val isSendingReset: Boolean = false,
    val error: SignInError? = null,
    val notice: SignInNotice? = null,
    val unsentChanges: Int = 0,
    val dataOnDevice: Boolean = true,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    val isBusy get() = isLoading || isSendingReset

    fun setSendingReset(sending: Boolean) = copy(isSendingReset = sending)

    fun setError(error: SignInError?) = copy(error = error)

    fun setNotice(notice: SignInNotice?) = copy(notice = notice)

    fun setUnsentChanges(count: Int) = copy(unsentChanges = count)
}
