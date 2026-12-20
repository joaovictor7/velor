package app.velor.feature.root.presentation.ui.root.viewmodel

import app.velor.core.router.enums.RootTabSlot
import app.velor.core.ui.interfaces.IntentReceiver

internal interface RootIntentReceiver : IntentReceiver<RootIntentReceiver> {
    fun tabSelected(slot: RootTabSlot)
    fun retryDatabase()
    fun requestRecoverDatabase()
    fun dismissRecoverDatabase()
    fun confirmRecoverDatabase()
    fun resumed()
    fun signOut()
}
