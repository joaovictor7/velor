package app.velor.core.testing.messaging

import app.velor.core.common.messaging.Messenger

class RecordingMessenger<M> : Messenger<M> {
    data class Shown<M>(val message: M, val undo: (suspend () -> Unit)?)

    val shown = mutableListOf<Shown<M>>()

    override suspend fun show(message: M, undo: (suspend () -> Unit)?) {
        shown += Shown(message, undo)
    }
}
