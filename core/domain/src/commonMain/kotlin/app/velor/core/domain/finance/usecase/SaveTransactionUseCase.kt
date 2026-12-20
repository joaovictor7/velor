package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.counterAmountError
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.isSimpleEntry
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.rule.settledOnForEntry
import app.velor.core.domain.finance.rule.signedEntryAmount
import kotlinx.coroutines.flow.first

/**
 * Creates the simple transaction of the draft, or updates the stored one when the draft is not
 * [TransactionDraft.creating], in a single write. The sign comes from the type, the entry always takes the currency of
 * its account (the origin one in a transfer) and the payment date follows [settledOnForEntry]. A transfer between
 * accounts of different currencies needs the destination amount, and one between accounts of the same currency
 * cannot have it ([FinanceError.MissingCounterAmount], [FinanceError.InvalidCounterAmount],
 * [FinanceError.UnexpectedCounterAmount]). When the stored category was deleted and the draft still
 * carries the "Outros" the screen showed in its place, the original category id is kept, so a restored category shows
 * again. Returns the validation error without writing anything when the entry is invalid,
 * [FinanceError.AccountNotFound] for a missing account or an archived one that the stored entry did not already use
 * (either of its two accounts), [FinanceError.CategoryNotFound] for a missing category or one of the other flow,
 * [FinanceError.FutureSettlement] for a paid entry dated in the future, [FinanceError.TransactionNotFound] when editing
 * one that is gone and [FinanceError.NotEditableTransaction] for installments, repetitions and adjustments.
 */
class SaveTransactionUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(draft: TransactionDraft): FinanceResult<SavedTransaction> {
        val stored = if (draft.creating) {
            null
        } else {
            transactions.get(draft.id) ?: return FinanceError.TransactionNotFound.failure()
        }
        val notEditable = (stored != null && !stored.isSimpleEntry()) || draft.type == TransactionType.ADJUSTMENT
        if (notEditable) return FinanceError.NotEditableTransaction.failure()
        val storedAccountIds = setOfNotNull(stored?.accountId, stored?.counterAccountId)
        val account = usableAccount(draft.accountId, storedAccountIds) ?: return FinanceError.AccountNotFound.failure()
        val counterId = draft.counterAccountId.takeIf { draft.type == TransactionType.TRANSFER }
        val counterAccount = counterId?.let { usableAccount(it, storedAccountIds) }
        if (counterId != null && counterAccount == null) return FinanceError.AccountNotFound.failure()
        val flow = draft.type.entryCategoryFlow()
        val keptCategoryId = deletedCategoryShownAsOthers(draft, stored)
        val categoryId = keptCategoryId ?: draft.categoryId.takeIf { flow != null }
        if (keptCategoryId == null && categoryId != null && categories.get(categoryId)?.flow != flow) {
            return FinanceError.CategoryNotFound.failure()
        }
        val today = clock.today()
        if (draft.settled && !canSettleEntry(draft.date, today)) return FinanceError.FutureSettlement.failure()
        val now = clock.now()
        val base = FinancialTransaction(
            id = draft.id,
            type = draft.type,
            amountCents = signedEntryAmount(draft.type, draft.amountMagnitudeCents),
            date = draft.date,
            settledOn = settledOnForEntry(draft.settled, draft.date, today, stored),
            accountId = draft.accountId,
            counterAccountId = counterId,
            counterAmountCents = draft.counterAmountMagnitudeCents,
            categoryId = categoryId,
            currency = account.currency,
            description = draft.description,
            excludedFromTotals = draft.excludedFromTotals,
            autoSettle = stored?.autoSettle ?: true,
            createdAt = stored?.createdAt ?: now,
            updatedAt = now,
        )
        base.counterAmountError(account, counterAccount)?.let { return it.failure() }
        return when (val validated = base.validated()) {
            is FinanceResult.Failure -> validated
            is FinanceResult.Success -> {
                transactions.upsert(validated.value)
                FinanceResult.Success(SavedTransaction(validated.value, stored))
            }
        }
    }

    private suspend fun deletedCategoryShownAsOthers(draft: TransactionDraft, stored: FinancialTransaction?): String? {
        val storedCategoryId = stored?.categoryId ?: return null
        val shown = draft.categoryId ?: return null
        if (shown == storedCategoryId || categories.get(storedCategoryId) != null) return null
        return storedCategoryId.takeIf { resolveCategory(stored, categories.observeAll().first())?.id == shown }
    }

    private suspend fun usableAccount(accountId: String, storedAccountIds: Set<String>): FinancialAccount? =
        accounts.get(accountId)?.takeIf { !it.isArchived || accountId in storedAccountIds }
}
