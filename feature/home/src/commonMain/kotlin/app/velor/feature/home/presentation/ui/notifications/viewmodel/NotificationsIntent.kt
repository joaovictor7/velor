package app.velor.feature.home.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.ui.interfaces.Intent

internal sealed interface NotificationsIntent : Intent<NotificationsIntentReceiver> {
    data object Retry : NotificationsIntent {
        override fun execute(intentReceiver: NotificationsIntentReceiver) = intentReceiver.retry()
    }

    data class VisibilityChanged(private val visible: Boolean) : NotificationsIntent {
        override fun execute(intentReceiver: NotificationsIntentReceiver) = intentReceiver.visibilityChanged(visible)
    }

    data class OpenItem(private val item: AlertItem) : NotificationsIntent {
        override fun execute(intentReceiver: NotificationsIntentReceiver) = intentReceiver.openItem(item)
    }
}
