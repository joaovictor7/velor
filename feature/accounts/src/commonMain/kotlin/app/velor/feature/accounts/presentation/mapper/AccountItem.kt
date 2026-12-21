package app.velor.feature.accounts.presentation.mapper

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.rule.AccountShare
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.forecastChange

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
    val statementClosingDay: Int? = null,
    val archived: Boolean,
    val share: AccountShare? = null,
    val forecastChangeCents: Long? = null,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val unsent: Boolean = false,
)

internal fun FinancialAccount.toItem(
    ledger: Ledger,
    institutions: Map<String, Institution>,
    share: AccountShare? = null,
): AccountItem {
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
        statementClosingDay = statementClosingDay,
        archived = isArchived,
        share = share,
        forecastChangeCents = ledger.forecastChange(id),
        currency = currency,
        unsent = ledger.isUnsent(this),
    )
}
