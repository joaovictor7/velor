package app.velor.core.data.repository

import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.openUserDatabase
import app.velor.core.database.preserveUserDatabase

class IosRealFinanceStorageTest : RealFinanceStorageContract() {

    override suspend fun openDatabase(userId: String): DatabaseOpenResult = openUserDatabase(userId)

    override fun discard(userId: String) = preserveUserDatabase(userId, "finance-storage-test")
}
