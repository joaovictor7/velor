package app.velor.feature.settings.presentation.ui.dataexchange

import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.SyncStatus
import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Instant

internal class FakeFinanceStorage(override var keepsDataOnDevice: Boolean = true) : FinanceStorage {
    override val state = MutableStateFlow<FinanceStorageState>(FinanceStorageState.Ready)
    override val generation: MutableStateFlow<Long> = MutableStateFlow(1L)

    override suspend fun retry() = Unit

    override suspend fun recoverUnreadable() = false

    fun switchUser() {
        generation.value += 1
    }
}

internal fun syncStatus(sendable: Int = 0, phase: SyncPhase = SyncPhase.Synced, synced: Boolean = true) =
    SyncStatus(phase, sendable, lastSuccessAt = Instant.fromEpochMilliseconds(1).takeIf { synced })

internal fun snapshotOf(source: FinanceSnapshot, owner: String) = FinanceSnapshot(
    source.accounts, source.categories, source.series, source.transactions, StorageOwner(owner),
)

internal fun emptySnapshot(owner: String = "a") = FinanceSnapshot(
    emptyList(), emptyList(), emptyList(), emptyList(), StorageOwner(owner),
)

internal fun usedSnapshot(owner: String = "a") = snapshotOf(ExchangeScenario.usedDevice(), owner)

internal class FakeFinanceData(var snapshot: FinanceSnapshot = emptySnapshot()) : FinanceDataRepository {
    var readFailure: Throwable? = null
    var writeFailure: Throwable? = null
    var writes = 0
    var openOwner = snapshot.owner

    override suspend fun readSnapshot(): FinanceSnapshot {
        readFailure?.let { throw it }
        return snapshot
    }

    override suspend fun <R> importData(owner: StorageOwner, decide: (FinanceSnapshot) -> ImportDecision<R>): R? {
        writeFailure?.let { throw it }
        if (owner != openOwner) return null
        writes++
        return decide(snapshot).result
    }
}
