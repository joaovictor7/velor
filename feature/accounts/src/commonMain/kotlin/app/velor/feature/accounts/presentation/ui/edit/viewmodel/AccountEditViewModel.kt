package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.model.signedAmount
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.ClosingDayEffect
import app.velor.core.domain.finance.rule.canDeleteAccount
import app.velor.core.domain.finance.rule.closingDayChangeEffect
import app.velor.core.domain.finance.rule.isSiglaTaken
import app.velor.core.domain.finance.rule.search
import app.velor.core.domain.finance.rule.suggestedName
import app.velor.core.domain.finance.rule.suggestedSigla
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import app.velor.feature.accounts.presentation.mapper.bankGrid
import app.velor.feature.accounts.presentation.message.AccountMessage
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val MAX_RESULTS = 50
private const val SIGLA_PADDING = '-'

internal class AccountEditViewModel(
    private val accountId: String?,
    newAccountId: String? = null,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    institutionRepository: InstitutionRepository,
    private val principalCurrency: PrincipalCurrencyRepository,
    private val saveAccount: SaveAccountUseCase,
    private val archiveAccount: ArchiveAccountUseCase,
    private val deleteAccount: DeleteAccountUseCase,
    private val observeLedger: ObserveLedgerUseCase,
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
    ids: IdGenerator,
    private val messenger: Messenger<AccountMessage>,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountEditUiState>, AccountEditIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountEditUiState(isNew = accountId == null))
    override val uiState = _uiState.asStateFlow()

    private val formId = accountId ?: newAccountId ?: ids.newId()
    private var allAccounts: List<FinancialAccount> = emptyList()
    private var ownTransactions: List<FinancialTransaction> = emptyList()
    private var today: LocalDate? = null
    private var institutions: List<Institution>? = null
    private val pinnedIspbs = mutableListOf<String>()
    private var nameTouched = accountId != null
    private var siglaTouched = accountId != null
    private var storedOpeningDate: LocalDate? = null
    private var readFailureShown = false

    init {
        load()
        observeAccounts()
        observeInstitutions(institutionRepository)
        accountId?.let { observeRecords(it) }
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(AccountEditScreenAnalytic))
            }
        }
    }

    override fun setName(value: String) {
        val name = value.take(FinanceLimits.NAME_MAX_LENGTH)
        if (name == _uiState.value.form.name) return
        nameTouched = true
        val suggestion = if (siglaTouched) null else suggestedSigla(name, takenSiglas())
        updateForm { it.copy(name = name, sigla = suggestion ?: it.sigla) }
        _uiState.update {
            it.copy(
                nameError = false,
                siglaError = if (suggestion != null) false else it.siglaError,
                saveFailed = false,
            )
        }
        recompute()
    }

    override fun setSigla(value: String) {
        val sigla = value.uppercase().take(FinanceLimits.SIGLA_LENGTH)
        if (sigla == _uiState.value.form.sigla) return
        siglaTouched = sigla.isNotEmpty()
        updateForm { it.copy(sigla = sigla) }
        _uiState.update { it.copy(siglaError = false, saveFailed = false) }
        recompute()
    }

    override fun setKind(kind: AccountKind) {
        updateForm { it.copy(kind = kind) }
    }

    override fun setCurrencySheetVisible(visible: Boolean) {
        if (visible && _uiState.value.currencyLocked) return
        _uiState.update { it.copy(currencySheetVisible = visible) }
    }

    override fun selectCurrency(currency: String) {
        if (_uiState.value.currencyLocked || !SupportedCurrencies.isSupported(currency)) return
        updateForm { it.copy(currency = currency) }
        _uiState.update { it.copy(currencySheetVisible = false, saveFailed = false) }
    }

    override fun setBalance(amount: AmountInput) {
        _uiState.update { state ->
            state.copy(
                form = state.form.copy(
                    balanceMagnitudeCents = amount.magnitudeCents,
                    balanceNegative = amount.negative,
                ),
                balancePrefilled = amount.prefilled,
                balanceSignChosen = amount.signChosen,
            )
        }
    }

    override fun setIncludeInTotal(value: Boolean) {
        updateForm { it.copy(includeInTotal = value) }
    }

    override fun setClosingSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(closingSheetVisible = visible) }
    }

    override fun selectClosingDay(day: Int) {
        if (day !in 1..FinanceLimits.MAX_DAY_OF_MONTH) return
        updateForm { it.copy(statementClosingDay = day) }
        _uiState.update { it.copy(closingSheetVisible = false, saveFailed = false) }
        recompute()
    }

    override fun clearStatement() {
        updateForm { it.copy(statementClosingDay = null) }
        _uiState.update { it.copy(closingSheetVisible = false, saveFailed = false) }
        recompute()
    }

    override fun setInstitutionPickerVisible(visible: Boolean) {
        if (visible && !_uiState.value.institutionAvailable) return
        _uiState.update { it.copy(institutionPickerVisible = visible, institutionQuery = "") }
        recompute()
    }

    override fun setInstitutionQuery(query: String) {
        _uiState.update { it.copy(institutionQuery = query) }
        recompute()
    }

    override fun selectInstitution(ispb: String?) {
        val institution = ispb?.let { id -> institutions.orEmpty().firstOrNull { it.ispb == id } }
        if (ispb != null && institution == null) return
        ispb?.let { pin(it) }
        val before = _uiState.value.form
        updateForm { form ->
            when {
                institution != null -> form.copy(
                    institutionIspb = ispb,
                    name = if (!nameTouched) institution.suggestedName() else form.name,
                    sigla = if (!siglaTouched) institution.suggestedSigla() else form.sigla,
                )
                form.institutionIspb != null -> form.withoutBankSuggestions()
                else -> form
            }
        }
        _uiState.update {
            it.copy(
                institutionPickerVisible = false,
                institutionQuery = "",
                nameError = it.nameError && it.form.name == before.name,
                siglaError = it.siglaError && it.form.sigla == before.sigla && institution?.logoUrl == null,
            )
        }
        recompute()
    }

    override fun useTypedName() {
        val typed = _uiState.value.typedInstitutionName
        if (typed.isEmpty()) return
        val before = _uiState.value.form
        updateForm { form ->
            val name = if (!nameTouched || form.name.isBlank()) typed else form.name
            form.copy(
                institutionIspb = null,
                name = name,
                sigla = if (!siglaTouched) suggestedSigla(name, takenSiglas()) else form.sigla,
            )
        }
        _uiState.update {
            it.copy(
                institutionPickerVisible = false,
                institutionQuery = "",
                nameError = false,
                siglaError = it.siglaError && it.form.sigla == before.sigla,
                saveFailed = false,
            )
        }
        recompute()
    }

    override fun save() {
        val state = _uiState.value
        val form = state.form
        if (!state.idle || !state.loaded || state.notFound || state.loadFailed) return
        _uiState.update { it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                val draft = AccountDraft(
                    id = formId,
                    name = form.name,
                    sigla = siglaToSave(form, state.logoUrl),
                    kind = form.kind,
                    currency = form.currency,
                    openingBalanceCents = signedAmount(form.balanceMagnitudeCents, form.balanceNegative),
                    openingDate = storedOpeningDate ?: clock.today(),
                    includeInTotal = form.includeInTotal,
                    statementClosingDay = form.statementClosingDay,
                    institutionIspb = form.institutionIspb,
                    creating = accountId == null,
                )
                when (val result = saveAccount(draft)) {
                    is FinanceResult.Success -> _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                    is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
                }
            }
        }
    }

    override fun toggleArchive() {
        val state = _uiState.value
        if (!state.canManage || !state.idle) return
        if (state.dirty && !state.archived) {
            _uiState.update {
                it.copy(archiveAfterDiscard = true, formStatus = it.formStatus.requestClose(dirty = true))
            }
        } else {
            archiveOrUnarchive()
        }
    }

    private fun archiveOrUnarchive() {
        val id = accountId ?: return
        runManaging {
            when (val outcome = archiveAccount(id)) {
                is ArchiveAccountUseCase.Outcome.Archived -> {
                    messenger.show(AccountMessage.Archived, outcome.undo)
                    _uiState.update { it.copy(leaving = true) }
                }
                is ArchiveAccountUseCase.Outcome.Unarchived -> messenger.show(AccountMessage.Unarchived, outcome.undo)
                ArchiveAccountUseCase.Outcome.NotFound -> Unit
            }
        }
    }

    override fun requestDelete() {
        val state = _uiState.value
        if (!state.canManage || !state.idle || !state.canDelete) return
        _uiState.update { it.copy(deleteConfirmVisible = true) }
    }

    override fun dismissDelete() {
        _uiState.update { it.copy(deleteConfirmVisible = false) }
    }

    override fun confirmDelete() {
        val id = accountId ?: return
        runManaging(deleting = true) {
            if (deleteAccount(id)) {
                messenger.show(AccountMessage.Deleted) { accounts.restore(id, clock.now()) }
                _uiState.update { it.copy(leaving = true) }
            } else {
                messenger.show(AccountMessage.DeleteBlocked)
            }
        }
    }

    private fun runManaging(deleting: Boolean = false, action: suspend () -> Unit) {
        val state = _uiState.value
        if (!state.canManage || !state.idle) return
        _uiState.update { it.copy(deleteConfirmVisible = false, busy = true, deleting = deleting) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(AccountMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false, deleting = false) } },
            ) { action() }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(loaded = false, loadFailed = false) }
        load()
    }

    override fun requestClose() {
        val state = _uiState.value
        if (state.busy || state.leaving) return
        _uiState.update { it.copy(archiveAfterDiscard = false, formStatus = it.formStatus.requestClose(it.dirty)) }
    }

    override fun keepEditing() {
        _uiState.update { it.copy(archiveAfterDiscard = false, formStatus = it.formStatus.keepEditing()) }
    }

    override fun discard() {
        if (_uiState.value.archiveAfterDiscard) {
            keepEditing()
            archiveOrUnarchive()
        } else {
            _uiState.update { it.copy(formStatus = it.formStatus.discard()) }
        }
    }

    private fun load() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(loaded = true, loadFailed = true) } },
            ) {
                val stored = accountId?.let { accounts.get(it) }
                if (accountId != null && stored == null) {
                    _uiState.update { it.copy(loaded = true, notFound = true) }
                    return@runAsyncTask
                }
                val form = stored?.toForm() ?: AccountForm(currency = principalCurrency.get())
                val locked = stored != null && accounts.hasRecords(stored.id)
                storedOpeningDate = stored?.openingDate
                form.institutionIspb?.let { pin(it) }
                _uiState.update {
                    it.copy(
                        loaded = true,
                        form = form,
                        initialForm = form,
                        balancePrefilled = stored != null,
                        currencyLocked = locked,
                    )
                }
                recompute()
            }
        }
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = accounts.observeAll(), onError = { readFailed() }) {
                allAccounts = it
                recompute()
            }
        }
    }

    private fun observeRecords(id: String) {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(observeLedger(), series.observeAll()) { ledger, seriesList ->
                    val related = ledger.transactions.filter { it.accountId == id || it.counterAccountId == id }
                    val canDelete =
                        canDeleteAccount(accountId = id, hasTransactions = related.isNotEmpty(), series = seriesList)
                    Triple(canDelete, related, ledger.today)
                }.flowOn(computation),
                onError = { readFailed() },
            ) { (canDelete, related, day) ->
                ownTransactions = related
                today = day
                _uiState.update { it.copy(canDelete = canDelete) }
                recompute()
            }
        }
    }

    private suspend fun readFailed() {
        if (readFailureShown) return
        readFailureShown = true
        messenger.show(AccountMessage.ReadFailed)
    }

    private fun observeInstitutions(repository: InstitutionRepository) {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = repository.observeCatalog(), onError = { readFailed() }) { catalog ->
                institutions = (catalog as? InstitutionCatalog.Available)?.institutions
                recompute()
            }
        }
    }

    private fun recompute() {
        _uiState.update { state ->
            val list = institutions
            val matches = if (state.institutionPickerVisible && list != null) {
                list.search(state.institutionQuery)
            } else {
                emptyList()
            }
            state.copy(
                logoUrl = list?.firstOrNull { it.ispb == state.form.institutionIspb }?.logoUrl,
                archived = allAccounts.firstOrNull { it.id == accountId }?.isArchived == true,
                siglaTaken = allAccounts.isSiglaTaken(state.form.sigla, accountId),
                institutionAvailable = list != null,
                bankGrid = list?.bankGrid(pinnedIspbs).orEmpty(),
                institutionResults = matches.take(MAX_RESULTS),
                institutionResultsTruncated = matches.size > MAX_RESULTS,
                closingDayEffect = closingDayEffectOf(state.form),
            )
        }
    }

    private fun closingDayEffectOf(form: AccountForm): ClosingDayEffect? {
        val stored = allAccounts.firstOrNull { it.id == accountId } ?: return null
        val day = form.statementClosingDay ?: return null
        return closingDayChangeEffect(stored, ownTransactions, day, today ?: return null)
    }

    private fun takenSiglas() = allAccounts.filter { it.id != accountId && !it.isArchived }.map { it.sigla }

    private fun siglaToSave(form: AccountForm, logoUrl: String?): String {
        if (logoUrl == null || form.sigla.trim().length == FinanceLimits.SIGLA_LENGTH) return form.sigla
        val bank = institutions.orEmpty().firstOrNull { it.ispb == form.institutionIspb }
        val candidates = listOfNotNull(suggestedSigla(form.name, takenSiglas()), bank?.suggestedSigla())
        return candidates.firstOrNull { it.length == FinanceLimits.SIGLA_LENGTH }
            ?: candidates.first().padEnd(FinanceLimits.SIGLA_LENGTH, SIGLA_PADDING)
    }

    private fun AccountForm.withoutBankSuggestions(): AccountForm {
        val keptName = if (nameTouched) name else ""
        return copy(
            institutionIspb = null,
            name = keptName,
            sigla = if (siglaTouched) sigla else suggestedSigla(keptName, takenSiglas()),
        )
    }

    private fun pin(ispb: String) {
        if (ispb !in pinnedIspbs) pinnedIspbs += ispb
    }

    private fun updateForm(transform: (AccountForm) -> AccountForm) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    private fun AccountEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.InvalidName -> copy(nameError = true)
        FinanceError.InvalidSigla -> copy(siglaError = true)
        FinanceError.AccountNotFound -> copy(notFound = true)
        FinanceError.CurrencyLocked -> copy(
            currencyLocked = true,
            currencySheetVisible = false,
            form = form.copy(currency = initialForm.currency),
        )
        else -> copy(saveFailed = true)
    }

    private fun FinancialAccount.toForm() = AccountForm(
        name = name,
        sigla = sigla,
        kind = kind,
        currency = currency,
        balanceMagnitudeCents = abs(openingBalanceCents),
        balanceNegative = openingBalanceCents < 0,
        includeInTotal = includeInTotal,
        statementClosingDay = statementClosingDay,
        institutionIspb = institutionIspb,
    )
}
