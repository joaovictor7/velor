package app.velor.core.data.repository

import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.openUserDatabase
import app.velor.core.database.preserveUserDatabase

class IosRealSyncLocalStoreTest : RealSyncLocalStoreContract() {

    override suspend fun open(userId: String): DatabaseOpenResult = openUserDatabase(userId)

    override fun discard(userId: String) = preserveUserDatabase(userId, "sync-store-test")
}
