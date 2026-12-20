package app.velor.core.ui.util

/** Closing and saving state shared by form screens; closing is state, never an event. */
data class FormStatus(
    val saving: Boolean = false,
    val saved: Boolean = false,
    val closed: Boolean = false,
    val discardConfirmVisible: Boolean = false,
) {
    val canSave get() = !saving && !saved

    fun startSaving() = copy(saving = true)

    fun finishSaving() = copy(saving = false)

    fun saveSucceeded() = copy(saved = true, closed = true)

    fun requestClose(dirty: Boolean) = when {
        saving || saved || closed -> this
        dirty -> copy(discardConfirmVisible = true)
        else -> copy(closed = true)
    }

    fun keepEditing() = copy(discardConfirmVisible = false)

    fun close() = copy(closed = true)

    fun discard() = copy(discardConfirmVisible = false, closed = true)
}
