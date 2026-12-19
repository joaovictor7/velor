package app.velor.feature.login.presentation.ui.unavailable.viewmodel

internal data class UnavailableUiState(
    val showDevServer: Boolean = false,
    val isLoading: Boolean = false,
    val retryFailed: Boolean = false,
) {
    fun setLoading(loading: Boolean) = copy(isLoading = loading)

    fun setRetryFailed(failed: Boolean) = copy(retryFailed = failed)
}
