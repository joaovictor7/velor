package app.velor.core.database

import android.content.Context
import androidx.room3.Room
import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.Path.Companion.toPath
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.File

internal actual val databaseFileSystem: FileSystem = FileSystem.SYSTEM

/** Opens the database file of [userId], encrypted with [key]. Never deletes or recreates an unreadable file. */
suspend fun openUserDatabase(context: Context, userId: String, key: ByteArray): DatabaseOpenResult =
    openChecked {
        System.loadLibrary("sqlcipher")
        val file = databaseFile(context, userId)
        file.parentFile?.mkdirs()
        buildEncrypted(file, key)
    }

fun userDatabaseExists(context: Context, userId: String): Boolean =
    databaseFileExists(databaseFile(context, userId).absolutePath.toPath())

/** Moves the file of [userId] (and its `-wal`, `-shm`, `-journal`) to a preserved name for [label]; never deletes. */
fun preserveUserDatabase(context: Context, userId: String, label: String) =
    preserveDatabaseFiles(databaseFile(context, userId).absolutePath.toPath(), userId, label)

/** Deletes the file of [userId], its side files and its unreadable copies; the database must be closed. */
fun deleteUserDatabase(context: Context, userId: String) =
    deleteDatabaseFiles(databaseFile(context, userId).absolutePath.toPath(), userId)

private fun databaseFile(context: Context, userId: String): File =
    context.applicationContext.getDatabasePath(databaseFileName(userId))

private fun buildEncrypted(file: File, key: ByteArray): VelorDatabase =
    Room.databaseBuilder<VelorDatabase>(name = file.absolutePath)
        .addMigrations(*ALL_MIGRATIONS)
        .setDriver(SQLCipherDriver(key, null, null))
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
