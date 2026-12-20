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
import app.velor.core.domain.finance.model.byIspb
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.rule.seriesImpact
import app.velor.core.domain.finance.rule.earliestMonthlyStart
import app.velor.core.domain.finance.rule.installmentsMovingToStatement
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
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
import app.velor.feature.transactions.presentation.message.TransactionMessage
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
    private val institutions: InstitutionRepository,
    private val observeLedger: ObserveLedgerUseCase,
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
            editingId = key.transactionId,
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
    private val quickText =
        QuickEntryText(_uiState, viewModelScope, interpretQuickEntry, quickEntryContext, asyncTaskUtils)

    init {
        load()
        observeLists()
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
        if (type == _uiState.value.form.type) return
        updateForm { it.withType(type) { accountId -> defaultCounterAccountId(allAccounts, accountId) } }
        quickText.touch(QuickField.Type)
        _uiState.update { it.clearErrors().copy(currencyNotice = null).withCategoryLead(reveal = true) }
    }

    override fun pressAmountKey(key: AmountKey) {
        val toCounter = _uiState.value.counterAmountActive
        if (!toCounter && _uiState.value.series?.amountLocked == true) return
        updateState { state ->
            if (state.counterAmountActive) {
                state.copy(
                    form = state.form.copy(counterAmount = state.form.counterAmount.press(key, signAllowed = false)),
                    counterAmountError = false,
                    currencyIssue = null,
                    saveFailed = false,
                )
            } else {
                state.copy(
                    form = state.form.copy(amount = state.form.amount.press(key, signAllowed = false)),
                    amountError = false,
                    currencyNotice = null,
                    currencyIssue = null,
                    saveFailed = false,
                )
            }
        }
        if (!toCounter) quickText.touch(QuickField.Amount)
    }

    override fun setDescription(value: String) {
        val description = value.take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
        if (description == _uiState.value.form.description) return
        updateForm { it.copy(description = description) }
        quickText.onTextChanged(description)
    }

    override fun setDate(date: LocalDate) {
        val today = _uiState.value.today ?: return
        updateForm { it.withDate(date, today) }
        quickText.touch(QuickField.Date)
        _uiState.update { it.copy(picker = null, datePickerVisible = false, saveFailed = false) }
    }

    override fun setDayOfMonth(value: String) {
        if (_uiState.value.series?.paidOnly == true) return
        val digits = value.filter { it.isDigit() }.take(DAY_OF_MONTH_MAX_DIGITS)
        if (digits == _uiState.value.form.dayOfMonth) return
        updateForm { it.copy(dayOfMonth = digits) }
        _uiState.update { it.copy(dayError = false, saveFailed = false) }
    }

    override fun setSettled(value: Boolean) {
        if (value && !_uiState.value.canSettle) return
        updateForm { it.copy(settled = value, settledChoice = value) }
    }

    override fun setFirstOnStatement(value: Boolean) {
        if (!_uiState.value.offersStatementChoice) return
        updateForm { it.copy(firstOnStatement = value) }
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun setRepeat(repeat: EntryRepeat) {
        val state = _uiState.value
        if (!state.canRepeat || repeat == state.form.repeat) return
        if (repeat == EntryRepeat.Installments && state.form.type != TransactionType.EXPENSE) return
        updateForm { it.copy(repeat = repeat) }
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

    override fun setInstallmentMode(mode: InstallmentAmountMode) {
        updateForm { it.copy(installmentMode = mode) }
        quickText.touch(QuickField.Installments)
    }

    override fun setExcludedFromTotals(value: Boolean) {
        if (_uiState.value.series?.paidOnly == true) return
        updateForm { it.copy(excludedFromTotals = value) }
    }

    override fun toggleMoreOptions() {
        _uiState.update { it.copy(moreOptionsOpen = !it.moreOptionsOpen) }
    }

    override fun setPicker(picker: EntryPicker?) {
        _uiState.update {
            val locked = picker != null && picker != EntryPicker.Category && it.series?.paidOnly == true
            if (locked) it else it.copy(picker = picker)
        }
    }

    override fun selectCategory(id: String, fromTile: Boolean) {
        if (_uiState.value.categoriesOfFlow.none { it.id == id } || _uiState.value.saving) return
        applyCategory(id, reveal = !fromTile)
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
        quickText.touch(if (state.picker == EntryPicker.To) QuickField.Counter else QuickField.Account)
        if (_uiState.value.form.counterAccountId != state.form.counterAccountId) quickText.touch(QuickField.Counter)
        if (_uiState.value.form.accountId != state.form.accountId) quickText.touch(QuickField.Account)
        _uiState.update {
            it.copy(
                picker = null,
                saveFailed = false,
                accountError = false,
                counterError = false,
                currencyIssue = null,
            ).withCurrencyNotice(from = state)
        }
        refreshStatementMoves()
    }

    override fun swapAccounts() {
        updateState { state ->
            val form = state.form
            val counter = form.counterAccountId ?: return@updateState state
            val swapped = form.copy(accountId = counter, counterAccountId = form.accountId)
            if (state.crossCurrency && form.counterAmount.magnitudeCents > 0L) {
                state.copy(
                    form = swapped.copy(amount = form.counterAmount, counterAmount = form.amount),
                    currencyNotice = null,
                )
            } else {
                state.copy(form = swapped).withCurrencyNotice(from = state)
            }
        }
        quickText.touch(QuickField.Account, QuickField.Counter)
    }

    override fun setCounterAmountTargeted(targeted: Boolean) {
        _uiState.update { state ->
            when {
                state.status != EntryStatus.Ready -> state
                !targeted -> state.copy(counterTargeted = false)
                state.crossCurrency && !state.saving -> state.copy(counterTargeted = true, keypadVisible = true)
                else -> state
            }
        }
    }

    override fun setDatePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(datePickerVisible = visible, picker = if (visible) null else it.picker) }
    }

    override fun setKeypadVisible(visible: Boolean) {
        if (visible && _uiState.value.series?.amountLocked == true) return
        _uiState.update {
            if (it.keypadVisible == visible) it else it.copy(keypadVisible = visible, counterTargeted = false)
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
        quickText.apply()
        _uiState.update { it.withCounterNormalized().withCategoryLead(reveal = true) }
        refreshStatementMoves()
    }

    override fun save() {
        val state = _uiState.value
        if (state.status != EntryStatus.Ready || !state.formStatus.canSave || state.transferBlocked) return
        val form = state.form
        val today = state.today ?: return
        val series = state.canRepeat && form.repeat != EntryRepeat.None
        val draft = form.toDraft(id = formId, creating = !editing, today = today)
        if (draft == null && form.accountId != null) return
        val seriesDraft = if (series) form.toSeriesDraft(id = formId, today = today) else null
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
                    counterTargeted = when (field) {
                        EntryField.CounterAmount -> true
                        EntryField.Amount -> false
                        else -> it.counterTargeted
                    },
                    keypadVisible = it.keypadVisible || field == EntryField.CounterAmount,
                    currencyIssue = null,
                    errorFocus = nextFocus(field),
                )
            }
            return
        }
        if (draft == null) return
        val seriesEdit = state.series
        val day = form.dayOfMonthValue
        if (seriesEdit != null && day !in 1..FinanceLimits.MAX_DAY_OF_MONTH) {
            _uiState.update { it.copy(dayError = true).focusing(EntryField.Day) }
            return
        }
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
        val edit = state.form.toOccurrenceEdit(state.initialForm, info.amountLocked)
        if (edit.isEmpty) {
            _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
            return
        }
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
                seriesMembers = series?.let { transactions.getBySeries(it.id) }.orEmpty()
                val form = formFactory.create(
                    key = key,
                    source = source,
                    today = today,
                    accounts = accountList,
                    categories = categoryList,
                    preferredAccountId = preferredAccountId,
                    series = series.takeIf { editScope == SeriesEditScope.THIS_AND_NEXT },
                )
                val differs = editScope == SeriesEditScope.THIS_AND_NEXT && source != null && series != null &&
                    source.withSeriesValues(series) != source
                val impact = if (series != null && source != null) {
                    seriesImpact(series, seriesMembers, source.id, accountList, today)
                } else {
                    null
                }
                val seriesInfo = editScope?.let {
                    SeriesEditInfo(
                        it,
                        installment = source?.isInstallment == true,
                        differsFromSeries = differs,
                        impact = impact,
                    )
                }
                _uiState.update {
                    val loaded = it.copy(
                        status = EntryStatus.Ready,
                        series = seriesInfo,
                        form = form,
                        today = today,
                        keypadVisible = source == null || form.amount.magnitudeCents == 0L,
                        moreOptionsOpen = form.excludedFromTotals,
                    ).withCounterNormalized()
                    loaded.copy(initialForm = loaded.form).withCategoryLead(reveal = true)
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

    private fun observeInstitutions() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = institutions.observeCatalog()) { catalog ->
                val logos = catalog.byIspb().mapNotNull { (ispb, institution) ->
                    institution.logoUrl?.let { ispb to it }
                }
                _uiState.update { it.copy(logos = logos.toMap()) }
            }
        }
    }

    private fun observeLedgerBalances() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = observeLedger()) { ledger ->
                _uiState.update { it.copy(ledger = ledger) }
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
                    state.copy(today = today, form = form).withStatementChoiceReset()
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
                            account.institutionIspb,
                            account.currency,
                        )
                    },
                categories = categoryList.sortedWith(categoryOrder)
                    .map { category ->
                        CategoryOption(category.id, category.name, category.flow, category.displayIcon)
                    },
            ).withStatementChoiceReset().withCategoryLead()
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

    private fun updateState(transform: (TransactionEditUiState) -> TransactionEditUiState) {
        _uiState.update { state ->
            if (state.status != EntryStatus.Ready) {
                state
            } else {
                transform(state).withCounterNormalized().withStatementChoiceReset().withCategoryLead()
            }
        }
    }

    private fun TransactionEditUiState.withCurrencyNotice(from: TransactionEditUiState): TransactionEditUiState {
        val changed = account(form.accountId) != null && from.account(from.form.accountId) != null &&
            currency != from.currency && form.amount.magnitudeCents > 0L
        return copy(currencyNotice = currency.takeIf { changed })
    }

    private fun FinancialTransaction.canOpenInForm() = when {
        type == TransactionType.ADJUSTMENT -> false
        seriesId == null -> true
        else -> !editing || key.seriesScope != null
    }

    private fun nextFocus(field: EntryField) = ErrorFocus(field, ++errorAttempts)

    private fun TransactionEditUiState.focusing(field: EntryField) = copy(
        errorFocus = nextFocus(field),
        keypadVisible = keypadVisible && !field.hiddenWithKeypad,
    )

    private fun TransactionEditUiState.clearErrors() = copy(
        amountError = false,
        categoryError = false,
        accountError = false,
        counterError = false,
        counterAmountError = false,
        currencyIssue = null,
        dayError = false,
        saveFailed = false,
        errorFocus = null,
    )

    private fun TransactionEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.ZeroAmount -> copy(amountError = true, errorFocus = nextFocus(EntryField.Amount))
        FinanceError.MissingCategory, FinanceError.CategoryNotFound ->
            copy(categoryError = true, errorFocus = nextFocus(EntryField.Category))
        FinanceError.AccountNotFound -> copy(accountError = true, errorFocus = nextFocus(EntryField.Account))
        FinanceError.InvalidDayOfMonth -> copy(dayError = true).focusing(EntryField.Day)
        FinanceError.MonthlyStartTooOld -> focusing(EntryField.Repeat)
        FinanceError.MissingCounterAccount, FinanceError.SameAccount ->
            copy(counterError = true, errorFocus = nextFocus(EntryField.Counter))
        FinanceError.MissingCounterAmount, FinanceError.InvalidCounterAmount -> if (crossCurrency) {
            copy(
                counterAmountError = true,
                counterTargeted = true,
                keypadVisible = true,
                errorFocus = nextFocus(EntryField.CounterAmount),
            )
        } else {
            copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic))
        }
        FinanceError.CurrencyMismatch ->
            copy(currencyIssue = CurrencyIssue.Mismatch, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.UnexpectedCounterAmount ->
            copy(currencyIssue = CurrencyIssue.UnexpectedCounterAmount, errorFocus = nextFocus(EntryField.Generic))
        FinanceError.InvalidInstallmentCount, FinanceError.AmountTooSmallForInstallments ->
            focusing(EntryField.Installments)
        FinanceError.TransactionNotFound -> copy(status = EntryStatus.NotFound)
        FinanceError.NotEditableTransaction -> copy(status = EntryStatus.NotEditable)
        else -> copy(saveFailed = true, errorFocus = nextFocus(EntryField.Generic))
    }
}

private const val DAY_OF_MONTH_MAX_DIGITS = 2
