package app.velor.core.database

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSUserDomainMask

internal actual val databaseFileSystem: FileSystem = FileSystem.SYSTEM

/**
 * Opens the database file of [userId] in the app support folder (not a cache). The folder gets the file protection
 * class "complete until first user authentication": files stay readable after the first unlock, so background tasks
 * keep working with the device locked. A stricter class would block them.
 */
suspend fun openUserDatabase(userId: String): DatabaseOpenResult = openUserDatabaseIn(appSupportDirectory(), userId)

internal suspend fun openUserDatabaseIn(directory: String, userId: String): DatabaseOpenResult =
    openChecked {
        ensureProtectedDirectory(directory)
        Room.databaseBuilder<VelorDatabase>(name = "$directory/${databaseFileName(userId)}")
            .addMigrations(*ALL_MIGRATIONS)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }

fun userDatabaseExists(userId: String): Boolean = userDatabaseExistsIn(appSupportDirectory(), userId)

/** Moves the file of [userId] (and its `-wal`, `-shm`, `-journal`) to a preserved name for [label]; never deletes. */
fun preserveUserDatabase(userId: String, label: String) = preserveUserDatabaseIn(appSupportDirectory(), userId, label)

/** Deletes the file of [userId], its side files and its unreadable copies; the database must be closed. */
fun deleteUserDatabase(userId: String) = deleteUserDatabaseIn(appSupportDirectory(), userId)

internal fun deleteUserDatabaseIn(directory: String, userId: String) =
    deleteDatabaseFiles("$directory/${databaseFileName(userId)}".toPath(), userId)

internal fun userDatabaseExistsIn(directory: String, userId: String): Boolean =
    databaseFileExists("$directory/${databaseFileName(userId)}".toPath())

internal fun preserveUserDatabaseIn(directory: String, userId: String, label: String) =
    preserveDatabaseFiles("$directory/${databaseFileName(userId)}".toPath(), userId, label)

@OptIn(ExperimentalForeignApi::class)
private fun appSupportDirectory(): String {
    val base = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return "${requireNotNull(base?.path)}/Velor"
}

@OptIn(ExperimentalForeignApi::class)
private fun ensureProtectedDirectory(path: String) {
    val attributes = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication)
    val manager = NSFileManager.defaultManager
    check(manager.createDirectoryAtPath(path, true, attributes, null)) { "Could not create the database folder" }
    check(manager.setAttributes(attributes, path, null)) { "Could not protect the database folder" }
}
