package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.rule.dateInMonth
import app.velor.core.domain.finance.rule.foldForSearch
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.InstallmentStart
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.InstallmentPurchaseTotals
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesScopeReach
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.installmentPurchaseTotals
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.rule.signedEntryAmount
import app.velor.core.domain.finance.rule.onlyOtherAccountId
import app.velor.core.domain.finance.rule.earliestMonthlyStart
import app.velor.core.domain.finance.rule.overdueOnMonthlyCreation
import app.velor.core.domain.finance.rule.planInstallmentStart
import app.velor.core.domain.finance.rule.previewTransfer
import app.velor.core.domain.finance.rule.occurrencePaymentAfterEdit
import app.velor.core.ui.util.FormStatus
import app.velor.feature.transactions.domain.quickentry.QuickEntryDraft
import app.velor.feature.transactions.domain.quickentry.QuickEntryOrigin
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal enum class EntryStatus { Loading, Ready, NoAccounts, NotFound, NotEditable, Failed }

internal enum class EntryPicker { Category, Account, From, To, Installments, Day, Scope, Tags }

internal enum class TagProblem { Limit, CreateFailed }

private const val CATEGORY_TILE_LIMIT = 8
private const val CATEGORY_LEAD_FROM = 4

private fun QuickPiece.carriesNews(form: EntryForm, draft: QuickEntryDraft) = when (this) {
    is QuickPiece.Description -> false
    is QuickPiece.Type -> type != form.type && type != TransactionType.EXPENSE
    is QuickPiece.Category -> id != form.categoryId
    is QuickPiece.Account -> id != form.accountId || draft.accountId?.origin == QuickEntryOrigin.WRITTEN
    is QuickPiece.Amount, is QuickPiece.Installments, is QuickPiece.Counter, is QuickPiece.Date -> true
}

internal enum class SaveIssue {
    Mismatch, UnexpectedCounterAmount, FutureSettlement, NothingPending, AmountTooLarge
}

internal enum class EntryField(val inOptions: Boolean = false) {
    Amount,
    Category,
    Account,
    Counter,
    CounterAmount,
    Installments(inOptions = true),
    Repeat(inOptions = true),
    Generic,
}

internal data class SeriesEditInfo(
    val installment: Boolean,
    val targetId: String,
    val stored: TransactionSeries,
    val members: List<FinancialTransaction>,
    val reaches: List<SeriesScopeReach>,
    val scope: SeriesScope = SeriesScope.THIS_ONLY,
    val position: Int? = null,
    val count: Int? = null,
) {
    val thisOnly get() = scope == SeriesScope.THIS_ONLY

    val reach get() = reaches.first { it.scope == scope }

    val nothingPending get() = !thisOnly && reach.valueChangeable.isEmpty() && !reach.followsFuture

    val targetPaid
        get() = reaches.first { it.scope == SeriesScope.WHOLE_SERIES }.valueChangeable.none { it.id == targetId }
}

internal data class TransferSideView(
    val account: AccountOption?,
    val balanceCents: Long? = null,
    val balanceAfterCents: Long? = null,
)

internal data class TransferView(val from: TransferSideView, val to: TransferSideView, val pendingNote: Boolean)

internal data class ErrorFocus(val field: EntryField, val attempt: Int)

