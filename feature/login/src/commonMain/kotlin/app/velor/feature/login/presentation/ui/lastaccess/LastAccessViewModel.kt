package app.velor.feature.login.presentation.ui.lastaccess

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.model.auth.DeletionStage
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.yearMonth

internal class LastAccessViewModel(
    private val lastAccessSnapshotRepository: LastAccessSnapshotRepository,
    private val clock: FinanceClock,
    private val accountNotices: AccountNoticeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<LastAccessState>(LastAccessState.Loading)
    val state: StateFlow<LastAccessState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = lastAccessSnapshotRepository.getSnapshot()
            val deleted = stored != null &&
                accountNotices.get().deletionOf(stored.userId)?.stage == DeletionStage.Confirmed
            val snapshot = stored?.takeUnless { deleted }?.forMonth(clock.today().yearMonth)
            _state.value = if (snapshot == null) LastAccessState.Sample else LastAccessState.Recorded(snapshot)
        }
    }
}
