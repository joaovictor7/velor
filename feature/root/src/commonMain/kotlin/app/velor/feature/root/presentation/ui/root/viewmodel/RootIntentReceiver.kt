package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.ui.interfaces.IntentReceiver
import app.velor.feature.root.presentation.enums.NavigationFeature

internal interface RootIntentReceiver : IntentReceiver<RootIntentReceiver> {
    fun navigateToFeature(navigationFeature: NavigationFeature)
    fun backHandler()
    fun signOut()
    fun currentScreenObservable(currentRoute: NavKey?)
}
