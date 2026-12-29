package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.testing.finance.ExchangeScenario
import app.velor.core.testing.finance.ScenarioIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.assertEquals
import kotlin.time.Instant

internal val CLOCK_NOW = Instant.parse("2026-12-19T12:00:00Z")
internal val CLOCK_TODAY = LocalDate(2026, 12, 19)
internal val STAMP = Instant.parse("2026-05-01T10:15:30.123Z")

internal class TestClock(var now: Instant = CLOCK_NOW) : FinanceClock {
    override fun today() = CLOCK_TODAY
    override fun now() = now
    override fun observeToday(): Flow<LocalDate> = flowOf(CLOCK_TODAY)
}

internal class MemoryStore : FinanceDataRepository, TransactionSeriesRepository {
    private class Data {
        val accounts = LinkedHashMap<String, StoredRecord<FinancialAccount>>()
        val categories = LinkedHashMap<String, StoredRecord<Category>>()
        val series = LinkedHashMap<String, StoredRecord<TransactionSeries>>()
        val transactions = LinkedHashMap<String, StoredRecord<FinancialTransaction>>()
        val tags = LinkedHashMap<String, StoredRecord<Tag>>()
    }

    private val users = HashMap<String, Data>()
    private var user = "user-a"
    private var data = Data().also { users[user] = it }
    private val lock = Mutex()
    var completions = 0

    val accounts get() = data.accounts
    val categories get() = data.categories
    val series get() = data.series
    val transactions get() = data.transactions
    val tags get() = data.tags

    fun switchUser(id: String) {
        user = id
        data = users.getOrPut(id) { Data() }
    }

    fun load(snapshot: FinanceSnapshot) {
        snapshot.accounts.forEach { accounts[it.value.id] = it }
        snapshot.categories.forEach { categories[it.value.id] = it }
        snapshot.series.forEach { series[it.value.id] = it }
        snapshot.transactions.forEach { transactions[it.value.id] = it }
        snapshot.tags.forEach { tags[it.value.id] = it }
    }

    fun snapshot() = FinanceSnapshot(
        accounts.values.toList(), categories.values.toList(), series.values.toList(), transactions.values.toList(),
        StorageOwner(user), tags.values.toList(),
    )

    fun delete(transactionId: String) {
        transactions[transactionId] = StoredRecord(transactions.getValue(transactionId).value, CLOCK_NOW)
    }

    suspend fun seedDefaults(clock: TestClock = TestClock()) {
        SeedDefaultCategoriesUseCase(categoryRepository, ScenarioIds(), clock)
            .invoke { ExchangeScenario.defaultName(it) }
    }

    suspend fun completeMonthlyAt(clock: TestClock = TestClock()) =
        CompleteMonthlyOccurrencesUseCase(this, clock, ScenarioIds()).invoke()

    val categoryRepository = object : CategoryRepository {
        override fun observeAll(): Flow<List<Category>> =
            flowOf(categories.values.filter { it.deletedAt == null }.map { it.value })

        override suspend fun get(id: String) = categories[id]?.takeIf { it.deletedAt == null }?.value

        override suspend fun upsert(category: Category) {
            categories[category.id] = StoredRecord(category, categories[category.id]?.deletedAt)
        }

        override suspend fun insertMissing(categories: List<Category>) {
            categories.forEach { if (it.id !in this@MemoryStore.categories) upsert(it) }
        }

        override suspend fun delete(id: String, deletedAt: Instant) {
            categories[id]?.let { categories[id] = StoredRecord(it.value, deletedAt) }
        }

        override suspend fun restore(id: String, restoredAt: Instant) {
            categories[id]?.let { categories[id] = StoredRecord(it.value) }
        }
    }

    override suspend fun readSnapshot() = snapshot()

    private fun <T> MutableMap<String, StoredRecord<T>>.write(rows: List<ImportRow<T>>, id: (T) -> String) {
        rows.forEach {
            val kept = if (it.restore) null else this[id(it.value)]?.deletedAt
            this[id(it.value)] = StoredRecord(it.value, it.deletedAt ?: kept)
        }
    }

    override suspend fun <R> importData(owner: StorageOwner, decide: (FinanceSnapshot) -> ImportDecision<R>): R? {
        if (owner != StorageOwner(user)) return null
        val decision = decide(snapshot())
        val writes = decision.writes
        accounts.write(writes.accounts) { it.id }
        categories.write(writes.categories) { it.id }
        tags.write(writes.tags) { it.id }
        series.write(writes.series) { it.id }
        transactions.write(writes.transactions) { it.id }
        return decision.result
    }

