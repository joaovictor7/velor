package app.velor.core.testing.finance

import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.StoredRecord
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

class ScenarioIds : IdGenerator {
    private var counter = 0

    override fun newId() = "id-${++counter}"

    override fun categoryId(systemKey: String) = "category-$systemKey"

    override fun occurrenceId(seriesId: String, month: YearMonth) = "occ-$seriesId-$month"
}

object ExchangeScenario {
    val today = LocalDate(2026, 12, 19)
    val now = Instant.parse("2026-12-19T12:00:00Z")
    private val installedAt = Instant.parse("2026-01-02T09:00:00.000Z")
    val editedAt = Instant.parse("2026-05-10T10:00:00.123Z")
    val futureStamp = Instant.parse("2027-02-01T00:00:00.000Z")
    val deletedMonths = listOf(YearMonth(2026, 3), YearMonth(2026, 5), YearMonth(2026, 8))
    private val cutOffEmoji = "recibo\tvia\u000B x 😀 meio" + "😀".first()

    fun defaultName(category: DefaultCategory) = "Padrão ${category.key}"

    fun occurrenceId(seriesId: String, month: YearMonth) = "occ-$seriesId-$month"

    fun usedDevice(): FinanceSnapshot {
        val settlingKind = AccountKind.entries.first { it.allowsInstallmentSettlement }
        val accounts = listOf(
            account(
                "acc-main", "Conta\tCorrente Açaí", "CC", settlingKind, openingDate = LocalDate(1995, 3, 10),
                settleFrom = LocalDate(2026, 11, 1), opening = -123_456,
            ),
            account("acc-nu", "Nubank", "NU", AccountKind.SAVINGS, includeInTotal = false, ispb = "18236120"),
            account("acc-old", "Carteira antiga", "CC", AccountKind.CASH, archivedAt = editedAt),
        )
        val deletedAccount = account("acc-gone", "Nubanco", "NU", AccountKind.CHECKING)
        val defaults = DefaultCategory.entries.map {
            val category = Category(
                "category-${it.key}", defaultName(it), it.sigla, it.flow, it.key, installedAt, installedAt,
            )
            when (it) {
                DefaultCategory.FOOD -> category.copy(name = "Comida", sigla = "CO", updatedAt = editedAt)
                DefaultCategory.HEALTH -> category.copy(flow = CategoryFlow.INCOME, updatedAt = editedAt)
                else -> category
            }
        }
        val categories = defaults.filter { it.systemKey != DefaultCategory.CAR.key } + listOf(
            Category(
                "cat-cart", "Cartório", DefaultCategory.CAR.sigla, CategoryFlow.EXPENSE, null, editedAt, editedAt,
            ),
            Category("cat-hobby", "Hobby; \"x\"", "HB", CategoryFlow.EXPENSE, null, editedAt, editedAt),
        )
        val deletedCategory = defaults.first { it.systemKey == DefaultCategory.CAR.key }
        val rent = monthly("ser-rent", LocalDate(2026, 3, 5), null, -150_000, "acc-main", "category-housing")
        val gym = monthly("ser-gym", LocalDate(2026, 1, 10), LocalDate(2026, 9, 30), -9_900, "acc-nu", "cat-hobby")
        val tv = TransactionSeries(
            id = "ser-tv", kind = SeriesKind.INSTALLMENT, description = "TV", accountId = "acc-main",
            categoryId = "cat-hobby", excludedFromTotals = false, amountCents = -30_001, installments = 3,
            startDate = LocalDate(2026, 10, 28), endDate = null, dayOfMonth = 28,
            createdAt = editedAt, updatedAt = editedAt,
        )
        val live = mutableListOf<FinancialTransaction>()
        val deleted = mutableListOf<FinancialTransaction>()
        deletedMonths.forEach { deleted += occurrence(rent, it) }
        deleted += occurrence(gym, YearMonth(2026, 2))
        live += occurrence(rent, YearMonth(2026, 6)).copy(settled = true)
        live += occurrence(rent, YearMonth(2026, 4)).copy(amountCents = -155_000, description = "Aluguel com reajuste")
        listOf(10_001L, 10_000L, 10_000L).forEachIndexed { index, part ->
            live += FinancialTransaction(
                "inst-$index", TransactionType.EXPENSE, -part, LocalDate(2026, 10 + index, 28),
                index == 0, "acc-main", categoryId = "cat-hobby",
                description = "TV", seriesId = "ser-tv", installmentNumber = index + 1,
                createdAt = editedAt, updatedAt = editedAt,
            )
        }
        live += tx("tx-ancient", -5_000, LocalDate(1999, 12, 31), categoryId = "category-food")
        live += tx("tx-chars", -1_234, LocalDate(2026, 7, 7), description = cutOffEmoji, categoryId = "category-food")
        live += tx("tx-future", -777, LocalDate(2026, 8, 8), stamp = futureStamp, categoryId = "category-groceries")
        live += tx("tx-dangling", -100, LocalDate(2026, 7, 3), categoryId = "category-car")
        live += tx(
            "tx-income", 500_000, LocalDate(2026, 12, 5), type = TransactionType.INCOME,
            categoryId = "category-salary",
        )
        live += tx(
            "tx-excluded", -4_000, LocalDate(2026, 12, 6), categoryId = "category-groceries", excluded = true,
            autoSettle = false,
        )
        live += FinancialTransaction(
            "tx-transfer", TransactionType.TRANSFER, -2_500, LocalDate(2026, 7, 1), true, "acc-main",
            counterAccountId = "acc-nu", createdAt = editedAt, updatedAt = editedAt,
        )
        live += tx("tx-adjust", 777, LocalDate(2026, 7, 2), type = TransactionType.ADJUSTMENT, description = "Ajuste")
        return FinanceSnapshot(
            accounts.map { StoredRecord(it) } + StoredRecord(deletedAccount, editedAt),
            categories.map { StoredRecord(it) } + StoredRecord(deletedCategory, editedAt),
            listOf(rent, gym, tv).map { StoredRecord(it) },
            live.map { StoredRecord(it) } + deleted.map { StoredRecord(it, editedAt) },
        )
    }

