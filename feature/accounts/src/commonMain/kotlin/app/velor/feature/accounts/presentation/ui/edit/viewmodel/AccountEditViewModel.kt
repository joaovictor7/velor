package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.util.signedAmount
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.isSiglaTaken
import app.velor.core.domain.finance.rule.search
import app.velor.core.domain.finance.rule.suggestedName
import app.velor.core.domain.finance.rule.suggestedSigla
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val MAX_RESULTS = 50

internal class AccountEditViewModel(
    private val accountId: String?,
    private val analyticSender: AnalyticSender,
    private val accounts: FinancialAccountRepository,
    institutionRepository: InstitutionRepository,
    private val saveAccount: SaveAccountUseCase,
    private val clock: FinanceClock,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountEditUiState>, UiEvent<AccountEditUiEvent>, AccountEditIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountEditUiState(isNew = accountId == null))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<AccountEditUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var allAccounts: List<FinancialAccount> = emptyList()
    private var institutions: List<Institution>? = null
    private var nameTouched = accountId != null
    private var siglaTouched = accountId != null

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
        updateForm { it.copy(name = name) }
        _uiState.update { it.copy(nameError = false, saveFailed = false) }
    }

    override fun setSigla(value: String) {
        val sigla = value.uppercase().take(FinanceLimits.SIGLA_LENGTH)
        if (sigla == _uiState.value.form.sigla) return
        siglaTouched = true
        updateForm { it.copy(sigla = sigla) }
        _uiState.update { it.copy(siglaError = false, saveFailed = false) }
        recompute()
    }

    override fun setKind(kind: AccountKind) {
        updateForm {
            it.copy(kind = kind, settleInstallments = it.settleInstallments && kind.allowsInstallmentSettlement)
        }
    }

    override fun setBalance(magnitudeCents: Long, negative: Boolean) {
        updateForm { it.copy(balanceMagnitudeCents = magnitudeCents, balanceNegative = negative) }
    }

    override fun setOpeningDate(date: LocalDate) {
        updateForm { it.copy(openingDate = date) }
        _uiState.update { it.copy(datePickerVisible = false) }
    }

    override fun setIncludeInTotal(value: Boolean) {
        updateForm { it.copy(includeInTotal = value) }
    }

    override fun setSettleInstallments(value: Boolean) {
        updateForm { it.copy(settleInstallments = value) }
    }

    override fun setBalanceSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(balanceSheetVisible = visible) }
    }

    override fun setDatePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(datePickerVisible = visible) }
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
        updateForm { form ->
            form.copy(
                institutionIspb = ispb,
                name = if (institution != null && !nameTouched) institution.suggestedName() else form.name,
                sigla = if (institution != null && !siglaTouched) institution.suggestedSigla() else form.sigla,
            )
        }
        _uiState.update { it.copy(institutionPickerVisible = false, institutionQuery = "") }
        recompute()
    }

    override fun save() {
        val state = _uiState.value
        val form = state.form
        val openingDate = form.openingDate ?: return
        if (state.saving || !state.loaded) return
        _uiState.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(saving = false) } },
            ) {
                val draft = AccountDraft(
                    id = accountId,
                    name = form.name,
                    sigla = form.sigla,
                    kind = form.kind,
                    openingBalanceCents = signedAmount(form.balanceMagnitudeCents, form.balanceNegative),
                    openingDate = openingDate,
                    includeInTotal = form.includeInTotal,
                    settleInstallments = form.settleInstallments,
                    institutionIspb = form.institutionIspb,
                )
                when (val result = saveAccount(draft)) {
                    is FinanceResult.Success -> _uiEvent.emit(AccountEditUiEvent.Close)
                    is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
                }
            }
        }
    }

    override fun requestClose() {
        if (_uiState.value.dirty) {
            _uiState.update { it.copy(discardConfirmVisible = true) }
        } else {
            _uiEvent.emitEvent(AccountEditUiEvent.Close)
        }
    }

    override fun keepEditing() {
        _uiState.update { it.copy(discardConfirmVisible = false) }
    }

    override fun discard() {
        _uiState.update { it.copy(discardConfirmVisible = false) }
        _uiEvent.emitEvent(AccountEditUiEvent.Close)
    }

    private fun load() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(loaded = true, notFound = true) } },
            ) {
                val stored = accountId?.let { accounts.get(it) }
                if (accountId != null && stored == null) {
                    _uiState.update { it.copy(loaded = true, notFound = true) }
                    return@runAsyncTask
                }
                val form = stored?.toForm() ?: AccountForm(openingDate = clock.today())
                _uiState.update { it.copy(loaded = true, form = form, initialForm = form) }
                recompute()
            }
        }
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = accounts.observeAll()) {
                allAccounts = it
                recompute()
            }
        }
    }

    private fun observeInstitutions(repository: InstitutionRepository) {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = repository.observeCatalog()) { catalog ->
                institutions = (catalog as? InstitutionCatalog.Available)?.institutions
                recompute()
            }
        }
    }

    private fun recompute() {
        _uiState.update { state ->
            val list = institutions
            state.copy(
                siglaTaken = allAccounts.isSiglaTaken(state.form.sigla, accountId),
                institutionAvailable = list != null,
                institutionName = state.form.institutionIspb?.let { id -> list?.firstOrNull { it.ispb == id }?.name },
                institutionResults = if (state.institutionPickerVisible && list != null) {
                    list.search(state.institutionQuery).take(MAX_RESULTS)
                } else {
                    emptyList()
                },
            )
        }
    }

    private fun updateForm(transform: (AccountForm) -> AccountForm) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    private fun AccountEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.InvalidName -> copy(nameError = true)
        FinanceError.InvalidSigla -> copy(siglaError = true)
        else -> copy(saveFailed = true)
    }

    private fun FinancialAccount.toForm() = AccountForm(
        name = name,
        sigla = sigla,
        kind = kind,
        balanceMagnitudeCents = abs(openingBalanceCents),
        balanceNegative = openingBalanceCents < 0,
        openingDate = openingDate,
        includeInTotal = includeInTotal,
        settleInstallments = settleInstallmentsFrom != null,
        institutionIspb = institutionIspb,
    )
}
