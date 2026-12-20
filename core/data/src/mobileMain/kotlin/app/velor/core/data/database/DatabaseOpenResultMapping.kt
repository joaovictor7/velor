package app.velor.core.data.database

import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.VelorDatabase

internal fun DatabaseOpenResult.toOpen(): UserDatabaseOpen<VelorDatabase> = when (this) {
    is DatabaseOpenResult.Opened -> UserDatabaseOpen.Opened(database)
    is DatabaseOpenResult.Unreadable -> UserDatabaseOpen.Unreadable(cause)
    is DatabaseOpenResult.Failed -> UserDatabaseOpen.Failed(cause)
}
