package app.velor.feature.login.presentation.ui.lastaccess

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.yearMonth

internal class LastAccessViewModel(
    private val lastAccessSnapshotRepository: LastAccessSnapshotRepository,
    private val clock: FinanceClock,
) : ViewModel() {

    private val _snapshot = MutableStateFlow<LastAccessSnapshot?>(null)
    val snapshot: StateFlow<LastAccessSnapshot?> = _snapshot.asStateFlow()

    init {
        viewModelScope.launch {
            _snapshot.value = lastAccessSnapshotRepository.getSnapshot()?.forMonth(clock.today().yearMonth)
        }
    }
}
