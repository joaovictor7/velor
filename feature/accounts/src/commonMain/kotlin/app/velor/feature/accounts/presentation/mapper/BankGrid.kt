package app.velor.feature.accounts.presentation.mapper

import app.velor.core.domain.finance.model.Institution

internal val FEATURED_BANK_CODES = listOf(260, 77, 341, 237, 104)

internal fun List<Institution>.bankGrid(selectedIspb: String?): List<Institution> {
    val featured = FEATURED_BANK_CODES.mapNotNull { code -> firstOrNull { it.code == code } }
    val selected = selectedIspb?.let { ispb -> firstOrNull { it.ispb == ispb } }
    return if (selected == null || featured.any { it.ispb == selected.ispb }) featured else featured + selected
}