    private fun seededOnNewDevice(at: Instant): List<Category> = DefaultCategory.entries.map {
        Category("category-${it.key}", defaultName(it), it.sigla, it.flow, it.key, at, at)
    }

    fun differences(old: FinanceSnapshot, restored: FinanceSnapshot, importedAt: Instant): List<String> {
        val found = mutableListOf<String>()
        val oldLive = old.live()
        val after = restored.live()
        fun clamp(instant: Instant) = minOf(instant, importedAt)
        fun <T> compare(label: String, expected: List<T>, actual: List<T>, id: (T) -> String) {
            val wanted = expected.associateBy(id)
            val got = actual.associateBy(id)
            (wanted.keys - got.keys).forEach { found += "$label $it missing" }
            (got.keys - wanted.keys).forEach { found += "$label $it unexpected" }
            wanted.forEach { (key, value) -> if (got[key] != null && got[key] != value) found += "$label $key differs" }
        }
        compare(
            "account",
            oldLive.accounts.map {
                val a = it.value
                a.copy(
                    name = a.name.clean(), sigla = a.sigla.clean(), archivedAt = a.archivedAt?.let(::clamp),
                    createdAt = clamp(a.createdAt), updatedAt = clamp(a.updatedAt),
                )
            },
            after.accounts.map { it.value },
        ) { it.id }
        compare(
            "series",
            oldLive.series.map {
                it.value.copy(
                    description = it.value.description.clean(multiline = true),
                    createdAt = clamp(it.value.createdAt), updatedAt = clamp(it.value.updatedAt),
                )
            },
            after.series.map { it.value },
        ) { it.id }
        compare(
            "transaction",
            oldLive.transactions.map {
                it.value.copy(
                    description = it.value.description.clean(multiline = true).trim(),
                    createdAt = clamp(it.value.createdAt), updatedAt = clamp(it.value.updatedAt),
                )
            },
            after.transactions.map { it.value },
        ) { it.id }
        val keptKeys = oldLive.categories.mapNotNull { it.value.systemKey }.toSet()
        val comeBack = seededOnNewDevice(importedAt).filter { it.systemKey !in keptKeys }
        fun Category.content() = listOf(id, name.clean(), sigla.clean(), flow, systemKey)
        compare(
            "category",
            (oldLive.categories.map { it.value } + comeBack).map { it.content().joinToString("|") },
            after.categories.map { it.value.content().joinToString("|") },
        ) { it }
        old.transactions.filter { it.deletedAt != null && it.value.occurrenceMonth != null }.forEach { row ->
            val value = row.value
            val sameMonth = restored.transactions.filter {
                it.value.seriesId == value.seriesId && it.value.occurrenceMonth == value.occurrenceMonth
            }
            if (sameMonth.size != 1 || sameMonth.single().deletedAt == null) {
                found += "deleted occurrence ${value.id} is not deleted"
            }
        }
        return found
    }

