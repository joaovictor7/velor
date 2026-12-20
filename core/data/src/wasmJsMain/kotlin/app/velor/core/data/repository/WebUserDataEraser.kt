package app.velor.core.data.repository

import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.domain.repository.UserDataEraser

internal class WebUserDataEraser(
    private val snapshots: LastAccessSnapshotRepository,
    private val principalCurrency: PrincipalCurrencyRepository,
) : UserDataEraser {
    override suspend fun erase(userId: String) {
        snapshots.clearOf(userId)
        principalCurrency.clearOf(userId)
    }
}
