package app.velor.feature.root.presentation.state

import app.velor.core.domain.finance.repository.FinanceStorageState

internal enum class RootDatabaseState {
    Opening,
    Ready,
    Failed,
    Unreadable,
}

internal fun FinanceStorageState.toDatabaseState() = when (this) {
    FinanceStorageState.Ready -> RootDatabaseState.Ready
    FinanceStorageState.Failed -> RootDatabaseState.Failed
    FinanceStorageState.Unreadable -> RootDatabaseState.Unreadable
    FinanceStorageState.NoUser, FinanceStorageState.Opening -> RootDatabaseState.Opening
}
