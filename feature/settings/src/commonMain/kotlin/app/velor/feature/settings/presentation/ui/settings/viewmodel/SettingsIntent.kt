package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.domain.enums.Theme
import app.velor.core.ui.interfaces.Intent
import androidx.navigation3.runtime.NavKey

internal sealed interface SettingsIntent : Intent<SettingsIntentReceiver> {
    data class SetTheme(private val theme: Theme) : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.setTheme(theme)
        }
    }

    data class SetHideValues(private val hidden: Boolean) : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.setHideValues(hidden)
        }
    }

    data class SetCurrencySheetVisible(private val visible: Boolean) : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.setCurrencySheetVisible(visible)
        }
    }

    data class SelectPrincipalCurrency(private val currency: String) : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.selectPrincipalCurrency(currency)
        }
    }

    data class OpenEntry(private val navKey: NavKey) : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.openEntry(navKey)
        }
    }

    data object OpenSync : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.openSync()
        }
    }

    data object OpenNotifications : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.openNotifications()
        }
    }

    data object OpenDevServer : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.openDevServer()
        }
    }

    data object RequestSignOut : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.requestSignOut()
        }
    }

    data object DismissSignOut : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.dismissSignOut()
        }
    }

    data object SyncAndSignOut : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.syncAndSignOut()
        }
    }

    data object SignOutAnyway : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.signOutAnyway()
        }
    }

    data object ConfirmSignOut : SettingsIntent {
        override fun execute(intentReceiver: SettingsIntentReceiver) {
            intentReceiver.confirmSignOut()
        }
    }
}
