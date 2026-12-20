package app.velor.core.data.database

import android.content.Context
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.database.VelorDatabase
import app.velor.core.database.deleteUserDatabase
import app.velor.core.database.openUserDatabase
import app.velor.core.database.preserveUserDatabase
import app.velor.core.database.userDatabaseExists
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class AndroidUserDatabaseGateway(
    private val context: Context,
    private val keys: DatabaseKeyResolver,
    private val dispatchers: DispatcherProvider,
) : UserDatabaseGateway<VelorDatabase> {

    override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> = withContext(dispatchers.io) {
        when (val resolution = keys.resolve(userId, userDatabaseExists(context, userId))) {
            is KeyResolution.Found -> openUserDatabase(context, userId, resolution.key).toOpen()
            is KeyResolution.Unreadable -> UserDatabaseOpen.Unreadable(resolution.cause)
            is KeyResolution.Failed -> UserDatabaseOpen.Failed(resolution.cause)
        }
    }

    override suspend fun preserveUnreadable(userId: String) = withContext(dispatchers.io) {
        val label = Clock.System.now().toEpochMilliseconds().toString()
        preserveUserDatabase(context, userId, label)
        check(keys.archive(userId, label)) { "Could not set the old database key aside" }
    }

    override suspend fun delete(userId: String) = withContext(dispatchers.io) {
        check(keys.delete(userId)) { "Could not delete the database key" }
        deleteUserDatabase(context, userId)
    }

    override fun close(database: VelorDatabase) = database.close()
}
