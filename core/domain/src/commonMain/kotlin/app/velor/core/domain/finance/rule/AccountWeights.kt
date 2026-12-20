package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount

private const val FULL_SHARE = 100

/**
 * How much of the total one account holds. [fraction] is 0 to 1; [belowOnePercent] says the share is positive but under
 * 1%, so the screen writes "<1%" instead of [percent].
 */
data class AccountShare(val fraction: Float, val percent: Int, val belowOnePercent: Boolean)

/**
 * The weight of each account in the total of its own currency, by account id. Only accounts that count in the balance
 * take part (cents of different currencies never add up). In each currency the base is the sum of the positive
 * balances, so a zero balance weighs 0 and no share passes 100%; an account with a negative balance has no weight, and
 * with no positive balance in a currency nobody has one. Percents of each currency add up to exactly 100
 * ([roundedShares]).
 */
fun Ledger.accountShares(): Map<String, AccountShare> = accounts
    .filter { it.countsInBalance && balance(it.id) >= 0L }
    .groupBy { it.currency }
    .values
    .flatMap { sharesOf(it) }
    .toMap()

private fun Ledger.sharesOf(weighted: List<FinancialAccount>): List<Pair<String, AccountShare>> {
    val positives = weighted.map { balance(it.id) }
    val base = positives.sum()
    if (base <= 0L) return emptyList()
    val percents = roundedShares(positives)
    return weighted.mapIndexed { index, account ->
        account.id to AccountShare(
            fraction = positives[index].toFloat() / base,
            percent = percents[index],
            belowOnePercent = positives[index] > 0L && positives[index] * FULL_SHARE < base,
        )
    }
}

/**
 * How much the balance of [accountId] changes until the end of the month: the forecast minus today's balance. Null
 * when nothing is scheduled (a new account, a month without pending entries), when the account is archived or when it
 * does not exist, so a trend is never shown without entries behind it.
 */
fun Ledger.forecastChange(accountId: String): Long? {
    val account = accounts.firstOrNull { it.id == accountId } ?: return null
    if (account.isArchived) return null
    return (forecastBalance(accountId) - balance(accountId)).takeIf { it != 0L }
}

/** [forecastChange] of the total of the [currency] accounts that count in the balance; null when it does not change. */
fun Ledger.totalForecastChange(currency: String = principalCurrency): Long? =
    (totalForecast(currency = currency) - totalBalance(currency)).takeIf { it != 0L }
