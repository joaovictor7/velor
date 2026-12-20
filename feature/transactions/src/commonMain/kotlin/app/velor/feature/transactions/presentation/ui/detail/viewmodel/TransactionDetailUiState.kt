package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.feature.transactions.presentation.ui.series.SeriesAction

internal data class TransferAmounts(
    val sentCents: Long,
    val sentCurrency: String,
    val receivedCents: Long,
    val receivedCurrency: String,
)

internal enum class DetailStatus { Loading, Ready, NotFound, Error }

internal data class TransactionDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val entry: LedgerEntry? = null,
    val impact: SeriesImpact? = null,
    val transfer: TransferAmounts? = null,
    val sheet: SeriesAction? = null,
    val confirmDeleteAll: Boolean = false,
    val busy: Boolean = false,
    val closed: Boolean = false,
) {
    val canChangeSeries get() = impact != null
}
