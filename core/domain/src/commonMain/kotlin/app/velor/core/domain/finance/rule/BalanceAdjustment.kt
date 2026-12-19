package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * Builds the settled `ADJUSTMENT` transaction, dated today, that makes the balance of [account] in
 * [ledger] equal to [realBalanceCents]; fails when there is no difference.
 */
fun adjustBalance(
    ledger: Ledger,
    account: FinancialAccount,
    realBalanceCents: Long,
    ids: IdGenerator,
    now: Instant,
): FinanceResult<FinancialTransaction> {
    val difference = realBalanceCents - ledger.balance(account.id)
    if (difference == 0L) return FinanceError.NoBalanceDifference.failure()
    return FinancialTransaction(
        id = ids.newId(),
        type = TransactionType.ADJUSTMENT,
        amountCents = difference,
        date = ledger.today,
        settledOn = ledger.today,
        accountId = account.id,
        currency = account.currency,
        createdAt = now,
        updatedAt = now,
    ).success()
}
