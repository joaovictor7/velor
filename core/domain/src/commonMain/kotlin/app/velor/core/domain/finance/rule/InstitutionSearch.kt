package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.Institution

private const val CODE_DIGITS = 3
private const val ACCENTED = "ÁÀÂÃÄáàâãäÉÈÊËéèêëÍÌÎÏíìîïÓÒÔÕÖóòôõöÚÙÛÜúùûüÇç"
private const val PLAIN = "AAAAAaaaaaEEEEeeeeIIIIiiiiOOOOOoooooUUUUuuuuCc"

/** Lower-cases and drops the accents of [this], so searches ignore both. */
fun String.foldForSearch(): String = buildString(length) {
    this@foldForSearch.forEach { char ->
        val index = ACCENTED.indexOf(char)
        append((if (index >= 0) PLAIN[index] else char).lowercaseChar())
    }
}

/**
 * Institutions whose name or full name contains [query], or whose code starts with it, ignoring case and accents.
 * An empty query returns all of them; names that start with the query come first.
 */
fun List<Institution>.search(query: String): List<Institution> {
    val folded = query.trim().foldForSearch()
    if (folded.isEmpty()) return this
    val numeric = folded.all { it.isDigit() }
    return filter { institution ->
        institution.name.foldForSearch().contains(folded) ||
            institution.fullName.foldForSearch().contains(folded) ||
            (numeric && institution.codeText().startsWithAny(folded))
    }.sortedBy { if (it.name.foldForSearch().startsWith(folded)) 0 else 1 }
}

fun Institution.suggestedName(): String = name.trim().take(FinanceLimits.NAME_MAX_LENGTH)

fun Institution.suggestedSigla(): String =
    name.foldForSearch().filter { it in 'a'..'z' }.take(FinanceLimits.SIGLA_LENGTH).uppercase()

private fun Institution.codeText(): List<String> {
    val raw = code?.toString() ?: return emptyList()
    return listOf(raw, raw.padStart(CODE_DIGITS, '0'))
}

private fun List<String>.startsWithAny(prefix: String) = any { it.startsWith(prefix) }
