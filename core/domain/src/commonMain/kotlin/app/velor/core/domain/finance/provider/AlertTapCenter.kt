package app.velor.core.domain.finance.provider

import app.velor.core.domain.finance.model.AlertTap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlertTapCenter {
    private val tapped = MutableStateFlow<AlertTap?>(null)

    val pending: StateFlow<AlertTap?> = tapped.asStateFlow()

    fun open(tap: AlertTap) {
        tapped.value = tap
    }

    fun consume(tap: AlertTap) {
        tapped.compareAndSet(tap, null)
    }
}
