package app.velor.feature.login.presentation.ui.devserver.viewmodel

internal data class DevServerUiState(
    val currentUrl: String = "",
    val isOverridden: Boolean = false,
    val isBusy: Boolean = false,
    val result: DevServerResult? = null,
) {
    fun setCurrent(url: String, overridden: Boolean) = copy(currentUrl = url, isOverridden = overridden)

    fun setBusy(busy: Boolean) = copy(isBusy = busy)

    fun setResult(result: DevServerResult?) = copy(result = result)
}
