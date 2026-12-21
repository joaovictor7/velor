package app.velor.core.database

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import app.velor.core.database.dao.AccountDao
import app.velor.core.database.dao.CategoryDao
import app.velor.core.database.dao.SyncStateDao
import app.velor.core.database.dao.TransactionDao
import app.velor.core.database.dao.TransactionSeriesDao
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.SyncStateEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

const val DATABASE_VERSION = 7

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSeriesEntity::class,
        SyncStateEntity::class,
    ],
    version = DATABASE_VERSION,
    exportSchema = true,
)
@ConstructedBy(VelorDatabaseConstructor::class)
abstract class VelorDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun transactionSeriesDao(): TransactionSeriesDao
    abstract fun syncStateDao(): SyncStateDao
}

@Suppress("KotlinNoActualForExpect")
expect object VelorDatabaseConstructor : RoomDatabaseConstructor<VelorDatabase> {
    override fun initialize(): VelorDatabase
}
