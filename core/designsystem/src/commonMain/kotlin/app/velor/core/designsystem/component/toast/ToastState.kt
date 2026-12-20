package app.velor.core.designsystem.component.toast

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.velor.core.designsystem.component.toast.enums.ToastKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val defaultDuration = 4500.milliseconds

@Stable
class ToastData internal constructor(
    val id: Long,
    val message: String,
    val kind: ToastKind,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
    val duration: Duration,
)

@Stable
class ToastState {
    var current: ToastData? by mutableStateOf(null)
        private set

    private var counter = 0L

    /** A new toast replaces the current one. Returns the id to pass to [dismiss]. */
    fun show(
        message: String,
        kind: ToastKind = ToastKind.Info,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        duration: Duration = defaultDuration,
    ): Long {
        val id = ++counter
        current = ToastData(id, message, kind, actionLabel, onAction, duration)
        return id
    }

    /** Closes the toast with [id]; does nothing when it was already replaced. */
    fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }

    fun clear() {
        current = null
    }
}

@Composable
fun rememberToastState(): ToastState = remember { ToastState() }
