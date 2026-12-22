package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.model.signedAmount
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.rule.isSiglaTaken
import app.velor.core.domain.finance.rule.search
import app.velor.core.domain.finance.rule.suggestedName
import app.velor.core.domain.finance.rule.suggestedSigla
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import app.velor.feature.accounts.presentation.mapper.bankGrid
import app.velor.feature.accounts.presentation.message.AccountMessage
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val MAX_RESULTS = 50

internal class AccountEditViewModel(
    private val accountId: String?,
    newAccountId: String? = null,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    institutionRepository: InstitutionRepository,
    private val principalCurrency: PrincipalCurrencyRepository,
    private val saveAccount: SaveAccountUseCase,
    private val clock: FinanceClock,
    ids: IdGenerator,
    private val messenger: Messenger<AccountMessage>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountEditUiState>, AccountEditIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountEditUiState(isNew = accountId == null))
    override val uiState = _uiState.asStateFlow()

    private val formId = accountId ?: newAccountId ?: ids.newId()
    private var allAccounts: List<FinancialAccount> = emptyList()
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

    override fun pressBalanceKey(key: AmountKey) {
        _uiState.update { state ->
            val form = state.form
            val input = AmountInput(
                magnitudeCents = form.balanceMagnitudeCents,
                negative = form.balanceNegative,
                prefilled = state.balancePrefilled,
                signChosen = state.balanceSignChosen,
            ).press(key)
            state.copy(
                form = form.copy(balanceMagnitudeCents = input.magnitudeCents, balanceNegative = input.negative),
                balancePrefilled = input.prefilled,
                balanceSignChosen = input.signChosen,
            )
        }
    }

    override fun setIncludeInTotal(value: Boolean) {
        updateForm { it.copy(includeInTotal = value) }
    }

    override fun setClosingSheetVisible(visible: Boolean) {
        if (visible && !_uiState.value.showSettleInstallments) return
        _uiState.update { it.copy(closingSheetVisible = visible) }
    }

    override fun selectClosingDay(day: Int) {
        if (day !in 1..FinanceLimits.MAX_DAY_OF_MONTH) return
        updateForm { it.copy(settleInstallments = true, statementClosingDay = day) }
        _uiState.update { it.copy(closingSheetVisible = false, saveFailed = false) }
    }

    override fun clearStatement() {
        updateForm { it.copy(settleInstallments = false, statementClosingDay = null) }
        _uiState.update { it.copy(closingSheetVisible = false, saveFailed = false) }
    }

    override fun setBalanceSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(balanceSheetVisible = visible) }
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
        _uiState.update { it.copy(institutionPickerVisible = false, institutionQuery = "") }
        recompute()
    }

    override fun useTypedName() {
        val typed = _uiState.value.typedInstitutionName
        if (typed.isEmpty()) return
        updateForm { form ->
            val name = if (!nameTouched || form.name.isBlank()) typed else form.name
            form.copy(
                institutionIspb = null,
                name = name,
                sigla = if (!siglaTouched) suggestedSigla(name, takenSiglas()) else form.sigla,
            )
        }
        _uiState.update {
            it.copy(institutionPickerVisible = false, institutionQuery = "", nameError = false, saveFailed = false)
        }
        recompute()
    }

    override fun save() {
        val state = _uiState.value
        val form = state.form
        if (state.saving || state.saved || !state.loaded || state.notFound || state.loadFailed) return
        _uiState.update { it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                val draft = AccountDraft(
                    id = formId,
                    name = form.name,
                    sigla = form.sigla,
                    kind = form.kind,
                    currency = form.currency,
                    openingBalanceCents = signedAmount(form.balanceMagnitudeCents, form.balanceNegative),
                    openingDate = storedOpeningDate ?: clock.today(),
                    includeInTotal = form.includeInTotal,
                    settleInstallments = form.settleInstallments && form.kind.allowsInstallmentSettlement,
                    statementClosingDay = form.statementClosingDay.takeIf {
                        form.settleInstallments && form.kind.allowsInstallmentSettlement
                    },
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

    override fun retry() {
        _uiState.update { it.copy(loaded = false, loadFailed = false) }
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
                siglaTaken = allAccounts.isSiglaTaken(state.form.sigla, accountId),
                institutionAvailable = list != null,
                bankGrid = list?.bankGrid(pinnedIspbs).orEmpty(),
                institutionResults = matches.take(MAX_RESULTS),
                institutionResultsTruncated = matches.size > MAX_RESULTS,
            )
        }
    }

    private fun takenSiglas() = allAccounts.filter { it.id != accountId && !it.isArchived }.map { it.sigla }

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
        settleInstallments = settleInstallmentsFrom != null,
        statementClosingDay = statementClosingDay,
        institutionIspb = institutionIspb,
    )
}
