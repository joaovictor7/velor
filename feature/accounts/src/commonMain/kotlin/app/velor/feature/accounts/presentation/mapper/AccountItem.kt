package app.velor.feature.accounts.presentation.mapper

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.rule.Ledger

internal data class AccountItem(
    val id: String,
    val sigla: String,
    val name: String,
    val kind: AccountKind,
    val logoUrl: String?,
    val institutionName: String?,
    val balanceCents: Long,
    val forecastCents: Long,
    val includeInTotal: Boolean,
    val settlesInstallments: Boolean,
    val archived: Boolean,
)

internal fun InstitutionCatalog.byIspb(): Map<String, Institution> = when (this) {
    InstitutionCatalog.Unavailable -> emptyMap()
    is InstitutionCatalog.Available -> institutions.associateBy { it.ispb }
}

internal fun FinancialAccount.toItem(ledger: Ledger, institutions: Map<String, Institution>): AccountItem {
    val institution = institutionIspb?.let(institutions::get)
    return AccountItem(
        id = id,
        sigla = sigla,
        name = name,
        kind = kind,
        logoUrl = institution?.logoUrl,
        institutionName = institution?.name,
        balanceCents = ledger.balance(id),
        forecastCents = ledger.forecastBalance(id),
        includeInTotal = includeInTotal,
        settlesInstallments = settleInstallmentsFrom != null,
        archived = isArchived,
    )
}
