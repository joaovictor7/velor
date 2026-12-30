package app.velor.feature.home.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.ui.interfaces.IntentReceiver

internal interface NotificationsIntentReceiver : IntentReceiver<NotificationsIntentReceiver> {
    fun retry()
    fun visibilityChanged(visible: Boolean)
    fun openItem(item: AlertItem)
}
