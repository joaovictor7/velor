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
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.time.Duration.Companion.seconds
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
    val seriesRepository = get<app.velor.core.domain.finance.repository.TransactionSeriesRepository>()
    seriesRepository.observeAll().first().forEach {
        seriesRepository.apply(app.velor.core.domain.finance.rule.SeriesWrite(series = it, deleteSeries = true, at = now))
    }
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

private fun Koin.dateRelativeToToday(days: Int): LocalDate =
    get<app.velor.core.domain.finance.provider.FinanceClock>().today().plus(days, kotlinx.datetime.DateTimeUnit.DAY)

/**
 * Two accounts (the first settles installments), the default categories and one entry of each kind around today:
 * paid, income, pending, overdue (this month and a previous one), transfer, adjustment, installment on the statement
 * and a monthly repetition. [extra] adds that many small paid expenses over the last 200 days.
 */
suspend fun Koin.sampleBlock7(extra: Int = 0) {
    val categories = get<CategoryRepository>()
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<FinancialTransactionRepository>()
    val seriesRepository = get<app.velor.core.domain.finance.repository.TransactionSeriesRepository>()
    val ids = get<IdGenerator>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    val today = get<app.velor.core.domain.finance.provider.FinanceClock>().today()
    clearFinance()
    categories.observeAll().first().filter { it.systemKey == null }.forEach { categories.delete(it.id, now) }
    DefaultCategory.entries.forEach { categories.restore(ids.categoryId(it.key), now) }
    listOf("b7-a", "b7-b").forEach { accounts.restore(it, now) }
    accounts.upsert(
        FinancialAccount(
            id = "b7-a", name = "Conta corrente", sigla = "CC", kind = AccountKind.CHECKING,
            openingBalanceCents = 500_000L, openingDate = LocalDate(2026, 1, 1),
            settleInstallmentsFrom = LocalDate(today.year, today.month, 1), createdAt = now, updatedAt = now,
        ),
    )
    accounts.upsert(
        FinancialAccount(
            id = "b7-b", name = "Carteira", sigla = "CA", kind = AccountKind.CASH,
            openingBalanceCents = 20_000L, openingDate = LocalDate(2026, 1, 1), createdAt = now, updatedAt = now,
        ),
    )
    val expense = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.EXPENSE }.key)
    val income = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.INCOME }.key)
    fun tx(
        id: String, type: TransactionType, cents: Long, offset: Int, description: String, paid: Boolean,
        category: String? = if (type == TransactionType.INCOME) income else expense,
        counter: String? = null, seriesId: String? = null, installment: Int? = null,
    ) = FinancialTransaction(
        id = id, type = type, amountCents = cents, date = today.plus(offset, kotlinx.datetime.DateTimeUnit.DAY),
        settledOn = if (paid) today.plus(offset, kotlinx.datetime.DateTimeUnit.DAY) else null,
        accountId = "b7-a", counterAccountId = counter,
        categoryId = if (type == TransactionType.TRANSFER || type == TransactionType.ADJUSTMENT) null else category,
        description = description, seriesId = seriesId, installmentNumber = installment,
        occurrenceMonth = if (seriesId != null && installment == null) today.yearMonth else null,
        createdAt = now.plus(offset.toLong().coerceAtLeast(0L).seconds + (extra + offset).seconds), updatedAt = now,
    )
    val list = listOf(
        tx("b7-t1", TransactionType.EXPENSE, -18_742L, 0, "Mercado Zona Sul", paid = true),
        tx("b7-t2", TransactionType.INCOME, 450_000L, -1, "Salário", paid = true),
        tx("b7-t3", TransactionType.EXPENSE, -150_000L, 2, "Aluguel", paid = false),
        tx("b7-t4", TransactionType.EXPENSE, -21_050L, -3, "Conta de luz", paid = false),
        tx("b7-t5", TransactionType.EXPENSE, -9_990L, -40, "Internet", paid = false),
        tx("b7-t6", TransactionType.TRANSFER, -50_000L, -2, "Reserva", paid = true, counter = "b7-b"),
        tx("b7-t7", TransactionType.ADJUSTMENT, 1_234L, 0, "", paid = true),
        tx("b7-t8", TransactionType.EXPENSE, -12_000L, 0, "Notebook", paid = false, seriesId = "b7-inst", installment = 3),
        tx("b7-t9", TransactionType.EXPENSE, -5_590L, 1, "Streaming", paid = false, seriesId = "b7-mon"),
    )
    list.forEach { transactions.restore(it.id, now) }
    transactions.upsertAll(list)
    seriesRepository.apply(
        app.velor.core.domain.finance.rule.SeriesWrite(
            series = app.velor.core.domain.finance.model.TransactionSeries(
                id = "b7-inst", kind = app.velor.core.domain.finance.model.SeriesKind.INSTALLMENT,
                description = "Notebook", accountId = "b7-a", categoryId = expense, amountCents = -120_000L,
                installments = 10, startDate = today, createdAt = now, updatedAt = now,
            ),
            at = now,
        ),
    )
    seriesRepository.apply(
        app.velor.core.domain.finance.rule.SeriesWrite(
            series = app.velor.core.domain.finance.model.TransactionSeries(
                id = "b7-mon", kind = app.velor.core.domain.finance.model.SeriesKind.MONTHLY,
                description = "Streaming", accountId = "b7-a", categoryId = expense, amountCents = -5_590L,
                startDate = today, createdAt = now, updatedAt = now,
            ),
            at = now,
        ),
    )
    if (extra > 0) {
        val bulk = (1..extra).map { index ->
            tx("b7-x$index", TransactionType.EXPENSE, -(100L + index % 900), -(index % 200) - 5,
                if (index % 7 == 0) "Mercado $index" else "Compra $index", paid = true)
        }
        transactions.upsertAll(bulk)
    }
}

