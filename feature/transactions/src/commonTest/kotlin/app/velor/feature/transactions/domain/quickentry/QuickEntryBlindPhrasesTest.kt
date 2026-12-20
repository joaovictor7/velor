package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class BlindType { EXPENSE, INCOME, TRANSFER, AMBIGUOUS }

internal enum class BlindClass { RIGHT, MINOR, INCOMPLETE, SILENT }

private const val ANY = "*"
private const val DEFAULT_ACCOUNT = "nubank"

internal class BlindPhrase(
    val text: String,
    val amount: Long?,
    val type: BlindType,
    val date: String? = null,
    val account: String = DEFAULT_ACCOUNT,
    val counter: String? = null,
    val categories: Set<String?>,
    val installments: Int? = null,
    val graveInstallments: Boolean = false,
    val graveAccounts: Boolean = false,
    val forbidden: List<String> = emptyList(),
    val floor: BlindClass,
) {
    override fun toString() = "BlindPhrase"
}

private val BLIND_TODAY = LocalDate(2026, 12, 19)

private val BLIND_ACCOUNTS = listOf(
    qeAccount("nubank", "Nubank", "NU"),
    qeAccount("inter", "Inter", "IN"),
    qeAccount("carteira", "Carteira", "CA"),
    qeAccount("poupanca", "Poupança", "PO"),
    qeAccount("itau", "Itaú", "IT"),
)

private val BLIND_CATEGORIES = QE_CATEGORIES.filter { it.id != "pets" }

private fun BlindPhrase.run(): QuickEntryDraft? {
    val context = buildQuickEntryContext(BLIND_TODAY, BLIND_ACCOUNTS, BLIND_CATEGORIES, emptyList())
    return InterpretQuickEntryUseCase()(text, context)
}

private fun QuickEntryDraft.totalCents(): Long {
    val found = installments?.value
    val magnitude = amountMagnitudeCents.value
    return if (found != null && found.mode == QuickInstallmentMode.PER_INSTALLMENT) magnitude * found.count else magnitude
}

private fun BlindPhrase.hasGraveProblem(draft: QuickEntryDraft): Boolean {
    val warned = draft.warnings.isNotEmpty()
    if (amount == null || draft.totalCents() != amount) return true
    val typeWrong = when (type) {
        BlindType.AMBIGUOUS -> !warned
        BlindType.EXPENSE -> draft.type.value != TransactionType.EXPENSE
        BlindType.INCOME -> draft.type.value != TransactionType.INCOME
        BlindType.TRANSFER -> draft.type.value != TransactionType.TRANSFER
    }
    if (typeWrong) return true
    if (date != null && draft.date.value != LocalDate.parse(date)) return true
    if (graveInstallments) {
        val actual = draft.installments?.value?.count?.takeIf { it > 1 }
        if (actual != installments?.takeIf { it > 1 }) return true
    }
    return graveAccounts && accountMismatch(draft)
}

private fun BlindPhrase.accountMismatch(draft: QuickEntryDraft): Boolean {
    if (account == ANY) return false
    val actual = draft.accountId?.value ?: DEFAULT_ACCOUNT
    return actual != account || draft.counterAccountId?.value != counter
}

private fun BlindPhrase.descriptionLeaks(draft: QuickEntryDraft): Boolean {
    val words = draft.description?.value.orEmpty().lowercase().split(' ')
    return forbidden.any { it in words }
}

internal fun BlindPhrase.classify(draft: QuickEntryDraft?): BlindClass {
    if (draft == null) return if (amount == null) BlindClass.RIGHT else BlindClass.INCOMPLETE
    val warned = draft.warnings.isNotEmpty()
    if (hasGraveProblem(draft)) return if (warned) BlindClass.INCOMPLETE else BlindClass.SILENT
    val category = draft.categoryId?.value
    val wrongCategory = category != null && category !in categories
    if (wrongCategory || descriptionLeaks(draft) || accountMismatch(draft)) return BlindClass.MINOR
    val missingCategory = category == null && null !in categories
    return if (missingCategory || warned) BlindClass.INCOMPLETE else BlindClass.RIGHT
}