    override fun observeAll(): Flow<List<TransactionSeries>> = flowOf(series.values.map { it.value })

    override suspend fun get(id: String) = series[id]?.value

    override suspend fun completeMonthly(
        missingFor: (TransactionSeries, Set<YearMonth>) -> List<FinancialTransaction>,
    ) = lock.withLock {
        completions++
        series.values.filter { it.deletedAt == null && it.value.kind.isRecurring }.forEach { stored ->
            val months = transactions.values
                .filter { it.value.seriesId == stored.value.id }
                .mapNotNullTo(HashSet()) { it.value.occurrenceMonth }
            missingFor(stored.value, months).forEach {
                if (it.id !in transactions) transactions[it.id] = StoredRecord(it)
            }
        }
    }

    override suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { block() }

    override suspend fun apply(write: SeriesWrite) = Unit

    fun export() = ExportFinanceDataUseCase(this, this, TestClock(), Dispatchers.Unconfined)

    suspend fun exportData(): ExportedData = when (val result = export().invoke()) {
        is ExportResult.Ready -> result.data
        is ExportResult.Failed -> throw AssertionError(result.issues.toString())
    }

    fun prepare() = PrepareFinanceImportUseCase(this, TestClock(), Dispatchers.Unconfined)

    fun apply(clock: TestClock = TestClock()) = ApplyFinanceImportUseCase(
        this, this, clock, CompleteMonthlyOccurrencesUseCase(this, clock, ScenarioIds()), Dispatchers.Unconfined,
    )
}

internal fun sampleSnapshot(): FinanceSnapshot {
    val kinds = AccountKind.entries
    val accounts = kinds.mapIndexed { index, kind ->
        FinancialAccount(
            id = "acc-$index", name = if (index == 0) "=SOMA(A1)" else "Conta $kind Açaí", sigla = "C$index",
            kind = kind, openingBalanceCents = if (index == 1) -123_456L else 10_000_00L * index,
            openingDate = LocalDate(2026, 1, 1 + index),
            includeInTotal = index != 2,
            settleInstallmentsFrom = if (index != 7) LocalDate(2026, 11, 1) else null,
            statementClosingDay = if (index != 7) 31 else null,
            institutionIspb = if (index == 0) "00000000" else null,
            archivedAt = if (index == 3) STAMP else null,
            createdAt = STAMP, updatedAt = STAMP.plusMillis(index),
        )
    }
    val defaults = DefaultCategory.entries.map {
        Category("category-${it.key}", "Padrão ${it.key}", it.sigla, it.flow, it.key, STAMP, STAMP)
    }
    val custom = Category("cat-custom", "Café; \"especial\", ok", "ZZ", CategoryFlow.EXPENSE, null, STAMP, STAMP)
    val categories = defaults + custom
    val monthly = TransactionSeries(
        id = "ser-m", kind = SeriesKind.MONTHLY, description = "Aluguel\n+ condomínio", accountId = "acc-1",
        categoryId = "category-housing", excludedFromTotals = false, amountCents = -150_000, installments = null,
        startDate = LocalDate(2026, 6, 5), endDate = LocalDate(2026, 6, 30), dayOfMonth = 5,
        createdAt = STAMP, updatedAt = STAMP,
    )
    val installments = TransactionSeries(
        id = "ser-i", kind = SeriesKind.INSTALLMENT, description = "TV", accountId = "acc-0",
        categoryId = "cat-custom", excludedFromTotals = true, amountCents = -30_001, installments = 3,
        startDate = LocalDate(2026, 8, 31), endDate = null, dayOfMonth = 31, createdAt = STAMP, updatedAt = STAMP,
    )
    val texts = listOf(
        "=HYPERLINK(\"http://x\")", "'=x", "''=x", "'abc", "+1", "-5+3", "@SUM(A1)", "linha 1\nlinha 2",
        "aspas \"duplas\"; ponto e vírgula, vírgula", "café com leite ção ñ 日本語 😀", "",
    )
    val transactions = mutableListOf<FinancialTransaction>()
    texts.forEachIndexed { index, text ->
        transactions += FinancialTransaction(
            id = "tx-$index", type = if (index % 2 == 0) TransactionType.EXPENSE else TransactionType.INCOME,
            amountCents = if (index % 2 == 0) -(index + 1) * 99L else (index + 1) * 101L,
            date = LocalDate(2026, 6, 1 + index),
            settled = index % 3 == 0,
            accountId = "acc-1", categoryId = if (index % 2 == 0) "category-food" else "category-salary",
            description = text, excludedFromTotals = index == 4, autoSettle = index != 5,
            createdAt = STAMP, updatedAt = STAMP.plusMillis(index),
        )
    }
    transactions += FinancialTransaction(
        "tx-transfer", TransactionType.TRANSFER, -2_500, LocalDate(2026, 7, 1), true, "acc-1",
        counterAccountId = "acc-2", createdAt = STAMP, updatedAt = STAMP,
    )
    transactions += FinancialTransaction(
        "tx-adjust", TransactionType.ADJUSTMENT, 777, LocalDate(2026, 7, 2), true, "acc-1",
        description = "Ajuste", createdAt = STAMP, updatedAt = STAMP,
    )
    transactions += FinancialTransaction(
        "tx-dangling", TransactionType.EXPENSE, -100, LocalDate(2026, 7, 3), false, "acc-1", categoryId = "deleted-cat",
        createdAt = STAMP, updatedAt = STAMP,
    )
    transactions += FinancialTransaction(
        "occ-ser-m-2026-06", TransactionType.EXPENSE, -150_000, LocalDate(2026, 6, 5), false, "acc-1",
        categoryId = "category-housing", description = "Aluguel\n+ condomínio", seriesId = "ser-m",
        occurrenceMonth = YearMonth(2026, 6), createdAt = STAMP, updatedAt = STAMP,
    )
    listOf(10_001L, 10_000L, 10_000L).forEachIndexed { index, part ->
        transactions += FinancialTransaction(
            "inst-$index", TransactionType.EXPENSE, -part, LocalDate(2026, 8 + index, 28), false, "acc-0",
            categoryId = "cat-custom", description = "TV", excludedFromTotals = true, seriesId = "ser-i",
            installmentNumber = index + 1, createdAt = STAMP, updatedAt = STAMP,
        )
    }
    return FinanceSnapshot(
        accounts.map { StoredRecord(it) }, categories.map { StoredRecord(it) },
        listOf(StoredRecord(monthly), StoredRecord(installments)), transactions.map { StoredRecord(it) },
    )
}

