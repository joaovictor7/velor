package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesEditReach
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.editReach
import app.velor.core.domain.finance.rule.fullReach
import app.velor.core.domain.finance.rule.onlyOtherAccountId
import app.velor.core.domain.finance.rule.earliestMonthlyStart
import app.velor.core.domain.finance.rule.overdueOnMonthlyCreation
import app.velor.core.domain.finance.rule.settlesInstallmentOn
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.core.ui.util.FormStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal enum class EntryStatus { Loading, Ready, NoAccounts, NotFound, NotEditable, Failed }

internal enum class EntryPicker { Category, Account, From, To, Date }

private const val CATEGORY_TILE_LIMIT = 8

private fun QuickPiece.carriesNews() = this !is QuickPiece.Description &&
    !(this is QuickPiece.Type && type == TransactionType.EXPENSE)

internal enum class EntryField { Amount, Category, Account, Counter, Installments, Repeat, Day, Generic }

internal data class SeriesEditInfo(
    val scope: SeriesEditScope,
    val installment: Boolean,
    val differsFromSeries: Boolean = false,
    val impact: SeriesImpact? = null,
) {
    val seriesScope get() = if (scope == SeriesEditScope.THIS_ONLY) SeriesScope.THIS_ONLY else SeriesScope.THIS_AND_NEXT

    val paidOnly get() = scope == SeriesEditScope.THIS_ONLY && impact?.thisOnly == false

    val amountLocked get() = installment || paidOnly
}

internal data class ErrorFocus(val field: EntryField, val attempt: Int)

internal data class AccountOption(
    val id: String,
    val name: String,
    val sigla: String,
    val archived: Boolean,
    val settleInstallmentsFrom: LocalDate? = null,
    val institutionIspb: String? = null,
)

internal data class CategoryOption(
    val id: String,
    val name: String,
    val flow: CategoryFlow,
    val icon: CategoryIcon = CategoryIcon.TAG,
)

internal data class TransactionEditUiState(
    val status: EntryStatus = EntryStatus.Loading,
    val isNew: Boolean = true,
    val form: EntryForm = EntryForm(),
    val initialForm: EntryForm = EntryForm(),
    val today: LocalDate? = null,
    val accounts: List<AccountOption> = emptyList(),
    val categories: List<CategoryOption> = emptyList(),
    val picker: EntryPicker? = null,
    val moreOptionsOpen: Boolean = false,
    val datePickerVisible: Boolean = false,
    val keypadVisible: Boolean = true,
    val amountError: Boolean = false,
    val categoryError: Boolean = false,
    val accountError: Boolean = false,
    val counterError: Boolean = false,
    val dayError: Boolean = false,
    val series: SeriesEditInfo? = null,
    val statementMoves: Int = 0,
    val errorFocus: ErrorFocus? = null,
    val saveFailed: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
    val quick: QuickEntryState = QuickEntryState(),
    val categoryLeadId: String? = null,
    val logos: Map<String, String> = emptyMap(),
) {
    val saving get() = formStatus.saving

    val dirty get() = status == EntryStatus.Ready && form.withoutPrefill() != initialForm.withoutPrefill()

    val selectableAccounts get() = accounts.filterNot { it.archived }

    val pickableAccounts
        get() = if (picker == EntryPicker.To && form.counterAccountId == null) {
            selectableAccounts.filterNot { it.id == form.accountId }
        } else {
            selectableAccounts
        }

    val transferBlocked
        get() = form.type == TransactionType.TRANSFER &&
            (form.accountId == null || form.counterAccountId == null) &&
            selectableAccounts.size < 2

    val categoriesOfFlow
        get() = categories.filter {
            it.flow == if (form.type == TransactionType.INCOME) CategoryFlow.INCOME else CategoryFlow.EXPENSE
        }

    val categoryTiles: List<CategoryOption>
        get() {
            val all = categoriesOfFlow
            val lead = all.firstOrNull { it.id == categoryLeadId }
            val rest = all.filter { it != lead }.take(CATEGORY_TILE_LIMIT - if (lead != null) 1 else 0)
            return listOfNotNull(lead) + rest
        }

    val selectedCategory get() = categories.firstOrNull { it.id == form.categoryId }

    val seriesReach: SeriesEditReach?
        get() {
            val info = series ?: return null
            val impact = info.impact ?: return null
            val edit = form.toOccurrenceEdit(initialForm, info.amountLocked)
            return if (edit.isEmpty) impact.fullReach(info.seriesScope) else impact.editReach(info.seriesScope, edit)
        }

    val canRepeat get() = isNew && series == null && form.type != TransactionType.TRANSFER

    val installmentPlan get() = if (canRepeat) form.installmentPlan() else null

    val installmentError
        get() = if (canRepeat) (form.installmentPlan() as? FinanceResult.Failure)?.error else null

    val firstOnStatement
        get() = canRepeat && form.repeat == EntryRepeat.Installments && form.date != null && today != null &&
            settlesInstallmentOn(account(form.accountId)?.settleInstallmentsFrom, form.date, today.yearMonth)

    val monthlyStart
        get() = form.date.takeIf { canRepeat && form.repeat == EntryRepeat.Monthly }

    val earliestStart get() = if (monthlyStart != null) today?.let(::earliestMonthlyStart) else null

    val monthlyStartTooOld get() = monthlyStart?.let { start -> earliestStart?.let { start < it } } ?: false

    val overdueOnCreation
        get() = monthlyStart?.let { start ->
            today?.let { overdueOnMonthlyCreation(start, it, firstSettled = form.settled && canSettle) }
        } ?: 0

    val canSettle get() = form.date?.let { date -> today?.let { canSettleEntry(date, it) } } ?: false

    val quickPreview: QuickEntryMerge?
        get() {
            val draft = quick.draft
            val today = today
            val showing = quick.enabled && status == EntryStatus.Ready && !saving && !formStatus.saved
            if (draft == null || today == null || !showing || form.description == quick.appliedDescription) return null
            return mergeQuickEntry(
                form = form,
                draft = draft,
                quick = quick,
                today = today,
                canRepeat = isNew && series == null,
                categoryFlow = { id -> categories.firstOrNull { it.id == id }?.flow },
                defaultCounter = { accountId -> onlyOtherAccountId(selectableAccounts.map { it.id }, accountId) },
            ).takeIf { merge ->
                merge.pieces.any { it.carriesNews() } || merge.warnings.isNotEmpty() ||
                    draft.warnings.isNotEmpty()
            }
        }

    fun account(id: String?) = accounts.firstOrNull { it.id == id }

    fun logoUrl(account: AccountOption?) = account?.institutionIspb?.let(logos::get)

    fun withCategoryLead(): TransactionEditUiState {
        val id = form.categoryId ?: return this
        if (categoryTiles.any { it.id == id } || categoriesOfFlow.none { it.id == id }) return this
        return copy(categoryLeadId = id)
    }
}
