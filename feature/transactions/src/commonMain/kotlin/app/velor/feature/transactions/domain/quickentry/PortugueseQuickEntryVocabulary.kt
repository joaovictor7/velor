package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.DefaultCategory
import kotlinx.datetime.DayOfWeek

val PortugueseQuickEntryVocabulary = QuickEntryVocabulary(
    linkWords = listOf(
        "a", "o", "as", "os", "um", "uma", "uns", "umas", "e", "de", "do", "da", "dos", "das", "no", "na", "nos", "nas",
        "em", "para", "pra", "pro", "por", "pelo", "pela", "com", "ao", "aos",
    ),
    articles = listOf("a", "o", "as", "os", "um", "uma"),
    commonWords = listOf(
        "ou", "eu", "tu", "me", "te", "se", "so", "ja", "la", "ai", "ta", "ti", "ve", "vi", "ha", "ca", "ir", "ao",
        "ate", "mas", "que", "foi", "fui", "vou", "tem", "ter", "ser", "sem", "sob", "uns", "meu", "seu",
    ),
    today = listOf("hoje"),
    yesterday = listOf("ontem"),
    dayBeforeYesterday = listOf("anteontem"),
    dayMarkers = listOf("dia"),
    weekdays = mapOf(
        DayOfWeek.MONDAY to listOf("segunda-feira", "segunda feira", "segunda"),
        DayOfWeek.TUESDAY to listOf("terça-feira", "terça feira", "terça"),
        DayOfWeek.WEDNESDAY to listOf("quarta-feira", "quarta feira", "quarta"),
        DayOfWeek.THURSDAY to listOf("quinta-feira", "quinta feira", "quinta"),
        DayOfWeek.FRIDAY to listOf("sexta-feira", "sexta feira", "sexta"),
        DayOfWeek.SATURDAY to listOf("sábado"),
        DayOfWeek.SUNDAY to listOf("domingo"),
    ),
    currencyPrefixes = listOf("rs"),
    amountSuffixes = listOf("reais", "real"),
    centsSuffixes = listOf("centavos", "centavo"),
    installmentMarkers = listOf("x", "vezes", "parcelas"),
    installmentValueLinks = listOf("de"),
    incomeWords = listOf("recebi", "ganhei", "entrada", "recebimento", "recebido", "recebida", "vendi"),
    transferWords = listOf("transferi", "transferência"),
    originMarkers = listOf("de", "do", "da"),
    destinationMarkers = listOf("para", "pra", "pro"),
    categoryKeywords = mapOf(
        DefaultCategory.FOOD to listOf(
            "restaurante", "lanche", "lanches", "lanchonete", "pizza", "pizzas", "hambúrguer", "almoço", "jantar",
            "café", "padaria", "ifood", "sorvete", "cerveja", "açaí", "marmita", "delivery", "churrasco", "sushi",
            "bar", "pastel", "pão",
        ),
        DefaultCategory.GROCERIES to listOf(
            "mercado", "supermercado", "feira", "hortifruti", "açougue", "atacadão", "sacolão", "mercearia",
        ),
        DefaultCategory.CAR to listOf(
            "gasolina", "combustível", "posto", "estacionamento", "pedágio", "uber", "táxi", "oficina", "ipva",
            "mecânico",
        ),
        DefaultCategory.HOUSING to listOf(
            "aluguel", "condomínio", "luz", "água", "internet", "gás", "iptu", "energia", "reforma",
        ),
        DefaultCategory.SUBSCRIPTIONS to listOf(
            "netflix", "spotify", "assinatura", "disney", "hbo", "deezer", "icloud", "youtube",
        ),
        DefaultCategory.HEALTH to listOf(
            "farmácia", "remédio", "remédios", "médico", "consulta", "dentista", "exame", "exames", "hospital",
            "psicólogo", "saúde",
        ),
        DefaultCategory.PAYMENTS to listOf(
            "boleto", "fatura", "cartão", "empréstimo", "financiamento", "imposto", "impostos", "taxa", "multa",
        ),
        DefaultCategory.SALARY to listOf("salário", "holerite"),
        DefaultCategory.FREELANCE to listOf("freela", "freelance", "freelancer", "bico"),
        DefaultCategory.REIMBURSEMENT to listOf("reembolso", "estorno", "devolução"),
        DefaultCategory.YIELDS to listOf(
            "rendimento", "rendimentos", "dividendo", "dividendos", "cdb", "proventos",
        ),
    ),    tomorrow = listOf("amanhã"),
    dayAfterTomorrow = listOf("depois de amanhã"),
    months = mapOf(
        1 to listOf("janeiro", "jan"),
        2 to listOf("fevereiro", "fev"),
        3 to listOf("março", "mar"),
        4 to listOf("abril", "abr"),
        5 to listOf("maio", "mai"),
        6 to listOf("junho", "jun"),
        7 to listOf("julho", "jul"),
        8 to listOf("agosto", "ago"),
        9 to listOf("setembro", "set"),
        10 to listOf("outubro", "out"),
        11 to listOf("novembro", "nov"),
        12 to listOf("dezembro", "dez"),
    ),
    nextMarkers = listOf("que vem", "próxima", "próximo"),
    previousMarkers = listOf("passada", "passado"),
    nonDateFollowers = listOf("via", "vez", "vezes"),
    installmentNouns = listOf("parcela", "parcelas", "parc", "prestação"),
    thousandWords = listOf("mil"),
    unsupportedMagnitudeWords = listOf("milhão", "milhões", "bilhão", "bilhões"),
    expenseWords = listOf("paguei", "gastei", "comprei"),
    weakIncomeWords = listOf("entrada"),
    weakIncomeBlockers = listOf("de", "do", "da", "no", "na"),
    genericWords = listOf("pix", "conta", "paguei", "gastei", "comprei", "compra", "pagamento"),
    installmentFillers = listOf("fixas", "fixa", "iguais", "igual", "mensais", "mensal"),
    installmentTails = listOf("cada", "por mês", "ao mês", "por parcela", "mensais", "mensal"),
    unambiguousInstallmentMarkers = listOf("parcelas"),
    vezesMarkers = listOf("vezes"),
    quantityFollowers = listOf("no", "na", "nos", "nas", "ao", "aos", "em", "por", "pra", "para", "pelo", "pela"),
)
