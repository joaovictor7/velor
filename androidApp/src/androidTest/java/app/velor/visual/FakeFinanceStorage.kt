package app.velor.visual

import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the storage in one state so the screens of Opening and Failed can be seen. */
class FakeFinanceStorage(initial: FinanceStorageState) : FinanceStorage {

    val mutableState = MutableStateFlow(initial)
    var retryCalls = 0

    override val state: StateFlow<FinanceStorageState> = mutableState

    override val generation: StateFlow<Long> = MutableStateFlow(0L)

    override suspend fun retry() {
        retryCalls++
    }

    override suspend fun recoverUnreadable() = false
}
