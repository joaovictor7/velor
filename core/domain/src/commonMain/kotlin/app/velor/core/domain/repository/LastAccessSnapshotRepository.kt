package app.velor.core.domain.repository

import app.velor.core.domain.model.lastaccess.LastAccessSnapshot

/**
 * What the sign-in screen shows about the last user who signed in on this device. It holds no amounts, only the share
 * of each day against the highest one, and is stored protected like the session. A failure to read or write is never
 * thrown: reading returns null and writing does nothing.
 */
interface LastAccessSnapshotRepository {
    suspend fun getSnapshot(): LastAccessSnapshot?

    suspend fun save(snapshot: LastAccessSnapshot)

    /** Removes the snapshot; to be called when the account is deleted. Signing out keeps it. */
    suspend fun clear()

    /** Removes the snapshot only when it belongs to [userId]; the one of another user is left alone. */
    suspend fun clearOf(userId: String) {
        if (getSnapshot()?.userId == userId) clear()
    }
}
