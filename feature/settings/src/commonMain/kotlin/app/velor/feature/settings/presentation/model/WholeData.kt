package app.velor.feature.settings.presentation.model

import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

internal suspend fun Flow<SyncStatus>.hasWholeData(runSync: suspend () -> Unit): Boolean {
    if (first().isWhole) return true
    runSync()
    return first().isWhole
}

// An unverified e-mail cannot synchronize, so what is open is all there is.
private val SyncStatus.isWhole get() = lastSuccessAt != null || phase == SyncPhase.EmailNotVerified
