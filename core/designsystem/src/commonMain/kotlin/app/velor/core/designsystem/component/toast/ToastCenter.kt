package app.velor.core.designsystem.component.toast

import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toast_action_failed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * App-wide entry point to show a toast from any feature. The state and the actions live here, not in the
 * composition: a toast survives the recreation of the screen and an undo runs to the end even after the ViewModel
 * that asked for it is gone. A new toast replaces the current one, and each action runs at most once.
 * [bindSession] ties the toasts to a signed-in user: when the user changes, the toast is cleared, running actions are
 * cancelled and actions created for the previous user are refused.
 */
class ToastCenter(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val failureMessage: suspend () -> String = { getString(Res.string.toast_action_failed) },
    private val reportFailure: suspend (errorType: String) -> Unit = {},
) {
    val state = ToastState()

    private var session: String? = null
    private val running = mutableSetOf<Job>()

    fun bindSession(userId: String?) {
        if (userId == session) return
        session = userId
        state.clear()
        running.toList().forEach { it.cancel() }
        running.clear()
    }

    fun show(
        message: String,
        kind: ToastKind = ToastKind.Info,
        actionLabel: String? = null,
        onAction: (suspend () -> Unit)? = null,
    ) {
        val owner = session
        var id = 0L
        var claimed = false
        val trigger = onAction?.let { action ->
            {
                if (!claimed) {
                    claimed = true
                    state.dismiss(id)
                    execute(owner, action)
                }
            }
        }
        id = state.show(message, kind, actionLabel, trigger)
    }

    suspend fun showWhenEmpty(
        message: suspend () -> String,
        kind: ToastKind = ToastKind.Info,
        canShow: () -> Boolean = { true },
    ) {
        val owner = session
        val text = message()
        state.awaitEmpty()
        if (owner == session && canShow()) show(text, kind)
    }

    private fun execute(owner: String?, action: suspend () -> Unit) {
        if (owner != session) return
        val job = scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                handleFailure(owner, error)
            }
        }
        running += job
        job.invokeOnCompletion { running -= job }
    }

    private suspend fun handleFailure(owner: String?, error: Throwable) {
        try {
            reportFailure(error::class.simpleName ?: UNKNOWN_ERROR)
        } catch (reportError: CancellationException) {
            throw reportError
        } catch (_: Throwable) {
            // A failing reporter must not keep the user from seeing the error.
        }
        if (owner == session) state.show(failureMessage(), ToastKind.Error)
    }

    private companion object {
        const val UNKNOWN_ERROR = "Throwable"
    }
}
