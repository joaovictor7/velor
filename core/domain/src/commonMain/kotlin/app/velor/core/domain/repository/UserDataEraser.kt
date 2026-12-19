package app.velor.core.domain.repository

/** Removes what this device keeps for a user whose account no longer exists. */
interface UserDataEraser {
    /** Stops the last access recorder for [userId] before removing the database, its key and the summary. */
    suspend fun erase(userId: String)
}
