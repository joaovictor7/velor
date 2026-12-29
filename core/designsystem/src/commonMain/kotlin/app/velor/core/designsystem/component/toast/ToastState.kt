package app.velor.core.designsystem.component.toast

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.velor.core.designsystem.component.toast.enums.ToastKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val confirmationDuration = 2.seconds
private val readingDuration = 4.seconds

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
    private val occupied = MutableStateFlow(false)

    fun show(
        message: String,
        kind: ToastKind = ToastKind.Info,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        duration: Duration =
            if (kind == ToastKind.Success && onAction == null) confirmationDuration else readingDuration,
    ): Long {
        val id = ++counter
        current = ToastData(id, message, kind, actionLabel, onAction, duration)
        occupied.value = true
        return id
    }

    fun dismiss(id: Long) {
        if (current?.id == id) clear()
    }

    fun clear() {
        current = null
        occupied.value = false
    }

    suspend fun awaitEmpty() {
        while (current != null) occupied.first { !it }
    }
}