    private fun String.clean(multiline: Boolean = false): String = buildString {
        this@clean.forEachIndexed { index, char ->
            val next = this@clean.getOrNull(index + 1)
            val previous = this@clean.getOrNull(index - 1)
            when {
                char.isHighSurrogate() && next?.isLowSurrogate() != true -> Unit
                char.isLowSurrogate() && previous?.isHighSurrogate() != true -> Unit
                multiline && (char == '\n' || char == '\r' || char == '\t') -> append(char)
                char < ' ' || char == '\u007F' -> append(' ')
                else -> append(char)
            }
        }
    }.let { if (multiline) it else it.trim() }

    private fun account(
        id: String,
        name: String,
        sigla: String,
        kind: AccountKind,
        openingDate: LocalDate = LocalDate(2026, 1, 1),
        opening: Long = 10_000_00,
        includeInTotal: Boolean = true,
        settleFrom: LocalDate? = null,
        ispb: String? = null,
        archivedAt: Instant? = null,
    ) = FinancialAccount(
        id = id, name = name, sigla = sigla, kind = kind, openingBalanceCents = opening, openingDate = openingDate,
        includeInTotal = includeInTotal, settleInstallmentsFrom = settleFrom,
        statementClosingDay = settleFrom?.let { 31 }, institutionIspb = ispb,
        archivedAt = archivedAt, createdAt = installedAt, updatedAt = editedAt,
    )

    private fun monthly(
        id: String,
        start: LocalDate,
        end: LocalDate?,
        amount: Long,
        accountId: String,
        categoryId: String,
    ) = TransactionSeries(
        id = id, kind = SeriesKind.MONTHLY, description = id, accountId = accountId, categoryId = categoryId,
        excludedFromTotals = false, amountCents = amount, installments = null, startDate = start, endDate = end,
        dayOfMonth = start.day, createdAt = editedAt, updatedAt = editedAt,
    )

    private fun occurrence(series: TransactionSeries, month: YearMonth) = FinancialTransaction(
        occurrenceId(series.id, month), TransactionType.EXPENSE, series.amountCents,
        LocalDate(month.year, month.month, series.dayOfMonth), false, series.accountId,
        categoryId = series.categoryId, description = series.description, seriesId = series.id,
        occurrenceMonth = month, createdAt = editedAt, updatedAt = editedAt,
    )

    private fun tx(
        id: String,
        amount: Long,
        date: LocalDate,
        type: TransactionType = TransactionType.EXPENSE,
        description: String = "",
        categoryId: String? = null,
        stamp: Instant = editedAt,
        excluded: Boolean = false,
        autoSettle: Boolean = true,
    ) = FinancialTransaction(
        id = id, type = type, amountCents = amount, date = date, accountId = "acc-main",
        categoryId = if (type == TransactionType.ADJUSTMENT) null else categoryId, description = description,
        excludedFromTotals = excluded, autoSettle = autoSettle, createdAt = stamp, updatedAt = stamp,
    )
}
