package app.velor.core.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** The choice to stay signed in after the browser closes, held in memory and unchecked again after each sign-in. */
interface KeepSignedInRepository {

    /** False where the session is always kept; [keepSignedIn] then stays false. */
    val isAvailable: Boolean

    val keepSignedIn: StateFlow<Boolean>

    /** True while a sign-in is running with the choice it read; [setKeepSignedIn] then does nothing. */
    val isLocked: StateFlow<Boolean>

    fun setKeepSignedIn(keep: Boolean)
}
