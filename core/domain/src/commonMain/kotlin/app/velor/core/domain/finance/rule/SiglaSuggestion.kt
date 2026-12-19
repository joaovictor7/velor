package app.velor.core.domain.finance.rule

private val LINKING_WORDS = setOf("de", "da", "do", "das", "dos", "e", "of", "the", "and")

/**
 * Two letters or digits for an account or category name: the initials of the first two words, or the first two
 * characters of a single word. Linking words ("de", "do", "of"...) are skipped when another word remains; accents,
 * emoji, symbols and punctuation are never used.
 *
 * When that suggestion is in [takenSiglas] (compared ignoring case), the first letter is paired with each following
 * letter of the name, in order, and the first free pair wins; if none is free, the first suggestion is returned.
 */
fun suggestedSigla(name: String, takenSiglas: Collection<String> = emptyList()): String {
    val words = name.split(' ')
        .map { word -> word.foldForSearch().filter { it.isLetterOrDigit() } }
        .filter { it.isNotEmpty() }
    val meaningful = words.filter { it !in LINKING_WORDS }.ifEmpty { words }
    val suggestion = when {
        meaningful.size > 1 -> "${meaningful[0].first()}${meaningful[1].first()}"
        else -> meaningful.firstOrNull().orEmpty().take(2)
    }.uppercase()
    val taken = takenSiglas.mapTo(mutableSetOf()) { it.trim().uppercase() }
    if (suggestion !in taken) return suggestion
    val letters = meaningful.joinToString("").uppercase()
    return letters.drop(1).map { "${letters.first()}$it" }.firstOrNull { it !in taken } ?: suggestion
}
