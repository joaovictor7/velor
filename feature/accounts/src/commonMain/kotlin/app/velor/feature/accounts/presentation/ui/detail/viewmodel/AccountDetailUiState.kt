package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.feature.accounts.presentation.mapper.AccountItem
import kotlinx.datetime.LocalDate

internal enum class DetailStatus { Loading, Ready, NotFound, Error }

internal data class AdjustState(
    val magnitudeCents: Long,
    val negative: Boolean,
    val currentBalanceCents: Long,
    val differenceCents: Long,
    val saving: Boolean = false,
)

internal data class AccountDetailUiState(
    val status: DetailStatus = DetailStatus.Loading,
    val account: AccountItem? = null,
    val forecastDate: LocalDate? = null,
    val hasTransactions: Boolean = false,
    val adjust: AdjustState? = null,
    val deleteConfirmVisible: Boolean = false,
    val busy: Boolean = false,
) {
    fun setError() = copy(status = DetailStatus.Error)

    fun setDeleteConfirmVisible(visible: Boolean) = copy(deleteConfirmVisible = visible)

    fun setBusy(busy: Boolean) = copy(busy = busy)
}
