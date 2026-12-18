package app.velor.core.data.repository

import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository

internal class LastAccessSnapshotRepositoryImpl : LastAccessSnapshotRepository {

    override suspend fun getSnapshot(): LastAccessSnapshot? = null
}
