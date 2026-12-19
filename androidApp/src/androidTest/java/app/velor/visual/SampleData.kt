package app.velor.visual

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.first
import org.koin.core.Koin
import kotlin.time.Instant

/**
 * Example data, written through the real repositories into the database of the fictional user. Each block adds its
 * own function here (for example `Koin.sampleTransactions()`) and calls it with `seed { sampleAccounts() }`.
 */
suspend fun Koin.sampleAccounts() {
    val accounts = get<FinancialAccountRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    listOf(
        Triple("visual-acc-1", "Conta corrente", AccountKind.CHECKING),
        Triple("visual-acc-2", "Carteira", AccountKind.CASH),
    ).forEachIndexed { index, (id, name, kind) ->
        accounts.upsert(
            FinancialAccount(
                id = id,
                name = name,
                sigla = name.take(2).uppercase(),
                kind = kind,
                openingBalanceCents = 250_000L * (index + 1),
                openingDate = LocalDate(2026, 6, 1),
                createdAt = now,
                updatedAt = now,
            )
        )
    }
}

/**
 * Accounts of the accounts block: normal, negative, archived and outside the total (the last one without entries, so
 * it can be deleted; the normal one has an adjustment entry, so it can only be archived).
 */
suspend fun Koin.sampleBlock4Accounts() {
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<app.velor.core.domain.finance.repository.FinancialTransactionRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    fun account(
        id: String,
        name: String,
        sigla: String,
        kind: AccountKind,
        cents: Long,
        includeInTotal: Boolean = true,
        archived: Boolean = false,
        ispb: String? = null,
    ) = FinancialAccount(
        id = id,
        name = name,
        sigla = sigla,
        kind = kind,
        openingBalanceCents = cents,
        openingDate = LocalDate(2026, 6, 1),
        includeInTotal = includeInTotal,
        institutionIspb = ispb,
        archivedAt = if (archived) now else null,
        createdAt = now,
        updatedAt = now,
    )
    clearFinance()
    listOf("b4-normal", "b4-negative", "b4-archived", "b4-outside", "b4-big").forEach { accounts.restore(it, now) }
    transactions.restore("b4-adjust", now)
    accounts.upsertAll(
        listOf(
            account("b4-normal", "Conta corrente", "CC", AccountKind.CHECKING, 428_750L, ispb = "60701190"),
            account("b4-negative", "Cartao Nubank", "NU", AccountKind.OTHER, -35_000L),
            account("b4-archived", "Poupanca antiga", "PA", AccountKind.SAVINGS, 120_000L, archived = true),
            account("b4-outside", "Reserva da familia", "RF", AccountKind.SAVINGS, 800_000L, includeInTotal = false),
            account("b4-big", "Cartao grande", "CG", AccountKind.OTHER, -123_456_789L),
        ),
    )
    transactions.upsert(
        app.velor.core.domain.finance.model.FinancialTransaction(
            id = "b4-adjust",
            type = app.velor.core.domain.finance.model.TransactionType.ADJUSTMENT,
            amountCents = 1_000L,
            date = LocalDate(2026, 6, 2),
            settledOn = LocalDate(2026, 6, 2),
            accountId = "b4-normal",
            createdAt = now,
            updatedAt = now,
        ),
    )
}

/** Removes every account and transaction of the fictional user, so each test starts from the data it seeds. */
suspend fun Koin.clearFinance() {
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<app.velor.core.domain.finance.repository.FinancialTransactionRepository>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    transactions.observeAll().first().forEach { transactions.delete(it.id, now) }
    accounts.observeAll().first().forEach { accounts.delete(it.id, now) }
}

suspend fun Koin.sampleBlock5Categories() {
    val categories = get<CategoryRepository>()
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<FinancialTransactionRepository>()
    val ids = get<IdGenerator>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    clearFinance()
    categories.observeAll().first().filter { it.systemKey == null }.forEach { categories.delete(it.id, now) }
    DefaultCategory.entries.forEach { categories.restore(ids.categoryId(it.key), now) }
    listOf("b5-acc").forEach { accounts.restore(it, now) }
    listOf("b5-t1", "b5-t2").forEach { transactions.restore(it, now) }
    listOf("b5-pets", "b5-trips").forEach { categories.restore(it, now) }
    accounts.upsert(
        FinancialAccount(
            id = "b5-acc",
            name = "Conta corrente",
            sigla = "CC",
            kind = AccountKind.CHECKING,
            openingBalanceCents = 100_000L,
            openingDate = LocalDate(2026, 6, 1),
            createdAt = now,
            updatedAt = now,
        ),
    )
    listOf("b5-pets" to ("Pets" to "PT"), "b5-trips" to ("Viagens" to "VI")).forEach { (id, pair) ->
        categories.upsert(
            Category(
                id = id,
                name = pair.first,
                sigla = pair.second,
                flow = CategoryFlow.EXPENSE,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
    listOf("b5-t1", "b5-t2").forEach { id ->
        transactions.upsert(
            FinancialTransaction(
                id = id,
                type = TransactionType.EXPENSE,
                amountCents = -2_500L,
                date = LocalDate(2026, 6, 2),
                settledOn = LocalDate(2026, 6, 2),
                accountId = "b5-acc",
                categoryId = "b5-trips",
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}

/** Two active accounts and an archived one, the default categories, a simple expense and an installment entry. */
suspend fun Koin.sampleBlock6() {
    val categories = get<CategoryRepository>()
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<FinancialTransactionRepository>()
    val ids = get<IdGenerator>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    clearFinance()
    categories.observeAll().first().filter { it.systemKey == null }.forEach { categories.delete(it.id, now) }
    DefaultCategory.entries.forEach { categories.restore(ids.categoryId(it.key), now) }
    listOf("b6-a", "b6-b", "b6-old").forEach { accounts.restore(it, now) }
    listOf("b6-t1", "b6-s1").forEach { transactions.restore(it, now) }
    listOf("b6-a" to "Conta corrente", "b6-b" to "Carteira", "b6-old" to "Poupanca antiga").forEach { (id, name) ->
        accounts.upsert(
            FinancialAccount(
                id = id,
                name = name,
                sigla = name.take(2).uppercase(),
                kind = AccountKind.CHECKING,
                openingBalanceCents = 100_000L,
                openingDate = LocalDate(2026, 6, 1),
                archivedAt = if (id == "b6-old") now else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
    val expenseCategory = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key)
    listOf("b6-t1", "b6-s1").forEach { id ->
        transactions.upsert(
            FinancialTransaction(
                id = id,
                type = TransactionType.EXPENSE,
                amountCents = -4_250L,
                date = LocalDate(2026, 6, 2),
                settledOn = LocalDate(2026, 6, 2),
                accountId = "b6-a",
                categoryId = expenseCategory,
                description = "Mercado",
                seriesId = if (id == "b6-s1") "b6-series" else null,
                occurrenceMonth = if (id == "b6-s1") kotlinx.datetime.YearMonth(2026, 6) else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}
