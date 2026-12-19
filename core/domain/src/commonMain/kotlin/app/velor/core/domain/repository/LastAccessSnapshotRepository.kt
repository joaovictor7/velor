package app.velor.core.domain.repository

import app.velor.core.domain.model.lastaccess.LastAccessSnapshot

/** Local cache of the last signed-in user's activity, shown before sign-in. */
interface LastAccessSnapshotRepository {

    /**
     * Up to 5 latest entries and the spending of each day of the current month (index 0 is day 1),
     * or null when nothing is cached.
     */
    suspend fun getSnapshot(): LastAccessSnapshot?
}
