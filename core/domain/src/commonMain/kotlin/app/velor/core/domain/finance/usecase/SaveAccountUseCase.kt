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
import kotlinx.coroutines.flow.first

/**
 * Creates the account, or updates the stored one when the draft has an id, in a single atomic write. The statement
 * option is on when the draft has a [AccountDraft.statementClosingDay] or, for an account without a day, when
 * [AccountDraft.settleInstallments] is set (the old mode, settled on day 1). Turning it on starts it at the current
 * month, and informing the day of an account already on only stores the day, never touching saved transactions;
 * turning it off, which removing the day does, also settles the installments it had settled and clears the day; a kind
 * that does not allow it always ends with the option off. The currency of a new account is the
 * one of the draft (the default one when absent) and must be supported; an existing one keeps its own unless the draft
 * names another, which is refused with [FinanceError.CurrencyLocked] once any transaction or series, deleted ones
 * included, uses the account. Returns the validation error without writing anything when the account is invalid, and
 * [FinanceError.AccountNotFound] when editing one that is gone. A closing day outside 1 to 31 is refused with
 * [FinanceError.InvalidStatementClosingDay].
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
        val settleInstallments = draft.kind.allowsInstallmentSettlement &&
            (draft.statementClosingDay != null || (draft.settleInstallments && stored?.statementClosingDay == null))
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
            statementClosingDay = draft.statementClosingDay,
            institutionIspb = draft.institutionIspb,
            archivedAt = stored?.archivedAt,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        val validated = base.validated()
        val checked = (validated as? FinanceResult.Success)?.value ?: return validated
        val account = checked.copy(statementClosingDay = checked.statementClosingDay.takeIf { settleInstallments })
        val wasOn = account.settleInstallmentsFrom != null
        return when {
            settleInstallments && !wasOn -> account.withInstallmentSettlement(today, now).also { accounts.upsert(it) }
            !settleInstallments && wasOn -> {
                val own = transactions.observeByAccount(account.id).first()
                val change = withoutInstallmentSettlement(account, own, today, now)
                accounts.applyInstallmentSettlement(change)
                change.account
            }
            else -> account.also { accounts.upsert(it) }
        }.success()
    }
}
