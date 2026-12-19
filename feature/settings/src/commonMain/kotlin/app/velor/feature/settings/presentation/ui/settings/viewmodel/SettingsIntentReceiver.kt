package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.domain.enums.Theme
import app.velor.core.ui.interfaces.IntentReceiver

internal interface SettingsIntentReceiver : IntentReceiver<SettingsIntentReceiver> {
    fun setTheme(theme: Theme)
    fun setHideValues(hidden: Boolean)
    fun openDevServer()
    fun requestSignOut()
    fun dismissSignOut()
    fun confirmSignOut()
}
