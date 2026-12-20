package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.domain.finance.model.AmountInput
import app.velor.feature.accounts.presentation.mapper.AccountItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal enum class DetailStatus { Loading, Ready, NotFound, Error }

internal data class AdjustState(
    val input: AmountInput,
    val currentBalanceCents: Long,
    val differenceCents: Long,
    val saving: Boolean = false,
) {
    val shownDifferenceCents: Long? get() = differenceCents.takeUnless { input.prefilled && differenceCents == 0L }
}

internal data class AccountDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val account: AccountItem? = null,
    val forecastDate: LocalDate? = null,
    val month: YearMonth? = null,
    val monthResultCents: Long = 0L,
    val monthEntries: List<LedgerEntry> = emptyList(),
    val groupEntries: List<LedgerEntry> = emptyList(),
    val groupPurchaseMonth: YearMonth? = null,
    val groupTotalCents: Long? = null,
    val hasTransactions: Boolean = false,
    val canTransfer: Boolean = false,
    val adjust: AdjustState? = null,
    val deleteConfirmVisible: Boolean = false,
    val busy: Boolean = false,
    val closed: Boolean = false,
) {
    fun setLoading() = copy(status = DetailStatus.Loading)

    fun setError() = copy(status = DetailStatus.Error)

    fun setDeleteConfirmVisible(visible: Boolean) = copy(deleteConfirmVisible = visible)

    fun setBusy(busy: Boolean) = copy(busy = busy)
}
