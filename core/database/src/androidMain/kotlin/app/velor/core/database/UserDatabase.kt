package app.velor.core.database

import android.content.Context
import androidx.room3.Room
import kotlinx.coroutines.Dispatchers
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.File

/** Opens the database file of [userId], encrypted with [key]. Never deletes or recreates an unreadable file. */
suspend fun openUserDatabase(context: Context, userId: String, key: ByteArray): DatabaseOpenResult =
    openChecked {
        System.loadLibrary("sqlcipher")
        val file = context.applicationContext.getDatabasePath(databaseFileName(userId))
        file.parentFile?.mkdirs()
        buildEncrypted(file, key)
    }

private fun buildEncrypted(file: File, key: ByteArray): VelorDatabase =
    Room.databaseBuilder<VelorDatabase>(name = file.absolutePath)
        .setDriver(SQLCipherDriver(key, null, null))
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
