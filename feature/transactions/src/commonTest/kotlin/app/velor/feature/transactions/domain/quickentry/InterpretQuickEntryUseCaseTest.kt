package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun e(
    amount: Long,
    type: String = "EXPENSE",
    date: String = "2026-06-15",
    paid: Boolean = true,
    acc: String = "-",
    cnt: String = "-",
    cat: String = "-",
    desc: String = "-",
    inst: String = "-",
    warn: String = "-",
): String {
    val descText = if (desc == "-") "-" else "$desc(w)"
    return "$amount $type $date ${if (paid) "paid" else "pending"} acc=$acc cnt=$cnt cat=$cat desc=$descText " +
        "inst=$inst warn=$warn"
}

private const val NONE = "none"

class InterpretQuickEntryUseCaseTest {

    private fun check(cases: List<Pair<String, String>>, context: QuickEntryContext = qeContext()) {
        val failures = cases.mapNotNull { (input, expected) ->
            val actual = interpretQuickEntry(input, context).summary()
            if (actual == expected) null else "[$input]\n  expected $expected\n  actual   $actual"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun amountsTable() = check(
        listOf(
            "bala 160" to e(16000, desc = "Bala"),
            "bala 160,30" to e(16030, desc = "Bala"),
            "bala 160.30" to e(16030, desc = "Bala"),
            "bala 1.200" to e(120000, desc = "Bala"),
            "bala 1.200,50" to e(120050, desc = "Bala"),
            "bala 1.200,5" to e(120050, desc = "Bala"),
            "bala 1.5" to e(150, desc = "Bala"),
            "bala 160.300" to e(16030000, desc = "Bala"),
            "bala R$160" to e(16000, desc = "Bala"),
            "bala R$ 160" to e(16000, desc = "Bala"),
            "bala R$\n160" to e(16000, desc = "Bala"),
            "bala r$160,5" to e(16050, desc = "Bala"),
            "bala R$ 160,00." to e(16000, desc = "Bala"),
            "bala 160 reais" to e(16000, desc = "Bala"),
            "160 reais de bala" to e(16000, desc = "Bala"),
            "bala 50 centavos" to e(50, desc = "Bala"),
            "bala 10 20" to e(2000, desc = "Bala 10", warn = "AmbiguousAmount"),
            "bala 10 reais 20 reais" to e(2000, desc = "Bala 10 reais", warn = "AmbiguousAmount"),
            "2 pizzas 80" to e(8000, cat = "food(k)", desc = "2 pizzas", warn = "AmbiguousAmount"),
            "pizza R$ 80 2" to e(8000, cat = "food(k)", desc = "Pizza 2"),
            "mp3 50" to e(5000, desc = "Mp3"),
            "99pay 30" to e(3000, desc = "99pay"),
            "bala 1,500" to NONE,
            "bala 1.2.3" to NONE,
            "bala 0" to NONE,
            "bala 0,00" to NONE,
            "bala 999999999999" to NONE,
        ),
    )

    @Test
    fun nothingUnderstoodTable() = check(
        listOf(
            "" to NONE,
            "   " to NONE,
            "\n\n" to NONE,
            "160" to NONE,
            "50\n" to NONE,
            "R$ 160" to NONE,
            "160 reais" to NONE,
            "bala" to NONE,
            "bala sem valor" to NONE,
            "10/12" to NONE,
            "hoje" to NONE,
            "3x" to NONE,
        ),
    )

    @Test
    fun installmentsTable() = check(
        listOf(
            "celular 3x 900" to e(90000, desc = "Celular", inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 3 x 900" to e(90000, desc = "Celular", inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 3x de 300" to e(30000, desc = "Celular", inst = "3P"),
            "celular em 3x de R$ 300" to e(30000, desc = "Celular", inst = "3P"),
            "celular 10x 1.200,50" to e(120050, desc = "Celular", inst = "10T", warn = "InstallmentValueUnclear"),
            "celular 3x 900 nubank" to e(90000, acc = "nu(w)", desc = "Celular", inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 3x de 300 no nubank" to e(30000, acc = "nu(w)", desc = "Celular", inst = "3P"),
            "3x 900" to e(90000, inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 1x 900" to e(90000, desc = "Celular 1x", warn = "InvalidInstallments"),
            "celular 100x 900" to e(90000, desc = "Celular 100x", warn = "InvalidInstallments"),
            "celular 3x 0,02" to e(2, desc = "Celular 3x", warn = "InstallmentAmountTooSmall"),
            "recebi 3x 900 salário" to e(
                90000,
                type = "INCOME(w)",
                cat = "salary(w)",
                desc = "3x salário",
                warn = "InstallmentsOnlyForExpense",
            ),
            "transferi 3x 900 do inter para poupança" to e(
                90000,
                type = "TRANSFER(w)",
                acc = "in(w)",
                cnt = "po(w)",
                desc = "3x",
                warn = "InstallmentsOnlyForExpense",
            ),
        ),
    )

    @Test
    fun datesTable() = check(
        listOf(
            "bala 10 hoje" to e(1000, date = "2026-06-15(w)", desc = "Bala"),
            "bala 10 ontem" to e(1000, date = "2026-06-14(w)", desc = "Bala"),
            "bala 10 anteontem" to e(1000, date = "2026-06-13(w)", desc = "Bala"),
            "bala 10 dia 10" to e(1000, date = "2026-06-10(w)", desc = "Bala"),
            "bala 50 dia 20" to e(5000, date = "2026-06-20(w)", paid = false, desc = "Bala"),
            "bala 50 no dia 20" to e(5000, date = "2026-06-20(w)", paid = false, desc = "Bala"),
            "bala 50 10/12" to e(5000, date = "2026-12-10(w)", paid = false, desc = "Bala"),
            "bala 50 10/12/2026" to e(5000, date = "2026-12-10(w)", paid = false, desc = "Bala"),
            "bala 50 em 10/12/2025" to e(5000, date = "2025-12-10(w)", desc = "Bala"),
            "bala 50 29/02/2028" to e(5000, date = "2028-02-29(w)", paid = false, desc = "Bala"),
            "bala 50 dia 31" to e(5000, desc = "Bala dia 31", warn = "InvalidDate"),
            "bala 50 32/13" to e(5000, desc = "Bala 32/13", warn = "InvalidDate"),
            "bala 50 10/12/26" to e(5000, date = "2026-12-10(w)", paid = false, desc = "Bala"),
            "bala 50 29/02/2027" to e(5000, desc = "Bala 29/02/2027", warn = "InvalidDate"),
            "bala 50 1/2/3/4" to e(5000, desc = "Bala 1/2/3/4", warn = "InvalidDate"),
            "bala 50 dia" to e(5000, desc = "Bala dia"),
            "bala 50 sexta" to e(5000, date = "2026-06-12(w)", desc = "Bala"),
            "bala 50 segunda" to e(5000, date = "2026-06-15(w)", desc = "Bala"),
            "bala 50 domingo" to e(5000, date = "2026-06-14(w)", desc = "Bala"),
            "bala 50 sábado" to e(5000, date = "2026-06-13(w)", desc = "Bala"),
            "bala 50 sabado" to e(5000, date = "2026-06-13(w)", desc = "Bala"),
            "bala 50 terça-feira" to e(5000, date = "2026-06-09(w)", desc = "Bala"),
            "bala 50 quarta feira" to e(5000, date = "2026-06-10(w)", desc = "Bala"),
            "bala 50 hoje ontem" to e(5000, desc = "Bala hoje ontem", warn = "AmbiguousDate"),
            "bala 50 hoje hoje" to e(5000, date = "2026-06-15(w)", desc = "Bala"),
        ),
    )

    @Test
    fun weekdayOnTheSameWeekdayIsToday() = check(
        listOf(
            "bala 50 sexta" to e(5000, date = "2026-06-19(w)", desc = "Bala"),
            "bala 50 quinta" to e(5000, date = "2026-06-18(w)", desc = "Bala"),
            "bala 50 sábado" to e(5000, date = "2026-06-13(w)", desc = "Bala"),
            "bala 50 dia 25" to e(5000, date = "2026-06-25(w)", paid = false, desc = "Bala"),
        ),
        qeContext(today = QE_FRIDAY),
    )

    @Test
    fun accountsTable() = check(
        listOf(
            "mercado 50 nubank" to e(5000, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 Nubank" to e(5000, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 no nu" to e(5000, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 banco do brasil" to e(5000, acc = "bb(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 no banco do brasil" to e(5000, acc = "bb(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 bb" to e(5000, acc = "bb(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 c6 bank" to e(5000, acc = "c6(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 c6" to e(5000, acc = "c6(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 dinheiro" to e(5000, acc = "dn(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 poupanca" to e(5000, acc = "po(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 nubank nu" to e(5000, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 de" to e(5000, cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 nubank inter" to e(
                5000,
                cat = "groceries(k)",
                desc = "Mercado nubank inter",
                warn = "AmbiguousAccount",
            ),
            "mercado 50 arquivada" to e(5000, cat = "groceries(k)", desc = "Mercado arquivada"),
            "mercado 50 ar" to e(5000, cat = "groceries(k)", desc = "Mercado ar"),
            "mercado 50 banco" to e(5000, cat = "groceries(k)", desc = "Mercado banco"),
        ),
    )

    @Test
    fun transfersTable() = check(
        listOf(
            "transferi 500 do inter para poupança" to
                e(50000, type = "TRANSFER(w)", acc = "in(w)", cnt = "po(w)"),
            "transferi 500 da poupança pro nubank" to
                e(50000, type = "TRANSFER(w)", acc = "po(w)", cnt = "nu(w)"),
            "transferi 500 para poupança do inter" to
                e(50000, type = "TRANSFER(w)", acc = "in(w)", cnt = "po(w)"),
            "transferi 500 inter para poupança" to
                e(50000, type = "TRANSFER(w)", acc = "in(w)", cnt = "po(w)"),
            "500 do inter para poupança" to
                e(50000, type = "TRANSFER(w)", acc = "in(w)", cnt = "po(w)"),
            "transferi 500 inter poupança" to e(
                50000,
                type = "TRANSFER(w)",
                desc = "Inter poupança",
                warn = "TransferDirectionUnclear",
            ),
            "transferi 500 para poupança" to
                e(50000, desc = "Transferi para poupança", warn = "TransferNeedsTwoAccounts"),
            "transferi 500 do inter" to
                e(50000, desc = "Transferi do inter", warn = "TransferNeedsTwoAccounts"),
            "transferi 500 do inter para inter" to
                e(50000, desc = "Transferi do inter para inter", warn = "TransferNeedsTwoAccounts"),
            "transferi 500 do inter para poupança e nubank" to e(
                50000,
                desc = "Transferi do inter para poupança e nubank",
                warn = "TransferNeedsTwoAccounts",
            ),
            "recebi 500 do inter para poupança" to e(
                50000,
                desc = "Recebi do inter para poupança",
                warn = "AmbiguousType+AmbiguousAccount",
            ),
            "paguei 50 do inter para o joao" to e(5000, acc = "in(w)", desc = "Paguei para o joao"),
        ),
    )

    @Test
    fun typeAndCategoryTable() = check(
        listOf(
            "recebi 1000 no nubank" to e(100000, type = "INCOME(w)", acc = "nu(w)"),
            "recebi 1000 salário" to e(100000, type = "INCOME(w)", cat = "salary(w)", desc = "Salário"),
            "ganhei 200 freela" to e(20000, type = "INCOME(w)", cat = "freelance(w)", desc = "Freela"),
            "entrada 300 do joao" to e(30000, type = "INCOME(w)", desc = "Joao"),
            "recebi 50 do mercado" to e(5000, type = "INCOME(w)", desc = "Mercado"),
            "salario 3000 nubank" to
                e(300000, type = "INCOME(w)", acc = "nu(w)", cat = "salary(w)", desc = "Salario"),
            "freelance 800" to e(80000, type = "INCOME(k)", cat = "freelance(k)", desc = "Freelance"),
            "rendimento 12,50" to e(1250, type = "INCOME(k)", cat = "yields(k)", desc = "Rendimento"),
            "imposto 100" to e(10000, cat = "payments(k)", desc = "Imposto"),
            "posto 100" to e(10000, cat = "car(k)", desc = "Posto"),
            "luzia 100" to e(10000, desc = "Luzia"),
            "luz 100" to e(10000, cat = "housing(k)", desc = "Luz"),
            "conta de luz 120" to e(12000, cat = "housing(k)", desc = "Conta de luz"),
            "gasolina posto 100" to e(10000, cat = "car(k)", desc = "Gasolina posto"),
            "pizza mercado 40" to e(4000, desc = "Pizza mercado", warn = "AmbiguousCategory"),
            "pets 80" to e(8000, cat = "pets(w)", desc = "Pets"),
            "outros 30" to e(3000, cat = "other_expense(w)", desc = "Outros"),
            "aluguel 1.500" to e(150000, cat = "housing(k)", desc = "Aluguel"),
            "netflix 40" to e(4000, cat = "subscriptions(k)", desc = "Netflix"),
        ),
    )

    @Test
    fun historyTable() {
        val history = listOf(
            qeTransaction("t1", "Ração Premium", "pets", accountId = "in"),
            qeTransaction("t2", "Pizza do Zé", "groceries", accountId = "bb"),
            qeTransaction("t3", "Mesada", "other_income", accountId = "nu", type = TransactionType.INCOME),
            qeTransaction("t4", "Curso", "housing", accountId = "ar"),
            qeTransaction("t5", "Aula", "housing", accountId = "po", updatedAtSeconds = 300),
            qeTransaction("t6", "Aula", "health", accountId = "po", updatedAtSeconds = 100),
            qeTransaction("t7", "Ajuste", null, type = TransactionType.ADJUSTMENT),
            qeTransaction("t8", "Pix", null, type = TransactionType.TRANSFER),
            qeTransaction("t9", "Sumida", "ghost"),
        )
        check(
            listOf(
                "ração premium 80" to e(8000, acc = "in(h)", cat = "pets(h)", desc = "Ração premium"),
                "racao 80" to e(8000, acc = "in(h)", cat = "pets(h)", desc = "Racao"),
                "premium 80" to e(8000, acc = "in(h)", cat = "pets(h)", desc = "Premium"),
                "pizza do ze 40" to e(4000, acc = "bb(h)", cat = "groceries(h)", desc = "Pizza do ze"),
                "pizza 40" to e(4000, acc = "bb(h)", cat = "groceries(h)", desc = "Pizza"),
                "pizza 40 nubank" to e(4000, acc = "nu(w)", cat = "groceries(h)", desc = "Pizza"),
                "mesada 100" to e(10000, type = "INCOME(h)", acc = "nu(h)", cat = "other_income(h)", desc = "Mesada"),
                "curso 100" to e(10000, cat = "housing(h)", desc = "Curso"),
                "aula 50" to e(5000, acc = "po(h)", cat = "housing(h)", desc = "Aula"),
                "aula 50 saude" to e(5000, acc = "po(h)", cat = "health(w)", desc = "Aula saude"),
                "ajuste 10" to e(1000, desc = "Ajuste"),
                "pix 10" to e(1000, desc = "Pix", warn = "AmbiguousType"),
                "sumida 10" to e(1000, desc = "Sumida"),
                "cafe 10" to e(1000, cat = "food(k)", desc = "Cafe"),
            ),
            qeContext(transactions = history),
        )
    }

    @Test
    fun descriptionTable() = check(
        listOf(
            "  mercado   do   zé  50  " to e(5000, cat = "groceries(k)", desc = "Mercado do zé"),
            "50 no mercado" to e(5000, cat = "groceries(k)", desc = "Mercado"),
            "mercado\n50\nnubank" to e(5000, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "Mercado, 50" to e(5000, cat = "groceries(k)", desc = "Mercado"),
            "pizza (grande) 50" to e(5000, cat = "food(k)", desc = "Pizza (grande)"),
            "guarda-chuva 50" to e(5000, desc = "Guarda-chuva"),
            "café ☕ 8" to e(800, cat = "food(k)", desc = "Café ☕"),
            "😀 50" to e(5000, desc = "😀"),
        ),
    )

    @Test
    fun longDescriptionIsCutAndWarned() {
        val text = "palavra ".repeat(30) + "50"
        val draft = interpretQuickEntry(text)!!
        assertTrue(draft.description!!.value.length <= 120)
        assertEquals(listOf(QuickEntryWarning.DescriptionTruncated), draft.warnings)
    }

    @Test
    fun rangesPointToTheWrittenText() {
        val text = "mercado 50 nubank ontem"
        val draft = interpretQuickEntry(text)!!
        assertEquals("nubank", text.substring(draft.accountId!!.ranges.single()))
        assertEquals("ontem", text.substring(draft.date.ranges.single()))
        assertEquals("50", text.substring(draft.amountMagnitudeCents.ranges.single()))
        assertEquals(LocalDate(2026, 6, 14), draft.date.value)
    }
}
