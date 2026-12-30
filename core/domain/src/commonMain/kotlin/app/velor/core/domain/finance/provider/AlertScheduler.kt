package app.velor.core.domain.finance.provider

import app.velor.core.domain.finance.model.AlertGroup

interface AlertScheduler {
    val isSupported: Boolean

    suspend fun schedule(upcoming: List<AlertGroup>, due: List<AlertGroup>)

    suspend fun cancelAll()
}
