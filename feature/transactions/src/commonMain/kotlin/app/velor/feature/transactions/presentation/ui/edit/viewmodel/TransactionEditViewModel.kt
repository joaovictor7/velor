package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TagDraft
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.rule.installmentsMovingToStatement
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.defaultCounterAccountId
import app.velor.core.domain.finance.rule.categoryUseCounts
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.selectableForEntry
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import app.velor.core.domain.finance.rule.dateInMonth
import kotlinx.datetime.yearMonth
import app.velor.core.domain.finance.rule.SeriesScope
import kotlinx.datetime.plus

internal class TransactionEditViewModel(
    private val key: TransactionEditNavKey,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val transactions: FinancialTransactionRepository,
    private val institutions: InstitutionRepository,
    private val observeLedger: ObserveLedgerUseCase,
    private val seriesRepository: TransactionSeriesRepository,
    private val saveTransaction: SaveTransactionUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val createSeries: CreateSeriesUseCase,
    private val undoCreateSeries: UndoCreateSeriesUseCase,
    private val editSeries: EditSeriesOccurrenceUseCase,
    private val convertToSeries: ConvertToSeriesUseCase,
    private val editAdjustment: EditBalanceAdjustmentUseCase,
    private val undoSeries: UndoSeriesChangeUseCase,
    private val formFactory: EntryFormFactory,
    private val observeTags: ObserveTagsUseCase,
    private val saveTag: SaveTagUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    interpretQuickEntry: InterpretQuickEntryUseCase,
    quickEntryContext: GetQuickEntryContextUseCase,
    private val asyncTaskUtils: AsyncTaskUtils,
    savedState: SavedStateHandle,
) : BaseViewModel(), UiState<TransactionEditUiState>, UiEvent<TransactionEditUiEvent>, TransactionEditIntentReceiver {

    override val intentReceiver = this

    private val editing = key.transactionId != null
    private val quickEnabled = !editing && key.duplicateOfId == null
    private val _uiState = MutableStateFlow(
        TransactionEditUiState(
            isNew = !editing,
            editingId = key.transactionId,
            editsSeries = editing && key.editsSeries,
            typeKnownOnOpen = !editing && key.duplicateOfId == null,
            form = EntryForm(type = key.kind.toTransactionType()),
            quick = QuickEntryState(
                enabled = quickEnabled,
                seeded = setOfNotNull(
                    QuickField.Account.takeIf { key.accountId != null },
                    QuickField.Type.takeIf { key.kind != null },
                ),
            ),
        ),
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TransactionEditUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val drafts = EntryDraftStore(savedState)
    private val formId = key.transactionId ?: key.entryId ?: ids.newId()
    private val convertedSeriesId by lazy { key.entryId ?: ids.newId() }
    private var allAccounts: List<FinancialAccount> = emptyList()
    private var categoryUses: Map<String, Int> = emptyMap()
    private var pendingCategoryId: String? = null
    private var pendingAccountId: String? = null
    private var preferredAccountId: String? = key.accountId
    private var errorAttempts = 0
    private var readFailureShown = false
    private var storedSeries: TransactionSeries? = null
    private var seriesMembers: List<FinancialTransaction> = emptyList()
    private val quickText =
        QuickEntryText(_uiState, viewModelScope, interpretQuickEntry, quickEntryContext, asyncTaskUtils)
    private val saver = TransactionSaver(
        transactionId = key.transactionId,
        saveTransaction = saveTransaction,
        undoSave = undoSave,
        createSeries = createSeries,
        undoCreateSeries = undoCreateSeries,
        editSeries = editSeries,
        convertToSeries = convertToSeries,
        editAdjustment = editAdjustment,
        undoSeries = undoSeries,
    )

    init {
        load()
        keepDraft()
        observeLists()
        observeTagList()
        observeInstitutions()
        observeLedgerBalances()
        observeToday()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(TransactionEditScreenAnalytic))
            }
        }
    }

    override fun setType(type: TransactionType) {
        val state = _uiState.value
        if (type == state.form.type || state.series != null || state.isAdjustment) return
        updateForm { it.withType(type) { accountId -> defaultCounterAccountId(allAccounts, accountId) } }
        quickText.touch(QuickField.Type)
        _uiState.update { it.clearErrors().withCategoryLead(reveal = true) }
    }

    override fun setAmount(amount: AmountInput) {
        val state = _uiState.value
        val typed = amount.copy(negative = amount.negative && state.isAdjustment)
        if (state.saving || typed == state.form.amount) return
        updateState {
            it.copy(
                form = it.form.copy(amount = typed),
                amountError = false,
                currencyNotice = null,
                currencyNoticeFrom = null,
                saveIssue = null,
                saveFailed = false,
            )
        }
        quickText.touch(QuickField.Amount)
    }

    override fun setCounterAmount(amount: AmountInput) {
        val state = _uiState.value
        if (state.saving || !state.crossCurrency || amount == state.form.counterAmount) return
        updateState {
            it.copy(
                form = it.form.copy(counterAmount = amount),
                counterAmountError = false,
                saveIssue = null,
                saveFailed = false,
            )
        }
    }

    override fun setDescription(value: String) {
        val description = value.take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
        if (description == _uiState.value.form.description) return
        updateForm { it.copy(description = description) }
        quickText.onTextChanged(description)
    }

    override fun submitDescription(value: String) {
        setDescription(value)
        if (_uiState.value.quickPreview?.applicable == true) applyQuickEntry() else save()
    }

    override fun setDate(date: LocalDate) = applyDate { date }

    override fun stepDate(forward: Boolean) = applyDate { state ->
        val allowed = state.formStatus.canSave && if (forward) state.canStepToNextDay else state.canStepToPreviousDay
        state.form.date?.takeIf { allowed }?.plus(if (forward) 1 else -1, DateTimeUnit.DAY)
    }

    private fun applyDate(target: (TransactionEditUiState) -> LocalDate?) {
        var applied = false
        updateState { state ->
            val today = state.today
            val date = target(state)
            applied = date != null && today != null && !(state.isAdjustment && date > today)
            if (date == null || today == null || !applied) {
                state
            } else {
                val form = if (state.series != null) {
                    val chosen = state.form.chosenForSeries
                    state.form.copy(
                        date = date,
                        dayOfMonth = date.day,
                        chosenForSeries = if (date.day == state.form.dayOfMonth) {
                            chosen
                        } else {
                            chosen - SeriesField.DayOfMonth
                        },
                    )
                } else {
                    state.form.withDate(date, today)
                }
                state.copy(form = form)
            }
        }
        if (!applied) return
        refreshStatementMoves()
        quickText.touch(QuickField.Date)
        _uiState.update {
            it.copy(picker = null, datePickerVisible = false, saveFailed = false, saveIssue = null)
        }
    }

    override fun selectDayOfMonth(day: Int) {
        val state = _uiState.value
        if (!state.offersDayOfMonth || state.saving || state.protectedLocked) return
        updateForm { form ->
            form.copy(
                dayOfMonth = day,
                date = form.date?.let { dateInMonth(it.yearMonth, day) },
                chosenForSeries = form.chosenForSeries + SeriesField.DayOfMonth,
            )
        }
        _uiState.update { it.copy(picker = null, saveFailed = false) }
    }

    override fun setSettled(value: Boolean) {
        val state = _uiState.value
        if (value && state.series?.thisOnly != true && !state.canSettle) return
        updateState(tapped = true) {
            it.copy(form = it.form.copy(settled = value, settledChoice = value, settledTouched = state.series != null))
        }
        _uiState.update { it.copy(saveIssue = null) }
        refreshStatementMoves()
    }

    override fun setFirstOnStatement(value: Boolean) {
        updateState {
            if (it.offersStatementChoice) it.copy(statementChoice = value, saveFailed = false) else it
        }
    }

    override fun setAutoSettle(value: Boolean) {
        updateState(tapped = true) {
            if (it.offersAutoSettleChoice && value != it.form.autoSettle) it.withAutoSettle(value) else it
        }
        _uiState.update { it.copy(saveIssue = null) }
    }

    override fun setRepeat(repeat: EntryRepeat) {
        val state = _uiState.value
        if (!state.canRepeat || repeat == state.form.repeat) return
        if (repeat == EntryRepeat.Installments && state.form.type != TransactionType.EXPENSE) return
        updateForm {
            if (repeat == EntryRepeat.None) {
                it.copy(
                    repeat = repeat,
                    installmentCount = DEFAULT_INSTALLMENT_COUNT,
                    installmentMode = InstallmentAmountMode.Total,
                )
            } else {
                it.copy(repeat = repeat)
            }
        }
        if (repeat != EntryRepeat.Installments) quickText.touch(QuickField.Installments)
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun setInstallmentCount(value: String) {
        val digits = value.filter { it.isDigit() }.take(INSTALLMENT_COUNT_MAX_DIGITS)
        if (digits == _uiState.value.form.installmentCount) return
        updateForm { it.copy(installmentCount = digits) }
        quickText.touch(QuickField.Installments)
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun stepInstallments(forward: Boolean) {
        var applied = false
        updateState { state ->
            val count = state.form.steppedInstallments(forward)
            applied = count != null && state.formStatus.canSave
            if (count == null || !applied) {
                state
            } else {
                state.copy(form = state.form.copy(installmentCount = count.toString()), saveFailed = false)
            }
        }
        if (applied) quickText.touch(QuickField.Installments)
    }

    override fun setInstallmentMode(mode: InstallmentAmountMode) {
        updateForm { it.copy(installmentMode = mode) }
        quickText.touch(QuickField.Installments)
    }

    override fun setExcludedFromTotals(value: Boolean) {
        updateForm { it.copy(excludedFromTotals = value) }
    }

    override fun setOptionsVisible(visible: Boolean) {
        _uiState.update { it.copy(optionsOpen = visible && it.canRepeat) }
    }

    override fun selectScope(scope: SeriesScope) {
        if (_uiState.value.saving) return
        updateState { it.withScope(scope).clearErrors() }
        _uiState.update { it.copy(picker = null) }
        refreshStatementMoves()
    }

    override fun setPicker(picker: EntryPicker?) {
        _uiState.update { it.copy(picker = picker, categoryQuery = "", tagQuery = "", tagProblem = null) }
    }

    override fun setTagQuery(query: String) {
        val kept = query.take(FinanceLimits.NAME_MAX_LENGTH)
        _uiState.update { if (kept == it.tagQuery) it else it.copy(tagQuery = kept, tagProblem = null) }
    }

    override fun toggleTag(id: String) {
        val state = _uiState.value
        if (state.saving || state.tags.none { it.id == id }) return
        val chosen = id in state.form.tagIds
        if (!chosen && state.tagLimitReached) {
            _uiState.update { it.copy(tagProblem = TagProblem.Limit) }
            return
        }
        updateForm { it.withChosenTags(if (chosen) it.tagIds - id else it.tagIds + id) }
        _uiState.update { it.copy(tagProblem = null, saveFailed = false) }
    }

    override fun createTag() {
        val state = _uiState.value
        val name = state.creatableTagName ?: return
        if (state.saving || state.creatingTag || state.picker != EntryPicker.Tags) return
        if (state.tagLimitReached) {
            _uiState.update { it.copy(tagProblem = TagProblem.Limit) }
            return
        }
        _uiState.update { it.copy(creatingTag = true, tagProblem = null) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { reportTagCreationFailure() },
                onCompletion = { _uiState.update { it.copy(creatingTag = false) } },
            ) {
                when (val result = saveTag(TagDraft(name = name))) {
                    is FinanceResult.Success -> {
                        updateForm { it.withChosenTags(it.tagIds + result.value.id) }
                        _uiState.update { it.copy(tagQuery = "", saveFailed = false) }
                    }
                    is FinanceResult.Failure -> reportTagCreationFailure()
                }
            }
        }
    }

    private fun EntryForm.withChosenTags(ids: List<String>) = copy(
        tagIds = ids,
        chosenForSeries = if (_uiState.value.series != null) chosenForSeries + SeriesField.Tags else chosenForSeries,
    )

    private suspend fun reportTagCreationFailure() {
        if (_uiState.value.picker == EntryPicker.Tags) {
            _uiState.update { it.copy(tagProblem = TagProblem.CreateFailed) }
        } else {
            messenger.show(TransactionMessage.TagCreateFailed)
        }
    }

    override fun setCategoryQuery(query: String) {
        _uiState.update { it.copy(categoryQuery = query) }
    }

    override fun selectCategory(id: String, fromTile: Boolean) {
        if (_uiState.value.categoriesOfFlow.none { it.id == id } || _uiState.value.saving) return
        applyCategory(id, reveal = !fromTile)
        if (_uiState.value.series != null) {
            updateForm { it.copy(chosenForSeries = it.chosenForSeries + SeriesField.Category) }
        }
        _uiState.update { it.copy(picker = null, categoryError = false) }
    }

    override fun selectAccount(id: String) {
        val state = _uiState.value
        if (state.protectedLocked || state.pickableAccounts.none { it.id == id }) return
        updateState { current ->
            val form = current.form
            val counter = form.counterAccountId
            val toPicker = current.picker == EntryPicker.To
            val swaps = if (toPicker) id == form.accountId && counter != null else id == counter
            when {
                current.series != null -> current.copy(
                    form = form.copy(accountId = id, chosenForSeries = form.chosenForSeries + SeriesField.Account),
                ).withAccountChange(from = current)
                swaps -> current.withAccountsSwapped()
                toPicker -> current.copy(form = form.copy(counterAccountId = id)).withAccountChange(from = current)
                else -> current.copy(form = form.copy(accountId = id)).withAccountChange(from = current)
            }
        }
        quickText.touch(if (state.picker == EntryPicker.To) QuickField.Counter else QuickField.Account)
        if (_uiState.value.form.counterAccountId != state.form.counterAccountId) quickText.touch(QuickField.Counter)
        if (_uiState.value.form.accountId != state.form.accountId) quickText.touch(QuickField.Account)
        if (valuesMovedBetween(state, _uiState.value)) quickText.touch(QuickField.Amount)
        _uiState.update {
            it.copy(
                picker = null,
                saveFailed = false,
                accountError = false,
                counterError = false,
                saveIssue = null,
            )
        }
        refreshStatementMoves()
    }

    override fun swapAccounts() {
        val before = _uiState.value
        updateState { it.withAccountsSwapped() }
        quickText.touch(QuickField.Account, QuickField.Counter)
        if (valuesMovedBetween(before, _uiState.value)) quickText.touch(QuickField.Amount)
    }

    private fun valuesMovedBetween(before: TransactionEditUiState, after: TransactionEditUiState) =
        before.crossCurrency && before.form.counterAmount.magnitudeCents > 0L &&
            after.form.amount == before.form.counterAmount && after.form.accountId == before.form.counterAccountId

    override fun setDatePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(datePickerVisible = visible, picker = if (visible) null else it.picker) }
    }

    override fun createCategory() {
        if (_uiState.value.picker != EntryPicker.Category) return
        val income = _uiState.value.form.type == TransactionType.INCOME
        val newId = ids.newId()
        pendingCategoryId = newId
        _uiState.update { it.copy(picker = null) }
        val navKey = CategoryEditNavKey(incomeFlow = income, newCategoryId = newId)
        _uiEvent.emitEvent(TransactionEditUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    override fun createAccount() {
        val newId = pendingAccountId?.takeIf { id -> allAccounts.none { it.id == id } } ?: ids.newId()
        pendingAccountId = newId
        _uiEvent.emitEvent(TransactionEditUiEvent.NavigateTo(NavigationModel(AccountEditNavKey(newAccountId = newId))))
    }

    override fun applyQuickEntry() {
        quickText.apply()
        _uiState.update { it.withCounterNormalized().withCategoryLead(reveal = true) }
        refreshStatementMoves()
    }

    override fun applyRepeat(entry: RepeatableEntry) {
        quickText.applyRepeat(entry)
        _uiState.update { it.withCounterNormalized().withCategoryLead(reveal = true) }
        refreshStatementMoves()
    }

    override fun save() {
        val state = _uiState.value
        if (state.status != EntryStatus.Ready || !state.formStatus.canSave || state.transferBlocked) return
        if (state.creatingTag) return
        val form = state.shownForm
        val today = state.today ?: return
        val series = state.canRepeat && form.repeat != EntryRepeat.None
        val draft = form.toDraft(id = formId, creating = !editing, today = today)
        if (draft == null && form.accountId != null) return
        val seriesDraft = if (series) {
            form.toSeriesDraft(
                id = if (editing) convertedSeriesId else formId,
                today = today,
                firstOnStatement = state.firstOnStatement,
            )
        } else {
            null
        }
        if (series && seriesDraft == null && form.categoryId != null) return
        val missingAmount = form.amount.magnitudeCents == 0L
        val missingCategory = form.type.entryCategoryFlow() != null && form.categoryId == null
        val missingAccount = form.accountId == null
        val missingCounter = form.type == TransactionType.TRANSFER && form.counterAccountId == null
        val missingCounterAmount = state.crossCurrency && form.counterAmount.magnitudeCents == 0L
        if (missingAmount || missingCategory || missingAccount || missingCounter || missingCounterAmount) {
            val field = when {
                missingAmount -> EntryField.Amount
                missingCategory -> EntryField.Category
                missingAccount -> EntryField.Account
                missingCounter -> EntryField.Counter
                else -> EntryField.CounterAmount
            }
            _uiState.update {
                it.copy(
                    amountError = missingAmount,
                    categoryError = missingCategory,
                    accountError = missingAccount,
                    counterError = missingCounter,
                    counterAmountError = missingCounterAmount,
                    saveIssue = null,
                    errorFocus = nextFocus(field),
                )
            }
            return
        }
        if (draft == null) return
        val seriesEdit = state.series
        val adjustment = form.toAdjustmentEdit(formId).takeIf { state.isAdjustment }
        if (series && state.installmentError != null) {
            _uiState.update { it.focusing(EntryField.Installments) }
            return
        }
        if (series && state.monthlyStartTooOld) {
            _uiState.update { it.focusing(EntryField.Repeat) }
            return
        }
        _uiState.update { it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = {
                    _uiState.update { it.copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic)) }
                },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                when (val outcome = saver.save(state, draft, seriesDraft, adjustment)) {
                    SaveOutcome.Ignored -> Unit
                    SaveOutcome.Unchanged -> _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                    is SaveOutcome.Saved -> {
                        _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                        messenger.show(outcome.message, outcome.undo)
                    }
                    is SaveOutcome.Rejected -> _uiState.update { it.withError(outcome.error) }
                }
            }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(status = EntryStatus.Loading) }
        load()
    }

    override fun requestClose() {
        _uiState.update { it.copy(formStatus = it.formStatus.requestClose(it.dirty)) }
    }

    override fun keepEditing() {
        _uiState.update { it.copy(formStatus = it.formStatus.keepEditing()) }
    }

    override fun discard() {
        _uiState.update { it.copy(formStatus = it.formStatus.discard()) }
    }

    private fun load() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(status = EntryStatus.Failed) } },
            ) {
                asyncTaskUtils.runAsyncTask {
                    categoryUses = categoryUseCounts(observeLedger().first().transactions)
                }
                val accountList = accounts.observeAll().first()
                val categoryList = categories.observeAll().first()
                applyLists(accountList, categoryList)
                val today = clock.today()
                val sourceId = key.transactionId ?: key.duplicateOfId
                val source = sourceId?.let { transactions.get(it) }
                val status = when {
                    sourceId != null && source == null -> EntryStatus.NotFound
                    source != null && !source.canOpenInForm() -> EntryStatus.NotEditable
                    !editing && accountList.selectableForEntry().isEmpty() -> EntryStatus.NoAccounts
                    else -> EntryStatus.Ready
                }
                if (status != EntryStatus.Ready) {
                    _uiState.update { it.copy(status = status, today = today) }
                    return@runAsyncTask
                }
                val seriesId = source?.seriesId?.takeIf { editing && key.editsSeries }
                val series = seriesId?.let { seriesRepository.get(it) }
                storedSeries = series
                seriesMembers = series?.let { transactions.getBySeries(it.id) }.orEmpty()
                val seriesInfo = if (source != null && series != null) {
                    seriesScopeReaches(series, seriesMembers, source.id, accountList, today)?.let { reaches ->
                        SeriesEditInfo(
                            installment = source.isInstallment,
                            targetId = source.id,
                            stored = series,
                            members = seriesMembers,
                            reaches = reaches,
                            position = source.installmentNumber,
                            count = series.installments,
                        )
                    }
                } else {
                    null
                }
                if (seriesId != null && seriesInfo == null) {
                    _uiState.update { it.copy(status = EntryStatus.NotFound, today = today) }
                    return@runAsyncTask
                }
                val form = formFactory.create(
                    key = key,
                    source = source,
                    today = today,
                    accounts = accountList,
                    categories = categoryList,
                    preferredAccountId = preferredAccountId,
                )
                val draft = drafts.read()
                pendingCategoryId = draft?.pendingCategoryId ?: pendingCategoryId
                _uiState.update {
                    val loaded = it.copy(
                        status = EntryStatus.Ready,
                        series = seriesInfo,
                        form = form,
                        today = today,
                    ).withCounterNormalized()
                    val reconciled = loaded.withOccurrencePayment(accountList)
                    reconciled.copy(initialForm = reconciled.form)
                        .restoring(draft, accountList)
                        .withCategoryLead(reveal = true)
                }
                val dayAfterLoad = clock.today()
                if (dayAfterLoad != today) _uiState.update { it.onDay(dayAfterLoad, allAccounts) }
                applyPendingCategory(categoryList)
                refreshStatementMoves()
                if (draft != null && _uiState.value.form.description.isNotBlank()) {
                    quickText.onTextChanged(_uiState.value.form.description)
                }
                if (editing && draft != null && draft.isOutdatedBy(_uiState.value.initialForm)) {
                    messenger.show(TransactionMessage.DraftDiscarded)
                }
            }
        }
    }

    private fun EntryDraft.isOutdatedBy(stored: EntryForm) =
        !startedFrom(stored) && form != initialForm && form != stored

    private fun EntryDraft.startedFrom(stored: EntryForm) = initialForm == if (form.settledTouched) {
        stored
    } else {
        stored.copy(settled = initialForm.settled, settledChoice = initialForm.settledChoice)
    }

    private fun EntryDraft.formOver(stored: EntryForm): EntryForm {
        val paymentLeftAlone = !form.settledTouched && form.settled == initialForm.settled &&
            form.settledChoice == initialForm.settledChoice
        return if (paymentLeftAlone) {
            form.copy(settled = stored.settled, settledChoice = stored.settledChoice)
        } else {
            form
        }
    }

    private fun TransactionEditUiState.restoring(
        draft: EntryDraft?,
        accountList: List<FinancialAccount>,
    ): TransactionEditUiState {
        if (draft == null || (editing && !draft.startedFrom(initialForm))) return this
        return copy(
            form = if (editing) draft.formOver(initialForm) else draft.form,
            initialForm = if (editing) initialForm else draft.initialForm,
            statementChoice = draft.statementChoice,
            quick = quick.copy(
                touched = draft.touched,
                written = draft.written,
                before = draft.beforeQuickEntry,
                appliedDescription = draft.appliedDescription,
            ),
        ).withCounterNormalized().withOccurrencePayment(accountList).withScope(draft.scope)
    }

    private fun keepDraft() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = uiState) { state ->
                val over = state.formStatus.closed ||
                    state.status == EntryStatus.NotFound || state.status == EntryStatus.NotEditable
                when {
                    over -> drafts.clear()
                    state.status != EntryStatus.Ready -> Unit
                    state.dirty || pendingCategoryId != null || state.series?.thisOnly == false ->
                        drafts.keep(state.toDraft())
                    else -> drafts.clear()
                }
            }
        }
    }

    private fun TransactionEditUiState.toDraft() = EntryDraft(
        form = form,
        initialForm = initialForm,
        statementChoice = statementChoice,
        pendingCategoryId = pendingCategoryId,
        touched = quick.touched,
        written = quick.written,
        beforeQuickEntry = quick.before,
        appliedDescription = quick.appliedDescription,
        scope = series?.scope ?: SeriesScope.THIS_ONLY,
    )

    private fun refreshStatementMoves() {
        _uiState.update { state ->
            val info = state.series
            val series = storedSeries
            val target = key.transactionId
            val accountId = state.shownForm.accountId
            val date = state.shownForm.date
            val today = state.today
            val unchanged = if (info?.thisOnly == false) {
                !state.shownForm.differsForSeries(SeriesField.Account, state.initialForm)
            } else {
                accountId == state.initialForm.accountId && date == state.initialForm.date
            }
            val moving = if (
                info == null || !info.installment || series == null || target == null || today == null ||
                accountId == null || unchanged || (info.thisOnly && state.keepsOutOfStatement)
            ) {
                null
            } else {
                installmentsMovingToStatement(
                    series, seriesMembers, target, info.scope, accountId, allAccounts, today,
                    date.takeIf { info.thisOnly },
                )
            }
            val moves = moving?.count ?: 0
            val awaiting = moving?.awaiting == true
            val paid = moving?.paidAfterAwaiting ?: 0
            state.copy(statementMoves = moves, statementMovesAwait = awaiting, statementPaidAfterAwaiting = paid)
        }
    }

    private fun observeLists() {
        viewModelScope.launch {
            val flow = combine(accounts.observeAll(), categories.observeAll()) { accountList, categoryList ->
                accountList to categoryList
            }
            asyncTaskUtils.runFlowTask(flow = flow, onError = { readFailed() }) {
                applyLists(it.first, it.second)
                applyPendingCategory(it.second)
                applyPendingAccount(it.first)
                _uiState.update { state -> state.withOccurrencePayment(allAccounts) }
                refreshStatementMoves()
            }
        }
    }

    private suspend fun readFailed() {
        if (readFailureShown) return
        readFailureShown = true
        messenger.show(TransactionMessage.ReadFailed)
    }

    private fun observeTagList() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = observeTags(), onError = { readFailed() }) { tags ->
                _uiState.update { it.copy(tags = tags) }
            }
        }
    }

    private fun observeInstitutions() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = institutions.observeLogos()) { logos ->
                _uiState.update { it.copy(logos = logos) }
            }
        }
    }

    private fun observeLedgerBalances() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = observeLedger(), onError = { readFailed() }) { ledger ->
                _uiState.update { it.copy(ledger = ledger) }
            }
        }
    }

    private fun observeToday() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = clock.observeToday(), onError = { readFailed() }) { today ->
                _uiState.update { state ->
                    val date = state.form.date
                    val next = state.copy(today = today)
                    val stale = state.status == EntryStatus.Ready && state.series == null &&
                        state.form.settled && date != null && !canSettleEntry(date, today, state.settlesAsInstallment)
                    next.copy(form = if (stale) state.form.copy(settled = false) else state.form)
                        .onDay(today, allAccounts)
                }
                refreshStatementMoves()
            }
        }
    }

    private fun applyLists(accountList: List<FinancialAccount>, categoryList: List<Category>) {
        allAccounts = accountList
        val categoryOrder = compareBy<Category>(
            { it.isProtected },
            { -(categoryUses[it.id] ?: 0) },
            { it.name.lowercase() },
        )
        _uiState.update {
            it.copy(
                accounts = accountList.sortedBy { account -> account.name.lowercase() }
                    .map { account ->
                        AccountOption(
                            id = account.id,
                            name = account.name,
                            sigla = account.sigla,
                            archived = account.isArchived,
                            settleInstallmentsFrom = account.settleInstallmentsFrom,
                            institutionIspb = account.institutionIspb,
                            currency = account.currency,
                            statementClosingDay = account.statementClosingDay,
                            openingDate = account.openingDate,
                        )
                    },
                categories = categoryList.sortedWith(categoryOrder)
                    .map { category ->
                        CategoryOption(category.id, category.name, category.flow, category.displayIcon)
                    },
            ).withCategoryLead()
        }
    }

    private fun applyPendingCategory(categoryList: List<Category>) {
        val id = pendingCategoryId ?: return
        if (_uiState.value.status != EntryStatus.Ready) return
        val category = categoryList.firstOrNull { it.id == id } ?: return
        pendingCategoryId = null
        if (category.flow == _uiState.value.form.type.entryCategoryFlow()) applyCategory(id, reveal = true)
    }

    private fun applyPendingAccount(accountList: List<FinancialAccount>) {
        val id = pendingAccountId ?: return
        if (_uiState.value.status != EntryStatus.NoAccounts) return
        if (accountList.none { it.id == id && !it.isArchived }) return
        pendingAccountId = null
        preferredAccountId = id
        _uiState.update { it.copy(status = EntryStatus.Loading) }
        load()
    }

    private fun applyCategory(id: String, reveal: Boolean) {
        quickText.touch(QuickField.Category)
        updateForm { form ->
            if (form.type == TransactionType.INCOME) {
                form.copy(incomeCategoryId = id)
            } else {
                form.copy(expenseCategoryId = id)
            }
        }
        _uiState.update {
            val cleared = it.copy(categoryError = false)
            if (reveal) cleared.withCategoryLead(reveal = true) else cleared
        }
    }

    private fun updateForm(transform: (EntryForm) -> EntryForm) {
        updateState { it.copy(form = transform(it.form)) }
    }

    private fun updateState(tapped: Boolean = false, transform: (TransactionEditUiState) -> TransactionEditUiState) {
        _uiState.update { state ->
            if (state.status != EntryStatus.Ready) {
                state
            } else {
                transform(state).withCounterNormalized().withStatementChoiceKept(from = state)
                    .withPaidAheadKept(from = state, tapped = tapped).withCategoryLead()
                    .withOccurrencePayment(allAccounts)
            }
        }
    }

    private fun FinancialTransaction.canOpenInForm() = when {
        type == TransactionType.ADJUSTMENT -> editing
        seriesId == null -> true
        else -> !editing || key.editsSeries
    }

    private fun nextFocus(field: EntryField) = ErrorFocus(field, ++errorAttempts)

    private fun TransactionEditUiState.focusing(field: EntryField) = copy(
        errorFocus = nextFocus(field),
        optionsOpen = optionsOpen || field.inOptions,
    )

    private fun TransactionEditUiState.clearErrors() = copy(
        amountError = false,
        categoryError = false,
        accountError = false,
        counterError = false,
        counterAmountError = false,
        saveIssue = null,
        saveFailed = false,
        errorFocus = null,
    )

    private fun TransactionEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.ZeroAmount -> copy(amountError = true, errorFocus = nextFocus(EntryField.Amount))
        FinanceError.MissingCategory, FinanceError.CategoryNotFound ->
            copy(categoryError = true, errorFocus = nextFocus(EntryField.Category))
        FinanceError.AccountNotFound -> copy(accountError = true, errorFocus = nextFocus(EntryField.Account))
        FinanceError.MonthlyStartTooOld -> focusing(EntryField.Repeat)
        FinanceError.MissingCounterAccount, FinanceError.SameAccount ->
            copy(counterError = true, errorFocus = nextFocus(EntryField.Counter))
        FinanceError.MissingCounterAmount, FinanceError.InvalidCounterAmount -> if (crossCurrency) {
            copy(
                counterAmountError = true,
                errorFocus = nextFocus(EntryField.CounterAmount),
            )
        } else {
            copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic))
        }
        FinanceError.FutureSettlement ->
            copy(saveIssue = SaveIssue.FutureSettlement, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.AmountTooLarge ->
            copy(saveIssue = SaveIssue.AmountTooLarge, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.OccurrenceSettled ->
            copy(saveIssue = SaveIssue.NothingPending, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.CurrencyMismatch ->
            copy(saveIssue = SaveIssue.Mismatch, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.UnexpectedCounterAmount ->
            copy(saveIssue = SaveIssue.UnexpectedCounterAmount, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.InvalidInstallmentCount, FinanceError.AmountTooSmallForInstallments ->
            focusing(EntryField.Installments)
        FinanceError.TransactionNotFound -> copy(status = EntryStatus.NotFound)
        FinanceError.NotEditableTransaction -> copy(status = EntryStatus.NotEditable)
        else -> copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic))
    }
}

