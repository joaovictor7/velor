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
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.rule.withInstallmentSettlement
import app.velor.core.domain.finance.rule.withoutInstallmentSettlement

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
            statementClosingDay = draft.statementClosingDay,
            institutionIspb = draft.institutionIspb,
            archivedAt = stored?.archivedAt,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        val previousStart = stored?.settleInstallmentsFrom
        val previousDay = stored?.statementClosingDay
        val requested = if (draft.statementClosingDay == null) {
            base.copy(settleInstallmentsFrom = previousStart.takeIf { previousDay == null })
        } else {
            base.copy(settleInstallmentsFrom = previousStart.takeIf { previousDay != null })
                .withInstallmentSettlement(today, now)
        }
        val validated = requested.validated()
        val account = (validated as? FinanceResult.Success)?.value ?: return validated
        return if (previousStart != null && account.settleInstallmentsFrom == null) {
            val own = transactions.getByAccount(account.id)
            val previous = account.copy(settleInstallmentsFrom = previousStart, statementClosingDay = previousDay)
            val change = withoutInstallmentSettlement(previous, own, today, now)
            accounts.applyInstallmentSettlement(change)
            change.account
        } else {
            account.also { accounts.upsert(it) }
        }.success()
    }
}
