package app.velor.feature.root.presentation.ui.root.viewmodel

import app.velor.core.router.enums.RootTabSlot
import app.velor.core.ui.interfaces.Intent

internal sealed interface RootIntent : Intent<RootIntentReceiver> {
    data class TabSelected(private val slot: RootTabSlot) : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.tabSelected(slot)
        }
    }

    data object RetryDatabase : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.retryDatabase()
        }
    }

    data object RequestRecoverDatabase : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.requestRecoverDatabase()
        }
    }

    data object DismissRecoverDatabase : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.dismissRecoverDatabase()
        }
    }

    data object ConfirmRecoverDatabase : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.confirmRecoverDatabase()
        }
    }

    data object Resumed : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.resumed()
        }
    }

    data object SignOut : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.signOut()
        }
    }
}
