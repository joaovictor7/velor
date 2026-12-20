package app.velor.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

internal val MIGRATION_1_2 = Migration(1, 2) { connection ->
    connection.execSQL("ALTER TABLE `categories` ADD COLUMN `icon` TEXT")
}

internal val MIGRATION_2_3 = Migration(2, 3) { connection ->
    connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `counter_amount_cents` INTEGER")
}

internal val MIGRATION_3_4 = Migration(3, 4) { connection ->
    connection.execSQL("ALTER TABLE `accounts` ADD COLUMN `statement_closing_day` INTEGER")
}

internal val MIGRATION_4_5 = Migration(4, 5) { connection ->
    connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `on_next_statement` INTEGER NOT NULL DEFAULT 0")
}

internal val MIGRATION_5_6 = Migration(5, 6) { connection ->
    connection.execSQL("DROP INDEX IF EXISTS `index_transactions_date`")
}

internal val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
