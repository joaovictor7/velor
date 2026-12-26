package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.toast.stillOverdueIn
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

internal data class MonthInstallments(val count: Int, val totalCents: Long, val onStatement: Boolean)

internal data class AccountDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val account: AccountItem? = null,
    val forecastDate: LocalDate? = null,
    val month: YearMonth? = null,
    val monthResultCents: Long = 0L,
    val monthEntries: List<LedgerEntry> = emptyList(),
    val installments: MonthInstallments? = null,
    val groupEntries: List<LedgerEntry> = emptyList(),
    val groupPurchaseMonth: YearMonth? = null,
    val groupTotalCents: Long? = null,
    val canTransfer: Boolean = false,
    val adjust: AdjustState? = null,
    val busy: Boolean = false,
    val today: LocalDate? = null,
    val overduePayment: LedgerEntry? = null,
) {
    val entries get() = monthEntries + groupEntries

    fun refreshOverduePayment() = copy(overduePayment = overduePayment?.stillOverdueIn(entries))

    fun setLoading() = copy(status = DetailStatus.Loading)

    fun setError() = copy(status = DetailStatus.Error, overduePayment = null)

    fun setBusy(busy: Boolean) = copy(busy = busy)
}
