package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.DefaultCategory

private val SUGGESTIONS: List<Pair<CategoryIcon, Regex>> = listOf(
    CategoryIcon.PET to Regex("""\b(pets?\b|petshop|cachorr|gat[oa]|racao|veterin|vet\b|dog)"""),
    CategoryIcon.HOME to Regex("""\b(casa|morad|alug|condom|iptu|mora|rent\b|rental|home|housing|mortgage)"""),
    CategoryIcon.CAR to Regex(
        """\b(carr[oa]\b|cars?\b|combust|gasol|uber|taxi|transp|estacion|moto|fuel|petrol|parking|vehicle)""",
    ),
    CategoryIcon.GROCERIES to Regex("""\b(super|mercad|feira|compra|grocer|market\b|shopping)"""),
    CategoryIcon.SUBSCRIPTION to Regex("""\b(assin|stream|mensal|subscri|monthly)"""),
    CategoryIcon.COFFEE to Regex("""\b(cafe|padar|lanch|coffee|bakery|snack)"""),
    CategoryIcon.FOOD to Regex("""\b(alim|comid|restau|delivery|ifood|almoc|jantar|food|meal|lunch|dinner|dining)"""),
    CategoryIcon.FITNESS to Regex("""\b(acad|trein|esport|gym|fitness|sport|workout)"""),
    CategoryIcon.HEALTH to Regex("""\b(saud|medic|farm|plano|dent|health|pharmac|doctor)"""),
    CategoryIcon.EDUCATION to Regex("""\b(educ|escol|facul|curso|livro|estud|school|course|book|stud|tuition)"""),
    CategoryIcon.CLOTHING to Regex("""\b(roup|vestu|calcad|beleza|cloth|apparel|shoes|beauty)"""),
    CategoryIcon.GIFT to Regex("""\b(present|doac|gift|donat|charity)"""),
    CategoryIcon.TRAVEL to Regex("""\b(viag|ferias|hotel|passag|travel|trip|vacation|flight)"""),
    CategoryIcon.LEISURE to Regex("""\b(lazer|jogo|game|cinema|show|divers|leisure|movie|fun\b|entertain)"""),
    CategoryIcon.INTERNET to Regex("""\b(internet|inter\b|telef|celul|wifi|phone|mobile)"""),
    CategoryIcon.ENERGY to Regex("""\b(energ|luz|agua|gas\b|electric|water|utilit)"""),
    CategoryIcon.REPAIR to Regex("""\b(manut|repar|reform|conser|maintenance|renovat)"""),
    CategoryIcon.SALARY to Regex("""\b(salar|pagto|bonus|13|wage|paycheck|payroll)"""),
    CategoryIcon.WORK to Regex("""\b(freel|trabal|projet|client|work|project|gig)"""),
    CategoryIcon.REFUND to Regex("""\b(reemb|devol|estorn|refund|reimburs|cashback)"""),
    CategoryIcon.YIELD to Regex("""\b(rend|invest|divid|juros|yield|interest|return)"""),
    CategoryIcon.BILL to Regex("""\b(pagam|conta|fatur|bolet|tax|impost|payment|bill|invoice)"""),
    CategoryIcon.OTHER to Regex("""\b(outr|other|misc)"""),
)

private val SYSTEM_ICONS: Map<DefaultCategory, CategoryIcon> = mapOf(
    DefaultCategory.PAYMENTS to CategoryIcon.BILL,
    DefaultCategory.HOUSING to CategoryIcon.HOME,
    DefaultCategory.CAR to CategoryIcon.CAR,
    DefaultCategory.OTHER_EXPENSE to CategoryIcon.OTHER,
    DefaultCategory.GROCERIES to CategoryIcon.GROCERIES,
    DefaultCategory.SUBSCRIPTIONS to CategoryIcon.SUBSCRIPTION,
    DefaultCategory.FOOD to CategoryIcon.FOOD,
    DefaultCategory.HEALTH to CategoryIcon.HEALTH,
    DefaultCategory.SALARY to CategoryIcon.SALARY,
    DefaultCategory.FREELANCE to CategoryIcon.WORK,
    DefaultCategory.REIMBURSEMENT to CategoryIcon.REFUND,
    DefaultCategory.YIELDS to CategoryIcon.YIELD,
    DefaultCategory.OTHER_INCOME to CategoryIcon.OTHER,
)

/** The icon a name suggests (Portuguese and English words, accents ignored); [CategoryIcon.TAG] when none fits. */
fun suggestedCategoryIcon(name: String): CategoryIcon {
    val folded = name.foldForSearch()
    return SUGGESTIONS.firstOrNull { (_, pattern) -> pattern.containsMatchIn(folded) }?.first ?: CategoryIcon.TAG
}

/**
 * The single place that decides which icon a category shows: the [storedKey] when this app version knows it, else the
 * icon of its [systemKey], else the one [suggestedCategoryIcon] gives for [name]. An unknown [storedKey] (written by a
 * newer app) only falls through here; callers keep it untouched in the data.
 */
fun resolveCategoryIcon(storedKey: String?, systemKey: String?, name: String): CategoryIcon =
    CategoryIcon.fromKey(storedKey)
        ?: DefaultCategory.fromKey(systemKey)?.let { SYSTEM_ICONS[it] }
        ?: suggestedCategoryIcon(name)

val Category.displayIcon: CategoryIcon get() = resolveCategoryIcon(icon, systemKey, name)
