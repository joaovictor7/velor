package app.velor.core.data.repository

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.openUserDatabase
import app.velor.core.database.preserveUserDatabase

class AndroidRealSyncLocalStoreTest : RealSyncLocalStoreContract() {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = "test-only-fixed-key-0123456789ab".toByteArray()

    override suspend fun open(userId: String): DatabaseOpenResult = openUserDatabase(context, userId, key)

    override fun discard(userId: String) = preserveUserDatabase(context, userId, "sync-store-test")
}
