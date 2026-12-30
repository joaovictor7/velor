@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.shared.alert

import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertMessage
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

private fun useLanguage(tag: String): Unit = js(
    """{
        Object.defineProperty(navigator, 'languages', { value: [tag], configurable: true });
        Object.defineProperty(navigator, 'language', { value: tag, configurable: true });
    }""",
)

class ResourceAlertMessageComposerTest {

    private val composer = ResourceAlertMessageComposer()

    private fun item(name: String?, statementMonth: YearMonth? = null) = AlertItem(
        alertId = "id",
        type = AlertType.OVERDUE_PAYMENT,
        targetId = "t",
        name = name,
        amountCents = null,
        currency = "BRL",
        referenceDate = LocalDate(2026, 6, 15),
        statementMonth = statementMonth,
        settled = false,
    )

    private suspend fun compose(type: AlertType, vararg items: AlertItem, cents: Long? = null): AlertMessage =
        composer.compose(
            AlertGroup(
                type = type,
                day = LocalDate(2026, 6, 15),
                notifyAt = Instant.fromEpochSeconds(0),
                items = items.toList(),
                totalCents = cents,
                totalCurrency = cents?.let { "BRL" },
            ),
        )

    private suspend fun overdue(vararg items: AlertItem, cents: Long? = null) =
        compose(AlertType.OVERDUE_PAYMENT, *items, cents = cents)

    private suspend fun income(vararg items: AlertItem, cents: Long? = null) =
        compose(AlertType.EXPECTED_INCOME, *items, cents = cents)

    private suspend fun statement(vararg items: AlertItem) = compose(AlertType.STATEMENT_CLOSING, *items)

    @Test
    fun `GIVEN portuguese WHEN composing overdue payments THEN follows the number of items`() = runTest {
        useLanguage("pt-BR")
        val money = formatMoney(14_235, "BRL")

        assertEquals(
            AlertMessage("Pagamento atrasado", "Luz venceu ontem · $money"),
            overdue(item("Luz"), cents = -14_235),
        )
        assertEquals(AlertMessage("2 pagamentos atrasados", "Luz e Água"), overdue(item("Luz"), item("Água")))
        assertEquals(
            AlertMessage("3 pagamentos atrasados", "Luz, Outros e mais 1"),
            overdue(item("Luz"), item(null), item("Gás")),
        )
    }

    @Test
    fun `GIVEN portuguese WHEN the single item has no name or is on a statement THEN says it`() = runTest {
        useLanguage("pt-BR")
        val money = formatMoney(100, "BRL")
        val november = YearMonth(2026, 11)

        assertEquals("Venceu ontem", overdue(item(null)).body)
        assertEquals("Venceu ontem · $money", overdue(item(null), cents = -100).body)
        assertEquals("Notebook, fatura de novembro", overdue(item("Notebook", november)).body)
        assertEquals("Fatura de novembro", overdue(item(null, november)).body)
        assertEquals("Fatura de novembro · $money", overdue(item(null, november), cents = -100).body)
    }

    @Test
    fun `GIVEN portuguese WHEN composing incomes and statements THEN uses their texts`() = runTest {
        useLanguage("pt-BR")
        val money = formatMoney(500, "BRL")

        assertEquals(
            AlertMessage("Recebimento previsto para hoje", "Salário · $money"),
            income(item("Salário"), cents = 500),
        )
        assertEquals("Previsto para hoje", income(item(null)).body)
        assertEquals("Previsto para hoje · $money", income(item(null), cents = 500).body)
        assertEquals("2 recebimentos previstos para hoje", income(item("A"), item("B")).title)
        assertEquals(
            AlertMessage("Fatura fecha amanhã", "Cartão · compras de hoje ainda entram nela"),
            statement(item("Cartão")),
        )
        assertEquals(
            AlertMessage("2 faturas fecham amanhã", "Azul e Verde · compras de hoje ainda entram nelas"),
            statement(item("Azul"), item("Verde")),
        )
        assertEquals("Notificações", composer.channelName())
    }

    @Test
    fun `GIVEN english WHEN composing overdue payments THEN follows the number of items`() = runTest {
        useLanguage("en-US")
        val money = formatMoney(14_235, "BRL")
        val november = YearMonth(2026, 11)

        assertEquals(
            AlertMessage("Overdue payment", "Power was due yesterday · $money"),
            overdue(item("Power"), cents = -14_235),
        )
        assertEquals(AlertMessage("2 overdue payments", "Power and Water"), overdue(item("Power"), item("Water")))
        assertEquals(
            AlertMessage("3 overdue payments", "Power, Other and 1 more"),
            overdue(item("Power"), item(null), item("Gas")),
        )
        assertEquals("Was due yesterday", overdue(item(null)).body)
        assertEquals("Laptop, November statement", overdue(item("Laptop", november)).body)
        assertEquals("November statement", overdue(item(null, november)).body)
    }

    @Test
    fun `GIVEN english WHEN composing incomes and statements THEN uses their texts`() = runTest {
        useLanguage("en-US")

        assertEquals(AlertMessage("Incoming payment expected today", "Salary"), income(item("Salary")))
        assertEquals("Expected today", income(item(null)).body)
        assertEquals("2 incoming payments expected today", income(item("A"), item("B")).title)
        assertEquals(
            AlertMessage("Card statement closes tomorrow", "Blue · purchases made today are still included"),
            statement(item("Blue")),
        )
        assertEquals("2 card statements close tomorrow", statement(item("Blue"), item("Green")).title)
        assertEquals("Notifications", composer.channelName())
    }
}
