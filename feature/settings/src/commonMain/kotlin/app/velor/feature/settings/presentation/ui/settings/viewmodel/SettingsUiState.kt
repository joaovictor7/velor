package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.router.model.SettingsEntry
import app.velor.core.domain.enums.Theme
import app.velor.feature.settings.navigation.DATA_EXCHANGE_FIRST_ORDER
import app.velor.feature.settings.presentation.model.SignOutPrompt
import app.velor.feature.settings.presentation.model.SyncStatusUi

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
    val sync: SyncStatusUi? = null,
    val signOutPrompt: SignOutPrompt? = null,
    val dataOnDevice: Boolean = true,
) {
    val entriesBeforePreferences get() = entries.filter { it.order < DATA_EXCHANGE_FIRST_ORDER }
    val entriesAfterPreferences get() = entries.filter { it.order >= DATA_EXCHANGE_FIRST_ORDER }

    fun setPreferences(theme: Theme, hideValues: Boolean) =
        copy(preferencesLoaded = true, theme = theme, hideValues = hideValues)

    fun setSignOutConfirmVisible(visible: Boolean) = copy(signOutConfirmVisible = visible)

    fun setSigningOut(signingOut: Boolean) = copy(isSigningOut = signingOut)
}
