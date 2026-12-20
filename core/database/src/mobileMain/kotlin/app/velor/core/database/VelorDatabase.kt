package app.velor.core.database

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import app.velor.core.database.dao.AccountDao
import app.velor.core.database.dao.CategoryDao
import app.velor.core.database.dao.TransactionDao
import app.velor.core.database.dao.TransactionSeriesDao
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSeriesEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@ConstructedBy(VelorDatabaseConstructor::class)
abstract class VelorDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun transactionSeriesDao(): TransactionSeriesDao
}

@Suppress("KotlinNoActualForExpect")
expect object VelorDatabaseConstructor : RoomDatabaseConstructor<VelorDatabase> {
    override fun initialize(): VelorDatabase
}
