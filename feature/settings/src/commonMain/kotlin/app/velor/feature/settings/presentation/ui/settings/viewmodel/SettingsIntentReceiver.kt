package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.domain.enums.Theme
import app.velor.core.ui.interfaces.IntentReceiver
import androidx.navigation3.runtime.NavKey

internal interface SettingsIntentReceiver : IntentReceiver<SettingsIntentReceiver> {
    fun setTheme(theme: Theme)
    fun setHideValues(hidden: Boolean)
    fun setCurrencySheetVisible(visible: Boolean)
    fun selectPrincipalCurrency(currency: String)
    fun openDevServer()
    fun openNotifications()
    fun openSync()
    fun openEntry(navKey: NavKey)
    fun requestSignOut()
    fun dismissSignOut()
    fun confirmSignOut()
    fun syncAndSignOut()
    fun signOutAnyway()
}
