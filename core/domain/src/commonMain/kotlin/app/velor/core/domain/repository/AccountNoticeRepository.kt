package app.velor.core.domain.repository

import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.PendingEmailChange

/**
 * What the sign-in screen explains after the session ended on its own, kept protected like the session. A failure to
 * read or write is never thrown: reading returns empty notices and writing does nothing.
 */
interface AccountNoticeRepository {
    suspend fun get(): AccountNotices

    suspend fun savePendingEmailChange(change: PendingEmailChange)

    suspend fun clearPendingEmailChange()

    suspend fun markPasswordChanged()

    suspend fun clearPasswordChanged()

    suspend fun clear()
}
