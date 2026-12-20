package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.defaultCounterAccountId
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.rule.selectableForEntry
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import kotlinx.datetime.LocalDate
import kotlin.math.abs

internal class EntryFormFactory(private val defaultAccount: GetDefaultEntryAccountUseCase) {

    suspend fun create(
        key: TransactionEditNavKey,
        source: FinancialTransaction?,
        today: LocalDate,
        accounts: List<FinancialAccount>,
        categories: List<Category>,
        preferredAccountId: String?,
        series: TransactionSeries? = null,
    ): EntryForm = if (source == null) {
        newEntry(key, today, accounts, preferredAccountId)
    } else {
        fromStored(source, editing = key.transactionId != null, today, accounts, categories, series)
    }

    private suspend fun newEntry(
        key: TransactionEditNavKey,
        today: LocalDate,
        accounts: List<FinancialAccount>,
        preferredAccountId: String?,
    ): EntryForm {
        val selectable = accounts.selectableForEntry()
        val accountId = preferredAccountId?.takeIf { id -> selectable.any { it.id == id } } ?: defaultAccount()
        return EntryForm(
            type = when (key.kind) {
                TransactionEntryKind.INCOME -> TransactionType.INCOME
                TransactionEntryKind.TRANSFER -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            },
            date = today,
            accountId = accountId,
            counterAccountId = defaultCounterAccountId(accounts, accountId),
        )
    }

    private suspend fun fromStored(
        stored: FinancialTransaction,
        editing: Boolean,
        today: LocalDate,
        accounts: List<FinancialAccount>,
        categories: List<Category>,
        series: TransactionSeries?,
    ): EntryForm {
        val source = if (series == null) stored else stored.withSeriesValues(series)
        val selectable = accounts.selectableForEntry().map { it.id }.toSet()
        val transfer = source.type == TransactionType.TRANSFER
        fun usable(id: String?) = id?.takeIf { editing || it in selectable }
        val accountId = if (transfer) {
            usable(source.accountId)
        } else if (editing || source.accountId in selectable) {
            source.accountId
        } else {
            defaultAccount()
        }
        val adjustment = source.type == TransactionType.ADJUSTMENT
        val counterId = if (transfer) {
            usable(source.counterAccountId)
        } else if (adjustment) {
            null
        } else {
            source.counterAccountId?.takeIf { (editing || it in selectable) && it != accountId }
                ?: defaultCounterAccountId(accounts, accountId)
        }
        val categoryId = resolveCategory(source, categories)?.id
        val settled = !editing || source.settledOn != null || Ledger(accounts, listOf(source), today).isSettled(source)
        fun currencyOf(id: String?) = accounts.firstOrNull { it.id == id }?.currency
        val originEmptied = transfer && accountId == null
        val counterEmptied = transfer && counterId == null
        val originMoved = !originEmptied && currencyOf(source.accountId) != currencyOf(accountId)
        val counterMoved = originMoved ||
            (!counterEmptied && currencyOf(source.counterAccountId) != currencyOf(counterId))
        return EntryForm(
            type = source.type,
            amount = if (adjustment) {
                AmountInput.prefilled(source.amountCents)
            } else if (originMoved) {
                AmountInput()
            } else {
                AmountInput(magnitudeCents = abs(source.amountCents), prefilled = true)
            },
            description = source.description,
            date = if (editing) source.date else today,
            settled = settled,
            settledChoice = settled,
            accountId = accountId,
            counterAccountId = counterId,
            counterAmount = source.counterAmountCents?.takeUnless { counterMoved }
                ?.let { AmountInput(magnitudeCents = abs(it), prefilled = true) }
                ?: AmountInput(),
            expenseCategoryId = categoryId.takeIf { source.type == TransactionType.EXPENSE },
            incomeCategoryId = categoryId.takeIf { source.type == TransactionType.INCOME },
            excludedFromTotals = source.excludedFromTotals,
            dayOfMonth = (series?.dayOfMonth ?: source.date.day).toString(),
            emptiedOriginCurrency = currencyOf(source.accountId).takeIf { originEmptied },
            emptiedCounterCurrency = currencyOf(source.counterAccountId).takeIf { counterEmptied },
        )
    }
}

internal fun FinancialTransaction.withSeriesValues(series: TransactionSeries) = copy(
    description = series.description,
    accountId = series.accountId,
    categoryId = series.categoryId,
    excludedFromTotals = series.excludedFromTotals,
    amountCents = if (series.kind == SeriesKind.MONTHLY) series.amountCents else amountCents,
)
