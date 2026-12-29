package app.velor.core.domain.finance.model

internal fun List<String>.tagIdsError(): FinanceError? = when {
    size > FinanceLimits.MAX_TAGS_PER_ITEM -> FinanceError.TooManyTags
    toSet().size != size -> FinanceError.DuplicateTag
    else -> null
}

internal fun mergeTagIds(chosen: List<String>, stored: List<String>, hidden: Set<String>): List<String> {
    val visible = chosen.filterNot { it in hidden }
    val room = (FinanceLimits.MAX_TAGS_PER_ITEM - visible.size).coerceAtLeast(0)
    return visible + stored.filter { it in hidden }.take(room)
}
