package app.velor.core.router.navstack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.router.enums.RootTabSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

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

@Composable
fun OnTabReselected(slot: RootTabSlot, action: suspend CoroutineScope.() -> Unit) {
    val reselections = LocalTabReselections.current
    val latestAction by rememberUpdatedState(action)
    LaunchedEffect(reselections, slot) {
        reselections.events.collect { if (it == slot) launch { latestAction() } }
    }
}
