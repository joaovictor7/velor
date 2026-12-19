package app.velor.feature.login.presentation.ui.devserver.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface DevServerIntentReceiver : IntentReceiver<DevServerIntentReceiver> {
    fun test(url: String)
    fun save(url: String)
    fun restoreDefault()
}
