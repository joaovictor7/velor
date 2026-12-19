package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.earliestMonthlyStart
import app.velor.core.domain.finance.rule.installmentsMovingToStatement
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.defaultCounterAccountId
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
import app.velor.feature.transactions.domain.quickentry.QuickEntryContext
import app.velor.feature.transactions.presentation.message.TransactionMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

internal class TransactionEditViewModel(
    private val key: TransactionEditNavKey,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val transactions: FinancialTransactionRepository,
    private val seriesRepository: TransactionSeriesRepository,
    private val saveTransaction: SaveTransactionUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val createSeries: CreateSeriesUseCase,
    private val undoCreateSeries: UndoCreateSeriesUseCase,
    private val editSeries: EditSeriesOccurrenceUseCase,
    private val undoSeries: UndoSeriesChangeUseCase,
    private val formFactory: EntryFormFactory,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val interpretQuickEntry: InterpretQuickEntryUseCase,
    private val quickEntryContext: GetQuickEntryContextUseCase,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TransactionEditUiState>, UiEvent<TransactionEditUiEvent>, TransactionEditIntentReceiver {

    override val intentReceiver = this

    private val editing = key.transactionId != null
    private val quickEnabled = !editing && key.duplicateOfId == null
    private val _uiState = MutableStateFlow(
        TransactionEditUiState(
            isNew = !editing,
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

    private val formId = key.transactionId ?: key.entryId ?: ids.newId()
    private var allAccounts: List<FinancialAccount> = emptyList()
    private var pendingCategoryId: String? = null
    private var pendingAccountId: String? = null
    private var preferredAccountId: String? = key.accountId
    private var errorAttempts = 0
    private var storedSeries: TransactionSeries? = null
    private var seriesMembers: List<FinancialTransaction> = emptyList()
    private var quickContext: QuickEntryContext? = null
    private var quickJob: Job? = null

    init {
        load()
        observeLists()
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
        if (type == _uiState.value.form.type) return
        updateForm { it.withType(type) { accountId -> defaultCounterAccountId(allAccounts, accountId) } }
        touch(QuickField.Type)
        _uiState.update { it.clearErrors() }
    }

    override fun pressAmountKey(key: AmountKey) {
        if (_uiState.value.series?.installment == true) return
        updateForm { it.copy(amount = it.amount.press(key, signAllowed = false)) }
        touch(QuickField.Amount)
        _uiState.update { it.copy(amountError = false, saveFailed = false) }
    }

    override fun setDescription(value: String) {
        val description = value.take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
        if (description == _uiState.value.form.description) return
        updateForm { it.copy(description = description) }
        onTextChanged(description)
    }

    override fun setDate(date: LocalDate) {
        val today = _uiState.value.today ?: return
        updateForm { it.withDate(date, today) }
        touch(QuickField.Date)
        _uiState.update { it.copy(datePickerVisible = false, saveFailed = false) }
    }

    override fun setDayOfMonth(value: String) {
        val digits = value.filter { it.isDigit() }.take(DAY_OF_MONTH_MAX_DIGITS)
        if (digits == _uiState.value.form.dayOfMonth) return
        updateForm { it.copy(dayOfMonth = digits) }
        _uiState.update { it.copy(dayError = false, saveFailed = false) }
    }

    override fun setSettled(value: Boolean) {
        if (value && !_uiState.value.canSettle) return
        updateForm { it.copy(settled = value, settledChoice = value) }
    }

    override fun setRepeat(repeat: EntryRepeat) {
        val state = _uiState.value
        if (!state.canRepeat || repeat == state.form.repeat) return
        if (repeat == EntryRepeat.Installments && state.form.type != TransactionType.EXPENSE) return
        updateForm { it.copy(repeat = repeat) }
        touch(QuickField.Installments)
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun setInstallmentCount(value: String) {
        val digits = value.filter { it.isDigit() }.take(INSTALLMENT_COUNT_MAX_DIGITS)
        if (digits == _uiState.value.form.installmentCount) return
        updateForm { it.copy(installmentCount = digits) }
        touch(QuickField.Installments)
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun setInstallmentMode(mode: InstallmentAmountMode) {
        updateForm { it.copy(installmentMode = mode) }
        touch(QuickField.Installments)
    }

    override fun setExcludedFromTotals(value: Boolean) {
        updateForm { it.copy(excludedFromTotals = value) }
    }

    override fun toggleMoreOptions() {
        _uiState.update { it.copy(moreOptionsOpen = !it.moreOptionsOpen) }
    }

    override fun setPicker(picker: EntryPicker?) {
        _uiState.update { it.copy(picker = picker) }
    }

    override fun selectCategory(id: String) {
        if (_uiState.value.categoriesOfFlow.none { it.id == id }) return
        applyCategory(id)
        _uiState.update { it.copy(picker = null, categoryError = false) }
    }

    override fun selectAccount(id: String) {
        val state = _uiState.value
        if (state.pickableAccounts.none { it.id == id }) return
        updateForm { form ->
            val counter = form.counterAccountId
            when (state.picker) {
                EntryPicker.To -> if (id == form.accountId && counter != null) {
                    form.copy(accountId = counter, counterAccountId = id)
                } else {
                    form.copy(counterAccountId = id)
                }
                else -> if (id == counter) {
                    form.copy(accountId = id, counterAccountId = form.accountId)
                } else {
                    form.copy(accountId = id)
                }
            }
        }
        touch(if (state.picker == EntryPicker.To) QuickField.Counter else QuickField.Account)
        if (_uiState.value.form.counterAccountId != state.form.counterAccountId) touch(QuickField.Counter)
        if (_uiState.value.form.accountId != state.form.accountId) touch(QuickField.Account)
        _uiState.update { it.copy(picker = null, saveFailed = false, accountError = false, counterError = false) }
        refreshStatementMoves()
    }

    override fun swapAccounts() {
        updateForm { form ->
            val counter = form.counterAccountId ?: return@updateForm form
            form.copy(accountId = counter, counterAccountId = form.accountId)
        }
        touch(QuickField.Account, QuickField.Counter)
    }

    override fun setDatePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(datePickerVisible = visible) }
    }

    override fun setKeypadVisible(visible: Boolean) {
        if (visible && _uiState.value.series?.installment == true) return
        _uiState.update { if (it.keypadVisible == visible) it else it.copy(keypadVisible = visible) }
    }

    override fun continueFromAmount() {
        val state = _uiState.value
        if (state.form.amount.magnitudeCents == 0L) {
            _uiState.update { it.copy(amountError = true, errorFocus = nextFocus(EntryField.Amount)) }
        } else {
            setKeypadVisible(false)
        }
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
        _uiState.update { state ->
            val merge = state.quickPreview ?: return@update state
            state.copy(
                form = merge.form,
                picker = null,
                keypadVisible = false,
                amountError = false,
                categoryError = false,
                accountError = false,
                counterError = false,
                saveFailed = false,
                errorFocus = null,
                quick = state.quick.copy(appliedDescription = merge.form.description),
            )
        }
        refreshQuick()
        refreshStatementMoves()
    }

    override fun save() {
        val state = _uiState.value
        if (state.status != EntryStatus.Ready || !state.formStatus.canSave || state.transferBlocked) return
        val form = state.form
        val today = state.today ?: return
        val series = state.canRepeat && form.repeat != EntryRepeat.None
        val draft = form.toDraft(id = formId, creating = !editing, today = today) ?: return
        val seriesDraft = if (series) form.toSeriesDraft(id = formId, today = today) else null
        if (series && seriesDraft == null && form.categoryId != null) return
        val missingAmount = form.amount.magnitudeCents == 0L
        val missingCategory = form.type.entryCategoryFlow() != null && form.categoryId == null
        val missingCounter = form.type == TransactionType.TRANSFER && form.counterAccountId == null
        if (missingAmount || missingCategory || missingCounter) {
            val field = when {
                missingAmount -> EntryField.Amount
                missingCategory -> EntryField.Category
                else -> EntryField.Counter
            }
            _uiState.update {
                it.copy(
                    amountError = missingAmount,
                    categoryError = missingCategory,
                    counterError = missingCounter,
                    errorFocus = nextFocus(field),
                )
            }
            return
        }
        val seriesEdit = state.series
        val day = form.dayOfMonthValue
        if (seriesEdit != null && day !in 1..FinanceLimits.MAX_DAY_OF_MONTH) {
            _uiState.update { it.copy(dayError = true, errorFocus = nextFocus(EntryField.Day)) }
            return
        }
        if (series && state.installmentError != null) {
            _uiState.update { it.copy(errorFocus = nextFocus(EntryField.Installments)) }
            return
        }
        if (series && state.monthlyStartTooOld) {
            _uiState.update { it.copy(errorFocus = nextFocus(EntryField.Repeat)) }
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
                if (seriesEdit != null) {
                    saveOccurrenceEdit(state, seriesEdit)
                    return@runAsyncTask
                }
                if (seriesDraft != null) {
                    saveSeries(seriesDraft)
                    return@runAsyncTask
                }
                when (val result = saveTransaction(draft)) {
                    is FinanceResult.Success -> {
                        _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                        messenger.show(TransactionMessage.Saved) { undoSave(result.value) }
                    }
                    is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
                }
            }
        }
    }

    private suspend fun saveOccurrenceEdit(state: TransactionEditUiState, info: SeriesEditInfo) {
        val edit = state.form.toOccurrenceEdit(state.initialForm, info.installment)
        val scope = info.scope.toSeriesScope()
        val target = key.transactionId ?: return
        when (val result = editSeries(target, scope, edit)) {
            is FinanceResult.Success -> {
                _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                val message = if (scope == SeriesScope.THIS_ONLY) {
                    TransactionMessage.Saved
                } else {
                    TransactionMessage.SeriesSaved
                }
                messenger.show(message) { undoSeries(result.value) }
            }
            is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
        }
    }

    private suspend fun saveSeries(draft: SeriesDraft) {
        when (val result = createSeries(draft)) {
            is FinanceResult.Success -> {
                _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                val message = if (draft.kind == SeriesKind.INSTALLMENT) {
                    TransactionMessage.InstallmentsSaved
                } else {
                    TransactionMessage.MonthlySaved
                }
                messenger.show(message) { undoCreateSeries(result.value) }
            }
            is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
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
                val seriesId = source?.seriesId
                val editScope = key.seriesScope?.takeIf { editing && seriesId != null }
                val series = if (editScope != null && seriesId != null) seriesRepository.get(seriesId) else null
                if (editScope != null && series == null) {
                    _uiState.update { it.copy(status = EntryStatus.NotFound, today = today) }
                    return@runAsyncTask
                }
                storedSeries = series
                seriesMembers = series?.takeIf { it.kind == SeriesKind.INSTALLMENT }
                    ?.let { transactions.getBySeries(it.id) }.orEmpty()
                val form = formFactory.create(
                    key = key,
                    source = source,
                    today = today,
                    accounts = accountList,
                    categories = categoryList,
                    preferredAccountId = preferredAccountId,
                    series = series.takeIf { editScope == SeriesEditScope.THIS_AND_NEXT },
                )
                val seriesInfo = editScope?.let { SeriesEditInfo(it, installment = source?.isInstallment == true) }
                _uiState.update {
                    it.copy(
                        status = EntryStatus.Ready,
                        series = seriesInfo,
                        form = form,
                        initialForm = form,
                        today = today,
                        keypadVisible = source == null || form.amount.magnitudeCents == 0L,
                        moreOptionsOpen = form.excludedFromTotals,
                    )
                }
                applyPendingCategory(categoryList)
                refreshStatementMoves()
            }
        }
    }

    private fun refreshStatementMoves() {
        _uiState.update { state ->
            val info = state.series
            val series = storedSeries
            val target = key.transactionId
            val accountId = state.form.accountId
            val today = state.today
            val moves = if (
                info == null || !info.installment || series == null || target == null || today == null ||
                accountId == null || accountId == state.initialForm.accountId
            ) {
                0
            } else {
                installmentsMovingToStatement(
                    series, seriesMembers, target, info.scope.toSeriesScope(), accountId, allAccounts, today,
                )
            }
            if (moves == state.statementMoves) state else state.copy(statementMoves = moves)
        }
    }

    private fun SeriesEditScope.toSeriesScope() =
        if (this == SeriesEditScope.THIS_ONLY) SeriesScope.THIS_ONLY else SeriesScope.THIS_AND_NEXT

    private fun observeLists() {
        viewModelScope.launch {
            val flow = combine(accounts.observeAll(), categories.observeAll()) { accountList, categoryList ->
                accountList to categoryList
            }
            asyncTaskUtils.runFlowTask(flow = flow) {
                applyLists(it.first, it.second)
                applyPendingCategory(it.second)
                applyPendingAccount(it.first)
                refreshStatementMoves()
            }
        }
    }

    private fun observeToday() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = clock.observeToday()) { today ->
                _uiState.update { state ->
                    val date = state.form.date
                    val stale = state.status == EntryStatus.Ready && state.form.settled &&
                        date != null && !canSettleEntry(date, today)
                    val form = if (stale) state.form.copy(settled = false) else state.form
                    state.copy(today = today, form = form)
                }
            }
        }
    }

    private fun applyLists(accountList: List<FinancialAccount>, categoryList: List<Category>) {
        allAccounts = accountList
        val categoryOrder = compareBy<Category>({ it.isProtected }, { it.name.lowercase() })
        _uiState.update {
            it.copy(
                accounts = accountList.sortedBy { account -> account.name.lowercase() }
                    .map { account ->
                        AccountOption(
                            account.id,
                            account.name,
                            account.sigla,
                            account.isArchived,
                            account.settleInstallmentsFrom,
                        )
                    },
                categories = categoryList.sortedWith(categoryOrder)
                    .map { category -> CategoryOption(category.id, category.name, category.sigla, category.flow) },
            )
        }
    }

    private fun applyPendingCategory(categoryList: List<Category>) {
        val id = pendingCategoryId ?: return
        if (_uiState.value.status != EntryStatus.Ready) return
        val category = categoryList.firstOrNull { it.id == id } ?: return
        pendingCategoryId = null
        if (category.flow == _uiState.value.form.type.entryCategoryFlow()) applyCategory(id)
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

    private fun touch(vararg fields: QuickField) {
        if (!quickEnabled) return
        _uiState.update { state ->
            if (state.quick.touched.containsAll(fields.toList())) {
                state
            } else {
                state.copy(quick = state.quick.copy(touched = state.quick.touched + fields))
            }
        }
    }

    private fun onTextChanged(text: String) {
        if (!quickEnabled) return
        if (text.isNotBlank() && quickJob == null) {
            quickJob = viewModelScope.launch {
                asyncTaskUtils.runFlowTask(flow = quickEntryContext()) {
                    quickContext = it
                    refreshQuick()
                }
            }
        }
        refreshQuick()
    }

    private fun refreshQuick() {
        if (!quickEnabled) return
        val context = quickContext
        val text = _uiState.value.form.description
        val draft = if (context == null || text.isBlank()) null else interpretQuickEntry(text, context)
        _uiState.update { state ->
            if (state.quick.draft == draft) state else state.copy(quick = state.quick.copy(draft = draft))
        }
    }

    private fun applyCategory(id: String) {
        touch(QuickField.Category)
        updateForm { form ->
            if (form.type == TransactionType.INCOME) {
                form.copy(incomeCategoryId = id)
            } else {
                form.copy(expenseCategoryId = id)
            }
        }
    }

    private fun updateForm(transform: (EntryForm) -> EntryForm) {
        _uiState.update { state ->
            if (state.status != EntryStatus.Ready) state else state.copy(form = transform(state.form))
        }
    }

    private fun FinancialTransaction.canOpenInForm() = when {
        type == TransactionType.ADJUSTMENT -> false
        seriesId == null -> true
        else -> !editing || key.seriesScope != null
    }

    private fun nextFocus(field: EntryField) = ErrorFocus(field, ++errorAttempts)

    private fun TransactionEditUiState.clearErrors() = copy(
        amountError = false,
        categoryError = false,
        accountError = false,
        counterError = false,
        dayError = false,
        saveFailed = false,
        errorFocus = null,
    )

    private fun TransactionEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.ZeroAmount -> copy(amountError = true, errorFocus = nextFocus(EntryField.Amount))
        FinanceError.MissingCategory, FinanceError.CategoryNotFound ->
            copy(categoryError = true, errorFocus = nextFocus(EntryField.Category))
        FinanceError.AccountNotFound -> copy(accountError = true, errorFocus = nextFocus(EntryField.Account))
        FinanceError.InvalidDayOfMonth -> copy(dayError = true, errorFocus = nextFocus(EntryField.Day))
        FinanceError.MonthlyStartTooOld -> copy(errorFocus = nextFocus(EntryField.Repeat))
        FinanceError.MissingCounterAccount, FinanceError.SameAccount ->
            copy(counterError = true, errorFocus = nextFocus(EntryField.Counter))
        FinanceError.InvalidInstallmentCount, FinanceError.AmountTooSmallForInstallments ->
            copy(errorFocus = nextFocus(EntryField.Installments))
        FinanceError.TransactionNotFound -> copy(status = EntryStatus.NotFound)
        FinanceError.NotEditableTransaction -> copy(status = EntryStatus.NotEditable)
        else -> copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic))
    }
}

private const val DAY_OF_MONTH_MAX_DIGITS = 2
