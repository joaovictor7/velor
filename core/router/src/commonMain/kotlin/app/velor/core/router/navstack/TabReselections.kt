package app.velor.core.router.navstack

import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.router.enums.RootTabSlot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Taps on the tab that is already selected; its screen may react, for example by going back to its start. */
class TabReselections {
    private val reselected = MutableSharedFlow<RootTabSlot>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val events: Flow<RootTabSlot> get() = reselected

    fun emit(slot: RootTabSlot) {
        reselected.tryEmit(slot)
    }
}

val LocalTabReselections = staticCompositionLocalOf { TabReselections() }
