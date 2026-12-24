package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.domain.finance.rule.EntryOutcome
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.feature.transactions.presentation.ui.series.EditScopes
import app.velor.feature.transactions.presentation.ui.series.SeriesAction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal data class TransferAmounts(
    val sentCents: Long,
    val sentCurrency: String,
    val receivedCents: Long,
    val receivedCurrency: String,
)

internal data class StatementInvoice(
    val month: YearMonth,
    val followsStatement: Boolean,
    val showYear: Boolean,
    val lastInstallment: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
)

internal enum class DetailStatus { Loading, Ready, NotFound, Error }

internal data class TransactionDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val entry: LedgerEntry? = null,
    val impact: SeriesImpact? = null,
    val transfer: TransferAmounts? = null,
    val invoice: StatementInvoice? = null,
    val paidByHand: Boolean = false,
    val editScopes: EditScopes? = null,
    val outcome: EntryOutcome? = null,
    val today: LocalDate? = null,
    val overduePayment: LedgerEntry? = null,
    val sheet: SeriesAction? = null,
    val confirmDeleteAll: Boolean = false,
    val busy: Boolean = false,
    val closed: Boolean = false,
    val finished: Boolean = false,
) {
    val locked get() = busy || finished

    val canChangeSeries get() = impact != null
}
