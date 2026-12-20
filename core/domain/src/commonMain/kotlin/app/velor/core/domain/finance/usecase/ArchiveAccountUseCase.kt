package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository

/**
 * Archives the account, or brings it back when it is archived, and hands back how to revert it: the undo restores the
 * archive mark the account had, on whatever the account is by then. An account that does not exist is
 * [Outcome.NotFound]. Failures reading or writing are thrown.
 */
class ArchiveAccountUseCase(
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(accountId: String): Outcome {
        val stored = accounts.get(accountId) ?: return Outcome.NotFound
        val archive = !stored.isArchived
        val now = clock.now()
        accounts.upsert(stored.copy(archivedAt = if (archive) now else null, updatedAt = now))
        val undo: suspend () -> Unit = {
            accounts.get(accountId)?.let { current ->
                accounts.upsert(current.copy(archivedAt = stored.archivedAt, updatedAt = clock.now()))
            }
        }
        return if (archive) Outcome.Archived(undo) else Outcome.Unarchived(undo)
    }

    sealed interface Outcome {
        data object NotFound : Outcome
        class Archived(val undo: suspend () -> Unit) : Outcome
        class Unarchived(val undo: suspend () -> Unit) : Outcome
    }
}
