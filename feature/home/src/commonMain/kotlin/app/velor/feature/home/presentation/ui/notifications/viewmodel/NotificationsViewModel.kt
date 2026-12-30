package app.velor.feature.home.presentation.ui.notifications.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.usecase.MarkAllAlertsReadUseCase
import app.velor.core.domain.finance.usecase.ObserveAlertsUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.home.analytic.screen.NotificationsScreenAnalytic
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class NotificationsViewModel(
    private val analyticSender: AnalyticSender,
    private val observeAlerts: ObserveAlertsUseCase,
    private val markAllRead: MarkAllAlertsReadUseCase,
    private val clock: FinanceClock,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(),
    UiState<NotificationsUiState>,
    UiEvent<NotificationsUiEvent>,
    NotificationsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(NotificationsUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<NotificationsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null
    private var visible = false

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(NotificationsScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(status = NotificationsStatus.Loading) }
        observe()
    }

    override fun visibilityChanged(visible: Boolean) {
        this.visible = visible
        markReadWhenVisible()
    }

    override fun openItem(item: AlertItem) {
        val key = if (item.type == AlertType.STATEMENT_CLOSING) {
            AccountDetailNavKey(item.targetId)
        } else {
            TransactionDetailNavKey(item.targetId)
        }
        _uiEvent.emitEvent(NotificationsUiEvent.NavigateTo(NavigationModel(key)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(observeAlerts(), clock.observeToday(), ::Pair),
                onError = { _uiState.update { it.copy(status = NotificationsStatus.Error) } },
            ) { (days, today) ->
                val unread = days.flatMap { it.entries }.filterNot { it.read }.map { it.item.alertId }
                _uiState.update {
                    it.copy(
                        status = NotificationsStatus.Ready,
                        today = today,
                        days = days,
                        unreadIds = it.unreadIds + unread,
                    )
                }
                markReadWhenVisible()
            }
        }
    }

    private fun markReadWhenVisible() {
        val hasUnread = _uiState.value.days.any { day -> day.entries.any { !it.read } }
        if (!visible || !hasUnread) return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { markAllRead() }
        }
    }
}
