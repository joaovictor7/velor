package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.rule.withInstallmentSettlement
import app.velor.core.domain.finance.rule.withoutInstallmentSettlement
import kotlinx.coroutines.flow.first

/**
 * Creates the account, or updates the stored one when the draft has an id, in a single atomic write. Turning the
 * "installments on day 1" option on starts it at the current month; turning it off also settles the installments it
 * had settled; a kind that does not allow it always ends with the option off. The currency of a new account is the
 * one of the draft (the default one when absent) and must be supported; an existing one keeps its own unless the draft
 * names another, which is refused with [FinanceError.CurrencyLocked] once any transaction or series, deleted ones
 * included, uses the account. Returns the validation error without writing anything when the account is invalid, and
 * [FinanceError.AccountNotFound] when editing one that is gone.
 */
class SaveAccountUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(draft: AccountDraft): FinanceResult<FinancialAccount> {
        val now = clock.now()
        val today = clock.today()
        val stored = draft.id?.let { accounts.get(it) }
        if (stored == null && !draft.creating) return FinanceError.AccountNotFound.failure()
        val settleInstallments = draft.settleInstallments && draft.kind.allowsInstallmentSettlement
        val currency = draft.currency ?: stored?.currency ?: FinanceLimits.DEFAULT_CURRENCY
        if (stored == null || currency != stored.currency) {
            if (!SupportedCurrencies.isSupported(currency)) return FinanceError.InvalidCurrency.failure()
            if (stored != null && accounts.hasRecords(stored.id)) return FinanceError.CurrencyLocked.failure()
        }
        val base = FinancialAccount(
            id = stored?.id ?: draft.id ?: ids.newId(),
            name = draft.name,
            sigla = draft.sigla,
            kind = draft.kind,
            currency = currency,
            openingBalanceCents = draft.openingBalanceCents,
            openingDate = draft.openingDate,
            includeInTotal = draft.includeInTotal,
            settleInstallmentsFrom = stored?.settleInstallmentsFrom,
            institutionIspb = draft.institutionIspb,
            archivedAt = stored?.archivedAt,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        val validated = base.validated()
        val account = (validated as? FinanceResult.Success)?.value ?: return validated
        val wasOn = account.settleInstallmentsFrom != null
        when {
            settleInstallments && !wasOn -> accounts.upsert(account.withInstallmentSettlement(today, now))
            !settleInstallments && wasOn -> {
                val own = transactions.observeByAccount(account.id).first()
                accounts.applyInstallmentSettlement(withoutInstallmentSettlement(account, own, today, now))
            }
            else -> accounts.upsert(account)
        }
        return validated
    }
}