internal data class AccountOption(
    val id: String,
    val name: String,
    val sigla: String,
    val archived: Boolean,
    val settleInstallmentsFrom: LocalDate? = null,
    val institutionIspb: String? = null,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val statementClosingDay: Int? = null,
    val openingDate: LocalDate? = null,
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
    val typeKnownOnOpen: Boolean = false,
    val form: EntryForm = EntryForm(),
    val initialForm: EntryForm = EntryForm(),
    val today: LocalDate? = null,
    val accounts: List<AccountOption> = emptyList(),
    val categories: List<CategoryOption> = emptyList(),
    val picker: EntryPicker? = null,
    val optionsOpen: Boolean = false,
    val datePickerVisible: Boolean = false,
    val amountError: Boolean = false,
    val categoryError: Boolean = false,
    val accountError: Boolean = false,
    val counterError: Boolean = false,
    val counterAmountError: Boolean = false,
    val currencyNotice: String? = null,
    val currencyNoticeFrom: String? = null,
    val saveIssue: SaveIssue? = null,
    val series: SeriesEditInfo? = null,
    val statementMoves: Int = 0,
    val statementMovesAwait: Boolean = false,
    val statementPaidAfterAwaiting: Int = 0,
    val statementChoice: Boolean? = null,
    val errorFocus: ErrorFocus? = null,
    val saveFailed: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
    val quick: QuickEntryState = QuickEntryState(),
    val categoryLeadId: String? = null,
    val categoryStripVersion: Int = 0,
    val categoryQuery: String = "",
    val tags: List<Tag> = emptyList(),
    val tagQuery: String = "",
    val tagProblem: TagProblem? = null,
    val creatingTag: Boolean = false,
    val ledger: Ledger? = null,
    val payment: OccurrencePayment? = null,
    val payable: Boolean = false,
    val editingId: String? = null,
    val editsSeries: Boolean = false,
    val logos: Map<String, String> = emptyMap(),
) {
    val saving get() = formStatus.saving

    val protectedLocked get() = series?.nothingPending == true

    val shownForm
        get() = if (protectedLocked) {
            form.copy(
                amount = initialForm.amount,
                accountId = initialForm.accountId,
                date = initialForm.date,
                dayOfMonth = initialForm.dayOfMonth,
                chosenForSeries = form.chosenForSeries - setOf(SeriesField.Account, SeriesField.DayOfMonth),
            )
        } else {
            form
        }

    fun withScope(scope: SeriesScope): TransactionEditUiState {
        val info = series ?: return this
        if (info.reaches.none { it.scope == scope && it.available }) return this
        return copy(series = info.copy(scope = scope))
    }

    private val chosenOverSeries
        get() = series?.thisOnly == false &&
            (form.chosenForSeries.isNotEmpty() || initialForm.amount.prefilled && !form.amount.prefilled)

    val dirty
        get() = status == EntryStatus.Ready &&
            (comparableForm != initialForm.withoutPrefill() || chosenOverSeries)

    private val comparableForm
        get() = form.withoutPrefill().let {
            if (series?.thisOnly == true) it.copy(dayOfMonth = initialForm.dayOfMonth) else it
        }

    val showsSignedAmount get() = isAdjustment

    val chosenTags get() = tags.filter { it.id in form.tagIds }

    val tagLimitReached get() = chosenTags.size >= FinanceLimits.MAX_TAGS_PER_ITEM

    val pickerTags: List<Tag>
        get() {
            val query = tagQuery.trim().foldForSearch()
            return tags.filter { query in it.name.foldForSearch() }
        }

    val creatableTagName: String?
        get() {
            val name = tagQuery.trim()
            val folded = name.foldForSearch()
            return name.takeIf { it.isNotEmpty() && tags.none { tag -> tag.name.foldForSearch() == folded } }
        }

    val selectableAccounts get() = accounts.filterNot { it.archived }

    private val seriesCurrency get() = series?.let { account(initialForm.accountId)?.currency }

    val pickableAccounts
        get() = (
            if (picker == EntryPicker.To && form.counterAccountId == null) {
                selectableAccounts.filterNot { it.id == form.accountId }
            } else {
                selectableAccounts
            }
            ).filter { seriesCurrency == null || it.currency == seriesCurrency }

    val currency get() = account(form.accountId)?.currency ?: FinanceLimits.DEFAULT_CURRENCY

    val counterCurrency get() = account(form.counterAccountId)?.currency ?: FinanceLimits.DEFAULT_CURRENCY

    val crossCurrency
        get() = form.type == TransactionType.TRANSFER && account(form.accountId) != null &&
            account(form.counterAccountId) != null && currency != counterCurrency

    val showsCurrencyInPicker get() = selectableAccounts.map { it.currency }.distinct().size > 1

    private val transferWithEmptySide
        get() = form.type == TransactionType.TRANSFER &&
            (account(form.accountId) == null || account(form.counterAccountId) == null)

    fun withCounterNormalized() = if (crossCurrency || transferWithEmptySide) {
        this
    } else {
        copy(
            form = if (form.counterAmount == AmountInput()) form else form.copy(counterAmount = AmountInput()),
            counterAmountError = false,
        )
    }

    fun withAccountsSwapped(): TransactionEditUiState {
        val counter = form.counterAccountId ?: return this
        val swapped = form.copy(accountId = counter, counterAccountId = form.accountId)
        return if (crossCurrency && form.counterAmount.magnitudeCents > 0L) {
            copy(
                form = swapped.copy(amount = form.counterAmount, counterAmount = form.amount),
                currencyNotice = null,
                currencyNoticeFrom = null,
                amountError = false,
                counterAmountError = false,
            )
        } else {
            copy(form = swapped).withAccountChange(from = this)
        }
    }

    private fun withEmptiedSidesFilled(from: TransactionEditUiState): TransactionEditUiState {
        val originFilled = from.form.accountId == null && form.accountId != null
        val counterFilled = from.form.counterAccountId == null && form.counterAccountId != null
        var next = form
        if (originFilled) {
            if (next.emptiedOriginCurrency?.let { it != currency } == true) {
                next = next.copy(amount = AmountInput(), counterAmount = AmountInput())
            }
            next = next.copy(emptiedOriginCurrency = null)
        }
        if (counterFilled) {
            if (next.emptiedCounterCurrency?.let { it != counterCurrency } == true) {
                next = next.copy(counterAmount = AmountInput())
            }
            next = next.copy(emptiedCounterCurrency = null)
        }
        return if (next == form) this else copy(form = next)
    }

    fun withAccountChange(from: TransactionEditUiState, amountWritten: Boolean = false): TransactionEditUiState {
        val filled = withEmptiedSidesFilled(from)
        val counterReplaced = from.account(from.form.counterAccountId) != null &&
            counterCurrency != from.counterCurrency
        val cleared = if (counterReplaced && filled.form.counterAmount.magnitudeCents > 0L) {
            filled.copy(form = filled.form.copy(counterAmount = AmountInput()))
        } else {
            filled
        }
        val originChanged = account(form.accountId) != null && from.account(from.form.accountId) != null &&
            currency != from.currency
        return when {
            amountWritten -> cleared.copy(currencyNotice = null, currencyNoticeFrom = null)
            !originChanged -> cleared
            form.amount.magnitudeCents == 0L -> cleared.copy(currencyNotice = null, currencyNoticeFrom = null)
            else -> {
                val base = from.currencyNoticeFrom ?: from.currency
                if (currency == base) {
                    cleared.copy(currencyNotice = null, currencyNoticeFrom = null)
                } else {
                    cleared.copy(currencyNotice = currency, currencyNoticeFrom = base)
                }
            }
        }
    }

    val transferBlocked
        get() = form.type == TransactionType.TRANSFER &&
            (form.accountId == null || form.counterAccountId == null) &&
            selectableAccounts.size < 2

    val categoriesOfFlow by lazy {
        categories.filter {
            it.flow == if (form.type == TransactionType.INCOME) CategoryFlow.INCOME else CategoryFlow.EXPENSE
        }
    }

    val pickerCategories: List<CategoryOption> by lazy {
        val query = categoryQuery.trim().foldForSearch()
        categoriesOfFlow.filter { query in it.name.foldForSearch() }
            .sortedBy { it.name.foldForSearch() }
    }

    val categoryTiles: List<CategoryOption> by lazy {
        val all = categoriesOfFlow
        val lead = all.firstOrNull { it.id == categoryLeadId }
        val rest = all.filter { it != lead }.take(CATEGORY_TILE_LIMIT - if (lead != null) 1 else 0)
        listOfNotNull(lead) + rest
    }

    val transferView: TransferView? by lazy {
        if (form.type != TransactionType.TRANSFER) return@lazy null
        val preview = ledger?.previewTransfer(
            fromAccountId = form.accountId,
            toAccountId = form.counterAccountId,
            amountMagnitudeCents = form.amount.magnitudeCents,
            date = form.date,
            settled = form.settled,
            editingId = editingId,
            counterAmountMagnitudeCents = form.counterAmount.magnitudeCents.takeIf { crossCurrency },
        )
        TransferView(
            from = TransferSideView(account(form.accountId), preview?.from?.beforeCents, preview?.from?.afterCents),
            to = TransferSideView(
                account(form.counterAccountId),
                preview?.to?.beforeCents,
                preview?.to?.afterCents,
            ),
            pendingNote = preview?.pending == true,
        )
    }

    val selectedCategory get() = categories.firstOrNull { it.id == form.categoryId }

    val isAdjustment get() = form.type == TransactionType.ADJUSTMENT

    val installmentsCountingAsPaid get() = statementMoves

    val keepsOutOfStatement
        get() = payment == OccurrencePayment.PAID || payment == OccurrencePayment.PENDING && form.settledTouched

    fun withOccurrencePayment(accounts: List<FinancialAccount>): TransactionEditUiState {
        val info = series?.takeIf { it.thisOnly }
        val today = today
        val target = info?.let { one -> one.members.firstOrNull { it.id == one.targetId } }
        val accountId = form.accountId
        val date = form.date
        if (status != EntryStatus.Ready || target == null || today == null || accountId == null || date == null) {
            return this
        }
        fun paymentFor(settled: Boolean?) =
            occurrencePaymentAfterEdit(target, accountId, date, settled, accounts, today)
        val choice = paymentFor(form.settled)
        val refused = form.settled && choice == OccurrencePayment.PENDING
        val chosen = if (form.settledTouched && (refused || choice == paymentFor(null))) {
            form.copy(
                settled = initialForm.settled,
                settledTouched = false,
                settledChoice = initialForm.settledChoice,
            )
        } else {
            form
        }
        val payment = paymentFor(chosen.settled.takeIf { chosen.settledTouched })
        return copy(
            form = chosen.copy(settled = payment != OccurrencePayment.PENDING),
            payment = payment,
            payable = paymentFor(true) != OccurrencePayment.PENDING,
        )
    }

    fun onDay(day: LocalDate, accounts: List<FinancialAccount>): TransactionEditUiState {
        val next = copy(today = day)
        val info = series ?: return next.withOccurrencePayment(accounts)
        val reaches = seriesScopeReaches(info.stored, info.members, info.targetId, accounts, day) ?: info.reaches
        val target = info.members.firstOrNull { it.id == info.targetId }
        val accountId = initialForm.accountId
        val date = initialForm.date
        val settled = if (target == null || accountId == null || date == null) {
            initialForm.settled
        } else {
            occurrencePaymentAfterEdit(target, accountId, date, null, accounts, day) != OccurrencePayment.PENDING
        }
        return next.copy(
            series = info.copy(reaches = reaches),
            form = if (form.settledTouched) form else form.copy(settled = settled),
            initialForm = initialForm.copy(settled = settled),
        ).withOccurrencePayment(accounts)
    }

    val purchaseTotals: InstallmentPurchaseTotals? by lazy {
        val info = series?.takeIf { it.installment } ?: return@lazy null
        val ledger = ledger ?: return@lazy null
        val shown = shownForm
        if (shown.amount.prefilled) {
            val current = info.members.sumOf { it.amountCents }
            return@lazy InstallmentPurchaseTotals(current, current)
        }
        installmentPurchaseTotals(
            series = info.stored,
            transactions = info.members,
            targetId = info.targetId,
            scope = info.scope,
            newAmountCents = signedEntryAmount(shown.type, shown.amount.magnitudeCents),
            accounts = ledger.accounts,
            today = ledger.today,
        )
    }

    val canRepeat get() = series == null && !isAdjustment && form.type != TransactionType.TRANSFER

    val installmentPlan by lazy { if (canRepeat) form.installmentPlan() else null }

    val installmentError get() = (installmentPlan as? FinanceResult.Failure)?.error

    private val installmentStart: InstallmentStart? by lazy {
        val date = form.date
        val today = today
        if (!canRepeat || form.repeat != EntryRepeat.Installments || date == null || today == null) return@lazy null
        val account = account(form.accountId)
        planInstallmentStart(
            purchase = date,
            settleFrom = account?.settleInstallmentsFrom,
            closingDay = account?.statementClosingDay,
            today = today,
            afterClosing = statementChoice?.not(),
            settled = form.settled,
            autoSettle = form.autoSettle,
        )
    }

    val offersAutoSettleChoice
        get() = installmentStart?.hasStatement == true

    val offersStatementChoice get() = installmentStart?.offersStatementChoice == true

    val firstOnStatement get() = installmentStart?.firstOnStatement ?: true

    val firstMonthHasNoStatement get() = installmentStart?.firstMonthHasNoStatement == true

    val nextStatementMonth get() = form.date?.let { countingMonth(it, onNextStatement = true) }

    val firstInstallmentMonth get() = form.date?.let { countingMonth(it, onNextStatement = !firstOnStatement) }

    val lastInstallmentMonth
        get() = (installmentPlan as? FinanceResult.Success)?.value
            ?.let { countingMonth(it.lastDate, onNextStatement = !firstOnStatement) }

    fun withAutoSettle(value: Boolean): TransactionEditUiState {
        val chosen = copy(form = form.copy(autoSettle = value, settledChoice = true), saveFailed = false)
        val settled = !chosen.dateInFuture && !chosen.firstInstallmentPaysAhead
        return chosen.copy(form = chosen.form.copy(settled = settled))
    }

    fun withStatementChoiceKept(from: TransactionEditUiState) =
        if (statementChoice != null && (form.accountId != from.form.accountId || form.date != from.form.date)) {
            copy(statementChoice = null)
        } else {
            this
        }

    val monthlyStart
        get() = form.date.takeIf { canRepeat && form.repeat.seriesKind?.isRecurring == true }

    val earliestStart get() = if (monthlyStart != null) today?.let(::earliestMonthlyStart) else null

    val monthlyStartTooOld get() = monthlyStart?.let { start -> earliestStart?.let { start < it } } ?: false

    val overdueOnCreation
        get() = monthlyStart?.let { start ->
            today?.let {
                overdueOnMonthlyCreation(start, it, form.settled && canSettle, form.repeat.seriesKind ?: return@let 0)
            }
        } ?: 0

    val offersSettledChoice
        get() = when {
            isAdjustment -> false
            series != null ->
                series.thisOnly && payment != null && (payable || payment != OccurrencePayment.PENDING)
            else -> installmentStart?.offersSettledChoice ?: canSettle
        }

    val offersDayOfMonth get() = series?.thisOnly == false

    val canStepToPreviousDay: Boolean
        get() {
            val date = form.date ?: return false
            val limit = earliestStart ?: return true
            return date > limit
        }

    val canStepToNextDay: Boolean
        get() {
            val date = form.date ?: return false
            val today = today ?: return false
            return !isAdjustment || date < today
        }

    val settlesAsInstallment
        get() = if (series != null) series.installment else canRepeat && form.repeat == EntryRepeat.Installments

    val canSettle
        get() = form.date?.let { date -> today?.let { canSettleEntry(date, it, settlesAsInstallment) } } ?: false

    val dateInFuture get() = form.date?.let { date -> today?.let { date > it } } ?: false

    val firstInstallmentPaysAhead get() = installmentStart?.canPayAhead == true

    fun withPaidAheadKept(from: TransactionEditUiState, tapped: Boolean): TransactionEditUiState {
        if (tapped) return this
        val ahead = firstInstallmentPaysAhead
        val sameContext = from.firstInstallmentPaysAhead && form.date == from.form.date &&
            form.accountId == from.form.accountId && form.repeat == from.form.repeat &&
            firstOnStatement == from.firstOnStatement
        return when {
            ahead && isNew && form.settled && !(sameContext && from.form.settled) ->
                copy(form = form.copy(settled = false))
            !ahead && from.firstInstallmentPaysAhead ->
                copy(form = form.copy(settled = form.settledChoice && !dateInFuture))
            else -> this
        }
    }

    val quickPreview: QuickEntryMerge? by lazy {
        val draft = quick.draft
        val today = today
        val showing = quick.enabled && status == EntryStatus.Ready && !saving && !formStatus.saved
        val applied = form.description == quick.appliedDescription
        if (draft == null || today == null || !showing || applied) return@lazy null
        mergeQuickEntry(
            form = form,
            draft = draft,
            quick = quick,
            today = today,
            canRepeat = isNew && series == null,
            categoryFlow = { id -> categories.firstOrNull { it.id == id }?.flow },
            defaultCounter = { accountId -> onlyOtherAccountId(selectableAccounts.map { it.id }, accountId) },
        ).takeIf { merge ->
            merge.pieces.any { it.carriesNews(form, draft) } || merge.warnings.isNotEmpty() ||
                draft.warnings.isNotEmpty()
        }
    }

    val repeatSuggestions by lazy { quick.repeats.filter(::repeatChangesEntry) }

    fun account(id: String?) = accounts.firstOrNull { it.id == id }

    val dateBeforeAccountOpening: LocalDate?
        get() {
            val shown = shownForm
            if (series?.thisOnly == false) return series.dateBeforeOpening(shown)
            val date = shown.date ?: return null
            val untouched = !isNew && shown.accountId == initialForm.accountId &&
                shown.counterAccountId == initialForm.counterAccountId && date == initialForm.date
            if (untouched || isAdjustment) return null
            val chosen = listOfNotNull(
                account(shown.accountId),
                account(shown.counterAccountId).takeIf { form.type == TransactionType.TRANSFER },
            )
            return chosen.mapNotNull { it.openingDate }.filter { date < it }.maxOrNull()
        }

    private fun SeriesEditInfo.dateBeforeOpening(shown: EntryForm): LocalDate? {
        val newDay = shown.dayOfMonth.takeIf { shown.differsForSeries(SeriesField.DayOfMonth, initialForm) }
        val newAccountId = shown.accountId.takeIf { shown.differsForSeries(SeriesField.Account, initialForm) }
        if (newDay == null && newAccountId == null) return null
        return reach.valueChangeable.mapNotNull { entry ->
            val date = newDay?.let { dateInMonth(entry.date.yearMonth, it) } ?: entry.date
            account(newAccountId ?: entry.accountId)?.openingDate?.takeIf { date < it }
        }.maxOrNull()
    }

    fun logoUrl(account: AccountOption?) = account?.institutionIspb?.let(logos::get)

    fun withCategoryLead(reveal: Boolean = false): TransactionEditUiState {
        val id = form.categoryId
        val position = categoriesOfFlow.indexOfFirst { it.id == id }
        if (id == null || position < 0) return if (reveal) copy(categoryLeadId = null) else this
        val restart = copy(categoryStripVersion = categoryStripVersion + 1)
        return when {
            reveal -> restart.copy(categoryLeadId = id.takeIf { position >= CATEGORY_LEAD_FROM })
            categoryTiles.none { it.id == id } -> restart.copy(categoryLeadId = id)
            else -> this
        }
    }
}
