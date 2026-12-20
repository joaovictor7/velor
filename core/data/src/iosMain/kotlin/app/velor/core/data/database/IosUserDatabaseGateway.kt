package app.velor.core.data.database

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.database.VelorDatabase
import app.velor.core.database.deleteUserDatabase
import app.velor.core.database.openUserDatabase
import app.velor.core.database.preserveUserDatabase
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class IosUserDatabaseGateway(
    private val dispatchers: DispatcherProvider,
) : UserDatabaseGateway<VelorDatabase> {

    override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> =
        withContext(dispatchers.io) { openUserDatabase(userId).toOpen() }

    override suspend fun preserveUnreadable(userId: String) = withContext(dispatchers.io) {
        preserveUserDatabase(userId, Clock.System.now().toEpochMilliseconds().toString())
    }

    override suspend fun delete(userId: String) = withContext(dispatchers.io) { deleteUserDatabase(userId) }

    override fun close(database: VelorDatabase) = database.close()
}