suspend fun Koin.sampleBlock9() {
    val categories = get<CategoryRepository>()
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<FinancialTransactionRepository>()
    val ids = get<IdGenerator>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    clearFinance()
    categories.observeAll().first().filter { it.systemKey == null }.forEach { categories.delete(it.id, now) }
    DefaultCategory.entries.forEach { categories.restore(ids.categoryId(it.key), now) }
    listOf("b9-nu" to "Nubank", "b9-in" to "Inter", "b9-po" to "Poupança").forEach { (id, name) ->
        accounts.restore(id, now)
        accounts.upsert(
            FinancialAccount(
                id = id,
                name = name,
                sigla = name.take(2).uppercase(),
                kind = AccountKind.CHECKING,
                openingBalanceCents = 300_000L,
                openingDate = LocalDate(2026, 6, 1),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
    val food = ids.categoryId(DefaultCategory.FOOD.key)
    listOf("b9-t1" to "Padaria", "b9-t2" to "Padaria").forEachIndexed { index, (id, description) ->
        transactions.restore(id, now)
        transactions.upsert(
            FinancialTransaction(
                id = id,
                type = TransactionType.EXPENSE,
                amountCents = -1_850L,
                date = LocalDate(2026, 6, 2 + index),
                settledOn = LocalDate(2026, 6, 2 + index),
                accountId = "b9-nu",
                categoryId = food,
                description = description,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}

/** Six months of spending in four categories, income every month, two accounts and one pending entry. */
suspend fun Koin.sampleBlock13() {
    val categories = get<CategoryRepository>()
    val accounts = get<FinancialAccountRepository>()
    val transactions = get<FinancialTransactionRepository>()
    val ids = get<IdGenerator>()
    val now = Instant.fromEpochMilliseconds(1_781_000_000_000)
    val today = get<app.velor.core.domain.finance.provider.FinanceClock>().today()
    clearFinance()
    categories.observeAll().first().filter { it.systemKey == null }.forEach { categories.delete(it.id, now) }
    DefaultCategory.entries.forEach { categories.restore(ids.categoryId(it.key), now) }
    listOf("b13-a", "b13-b").forEach { accounts.restore(it, now) }
    listOf("b13-a" to "Conta corrente", "b13-b" to "Carteira").forEach { (id, name) ->
        accounts.upsert(
            FinancialAccount(
                id = id, name = name, sigla = name.take(2).uppercase(), kind = AccountKind.CHECKING,
                openingBalanceCents = 500_000L, openingDate = LocalDate(2026, 1, 1), createdAt = now, updatedAt = now,
            ),
        )
    }
    val expense = DefaultCategory.entries.filter { it.flow == CategoryFlow.EXPENSE }.take(4).map { ids.categoryId(it.key) }
    val income = ids.categoryId(DefaultCategory.entries.first { it.flow == CategoryFlow.INCOME }.key)
    fun month(back: Int) = today.yearMonth.minus(back, kotlinx.datetime.DateTimeUnit.MONTH)
    fun tx(id: String, back: Int, cents: Long, category: String, account: String = "b13-a", paid: Boolean = true) =
        month(back).let { m ->
            val date = LocalDate(m.year, m.month, if (back == 0) 1 else 10)
            FinancialTransaction(
                id = id, type = if (cents > 0) TransactionType.INCOME else TransactionType.EXPENSE, amountCents = cents,
                date = date, settledOn = date.takeIf { paid }, accountId = account, categoryId = category,
                description = id, createdAt = now, updatedAt = now,
            )
        }
    val list = buildList {
        listOf(30_000L, 20_000L, 25_000L, 18_000L, 22_000L, 21_000L).forEachIndexed { back, v -> add(tx("b13-c0-$back", back, -v, expense[0])) }
        listOf(15_000L, 40_000L, 38_000L, 36_000L, 35_000L, 39_000L).forEachIndexed { back, v -> add(tx("b13-c1-$back", back, -v, expense[1])) }
        add(tx("b13-c2-0", 0, -8_000L, expense[2]))
        add(tx("b13-c3-1", 1, -12_000L, expense[3]))
        add(tx("b13-wallet", 0, -9_000L, expense[0], account = "b13-b"))
        add(tx("b13-pending", 0, -5_000L, expense[1], paid = false))
        (0..5).forEach { back -> add(tx("b13-in-$back", back, 300_000L, income)) }
    }
    list.forEach { transactions.restore(it.id, now) }
    transactions.upsertAll(list)
}
