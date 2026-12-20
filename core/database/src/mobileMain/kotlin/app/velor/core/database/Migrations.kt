package app.velor.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

internal val MIGRATION_1_2 = Migration(1, 2) { connection ->
    connection.execSQL("ALTER TABLE `categories` ADD COLUMN `icon` TEXT")
}

internal val MIGRATION_2_3 = Migration(2, 3) { connection ->
    connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `counter_amount_cents` INTEGER")
}

internal val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
