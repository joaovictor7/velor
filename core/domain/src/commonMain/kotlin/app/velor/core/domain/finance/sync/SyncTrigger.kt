package app.velor.core.domain.finance.sync

/** Entry point for the app to ask for a synchronization; platforms without synchronization do nothing. */
interface SyncTrigger {

    /** The app came back to the foreground: synchronizes when a signed-in user can, never throws. */
    fun onAppResumed()
}

object NoSyncTrigger : SyncTrigger {
    override fun onAppResumed() = Unit
}
