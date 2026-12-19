package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry

internal enum class DetailStatus { Loading, Ready, NotFound, Error }

internal data class TransactionDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val entry: LedgerEntry? = null,
    val busy: Boolean = false,
    val closed: Boolean = false,
)
