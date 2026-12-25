package app.velor.feature.settings.presentation.model

import app.velor.core.domain.finance.usecase.SyncOutcome

internal enum class SignOutBlock { Offline, EmailNotVerified }

internal enum class SignOutError { UpdateRequired, RateLimited, Session, InvalidItems, Server }

internal data class SignOutPrompt(
    val pending: Int,
    val block: SignOutBlock? = null,
    val syncing: Boolean = false,
    val error: SignOutError? = null,
    val refusedOnly: Boolean = false,
)

internal sealed interface SignOutSyncResult {
    data object Done : SignOutSyncResult

    data class Blocked(val block: SignOutBlock) : SignOutSyncResult

    data class Failed(val error: SignOutError) : SignOutSyncResult
}

internal fun SyncOutcome.toSignOutResult(): SignOutSyncResult = when (this) {
    is SyncOutcome.Completed ->
        if (rejected.isEmpty()) SignOutSyncResult.Done else SignOutSyncResult.Failed(SignOutError.InvalidItems)
    SyncOutcome.Offline -> SignOutSyncResult.Blocked(SignOutBlock.Offline)
    SyncOutcome.EmailNotVerified -> SignOutSyncResult.Blocked(SignOutBlock.EmailNotVerified)
    SyncOutcome.UpdateRequired -> SignOutSyncResult.Failed(SignOutError.UpdateRequired)
    is SyncOutcome.RateLimited -> SignOutSyncResult.Failed(SignOutError.RateLimited)
    SyncOutcome.SessionInvalid -> SignOutSyncResult.Failed(SignOutError.Session)
    SyncOutcome.ServerError, SyncOutcome.StorageUnavailable, SyncOutcome.OwnerChanged, SyncOutcome.Interrupted ->
        SignOutSyncResult.Failed(SignOutError.Server)
}
