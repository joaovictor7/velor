package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.root.presentation.enums.NavigationFeature

internal sealed interface RootIntent : Intent<RootIntentReceiver> {
    data class NavigateToFeature(private val navigationFeature: NavigationFeature) : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.navigateToFeature(navigationFeature)
        }
    }

    data class CurrentScreenObservable(private val currentScreen: NavKey?) : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.currentScreenObservable(currentScreen)
        }
    }

    data object SignOut : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.signOut()
        }
    }

    data object BackHandler : RootIntent {
        override fun execute(intentReceiver: RootIntentReceiver) {
            intentReceiver.backHandler()
        }
    }
}
