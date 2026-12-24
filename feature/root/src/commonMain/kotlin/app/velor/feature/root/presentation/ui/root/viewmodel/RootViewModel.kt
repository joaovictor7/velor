package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.root.analytic.event.RootEventAnalytic
import app.velor.feature.root.presentation.state.DefaultCategoryNameProvider
import app.velor.feature.root.presentation.state.RootDatabaseState
import app.velor.feature.root.presentation.state.toDatabaseState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.yearMonth

internal class RootViewModel(
    private val analyticSender: AnalyticSender,
    navGraphs: List<RootFeatureNavGraph>,
    private val financeStorage: FinanceStorage?,
    private val seedDefaultCategoriesUseCase: SeedDefaultCategoriesUseCase?,
    private val completeMonthlyOccurrences: CompleteMonthlyOccurrencesUseCase?,
    private val clock: FinanceClock?,
    private val signOutUseCase: SignOutUseCase,
    private val defaultCategoryNames: DefaultCategoryNameProvider,
    private val asyncTaskUtils: AsyncTaskUtils,
    private val recordLastAccess: RecordLastAccessUseCase? = null,
    syncAttention: Flow<Boolean>? = null,
    private val isOnline: () -> Boolean = { true },
) : BaseViewModel(), UiState<RootUiState>, UiEvent<RootUiEvent>, RootIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        RootUiState(
            database = if (financeStorage == null) RootDatabaseState.Ready else RootDatabaseState.Opening,
            navGraphs = navGraphs,
            tabs = navGraphs.flatMap { it.tabs },
            launchKinds = TransactionEntryKind.entries.filter { kind ->
                navGraphs.any { it.launchNavKey(kind) != null }
            },
        )
    )
    override val uiState = _uiState.asStateFlow()

    private var seeded = false
    private var seeding = false
    private var occurrencesJob: Job? = null
    private var lastAccessJob: Job? = null

    private val _uiEvent = MutableSharedFlow<RootUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        discardLastAccessOfOtherUsers()
        observeDatabase()
        observeSyncAttention(syncAttention)
    }

    private fun observeSyncAttention(attention: Flow<Boolean>?) {
        if (attention == null) return
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = attention) { current ->
                _uiState.update { it.copy(syncAttention = current) }
            }
        }
    }

    override fun tabSelected(slot: RootTabSlot) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(RootEventAnalytic.NavigateToTab(slot.name))
            }
        }
    }

    override fun retryDatabase() {
        val storage = financeStorage ?: return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { storage.retry() }
        }
    }

    override fun requestRecoverDatabase() {
        if (_uiState.value.database != RootDatabaseState.Unreadable) return
        _uiState.update { it.setRecoverConfirmVisible(true) }
    }

    override fun dismissRecoverDatabase() {
        _uiState.update { it.setRecoverConfirmVisible(false) }
    }

    override fun confirmRecoverDatabase() {
        val storage = financeStorage ?: return
        if (!_uiState.value.recoverConfirmVisible) return
        _uiState.update { it.setRecoverConfirmVisible(false) }
        if (!isOnline()) {
            viewModelScope.launch { _uiEvent.emit(RootUiEvent.RestoreOffline) }
            return
        }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiEvent.emit(RootUiEvent.RecoverDatabaseFailed) },
            ) {
                if (!storage.recoverUnreadable()) _uiEvent.emit(RootUiEvent.RecoverDatabaseFailed)
            }
        }
    }

    override fun resumed() {
        if (_uiState.value.database != RootDatabaseState.Ready) return
        viewModelScope.launch { seedDefaultCategories() }
    }

    override fun signOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.setSigningOut(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onCompletion = { _uiState.update { it.setSigningOut(false) } },
            ) { signOutUseCase() }
        }
    }

    private fun observeDatabase() {
        val storage = financeStorage ?: return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                storage.state.collect { state ->
                    _uiState.update { it.setDatabase(state.toDatabaseState()) }
                    if (state == FinanceStorageState.Ready) {
                        seedDefaultCategories()
                        keepOccurrencesComplete()
                        keepLastAccessRecorded()
                    } else {
                        lastAccessJob?.cancel()
                        lastAccessJob = null
                        seeded = false
                        occurrencesJob?.cancel()
                        occurrencesJob = null
                    }
                }
            }
        }
    }

    private suspend fun seedDefaultCategories() {
        val seed = seedDefaultCategoriesUseCase ?: return
        if (seeded || seeding) return
        seeding = true
        asyncTaskUtils.runAsyncTask(onCompletion = { seeding = false }) {
            val names = defaultCategoryNames.load()
            seed { category -> names.getValue(category) }
            seeded = true
        }
    }

    private fun discardLastAccessOfOtherUsers() {
        val record = recordLastAccess ?: return
        viewModelScope.launch { asyncTaskUtils.runAsyncTask { record.discardOfOtherUsers() } }
    }

    private fun keepLastAccessRecorded() {
        val record = recordLastAccess ?: return
        if (lastAccessJob?.isActive == true) return
        lastAccessJob = viewModelScope.launch { asyncTaskUtils.runAsyncTask { record() } }
    }

    private fun keepOccurrencesComplete() {
        val complete = completeMonthlyOccurrences ?: return
        val today = clock?.observeToday() ?: return
        if (occurrencesJob?.isActive == true) return
        occurrencesJob = viewModelScope.launch {
            today.map { it.yearMonth }.distinctUntilChanged().collect {
                asyncTaskUtils.runAsyncTask { complete() }
            }
        }
    }
}
