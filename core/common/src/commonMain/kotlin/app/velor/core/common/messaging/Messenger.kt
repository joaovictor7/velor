package app.velor.core.common.messaging

/** What a ViewModel uses to tell the person something that must survive the screen; [undo] reverts the action. */
interface Messenger<in M> {
    suspend fun show(message: M, undo: (suspend () -> Unit)? = null)
}
