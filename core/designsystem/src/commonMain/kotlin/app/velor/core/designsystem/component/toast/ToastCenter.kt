package app.velor.core.designsystem.component.toast

import app.velor.core.designsystem.component.toast.enums.ToastKind
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

class ToastRequest(
    val message: String,
    val kind: ToastKind,
    val actionLabel: String?,
    val onAction: (suspend () -> Unit)?,
)

/**
 * App-wide entry point to show a toast from any feature. [onAction] runs in the scope of the screen host, not of the
 * caller, so an undo still happens after the caller's ViewModel is gone.
 */
class ToastCenter {
    private val _requests = MutableSharedFlow<ToastRequest>(
        extraBufferCapacity = BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val requests: SharedFlow<ToastRequest> = _requests

    fun show(
        message: String,
        kind: ToastKind = ToastKind.Info,
        actionLabel: String? = null,
        onAction: (suspend () -> Unit)? = null,
    ) {
        _requests.tryEmit(ToastRequest(message, kind, actionLabel, onAction))
    }

    private companion object {
        const val BUFFER_CAPACITY = 8
    }
}
