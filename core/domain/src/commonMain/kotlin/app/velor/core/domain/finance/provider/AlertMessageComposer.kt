package app.velor.core.domain.finance.provider

import app.velor.core.domain.finance.model.AlertGroup

data class AlertMessage(val title: String, val body: String)

interface AlertMessageComposer {
    suspend fun compose(group: AlertGroup): AlertMessage

    suspend fun channelName(): String
}
