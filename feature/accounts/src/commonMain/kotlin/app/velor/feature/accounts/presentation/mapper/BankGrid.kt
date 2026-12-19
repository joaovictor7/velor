package app.velor.feature.accounts.presentation.mapper

import app.velor.core.domain.finance.model.Institution

internal val FEATURED_BANK_CODES = listOf(260, 77, 341, 237, 104)

internal fun List<Institution>.bankGrid(pinned: List<String>): List<Institution> {
    val featured = FEATURED_BANK_CODES.mapNotNull { code -> firstOrNull { it.code == code } }
    val extra = pinned.distinct().mapNotNull { ispb -> firstOrNull { it.ispb == ispb } }
        .filter { bank -> featured.none { it.ispb == bank.ispb } }
    return featured + extra
}
