package app.velor.core.domain.finance.exchange

import kotlinx.datetime.LocalDate

object FinanceExchange {
    const val FORMAT_VERSION = 2
    const val MAX_ARCHIVE_BYTES = 16 * 1024 * 1024
    const val MAX_CONTENT_BYTES = 32 * 1024 * 1024
    const val MAX_ENTRIES = 32
    const val MAX_TRANSACTION_ROWS = 100_000
    const val MAX_OTHER_ROWS = 5_000
    const val MAX_REPORTED_ISSUES = 100
    const val MAX_FIELD_LENGTH = 4_000
    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2100
    const val ID_MAX_LENGTH = 64

    fun fileName(today: LocalDate): String = "velor-$today.zip"
}

enum class ExchangeFile(
    val entryName: String,
    val maxRows: Int,
    val columns: List<String>,
    val optionalColumns: List<String> = emptyList(),
    val replacedColumns: Map<String, String> = emptyMap(),
) {
    ACCOUNTS(
        "contas.csv",
        FinanceExchange.MAX_OTHER_ROWS,
        listOf(
            "format", "id", "name", "sigla", "kind", "currency", "opening_balance_cents", "opening_date",
            "include_in_total", "settle_installments_from", "institution_ispb", "archived_at", "created_at",
            "updated_at",
        ),
        optionalColumns = listOf("statement_closing_day"),
    ),
    CATEGORIES(
        "categorias.csv",
        FinanceExchange.MAX_OTHER_ROWS,
        listOf("format", "id", "name", "sigla", "flow", "system_key", "created_at", "updated_at"),
        optionalColumns = listOf("icon"),
    ),
    TRANSACTIONS(
        "lancamentos.csv",
        FinanceExchange.MAX_TRANSACTION_ROWS,
        listOf(
            "format", "id", "type", "amount_cents", "date", "settled", "account_id", "counter_account_id",
            "category_id", "currency", "description", "excluded_from_totals", "series_id", "installment_number",
            "occurrence_month", "auto_settle", "created_at", "updated_at", "deleted_at",
        ),
        optionalColumns = listOf("counter_amount_cents", "on_next_statement"),
        replacedColumns = mapOf("settled" to "settled_on"),
    ),
    SERIES(
        "repeticoes.csv",
        FinanceExchange.MAX_OTHER_ROWS,
        listOf(
            "format", "id", "kind", "description", "account_id", "category_id", "excluded_from_totals",
            "amount_cents", "currency", "installments", "start_date", "end_date", "day_of_month", "created_at",
            "updated_at",
        ),
        optionalColumns = listOf("auto_settle"),
    ),
    ;

    internal val requiredColumns get() = columns.filter { it !in replacedColumns }

    internal val readableColumns get() = columns + optionalColumns + replacedColumns.values

    internal fun missingColumns(header: Collection<String>) =
        columns.filter { it !in header && replacedColumns[it]?.let { old -> old in header } != true }
}
