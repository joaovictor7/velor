package app.velor.feature.transactions.domain.quickentry

import kotlin.test.Test
import kotlin.test.assertTrue

private const val NONE = "none"

class QuickEntryBlock11Test {

    private fun check(cases: List<Pair<String, List<String>>>) {
        val failures = cases.mapNotNull { (input, fragments) ->
            val actual = interpretQuickEntry(input).summary()
            val ok = fragments.all { fragment ->
                when {
                    fragment == NONE -> actual == NONE
                    fragment.startsWith("!") -> fragment.drop(1) !in actual
                    else -> fragment in actual
                }
            }
            if (ok) null else "[$input] expected $fragments, actual $actual"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun shorthandThousandNeverWinsSilently() = check(
        listOf(
            "monitor 4k por 1800" to listOf("400000 ", "AmbiguousAmount"),
            "corrida 5k na orla 80" to listOf("500000 ", "AmbiguousAmount"),
            "monitor 4k por R$ 1800" to listOf("400000 ", "AmbiguousAmount"),
        ),
    )

    @Test
    fun shorthandThousandAloneStaysQuiet() = check(
        listOf(
            "freela 1,5k" to listOf("150000 ", "!AmbiguousAmount"),
            "salario 5k ontem" to listOf("500000 ", "!AmbiguousAmount"),
            "notebook 2k em 10x" to listOf("200000 ", "inst=10T", "!AmbiguousAmount"),
            "freela 1,5k dia 10" to listOf("150000 ", "!AmbiguousAmount"),
            "ps5 3k" to listOf("300000 ", "!AmbiguousAmount"),
        ),
    )

    @Test
    fun paus() = check(
        listOf(
            "almoço 50 paus" to listOf("5000 ", "AmbiguousAmount"),
            "janta 10 paus" to listOf("1000 ", "AmbiguousAmount"),
            "conserto 1 pau e meio" to listOf("150000 ", "!AmbiguousAmount"),
            "som 5 paus" to listOf("500000 ", "!AmbiguousAmount"),
            "tela 2 paus" to listOf("200000 ", "!AmbiguousAmount"),
            "tela 50k" to listOf("5000000 ", "!AmbiguousAmount"),
        ),
    )

    @Test
    fun negationFollowedByAnAndOrADeuNoLongerErasesTheLine() = check(
        listOf(
            "ração não transgênica e areia 80" to listOf("8000 EXPENSE"),
            "leite não integral e pão 22" to listOf("2200 EXPENSE"),
            "não deu tempo de cozinhar, ifood 45" to listOf("4500 EXPENSE"),
        ),
    )

    @Test
    fun negationStillErasesWhatItShould() = check(
        listOf(
            "isso nao e gasto 50" to listOf(NONE),
            "nao e almoco 50" to listOf(NONE),
            "nao me deu 50" to listOf(NONE),
            "nao me deram 80" to listOf(NONE),
            "nao paguei o aluguel 800" to listOf(NONE),
        ),
    )

    @Test
    fun dividedWithoutAnInOrByIsNotInstallments() = check(
        listOf(
            "dividi 50 com joão" to listOf("5000 ", "inst=-"),
            "jantar dividido 80" to listOf("8000 ", "inst=-"),
        ),
    )

    @Test
    fun dividedWithAnInOrByStillMakesInstallments() = check(
        listOf(
            "notebook 3000 dividido em 5" to listOf("300000 ", "inst=5T"),
            "dividi em 3 o jantar 90" to listOf("9000 ", "inst=3T"),
            "tv 1200 parcelado por 4" to listOf("120000 ", "inst=4T"),
            "tv 1200 parcelado em 4 vezes" to listOf("120000 ", "inst=4T"),
        ),
    )

    @Test
    fun movementNounsWithoutAnAccountStayWhatTheyWere() = check(
        listOf(
            "depósito do aluguel 1500" to listOf("150000 EXPENSE", "AmbiguousType", "!TRANSFER"),
            "retirada de documento 40" to listOf("4000 EXPENSE", "AmbiguousType", "!TRANSFER"),
            "resgate de brinde 25" to listOf("2500 EXPENSE", "AmbiguousType", "!TRANSFER"),
            "aporte no consórcio 300" to listOf("30000 EXPENSE", "AmbiguousType", "!TRANSFER"),
        ),
    )

    @Test
    fun movementNounsWithAnAccountStillTransfer() = check(
        listOf(
            "retirada 200 do inter" to listOf("20000 TRANSFER(w)", "acc=in(w)", "TransferNeedsTwoAccounts"),
            "aporte 500 na poupanca" to listOf("50000 TRANSFER(w)", "cnt=po(w)", "TransferNeedsTwoAccounts"),
            "deposito na poupanca 300" to listOf("30000 TRANSFER(w)", "cnt=po(w)", "TransferNeedsTwoAccounts"),
            "resgate 400 da poupanca" to listOf("40000 TRANSFER(w)", "acc=po(w)", "TransferNeedsTwoAccounts"),
        ),
    )

    @Test
    fun movementVerbsWithoutAnAccountStayTransfers() = check(
        listOf(
            "saquei 200" to listOf("20000 TRANSFER(w)", "TransferNeedsTwoAccounts"),
            "depositei 100" to listOf("10000 TRANSFER(w)", "TransferNeedsTwoAccounts"),
            "retirei 50" to listOf("5000 TRANSFER(w)", "TransferNeedsTwoAccounts"),
        ),
    )
}
