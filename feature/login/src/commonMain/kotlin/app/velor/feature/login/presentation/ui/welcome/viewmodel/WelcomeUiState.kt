package app.velor.feature.login.presentation.ui.welcome.viewmodel

internal data class WelcomeUiState(
    val showDevServer: Boolean = false,
    val googleAvailable: Boolean = false,
    val googleLoading: Boolean = false,
) {
    fun setShowDevServer(show: Boolean) = copy(showDevServer = show)

    fun setGoogleAvailable(available: Boolean) = copy(googleAvailable = available)

    fun setGoogleLoading(loading: Boolean) = copy(googleLoading = loading)
}
