package app.velor.core.data.mapper

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant

class FinanceMappersTest {

    private val created = Instant.fromEpochMilliseconds(1_700_000_000_123)
    private val updated = Instant.fromEpochMilliseconds(1_700_000_999_456)

    @Test
    fun `GIVEN an account with every field WHEN mapping to entity and back THEN nothing changes`() {
        val full = FinancialAccount(
            id = "a1", name = "Wallet", sigla = "WA", kind = AccountKind.CRYPTO, currency = "USD",
            openingBalanceCents = -12_345, openingDate = LocalDate(2026, 1, 31), includeInTotal = false,
            settleInstallmentsFrom = LocalDate(2026, 6, 1), archivedAt = updated, createdAt = created, updatedAt = updated,
        )
        val minimal = full.copy(settleInstallmentsFrom = null, archivedAt = null, includeInTotal = true)

        assertEquals(full, full.toEntity().toDomain())
        assertEquals(minimal, minimal.toEntity().toDomain())
    }

    @Test
    fun `GIVEN a category WHEN mapping to entity and back THEN nothing changes`() {
        val category = Category("c1", "Food", "AL", CategoryFlow.EXPENSE, "food", created, updated)

        assertEquals(category, category.toEntity().toDomain())
        assertEquals(category.copy(systemKey = null), category.copy(systemKey = null).toEntity().toDomain())
    }

    @Test
    fun `GIVEN transactions of every shape WHEN mapping to entity and back THEN nothing changes`() {
        val installment = FinancialTransaction(
            id = "t1", type = TransactionType.EXPENSE, amountCents = -3_334, date = LocalDate(2026, 6, 10),
            settled = true, accountId = "a1", categoryId = "c1", description = "TV",
            excludedFromTotals = true, seriesId = "s1", installmentNumber = 2, autoSettle = false,
            createdAt = created, updatedAt = updated,
        )
        val occurrence = installment.copy(installmentNumber = null, occurrenceMonth = YearMonth(2026, 6), settled = false)
        val transfer = FinancialTransaction(
            id = "t2", type = TransactionType.TRANSFER, amountCents = -500, date = LocalDate(2026, 6, 11),
            accountId = "a1", counterAccountId = "a2", createdAt = created, updatedAt = updated,
        )
        val crossCurrency = transfer.copy(id = "t3", counterAmountCents = 97)

        listOf(installment, occurrence, transfer, crossCurrency).forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun `GIVEN series of both kinds WHEN mapping to entity and back THEN nothing changes`() {
        val installments = TransactionSeries(
            id = "s1", kind = SeriesKind.INSTALLMENT, description = "TV", accountId = "a1", categoryId = "c1",
            amountCents = -10_000, installments = 3, startDate = LocalDate(2026, 5, 31), dayOfMonth = 31,
            createdAt = created, updatedAt = updated,
        )
        val monthly = installments.copy(
            id = "s2", kind = SeriesKind.MONTHLY, installments = null, endDate = LocalDate(2027, 5, 31),
            excludedFromTotals = true,
        )
        val byHand = installments.copy(id = "s3", autoSettle = false)

        listOf(installments, monthly, byHand).forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun `GIVEN an account stored with the legacy credit card kind WHEN mapping to domain THEN it is the other kind`() {
        val account = FinancialAccount(
            id = "a1", name = "Card", sigla = "CA", kind = AccountKind.OTHER, currency = "BRL", openingBalanceCents = 0,
            openingDate = LocalDate(2026, 1, 1), createdAt = created, updatedAt = updated,
        )

        val legacy = account.toEntity().copy(kind = "CREDIT_CARD")

        assertEquals(account, legacy.toDomain())
    }

    @Test
    fun `GIVEN a series stored with the legacy installments kind WHEN mapping THEN it is the installment kind`() {
        val series = TransactionSeries(
            id = "s1", kind = SeriesKind.INSTALLMENT, description = "TV", accountId = "a1", categoryId = "c1",
            amountCents = -10_000, installments = 3, startDate = LocalDate(2026, 5, 31), dayOfMonth = 31,
            createdAt = created, updatedAt = updated,
        )

        assertEquals(series, series.toEntity().copy(kind = "INSTALLMENTS").toDomain())
    }

    @Test
    fun `GIVEN an account stored with an unknown kind WHEN mapping to domain THEN it stays unreadable`() {
        val account = FinancialAccount(
            id = "a1", name = "Card", sigla = "CA", kind = AccountKind.OTHER, currency = "BRL", openingBalanceCents = 0,
            openingDate = LocalDate(2026, 1, 1), createdAt = created, updatedAt = updated,
        )

        assertFailsWith<IllegalArgumentException> { account.toEntity().copy(kind = "SOMETHING_NEW").toDomain() }
    }
}
