package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.defaultCounterAccountId
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.isSimpleEntry
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.rule.selectableForEntry
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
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
import kotlin.math.abs

private const val KEY_ID = "id"
private const val KEY_TYPE = "type"
private const val KEY_AMOUNT = "amount"
private const val KEY_PREFILLED = "prefilled"
private const val KEY_DESCRIPTION = "description"
private const val KEY_DATE = "date"
private const val KEY_SETTLED = "settled"
private const val KEY_ACCOUNT = "account"
private const val KEY_COUNTER = "counter"
private const val KEY_EXPENSE_CATEGORY = "expense_category"
private const val KEY_INCOME_CATEGORY = "income_category"
private const val KEY_PENDING_CATEGORY = "pending_category"
private val DRAFT_KEYS = listOf(
    KEY_ID, KEY_TYPE, KEY_AMOUNT, KEY_PREFILLED, KEY_DESCRIPTION, KEY_DATE, KEY_SETTLED, KEY_ACCOUNT, KEY_COUNTER,
    KEY_EXPENSE_CATEGORY, KEY_INCOME_CATEGORY, KEY_PENDING_CATEGORY,
)

internal class TransactionEditViewModel(
    private val key: TransactionEditNavKey,
    private val savedState: SavedStateHandle,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val transactions: FinancialTransactionRepository,
    private val saveTransaction: SaveTransactionUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val defaultAccount: GetDefaultEntryAccountUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TransactionEditUiState>, UiEvent<TransactionEditUiEvent>, TransactionEditIntentReceiver {

    override val intentReceiver = this

    private val editing = key.transactionId != null
    private val _uiState = MutableStateFlow(TransactionEditUiState(isNew = !editing))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TransactionEditUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val formId = key.transactionId
        ?: savedState.get<String>(KEY_ID)
        ?: ids.newId().also { savedState[KEY_ID] = it }
    private var allAccounts: List<FinancialAccount> = emptyList()
    private var pendingCategoryId: String? = savedState[KEY_PENDING_CATEGORY]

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
        updateForm { form ->
            val counter = form.counterAccountId.takeIf { it != form.accountId }
                ?: defaultCounterAccountId(allAccounts, form.accountId)
            form.copy(type = type, counterAccountId = counter)
        }
        _uiState.update { it.copy(categoryError = false, saveFailed = false) }
    }

    override fun pressAmountKey(key: AmountKey) {
        updateForm { it.copy(amount = it.amount.press(key, signAllowed = false)) }
        _uiState.update { it.copy(amountError = false, saveFailed = false) }
    }

    override fun setDescription(value: String) {
        val description = value.take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
        if (description == _uiState.value.form.description) return
        updateForm { it.copy(description = description) }
    }

    override fun setDate(date: LocalDate) {
        val today = _uiState.value.today ?: return
        updateForm { form ->
            val previous = form.date
            val settled = when {
                !canSettleEntry(date, today) -> false
                previous != null && !canSettleEntry(previous, today) -> true
                else -> form.settled
            }
            form.copy(date = date, settled = settled)
        }
        _uiState.update { it.copy(datePickerVisible = false) }
    }

    override fun setSettled(value: Boolean) {
        if (value && !_uiState.value.canSettle) return
        updateForm { it.copy(settled = value) }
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
        if (state.selectableAccounts.none { it.id == id }) return
        updateForm { form ->
            when (state.picker) {
                EntryPicker.To -> if (id == form.accountId) {
                    form.copy(accountId = form.counterAccountId, counterAccountId = id)
                } else {
                    form.copy(counterAccountId = id)
                }
                else -> if (id == form.counterAccountId) {
                    form.copy(accountId = id, counterAccountId = form.accountId)
                } else {
                    form.copy(accountId = id)
                }
            }
        }
        _uiState.update { it.copy(picker = null, saveFailed = false) }
    }

    override fun swapAccounts() {
        updateForm { it.copy(accountId = it.counterAccountId, counterAccountId = it.accountId) }
    }

    override fun setDatePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(datePickerVisible = visible) }
    }

    override fun setKeypadVisible(visible: Boolean) {
        _uiState.update { if (it.keypadVisible == visible) it else it.copy(keypadVisible = visible) }
    }

    override fun createCategory() {
        val income = _uiState.value.form.type == TransactionType.INCOME
        val newId = ids.newId()
        pendingCategoryId = newId
        savedState[KEY_PENDING_CATEGORY] = newId
        _uiState.update { it.copy(picker = null) }
        val navKey = CategoryEditNavKey(incomeFlow = income, newCategoryId = newId)
        _uiEvent.emitEvent(TransactionEditUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    override fun createAccount() {
        val navigation = NavigationModel(AccountEditNavKey(), NavigationMode.REMOVE_CURRENT_SCREEN)
        _uiEvent.emitEvent(TransactionEditUiEvent.NavigateTo(navigation))
    }

    override fun save() {
        val state = _uiState.value
        if (state.status != EntryStatus.Ready || !state.formStatus.canSave || state.transferBlocked) return
        val form = state.form
        val date = form.date
        val accountId = form.accountId
        if (date == null || accountId == null) return
        val missingAmount = form.amount.magnitudeCents == 0L
        val missingCategory = form.type.entryCategoryFlow() != null && form.categoryId == null
        if (missingAmount || missingCategory) {
            _uiState.update { it.copy(amountError = missingAmount, categoryError = missingCategory) }
            return
        }
        _uiState.update { it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                val draft = TransactionDraft(
                    id = formId,
                    type = form.type,
                    amountMagnitudeCents = form.amount.magnitudeCents,
                    date = date,
                    settled = form.settled,
                    accountId = accountId,
                    counterAccountId = form.counterAccountId,
                    categoryId = form.categoryId,
                    description = form.description,
                    creating = !editing,
                )
                when (val result = saveTransaction(draft)) {
                    is FinanceResult.Success -> {
                        clearDraft()
                        _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                        messenger.show(TransactionMessage.Saved) { undoSave(result.value) }
                    }
                    is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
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
        clearDraft()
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
                    source != null && !source.isSimpleEntry() -> EntryStatus.NotEditable
                    !editing && accountList.selectableForEntry().isEmpty() -> EntryStatus.NoAccounts
                    else -> EntryStatus.Ready
                }
                if (status != EntryStatus.Ready) {
                    _uiState.update { it.copy(status = status, today = today) }
                    return@runAsyncTask
                }
                val base = source?.toForm(today, accountList, categoryList) ?: newForm(today, accountList)
                val form = restored(base, accountList)
                _uiState.update {
                    it.copy(
                        status = EntryStatus.Ready,
                        form = form,
                        initialForm = base,
                        today = today,
                        keypadVisible = source == null || form.amount.magnitudeCents == 0L,
                    )
                }
                applyPendingCategory(categoryList)
            }
        }
    }

    private suspend fun newForm(today: LocalDate, accountList: List<FinancialAccount>): EntryForm {
        val selectable = accountList.selectableForEntry()
        val accountId = key.accountId?.takeIf { id -> selectable.any { it.id == id } } ?: defaultAccount()
        return EntryForm(
            type = when (key.kind) {
                TransactionEntryKind.INCOME -> TransactionType.INCOME
                TransactionEntryKind.TRANSFER -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            },
            date = today,
            settled = true,
            accountId = accountId,
            counterAccountId = defaultCounterAccountId(accountList, accountId),
        )
    }

    private fun FinancialTransaction.toForm(
        today: LocalDate,
        accountList: List<FinancialAccount>,
        categoryList: List<Category>,
    ): EntryForm {
        val categoryId = resolveCategory(this, categoryList)?.id
        return EntryForm(
            type = type,
            amount = AmountInput(magnitudeCents = abs(amountCents), prefilled = true),
            description = description,
            date = if (editing) date else today,
            settled = if (editing) settledOn != null else true,
            accountId = accountId,
            counterAccountId = counterAccountId ?: defaultCounterAccountId(accountList, accountId),
            expenseCategoryId = categoryId.takeIf { type == TransactionType.EXPENSE },
            incomeCategoryId = categoryId.takeIf { type == TransactionType.INCOME },
        )
    }

    private fun restored(base: EntryForm, accountList: List<FinancialAccount>): EntryForm {
        val type = TransactionType.entries.firstOrNull { it.name == savedState.get<String>(KEY_TYPE) } ?: return base
        val known = accountList.map { it.id }.toSet()
        return EntryForm(
            type = type,
            amount = AmountInput(
                magnitudeCents = savedState.get<Long>(KEY_AMOUNT) ?: 0L,
                prefilled = savedState.get<Boolean>(KEY_PREFILLED) ?: false,
            ),
            description = savedState.get<String>(KEY_DESCRIPTION).orEmpty(),
            date = savedState.get<String>(KEY_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: base.date,
            settled = savedState.get<Boolean>(KEY_SETTLED) ?: base.settled,
            accountId = savedState.get<String>(KEY_ACCOUNT)?.takeIf { it in known } ?: base.accountId,
            counterAccountId = savedState.get<String>(KEY_COUNTER)?.takeIf { it in known } ?: base.counterAccountId,
            expenseCategoryId = savedState.get<String>(KEY_EXPENSE_CATEGORY),
            incomeCategoryId = savedState.get<String>(KEY_INCOME_CATEGORY),
        )
    }

    private fun observeLists() {
        viewModelScope.launch {
            val flow = combine(accounts.observeAll(), categories.observeAll()) { accountList, categoryList ->
                accountList to categoryList
            }
            asyncTaskUtils.runFlowTask(flow = flow) {
                applyLists(it.first, it.second)
                applyPendingCategory(it.second)
            }
        }
    }

    private fun observeToday() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = clock.observeToday()) { today ->
                _uiState.update { it.copy(today = today) }
            }
        }
    }

    private fun applyLists(accountList: List<FinancialAccount>, categoryList: List<Category>) {
        allAccounts = accountList
        val categoryOrder = compareBy<Category>({ it.isProtected }, { it.name.lowercase() })
        _uiState.update {
            it.copy(
                accounts = accountList.sortedBy { account -> account.name.lowercase() }
                    .map { account -> AccountOption(account.id, account.name, account.sigla, account.isArchived) },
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
        savedState.remove<String>(KEY_PENDING_CATEGORY)
        if (category.flow == _uiState.value.form.type.entryCategoryFlow()) applyCategory(id)
    }

    private fun applyCategory(id: String) {
        updateForm { form ->
            if (form.type == TransactionType.INCOME) {
                form.copy(incomeCategoryId = id)
            } else {
                form.copy(expenseCategoryId = id)
            }
        }
    }

    private fun updateForm(transform: (EntryForm) -> EntryForm) {
        var next: EntryForm? = null
        _uiState.update { state ->
            if (state.status != EntryStatus.Ready) return@update state
            val form = transform(state.form)
            next = form
            state.copy(form = form)
        }
        next?.let(::persist)
    }

    private fun persist(form: EntryForm) {
        savedState[KEY_TYPE] = form.type.name
        savedState[KEY_AMOUNT] = form.amount.magnitudeCents
        savedState[KEY_PREFILLED] = form.amount.prefilled
        savedState[KEY_DESCRIPTION] = form.description
        savedState[KEY_DATE] = form.date?.toString()
        savedState[KEY_SETTLED] = form.settled
        savedState[KEY_ACCOUNT] = form.accountId
        savedState[KEY_COUNTER] = form.counterAccountId
        savedState[KEY_EXPENSE_CATEGORY] = form.expenseCategoryId
        savedState[KEY_INCOME_CATEGORY] = form.incomeCategoryId
    }

    private fun clearDraft() {
        DRAFT_KEYS.forEach { savedState.remove<Any>(it) }
    }

    private fun TransactionEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.ZeroAmount -> copy(amountError = true)
        FinanceError.MissingCategory, FinanceError.CategoryNotFound -> copy(categoryError = true)
        FinanceError.TransactionNotFound -> copy(status = EntryStatus.NotFound)
        FinanceError.NotEditableTransaction -> copy(status = EntryStatus.NotEditable)
        else -> copy(saveFailed = true)
    }
}
