package app.velor.feature.transactions.domain.quickentry

import kotlin.test.Test

class QuickEntryEverydayPhrasesTest {

    @Test
    fun groceriesBillsAndHomeTable() = checkTable(
        listOf(
            "mercado 189,90 nubank" to qe(18990, acc = "nu(w)", cat = "groceries(k)", desc = "Mercado"),
            "supermercado 340 ontem" to qe(
                34000, date = "2026-06-14(w)", cat = "groceries(w)", desc = "Supermercado",
            ),
            "conta de luz 215,40 dia 10" to qe(
                21540, date = "2026-06-10(w)", cat = "housing(k)", desc = "Conta de luz",
            ),
            "internet 99,90 débito automático" to qe(
                9990, cat = "housing(k)", desc = "Internet débito automático",
            ),
            "conta de água 130 dia 15" to qe(13000, date = "2026-06-15(w)", cat = "housing(k)", desc = "Conta de água"),
            "aluguel 1.800 dia 5" to qe(180000, date = "2026-06-05(w)", cat = "housing(k)", desc = "Aluguel"),
            "condomínio 650 vence dia 10" to qe(
                65000, date = "2026-06-10(w)", cat = "housing(k)", desc = "Condomínio vence",
            ),
            "dia 10 aluguel 1500" to qe(150000, date = "2026-06-10(w)", cat = "housing(k)", desc = "Aluguel"),
            "mercado 80 hoje" to qe(8000, date = "2026-06-15(w)", cat = "groceries(k)", desc = "Mercado"),
        ),
    )

    @Test
    fun pixCardsAndBanksTable() = checkTable(
        listOf(
            "pix 50 pro joão" to qe(5000, desc = "Pix pro joão"),
            "pix recebido do carlos 120" to qe(12000, type = "INCOME(w)", desc = "Pix do carlos"),
            "paguei 35 no pix" to qe(3500, desc = "Paguei no pix"),
            "fatura do cartão 1.250,75" to qe(125075, cat = "payments(k)", desc = "Fatura do cartão"),
            "boleto da escola 980" to qe(98000, cat = "payments(k)", desc = "Boleto da escola"),
            "netflix 55,90 nubank" to qe(5590, acc = "nu(w)", cat = "subscriptions(k)", desc = "Netflix"),
            "dinheiro 20 padaria" to qe(2000, acc = "dn(w)", cat = "food(k)", desc = "Padaria"),
            "c6 150 mercado" to qe(15000, acc = "c6(w)", cat = "groceries(k)", desc = "Mercado"),
            "bb 80 almoço" to qe(8000, acc = "bb(w)", cat = "food(k)", desc = "Almoço"),
            "transferi 1000 do nubank para poupança" to qe(
                100000, type = "TRANSFER(w)", acc = "nu(w)", cnt = "po(w)",
            ),
        ),
    )

    @Test
    fun incomeAndRefundsTable() = checkTable(
        listOf(
            "recebi salário 4500" to qe(450000, type = "INCOME(w)", cat = "salary(w)", desc = "Salário"),
            "salário 4.500,00 nubank" to qe(
                450000, type = "INCOME(w)", acc = "nu(w)", cat = "salary(w)", desc = "Salário",
            ),
            "estorno da compra 79,90" to qe(
                7990, type = "INCOME(k)", cat = "reimbursement(k)", desc = "Estorno da compra",
            ),
            "freela site 1.500 recebi" to qe(150000, type = "INCOME(w)", cat = "freelance(w)", desc = "Freela site"),
            "reembolso da viagem 320" to qe(
                32000, type = "INCOME(w)", cat = "reimbursement(w)", desc = "Reembolso da viagem",
            ),
            "rendimento poupança 12,34" to qe(
                1234, type = "INCOME(k)", acc = "po(w)", cat = "yields(k)", desc = "Rendimento",
            ),
            "recebi 200 de presente" to qe(20000, type = "INCOME(w)", desc = "Presente"),
        ),
    )

    @Test
    fun healthCarAndTripsTable() = checkTable(
        listOf(
            "farmácia 45,80" to qe(4580, cat = "health(k)", desc = "Farmácia"),
            "remédio pro cachorro 62" to qe(6200, cat = "health(k)", desc = "Remédio pro cachorro"),
            "dentista 250 dia 20" to qe(
                25000, date = "2026-06-20(w)", paid = false, cat = "health(k)", desc = "Dentista",
            ),
            "gasolina 200 no posto" to qe(20000, cat = "car(k)", desc = "Gasolina no posto"),
            "uber 23,50 ontem" to qe(2350, date = "2026-06-14(w)", cat = "car(k)", desc = "Uber"),
            "pedágio 12,40 ontem" to qe(1240, date = "2026-06-14(w)", cat = "car(k)", desc = "Pedágio"),
            "ração 180 pets" to qe(18000, cat = "pets(w)", desc = "Ração pets"),
            "viagem rio 3.500 12/07" to qe(
                350000, date = "2026-07-12(w)", paid = false, desc = "Viagem rio",
            ),
        ),
    )

    @Test
    fun giftsInstallmentsAndDatesTable() = checkTable(
        listOf(
            "presente da maria 150" to qe(15000, desc = "Presente da maria"),
            "presente aniversário 3x 100" to qe(10000, desc = "Presente aniversário", inst = "3T", warn = "InstallmentValueUnclear"),
            "passagem 1.200 em 6x" to qe(120000, desc = "Passagem", inst = "6T"),
            "hotel viagem 2.300,00 em 10 vezes" to qe(230000, desc = "Hotel viagem", inst = "10T"),
            "3x de 129,90 tênis" to qe(12990, desc = "Tênis", inst = "3P"),
            "geladeira 4x 1.000" to qe(100000, desc = "Geladeira", inst = "4T", warn = "InstallmentValueUnclear"),
            "empréstimo 5x 400" to qe(40000, cat = "payments(k)", desc = "Empréstimo", inst = "5T", warn = "InstallmentValueUnclear"),
            "seguro do carro 1.200 em 12x" to qe(120000, cat = "car(w)", desc = "Seguro do carro", inst = "12T"),
            "ifood 42,90 sexta" to qe(4290, date = "2026-06-12(w)", cat = "food(k)", desc = "Ifood"),
            "pizza 60 sábado" to qe(6000, date = "2026-06-13(w)", cat = "food(k)", desc = "Pizza"),
            "anteontem café 12,50" to qe(1250, date = "2026-06-13(w)", cat = "food(k)", desc = "Café"),
            "mercado 50 segunda" to qe(5000, date = "2026-06-15(w)", cat = "groceries(k)", desc = "Mercado"),
            "mercado 50 e farmácia 30" to qe(
                5000, desc = "Mercado e farmácia 30", warn = "AmbiguousAmount+AmbiguousCategory",
            ),
        ),
    )
}
