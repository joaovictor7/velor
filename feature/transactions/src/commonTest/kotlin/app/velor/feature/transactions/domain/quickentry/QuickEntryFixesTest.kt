package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

internal fun qe(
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

internal fun checkTable(cases: List<Pair<String, String>>, context: QuickEntryContext = qeContext()) {
    val failures = cases.mapNotNull { (input, expected) ->
        val actual = interpretQuickEntry(input, context).summary()
        if (actual == expected) null else "[$input]\n  expected $expected\n  actual   $actual"
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "\n"))
}

internal val QE_SATURDAY = LocalDate(2026, 12, 19)
private const val NONE = "none"

class QuickEntryFixesTest {

    @Test
    fun thousandsTable() = checkTable(
        listOf(
            "aluguel 2 mil" to qe(200000, cat = "housing(k)", desc = "Aluguel"),
            "carro 30 mil" to qe(3000000, cat = "car(w)", desc = "Carro"),
            "carro 30mil" to qe(3000000, cat = "car(w)", desc = "Carro"),
            "mensalidade R$ 2 mil" to qe(200000, desc = "Mensalidade"),
            "aluguel 1,5 mil" to qe(150000, cat = "housing(k)", desc = "Aluguel"),
            "reforma 2 mil reais" to qe(200000, cat = "housing(k)", desc = "Reforma"),
            "sofá 10x de 2 mil" to qe(200000, desc = "Sofá", inst = "10P"),
            "aluguel 2 mil e 500" to qe(250000, cat = "housing(k)", desc = "Aluguel"),
            "viagem 1 milhão" to "0 EXPENSE 2026-06-15 paid acc=- cnt=- cat=- desc=- inst=- warn=UnsupportedAmount",
            "aluguel mil" to NONE,
        ),
    )

