package app.velor.core.database

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver

class AndroidVersionSevenMigrationTest : VersionSevenMigrationContract() {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = "test-only-fixed-key-0123456789ab".toByteArray()

    override fun driver(): SQLCipherDriver {
        System.loadLibrary("sqlcipher")
        return SQLCipherDriver(key, null, null)
    }

    override fun fileFor(userId: String): String {
        val file = context.getDatabasePath(databaseFileName(userId))
        file.parentFile?.mkdirs()
        return file.absolutePath
    }

    override suspend fun open(userId: String) = openUserDatabase(context, userId, key)

    override fun fileExists(userId: String) = context.getDatabasePath(databaseFileName(userId)).exists()

    override fun deleteFiles(userIds: List<String>) {
        userIds.forEach { context.deleteDatabase(databaseFileName(it)) }
    }
}
