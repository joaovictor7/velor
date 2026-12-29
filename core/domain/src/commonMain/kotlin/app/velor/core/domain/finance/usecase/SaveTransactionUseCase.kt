package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.mergeTagIds
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.counterAmountError
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.isSimpleEntry
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.rule.signedEntryAmount
import kotlinx.coroutines.flow.first

class SaveTransactionUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
    private val tags: TagRepository,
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
        val tagIds = keptTagIds(draft, stored)
        val base = FinancialTransaction(
            id = draft.id,
            type = draft.type,
            amountCents = signedEntryAmount(draft.type, draft.amountMagnitudeCents),
            date = draft.date,
            settled = draft.settled,
            accountId = draft.accountId,
            counterAccountId = counterId,
            counterAmountCents = draft.counterAmountMagnitudeCents,
            categoryId = categoryId,
            tagIds = tagIds,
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

    private suspend fun keptTagIds(draft: TransactionDraft, stored: FinancialTransaction?): List<String> {
        val storedIds = stored?.tagIds.orEmpty()
        val hidden = tags.hiddenAmong(draft.tagIds + storedIds)
        val taggable = draft.type.entryCategoryFlow() != null
        return mergeTagIds(draft.tagIds, storedIds.takeIf { taggable }.orEmpty(), hidden)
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
