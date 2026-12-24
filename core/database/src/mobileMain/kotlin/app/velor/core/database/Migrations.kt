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

private val PENDING_TABLES = listOf("accounts", "categories", "transaction_series", "transactions")

internal val MIGRATION_6_7 = Migration(6, 7) { connection ->
    PENDING_TABLES.forEach { table ->
        connection.execSQL("ALTER TABLE `$table` ADD COLUMN `pending_seq` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE `$table` SET `pending_seq` = 1 WHERE `version` = 0")
    }
    connection.execSQL(
        "CREATE TABLE IF NOT EXISTS `sync_state` (`id` INTEGER NOT NULL, `cursor` TEXT, `last_success_at` INTEGER, " +
            "`last_attempt_at` INTEGER, `last_error` TEXT, `schema_version` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    )
}

internal val MIGRATION_7_8 = Migration(7, 8) { connection ->
    connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `settled` INTEGER NOT NULL DEFAULT 0")
    connection.execSQL("UPDATE `transactions` SET `settled` = 1 WHERE `settled_on` IS NOT NULL")
    connection.execSQL("ALTER TABLE `transactions` DROP COLUMN `settled_on`")
    connection.execSQL("UPDATE `sync_state` SET `cursor` = NULL")
}

internal val MIGRATION_8_9 = Migration(8, 9) { connection ->
    connection.execSQL("ALTER TABLE `transaction_series` ADD COLUMN `auto_settle` INTEGER NOT NULL DEFAULT 1")
}

internal val ALL_MIGRATIONS = arrayOf(
    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
    MIGRATION_7_8, MIGRATION_8_9,
)