private fun Instant.plusMillis(value: Int) = Instant.fromEpochMilliseconds(toEpochMilliseconds() + value)

internal fun assertSameLive(expected: FinanceSnapshot, actual: FinanceSnapshot) {
    val live = actual.live()
    assertEquals(
        expected.accounts.map { it.value }.sortedBy { it.id }, live.accounts.map { it.value }.sortedBy { it.id },
    )
    assertEquals(
        expected.categories.map { it.value }.sortedBy { it.id }, live.categories.map { it.value }.sortedBy { it.id },
    )
    assertEquals(expected.series.map { it.value }.sortedBy { it.id }, live.series.map { it.value }.sortedBy { it.id })
    assertEquals(
        expected.transactions.map { it.value }.sortedBy { it.id },
        live.transactions.map { it.value }.sortedBy { it.id },
    )
    assertEquals(expected.tags.map { it.value }.sortedBy { it.id }, live.tags.map { it.value }.sortedBy { it.id })
}

internal fun readFiles(zip: ByteArray): Map<ExchangeFile, List<List<String>>> =
    readExchangeZip(zip).files.mapValues { (_, bytes) ->
        parseCsv(bytes.decodeToString().withoutBom(), ';').map { it.cells }
    }

internal fun renderCsv(
    rows: List<List<String>>,
    delimiter: Char = ';',
    lineEnd: String = "\r\n",
    bom: Boolean = true,
): ByteArray {
    val text = rows.joinToString(lineEnd, postfix = lineEnd) { row ->
        row.joinToString(delimiter.toString()) { "\"" + it.replace("\"", "\"\"") + "\"" }
    }
    return ((if (bom) "\uFEFF" else "") + text).encodeToByteArray()
}

internal fun rebuild(zip: ByteArray, edit: (ExchangeFile, List<List<String>>) -> ByteArray): ByteArray =
    writeZip(readFiles(zip).map { (file, rows) -> file.entryName to edit(file, rows) })

internal fun editFile(zip: ByteArray, target: ExchangeFile, transform: (List<List<String>>) -> List<List<String>>) =
    rebuild(zip) { file, rows -> renderCsv(if (file == target) transform(rows) else rows) }

internal fun List<List<String>>.setCell(row: Int, column: String, value: String): List<List<String>> {
    val index = first().indexOf(column)
    return mapIndexed { r, cells -> if (r == row) cells.toMutableList().also { it[index] = value } else cells }
}

internal fun List<List<String>>.cell(row: Int, column: String) = this[row][first().indexOf(column)]