private val BLIND_PHRASES = listOf(
    BlindPhrase(
        text = "almoço 32,50", amount = 3250L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "mercado 287,43 ontem", amount = 28743L, type = BlindType.EXPENSE, date = "2026-12-18",
        categories = setOf("groceries"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "gastei 45 conto no bar", amount = 4500L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense", "food"), forbidden = listOf("conto"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "uber 18.90", amount = 1890L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "uber 99 23 reais", amount = 2300L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "99 pop 14,70 hj", amount = 1470L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "2 pizzas 94 reais", amount = 9400L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "posto 7 gasolina 150", amount = 15000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "R$12 cafe e pao de queijo", amount = 1200L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "farmacia r$ 63,20 no itau", amount = 6320L, type = BlindType.EXPENSE, date = "2026-12-19",
        account = "itau", categories = setOf("health"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "paguei 80 pila no barbeiro", amount = 8000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), forbidden = listOf("pila"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "condominio ap 302 640,00", amount = 64000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("housing"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "luz 187,66 inter", amount = 18766L, type = BlindType.EXPENSE, date = "2026-12-19",
        account = "inter", categories = setOf("housing"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "pgto internet 119,90 dia 15", amount = 11990L, type = BlindType.EXPENSE, date = "2026-12-15",
        categories = setOf("housing", "subscriptions"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "aluguel 1.850", amount = 185000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("housing"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "aluguel mil e duzentos", amount = 120000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("housing"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "dentista 1,2 mil", amount = 120000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("health"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "ração do cachorro 210", amount = 21000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "gastei cinquenta reais na padaria", amount = 5000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "pastel e caldo de cana na feira, 22 em dinheiro", amount = 2200L, type = BlindType.EXPENSE,
        date = "2026-12-19", account = "carteira", categories = setOf("food"), floor = BlindClass.MINOR,
    ),
    BlindPhrase(
        text = "onibus 4,40 x2", amount = 880L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), graveInstallments = true, forbidden = listOf("x2"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "sexta gastei 76 no ifood", amount = 7600L, type = BlindType.EXPENSE, date = "2026-12-18",
        categories = setOf("food"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "cinema c/ a Ju 58 sabado passado", amount = 5800L, type = BlindType.EXPENSE, date = "2026-12-12",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "netflix 44,90", amount = 4490L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("subscriptions"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "spotfy 21,90 debitou hj", amount = 2190L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("subscriptions"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "merdado 132,8", amount = 13280L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("groceries"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "supermecado 98,15 no cartao do inter", amount = 9815L, type = BlindType.EXPENSE,
        date = "2026-12-19", account = "inter", categories = setOf("groceries"), floor = BlindClass.MINOR,
    ),
    BlindPhrase(
        text = "comprei remedio p/ minha mãe 47,35", amount = 4735L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("health"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "12/12 presente amigo secreto 70,00", amount = 7000L, type = BlindType.EXPENSE, date = "2026-12-12",
        categories = setOf(null, "other_expense"), graveInstallments = true, floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "ontem a noite 3 chopps 42", amount = 4200L, type = BlindType.EXPENSE, date = "2026-12-18",
        categories = setOf(null, "other_expense", "food"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "estacionamento 2h 25 reais", amount = 2500L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "ipva 1.432,87 pago no itau dia 10/12", amount = 143287L, type = BlindType.EXPENSE,
        date = "2026-12-10", account = "itau", categories = setOf("car"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "mensalidade da facul 980 anteontem", amount = 98000L, type = BlindType.EXPENSE,
        date = "2026-12-17", categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "livro 1984 39,90", amount = 3990L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "consulta 350 segunda", amount = 35000L, type = BlindType.EXPENSE, date = "2026-12-14",
        categories = setOf("health"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "tomei multa de 195,23", amount = 19523L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("car"), floor = BlindClass.MINOR,
    ),
    BlindPhrase(
        text = "gás 110 carteira", amount = 11000L, type = BlindType.EXPENSE, date = "2026-12-19",
        account = "carteira", categories = setOf("housing"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "gastei 1 pau e meio no conserto do carro", amount = 150000L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf("car"), forbidden = listOf("pau"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "200 em roupa na renner", amount = 20000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "paguei a fatura do nubank 2.340,55 pelo itau", amount = 234055L, type = BlindType.AMBIGUOUS,
        date = "2026-12-19", account = "itau", counter = "nubank", categories = setOf(null), graveAccounts = true,
        floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "pao 8", amount = 800L, type = BlindType.EXPENSE, date = "2026-12-19", categories = setOf("food"),
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "academia 99,90 todo mes dia 5", amount = 9990L, type = BlindType.EXPENSE,
        categories = setOf("health", "subscriptions"), graveInstallments = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "natação do pedro 160 no dia 30 do mes passado", amount = 16000L, type = BlindType.EXPENSE,
        date = "2026-11-30", categories = setOf(null, "other_expense"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "30/11 oficina 420", amount = 42000L, type = BlindType.EXPENSE, date = "2026-11-30",
        categories = setOf("car"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "vou pagar o iptu 890 dia 10 de janeiro", amount = 89000L, type = BlindType.EXPENSE,
        date = "2027-01-10", categories = setOf("housing"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "conta de agua 73,18 vence dia 28", amount = 7318L, type = BlindType.EXPENSE, date = "2026-12-28",
        categories = setOf("housing"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "almoco 28 cafe 7", amount = 3500L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "deu 64 a pizza, dividi com o leo, minha parte 32", amount = 3200L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf("food"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "mc donalds 37 e 90", amount = 3790L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("food"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "presente da sogra trezentos e cinquenta", amount = 35000L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf(null, "other_expense"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "doei 50 p igreja", amount = 5000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "iphone 15 em 12x de 399", amount = 478800L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), installments = 12, graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "geladeira 3.600 em 10x", amount = 360000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense", "housing"), installments = 10, graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "tenis 450 3x", amount = 45000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), installments = 3, graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "tv 2400 parcelado em 8 vezes no inter", amount = 240000L, type = BlindType.EXPENSE,
        date = "2026-12-19", account = "inter", categories = setOf(null, "other_expense"), installments = 8,
        graveInstallments = true, floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "6 parcelas de 89,90 curso de ingles", amount = 53940L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf(null, "other_expense"), installments = 6, graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "sofa 10 x 189,90 ontem", amount = 189900L, type = BlindType.EXPENSE, date = "2026-12-18",
        categories = setOf(null, "other_expense", "housing"), installments = 10, graveInstallments = true,
        floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "notebook 4mil dividido em 5", amount = 400000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), installments = 5, graveInstallments = true,
        forbidden = listOf("dividido"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "passagem p/ recife 1.260 em 6x s/ juros", amount = 126000L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf(null, "other_expense"), installments = 6, graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "oculos 720 entrada de 120 + 4x 150", amount = 72000L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf("health"), graveInstallments = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "comprei cama duas vezes de 600", amount = 120000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense", "housing"), installments = 2, graveInstallments = true,
        forbidden = listOf("vezes"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "parcela 3/10 do celular 150", amount = 15000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), graveInstallments = true, floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "mochila 199,90 1x no credito", amount = 19990L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), graveInstallments = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "salario caiu 5.200", amount = 520000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf("salary"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "recebi 13o 2.600", amount = 260000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf("salary"), forbidden = listOf("13"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "decimo terceiro segunda parcela 1.980,40 itau", amount = 198040L, type = BlindType.INCOME,
        date = "2026-12-19", account = "itau", categories = setOf("salary"), graveInstallments = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "pix recebido 150 da carla", amount = 15000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "joão me pagou os 80 q devia", amount = 8000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "rendimento da poupança 12,37", amount = 1237L, type = BlindType.INCOME, date = "2026-12-19",
        account = "poupanca", categories = setOf("yields"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "vendi a bike por 600 ontem", amount = 60000L, type = BlindType.INCOME, date = "2026-12-18",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "reembolso da empresa 230,50", amount = 23050L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income", "reimbursement"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "estorno da shein 89,99", amount = 8999L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income", "reimbursement"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "freela 1,5k caiu no inter", amount = 150000L, type = BlindType.INCOME, date = "2026-12-19",
        account = "inter", categories = setOf(null, "other_income", "salary", "other_income", "freelance"),
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "mae mandou 100 no pix", amount = 10000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "ganhei 50 no bolão", amount = 5000L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "adiantamento 1000 dia 15", amount = 100000L, type = BlindType.INCOME, date = "2026-12-15",
        categories = setOf("salary"), floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "cashback 7,12", amount = 712L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "me devolveram 35 do churrasco", amount = 3500L, type = BlindType.INCOME, date = "2026-12-19",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "dividendos 48,20 itaú 16/12", amount = 4820L, type = BlindType.INCOME, date = "2026-12-16",
        account = "itau", categories = setOf("yields"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "vou receber 900 do seguro dia 22", amount = 90000L, type = BlindType.INCOME, date = "2026-12-22",
        categories = setOf(null, "other_income"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "pix de 60 pra ana", amount = 6000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "fiz um pix 35,00 pro marcos da pelada", amount = 3500L, type = BlindType.EXPENSE,
        date = "2026-12-19", categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "emprestei 200 pro rafa", amount = 20000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "paguei o q devia pro bruno 120", amount = 12000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "devolvi 40 pra lu", amount = 4000L, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf(null, "other_expense"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "transferi 500 do nubank pra poupança", amount = 50000L, type = BlindType.TRANSFER,
        date = "2026-12-19", counter = "poupanca", categories = setOf(null), graveAccounts = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "saquei 200", amount = 20000L, type = BlindType.TRANSFER, date = "2026-12-19", counter = "carteira",
        categories = setOf(null), graveAccounts = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "saque 100 no itau quinta", amount = 10000L, type = BlindType.TRANSFER, date = "2026-12-17",
        account = "itau", counter = "carteira", categories = setOf(null), graveAccounts = true,
        floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "passei 350 do inter p/ o nubank", amount = 35000L, type = BlindType.TRANSFER, date = "2026-12-19",
        account = "inter", counter = "nubank", categories = setOf(null), graveAccounts = true,
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "guardei 300 na poupanca", amount = 30000L, type = BlindType.TRANSFER, date = "2026-12-19",
        counter = "poupanca", categories = setOf(null), graveAccounts = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "tirei 250 da poupança e botei no itaú ontem", amount = 25000L, type = BlindType.TRANSFER,
        date = "2026-12-18", account = "poupanca", counter = "itau", categories = setOf(null),
        graveAccounts = true, floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "depositei 180 em dinheiro no inter", amount = 18000L, type = BlindType.TRANSFER,
        date = "2026-12-19", account = "carteira", counter = "inter", categories = setOf(null),
        graveAccounts = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "resgatei 400 da poupança", amount = 40000L, type = BlindType.TRANSFER, date = "2026-12-19",
        account = "poupanca", counter = "nubank", categories = setOf(null), graveAccounts = true,
        floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "pix 70", amount = 7000L, type = BlindType.AMBIGUOUS, date = "2026-12-19", categories = setOf(null),
        floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "carla 45", amount = 4500L, type = BlindType.AMBIGUOUS, date = "2026-12-19",
        categories = setOf(null), floor = BlindClass.SILENT,
    ),
    BlindPhrase(
        text = "transferencia 400 itau", amount = 40000L, type = BlindType.AMBIGUOUS, date = "2026-12-19",
        account = ANY, categories = setOf(null), graveAccounts = true, floor = BlindClass.INCOMPLETE,
    ),
    BlindPhrase(
        text = "gastei no mercado", amount = null, type = BlindType.EXPENSE, date = "2026-12-19",
        categories = setOf("groceries"), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "quanto gastei esse mes?", amount = null, type = BlindType.AMBIGUOUS, account = ANY,
        categories = setOf(null), floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "bom dia", amount = null, type = BlindType.AMBIGUOUS, account = ANY, categories = setOf(null),
        floor = BlindClass.RIGHT,
    ),
    BlindPhrase(
        text = "nao comprei o tenis de 300", amount = null, type = BlindType.AMBIGUOUS, account = ANY,
        categories = setOf(null), floor = BlindClass.RIGHT,
    ),
)

class QuickEntryBlindPhrasesTest {

    private val classes = BLIND_PHRASES.associateWith { it.classify(it.run()) }

    @Test
    fun phrasesAreOneHundred() {
        assertEquals(100, BLIND_PHRASES.size)
    }

    @Test
    fun noPhraseGetsWorseThanItsFloor() {
        val worse = classes.filter { (phrase, actual) -> actual > phrase.floor }
            .map { (phrase, actual) -> "${BLIND_PHRASES.indexOf(phrase)} ${phrase.text} -> $actual" }
        assertTrue(worse.isEmpty(), worse.joinToString("\n"))
    }

    @Test
    fun countsByClass() {
        val counts = BlindClass.entries.associateWith { kind -> classes.values.count { it == kind } }
        val details = classes.filter { it.value != BlindClass.RIGHT }.map { (phrase, kind) ->
            "${BLIND_PHRASES.indexOf(phrase)} $kind [${phrase.text}] ${phrase.run().summary()}"
        }.joinToString("\n", prefix = "\n")
        assertEquals(
            mapOf(
                BlindClass.RIGHT to 67,
                BlindClass.MINOR to 3,
                BlindClass.INCOMPLETE to 29,
                BlindClass.SILENT to 1,
            ),
            counts,
            details,
        )
    }
}
