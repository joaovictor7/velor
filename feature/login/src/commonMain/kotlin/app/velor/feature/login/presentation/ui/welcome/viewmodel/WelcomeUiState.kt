package app.velor.feature.login.presentation.ui.welcome.viewmodel

internal data class WelcomeUiState(
    val showDevServer: Boolean = false,
) {
    fun setShowDevServer(show: Boolean) = copy(showDevServer = show)
}
