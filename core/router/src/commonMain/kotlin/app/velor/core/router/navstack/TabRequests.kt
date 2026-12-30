package app.velor.core.router.navstack

import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.router.enums.RootTabSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TabRequests {
    private val requested = MutableStateFlow<RootTabSlot?>(null)

    val pending: StateFlow<RootTabSlot?> = requested.asStateFlow()

    fun request(slot: RootTabSlot) {
        requested.value = slot
    }

    fun consume(slot: RootTabSlot) {
        requested.compareAndSet(slot, null)
    }
}

val LocalTabRequests = staticCompositionLocalOf { TabRequests() }
