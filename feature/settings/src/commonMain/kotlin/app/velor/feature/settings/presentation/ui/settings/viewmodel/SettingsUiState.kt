package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.router.model.SettingsEntry
import app.velor.core.domain.enums.Theme

internal data class SettingsUiState(
    val preferencesLoaded: Boolean = false,
    val theme: Theme = Theme.AUTO,
    val hideValues: Boolean = false,
    val principalCurrencyAvailable: Boolean = false,
    val principalCurrency: String? = null,
    val currencySheetVisible: Boolean = false,
    val versionName: String = "",
    val versionCode: Int = 0,
    val showDevServer: Boolean = false,
    val signOutConfirmVisible: Boolean = false,
    val isSigningOut: Boolean = false,
    val entries: List<SettingsEntry> = emptyList(),
) {
    fun setPreferences(theme: Theme, hideValues: Boolean) =
        copy(preferencesLoaded = true, theme = theme, hideValues = hideValues)

    fun setSignOutConfirmVisible(visible: Boolean) = copy(signOutConfirmVisible = visible)

    fun setSigningOut(signingOut: Boolean) = copy(isSigningOut = signingOut)
}
