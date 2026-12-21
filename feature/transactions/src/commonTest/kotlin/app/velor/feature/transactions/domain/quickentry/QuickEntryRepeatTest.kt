package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class QuickEntryRepeatTest {

    private val groceries = DefaultCategory.GROCERIES.key
    private val food = DefaultCategory.FOOD.key
    private val salary = DefaultCategory.SALARY.key

    private fun entry(
        id: String,
        description: String,
        date: LocalDate = LocalDate(2026, 6, 1),
        type: TransactionType = TransactionType.EXPENSE,
        accountId: String = "nu",
        categoryId: String? = groceries,
        counterAccountId: String? = null,
        amountCents: Long = -1_000L,
        counterAmountCents: Long? = null,
    ) = FinancialTransaction(
        id = id,
        type = type,
        amountCents = amountCents,
        date = date,
        accountId = accountId,
        counterAccountId = counterAccountId,
        counterAmountCents = counterAmountCents,
        categoryId = categoryId,
        description = description,
        createdAt = Instant.fromEpochSeconds(1_700_000_000),
        updatedAt = Instant.fromEpochSeconds(1_700_000_000),
    )

    private fun found(text: String, vararg transactions: FinancialTransaction, limit: Int = 10) =
        findRepeatableEntries(text, qeContext(transactions = transactions.toList()), limit)

    @Test
    fun `GIVEN a description that contains the text WHEN searching THEN it matches ignoring case and accents`() {
        val stored = entry("t1", "Pão de Açúcar")

        assertEquals(listOf("Pão de Açúcar"), found("acucar", stored).map { it.description })
        assertEquals(listOf("Pão de Açúcar"), found("PAO DE", stored).map { it.description })
        assertEquals(emptyList(), found("padaria", stored))
    }

    @Test
    fun `GIVEN an empty or one letter text WHEN searching THEN nothing comes`() {
        val stored = entry("t1", "Mercado")

        assertEquals(emptyList(), found("", stored))
        assertEquals(emptyList(), found("  ", stored))
        assertEquals(emptyList(), found("m", stored))
        assertEquals(1, found("me", stored).size)
    }

    @Test
    fun `GIVEN a number in the text WHEN searching THEN nothing comes`() {
        val stored = entry("t1", "Mercado")

        assertEquals(emptyList(), found("mercado 50", stored))
        assertEquals(emptyList(), found("mercado 3 vezes", stored))
    }

    @Test
    fun `GIVEN the same description written differently WHEN searching THEN one card holds the most recent entry`() {
        val older = entry("t1", "Mercado  Extra", date = LocalDate(2026, 6, 1), amountCents = -1_000L)
        val newer = entry("t2", "mercado extra", date = LocalDate(2026, 6, 10), amountCents = -2_500L)

        val result = found("extra", older, newer).single()

        assertEquals(2_500L, result.amountCents)
        assertEquals(LocalDate(2026, 6, 10), result.date)
        assertEquals("mercado extra", result.description)
    }

    @Test
    fun `GIVEN other account category or type WHEN searching THEN each group has its own card`() {
        val result = found(
            "bônus",
            entry("t1", "Bônus", accountId = "nu", date = LocalDate(2026, 6, 1)),
            entry("t2", "Bônus", accountId = "in", date = LocalDate(2026, 6, 2)),
            entry("t3", "Bônus", categoryId = food, date = LocalDate(2026, 6, 3)),
            entry("t4", "Bônus", type = TransactionType.INCOME, categoryId = salary, date = LocalDate(2026, 6, 4)),
        )

        assertEquals(
            listOf(LocalDate(2026, 6, 4), LocalDate(2026, 6, 3), LocalDate(2026, 6, 2), LocalDate(2026, 6, 1)),
            result.map { it.date },
        )
        assertEquals(TransactionType.INCOME, result.first().type)
    }

    @Test
    fun `GIVEN transfers to different accounts WHEN searching THEN each destination has its own card`() {
        val result = found(
            "reserva",
            entry(
                "t1", "Reserva", type = TransactionType.TRANSFER, categoryId = null, counterAccountId = "in",
                date = LocalDate(2026, 6, 1),
            ),
            entry(
                "t2", "Reserva", type = TransactionType.TRANSFER, categoryId = null, counterAccountId = "po",
                date = LocalDate(2026, 6, 2),
            ),
            entry(
                "t3", "reserva", type = TransactionType.TRANSFER, categoryId = null, counterAccountId = "po",
                date = LocalDate(2026, 6, 3),
            ),
        )

        assertEquals(listOf("po", "in"), result.map { it.counterAccountId })
        assertEquals(LocalDate(2026, 6, 3), result.first().date)
    }

    @Test
    fun `GIVEN five groups WHEN searching THEN the 3 most recent come newest first`() {
        val names = listOf("um", "dois", "tres", "quatro", "cinco")
        val stored = names.mapIndexed { index, name ->
            entry("t$index", "Lanche $name", date = LocalDate(2026, 6, index + 1))
        }

        val result = findRepeatableEntries("lanche", qeContext(transactions = stored))

        assertEquals(listOf("Lanche cinco", "Lanche quatro", "Lanche tres"), result.map { it.description })
    }

    @Test
    fun `GIVEN a future installment WHEN searching THEN the last entry really used stands for the group`() {
        val used = entry("t1", "Geladeira", date = LocalDate(2026, 6, 10), amountCents = -9_000L)
        val future = entry("t2", "Geladeira", date = LocalDate(2026, 8, 10), amountCents = -9_500L)
        val onlyFuture = entry("t3", "Geladeira nova", date = LocalDate(2026, 6, 16))

        val result = found("gelad", used, future, onlyFuture)

        assertEquals(listOf(LocalDate(2026, 6, 10)), result.map { it.date })
        assertEquals(9_000L, result.single().amountCents)
    }

    @Test
    fun `GIVEN adjustments and unusable entries WHEN searching THEN they stay out`() {
        val result = found(
            "ajuste",
            entry("t1", "Ajuste de saldo", type = TransactionType.ADJUSTMENT, categoryId = null),
            entry("t2", "Ajuste de gasto", accountId = "ar"),
            entry("t3", "Ajuste de renda", categoryId = salary),
            entry("t4", "Ajuste de casa", categoryId = "gone"),
            entry("t5", "Ajuste de caixa"),
        )

        assertEquals(listOf("Ajuste de caixa"), result.map { it.description })
    }

    @Test
    fun `GIVEN an income and a transfer WHEN searching THEN both carry their own fields`() {
        val income = entry(
            "t1", "Pix recebido", type = TransactionType.INCOME, categoryId = salary, amountCents = 8_000L,
        )
        val transfer = entry(
            "t2", "Pix enviado", type = TransactionType.TRANSFER, categoryId = null, counterAccountId = "in",
            amountCents = -10_000L, counterAmountCents = 2_000L, date = LocalDate(2026, 6, 5),
        )

        val result = found("pix", income, transfer)

        val sent = result.first { it.type == TransactionType.TRANSFER }
        assertEquals(10_000L, sent.amountCents)
        assertEquals(2_000L, sent.counterAmountCents)
        assertEquals("Inter", sent.counterAccountName)
        assertEquals("Nubank", sent.accountName)
        assertNull(sent.categoryId)
        val received = result.first { it.type == TransactionType.INCOME }
        assertEquals(8_000L, received.amountCents)
        assertEquals(salary, received.categoryId)
        assertNull(received.counterAccountId)
    }
}
