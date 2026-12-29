package app.velor.feature.insights.presentation.ui.tag.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate

internal enum class TagReportStatus { Loading, Ready, NotFound, Error }

internal data class TagCategoryShare(
    val name: String?,
    val icon: CategoryIcon,
    val cents: Long,
    val percent: Int,
    val fraction: Float,
)

internal data class TagCurrencyBlock(
    val currencyCode: String,
    val spentCents: Long,
    val incomeCents: Long,
    val toPayCents: Long,
    val toReceiveCents: Long,
    val splitType: TransactionType,
    val categories: List<TagCategoryShare>,
)

internal data class TagReportUiState(
    val status: TagReportStatus = TagReportStatus.Loading,
    val name: String = "",
    val today: LocalDate? = null,
    val currencies: List<TagCurrencyBlock> = emptyList(),
    val entries: List<LedgerEntry> = emptyList(),
    val upcoming: List<LedgerEntry> = emptyList(),
) {
    val count get() = entries.size + upcoming.size

    fun setLoading() = copy(status = TagReportStatus.Loading)

    fun setError() = copy(status = TagReportStatus.Error)
}
