package app.velor.core.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

@OptIn(ExperimentalForeignApi::class)
class IosVersionThreeMigrationTest : VersionThreeMigrationContract() {

    private val directory = NSTemporaryDirectory() + "velor-migration-${NSUUID().UUIDString}"

    override fun driver() = BundledSQLiteDriver()

    override fun fileFor(userId: String): String {
        NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null)
        return "$directory/${databaseFileName(userId)}"
    }

    override suspend fun open(userId: String) = openUserDatabaseIn(directory, userId)

    override fun fileExists(userId: String) =
        NSFileManager.defaultManager.fileExistsAtPath("$directory/${databaseFileName(userId)}")

    override fun deleteFiles(userIds: List<String>) {
        userIds.forEach { id ->
            listOf("", "-wal", "-shm").forEach { suffix ->
                NSFileManager.defaultManager.removeItemAtPath("$directory/${databaseFileName(id)}$suffix", null)
            }
        }
    }
}
