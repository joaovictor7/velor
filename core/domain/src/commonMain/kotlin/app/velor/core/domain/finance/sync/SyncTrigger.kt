package app.velor.core.domain.finance.sync

/** Entry point for the app to ask for a synchronization. */
interface SyncTrigger {

    /** The app came back to the foreground: synchronizes when a signed-in user can, never throws. */
    fun onAppResumed()
}
