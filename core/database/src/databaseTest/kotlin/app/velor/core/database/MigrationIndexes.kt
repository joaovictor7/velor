package app.velor.core.database

import androidx.room3.useReaderConnection

internal val INDEXES_OF_VERSION_SIX = setOf(
    "index_transactions_account_id_date",
    "index_transactions_counter_account_id_date",
    "index_transactions_series_id",
)

internal suspend fun VelorDatabase.indexNames(): Set<String> = useReaderConnection { connection ->
    connection.usePrepared("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'") { statement ->
        buildSet { while (statement.step()) add(statement.getText(0)) }
    }
}