    @Test
    fun interestIsNotIncomeTable() = checkTable(
        listOf(
            "celular 3x 900 sem juros" to qe(90000, desc = "Celular sem juros", inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 3x 900 com juros" to qe(90000, desc = "Celular com juros", inst = "3T", warn = "InstallmentValueUnclear"),
            "juros do cheque especial 35" to qe(3500, desc = "Juros do cheque especial"),
            "rendimento 12,50" to qe(1250, type = "INCOME(k)", cat = "yields(k)", desc = "Rendimento"),
        ),
    )

    @Test
    fun similarHistoryNeverDecidesTheTypeTable() {
        val history = listOf(
            qeTransaction("h1", "Pix Maria", "other_income", accountId = "in", type = TransactionType.INCOME),
            qeTransaction("h2", "Conta de luz", "housing", accountId = "nu"),
        )
        checkTable(
            listOf(
                "pix pizza 40" to qe(4000, cat = "food(k)", desc = "Pix pizza"),
                "pix joao 50" to qe(5000, desc = "Pix joao"),
                "joao maria 50" to qe(5000, desc = "Joao maria"),
                "pix maria 50" to qe(
                    5000, type = "INCOME(h)", acc = "in(h)", cat = "other_income(h)", desc = "Pix maria",
                ),
                "conta do restaurante 80" to qe(8000, cat = "food(k)", desc = "Conta do restaurante"),
                "conta de luz 120" to qe(12000, acc = "nu(h)", cat = "housing(h)", desc = "Conta de luz"),
            ),
            qeContext(transactions = history),
        )
    }

    @Test
    fun similarIncomeHistoryDoesNotHideTheIncomeKeywordTable() {
        val history = listOf(
            qeTransaction("h1", "Holerite novembro", "salary", accountId = "in", type = TransactionType.INCOME),
            qeTransaction("h2", "Dividendos petr4", "yields", accountId = "bb", type = TransactionType.INCOME),
            qeTransaction("h3", "Estorno loja", "reimbursement", type = TransactionType.INCOME),
            qeTransaction("h4", "Mercado do bairro", "groceries"),
        )
        checkTable(
            listOf(
                "holerite extra 5000" to qe(
                    500000, type = "INCOME(k)", acc = "in(h)", cat = "salary(h)", desc = "Holerite extra",
                ),
                "dividendos itsa4 80" to qe(
                    8000, type = "INCOME(k)", acc = "bb(h)", cat = "yields(h)", desc = "Dividendos itsa4",
                ),
                "estorno americanas 30" to qe(
                    3000, type = "INCOME(k)", acc = "nu(h)", cat = "reimbursement(h)", desc = "Estorno americanas",
                ),
                "mercado do bairro 40" to qe(4000, acc = "nu(h)", cat = "groceries(h)", desc = "Mercado do bairro"),
            ),
            qeContext(transactions = history),
        )
    }

    @Test
    fun blindPhraseFixesTable() = checkTable(
        listOf(
            "apto 12 aluguel 1 milhão" to "0 EXPENSE 2026-06-15 paid acc=- cnt=- cat=- desc=- inst=- warn=UnsupportedAmount",
            "joão me pagou 80" to qe(8000, type = "INCOME(w)", desc = "João"),
            "vou receber 900 do seguro" to qe(90000, type = "INCOME(w)", desc = "Vou do seguro"),
            "não comprei o tênis de 300" to NONE,
            "gastei 1 pau e meio no conserto" to qe(150000, desc = "Gastei no conserto"),
            "mochila 4mil dividido em 5" to qe(400000, desc = "Mochila", inst = "5T"),
            "comprei cama duas vezes de 600" to qe(60000, desc = "Comprei cama", inst = "2P"),
            "onibus 4,40 x2" to qe(440, desc = "Onibus x2", warn = "AmbiguousAmount+InstallmentsUnclear"),
            "saquei 200 do inter" to qe(20000, type = "TRANSFER(w)", acc = "in(w)", warn = "TransferNeedsTwoAccounts"),
        ),
    )

    @Test
    fun spendingVerbsFixTheTypeTable() = checkTable(
        listOf(
            "paguei freelancer 800" to qe(80000, desc = "Paguei freelancer"),
            "paguei salário da diarista 1200" to qe(120000, desc = "Paguei salário da diarista"),
            "gastei 50 no mercado" to qe(5000, cat = "groceries(k)", desc = "Gastei no mercado"),
            "paguei e recebi 100" to qe(10000, desc = "Paguei e recebi", warn = "AmbiguousType"),
        ),
    )

    @Test
    fun entradaIsOnlyIncomeWhenNotFollowedByALinkTable() = checkTable(
        listOf(
            "entrada do cinema 40" to qe(4000, desc = "Entrada do cinema"),
            "entrada do carro 5000" to qe(500000, cat = "car(w)", desc = "Entrada do carro"),
            "entrada 300 salário" to qe(30000, type = "INCOME(w)", cat = "salary(w)", desc = "Salário"),
            "entrada 300 do joao" to qe(30000, type = "INCOME(w)", desc = "Joao"),
        ),
    )

    @Test
    fun installmentValueWordsTable() = checkTable(
        listOf(
            "sofá 10x 150 cada" to qe(15000, desc = "Sofá", inst = "10P"),
            "tênis 3x fixas de 100" to qe(10000, desc = "Tênis", inst = "3P"),
            "3 parcelas iguais de 100" to qe(10000, inst = "3P"),
            "notebook 12x 200 por mês" to qe(20000, desc = "Notebook", inst = "12P"),
            "tv 4x 250 ao mês" to qe(25000, desc = "Tv", inst = "4P"),
            "celular 3x 900" to qe(90000, desc = "Celular", inst = "3T", warn = "InstallmentValueUnclear"),
            "celular 3x de 300" to qe(30000, desc = "Celular", inst = "3P"),
        ),
    )

    @Test
    fun receivedWordsTable() = checkTable(
        listOf(
            "pix recebido maria 100" to qe(10000, type = "INCOME(w)", desc = "Pix maria"),
            "vendi bolo 50" to qe(5000, type = "INCOME(w)", desc = "Bolo"),
            "recebida 200 do joao" to qe(20000, type = "INCOME(w)", desc = "Joao"),
        ),
    )

    @Test
    fun relativeAndSpelledDatesTable() = checkTable(
        listOf(
            "mercado 50 amanhã" to qe(
                5000, date = "2026-12-20(w)", paid = false, cat = "groceries(k)", desc = "Mercado",
            ),
            "mercado 50 amanha" to qe(
                5000, date = "2026-12-20(w)", paid = false, cat = "groceries(k)", desc = "Mercado",
            ),
            "mercado 50 depois de amanhã" to qe(
                5000, date = "2026-12-21(w)", paid = false, cat = "groceries(k)", desc = "Mercado",
            ),
            "cinema 40 sexta que vem" to qe(4000, date = "2026-12-25(w)", paid = false, desc = "Cinema"),
            "cinema 40 próxima sexta" to qe(4000, date = "2026-12-25(w)", paid = false, desc = "Cinema"),
            "cinema 40 sexta passada" to qe(4000, date = "2026-12-18(w)", desc = "Cinema"),
            "aluguel 1500 dia 10 de janeiro" to qe(
                150000, date = "2027-01-10(w)", paid = false, cat = "housing(k)", desc = "Aluguel",
            ),
            "aluguel 1500 10 de janeiro" to qe(
                150000, date = "2027-01-10(w)", paid = false, cat = "housing(k)", desc = "Aluguel",
            ),
            "aluguel 1500 dia 10 de janeiro de 2027" to qe(
                150000, date = "2027-01-10(w)", paid = false, cat = "housing(k)", desc = "Aluguel",
            ),
            "aluguel 1500 dia 10 do mês que vem" to qe(
                150000,
                date = "2026-12-19",
                cat = "housing(k)",
                desc = "Aluguel dia 10 do mês que vem",
                warn = "UnrecognizedDate",
            ),
            "mercado 50 semana que vem" to qe(
                5000, date = "2026-12-19", cat = "groceries(k)", desc = "Mercado semana que vem", warn = "UnrecognizedDate",
            ),
            "mercado 50 mês passado" to qe(
                5000, date = "2026-12-19", cat = "groceries(k)", desc = "Mercado mês passado", warn = "UnrecognizedDate",
            ),
        ),
        qeContext(today = QE_SATURDAY),
    )

    @Test
    fun dateWithoutYearIsTheNearestToTodayTable() {
        checkTable(
            listOf(
                "mercado 50 28/12" to qe(5000, date = "2026-12-28(w)", cat = "groceries(k)", desc = "Mercado"),
                "mercado 50 dia 30" to qe(
                    5000, date = "2027-01-30(w)", paid = false, cat = "groceries(k)", desc = "Mercado",
                ),
            ),
            qeContext(today = LocalDate(2027, 1, 5)),
        )
        checkTable(
            listOf("bala 50 10/12" to qe(5000, date = "2026-12-10(w)", paid = false, desc = "Bala")),
        )
    }

    @Test
    fun twoDigitYearIsAccepted() = checkTable(
        listOf(
            "bala 50 10/12/26" to qe(5000, date = "2026-12-10(w)", paid = false, desc = "Bala"),
            "bala 50 10/12/1" to qe(5000, desc = "Bala 10/12/1", warn = "InvalidDate"),
        ),
    )

    @Test
    fun falseDatesAndInstallmentsTable() = checkTable(
        listOf(
            "celular parcela 3/10 100" to qe(10000, desc = "Celular parcela 3/10"),
            "segunda parcela do curso 300" to qe(30000, desc = "Segunda parcela do curso"),
            "sexta parcela do curso 300" to qe(30000, desc = "Sexta parcela do curso"),
            "fui 2 vezes no mercado 50" to qe(
                5000, cat = "groceries(k)", desc = "Fui 2 vezes no mercado", warn = "InstallmentsUnclear",
            ),
            "2x coxinha 12" to qe(1200, desc = "2x coxinha", warn = "InstallmentsUnclear"),
            "3x celular 900" to qe(90000, desc = "3x celular", warn = "InstallmentsUnclear"),
            "celular em 3 vezes no cartão 900" to qe(
                90000, cat = "payments(k)", desc = "Celular em 3 vezes no cartão", warn = "InstallmentsUnclear",
            ),
            "2 vezes 900" to qe(90000, inst = "2T"),
            "3x 900" to qe(90000, inst = "3T", warn = "InstallmentValueUnclear"),
        ),
    )

    @Test
    fun commonWordAccountNamesTable() = checkTable(
        listOf(
            "caixa de som 200" to qe(20000, desc = "Caixa de som"),
            "carteira de couro 120" to qe(12000, desc = "Carteira de couro"),
            "caixa 200" to qe(20000, acc = "cx(w)"),
            "mercado 50 caixa" to qe(5000, acc = "cx(w)", cat = "groceries(k)", desc = "Mercado"),
            "jogo do inter 80" to qe(8000, acc = "in(w)", desc = "Jogo"),
            "inter do mercado 50" to qe(5000, cat = "groceries(k)", desc = "Inter do mercado"),
            "transferi 500 do inter para poupança" to qe(50000, type = "TRANSFER(w)", acc = "in(w)", cnt = "po(w)"),
        ),
        qeContext(accounts = QE_ACCOUNTS + qeAccount("cx", "Caixa", "CX") + qeAccount("ca", "Carteira", "CA")),
    )
}
