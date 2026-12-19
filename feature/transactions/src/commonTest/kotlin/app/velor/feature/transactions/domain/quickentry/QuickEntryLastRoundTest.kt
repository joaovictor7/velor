package app.velor.feature.transactions.domain.quickentry

import kotlin.test.Test
import kotlin.test.assertTrue

private const val NONE = "none"

class QuickEntryLastRoundTest {

    private fun check(cases: List<Pair<String, List<String>>>) {
        val failures = cases.mapNotNull { (input, fragments) ->
            val actual = interpretQuickEntry(input).summary()
            val ok = if (fragments == listOf(NONE)) actual == NONE else fragments.all { it in actual }
            if (ok) null else "[$input] expected $fragments, actual $actual"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun installmentsWrittenOutTable() = check(
        listOf(
            "geladeira 3000 em vinte e quatro vezes" to listOf("300000 ", "inst=24T"),
            "tv 2400 em quinze parcelas" to listOf("240000 ", "inst=15T"),
            "sofa trinta vezes de 100" to listOf("10000 ", "inst=30P"),
            "reforma 6000 em quarenta e oito prestacoes" to listOf("600000 ", "inst=48T"),
            "curso 1200 em dez pagamentos" to listOf("120000 ", "inst=10T"),
            "cama varias vezes de 600" to listOf("InstallmentsUnclear"),
        ),
    )

    @Test
    fun negationAndGivingUpTable() = check(
        listOf(
            "nao paguei o aluguel 800" to listOf(NONE),
            "nem comprei o tenis 300" to listOf(NONE),
            "isso nao e gasto 50" to listOf(NONE),
            "deixei de pagar a academia 100" to listOf(NONE),
            "cancelei a assinatura da netflix 45" to listOf(NONE),
        ),
    )

    @Test
    fun givingMoneyAwayStillWorksTable() = check(
        listOf(
            "deixei 50 de gorjeta" to listOf("5000 EXPENSE"),
            "paguei 80 e 20 de gorjeta" to listOf("EXPENSE"),
        ),
    )

    @Test
    fun movementAndIncomeVocabularyTable() = check(
        listOf(
            "retirada 200 do inter" to listOf("20000 TRANSFER(w)", "acc=in(w)", "TransferNeedsTwoAccounts"),
            "aporte 500 na poupanca" to listOf("50000 TRANSFER(w)", "cnt=po(w)", "TransferNeedsTwoAccounts"),
            "deposito 150 no inter" to listOf("15000 TRANSFER(w)", "cnt=in(w)", "TransferNeedsTwoAccounts"),
            "resgate 400 da poupanca" to listOf("40000 TRANSFER(w)", "acc=po(w)", "TransferNeedsTwoAccounts"),
            "ressarcimento 90" to listOf("9000 INCOME(k)"),
            "restituicao 250 da receita federal" to listOf("25000 INCOME(k)"),
            "bonificacao 300" to listOf("30000 INCOME(k)"),
            "bonus 1500" to listOf("150000 INCOME(k)"),
            "comissao 800" to listOf("80000 INCOME(k)"),
            "mesada 200" to listOf("20000 INCOME(k)"),
            "pedro me ressarciu 60" to listOf("6000 INCOME(w)"),
        ),
    )
}
