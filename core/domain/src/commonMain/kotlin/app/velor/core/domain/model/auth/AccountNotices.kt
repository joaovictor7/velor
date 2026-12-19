package app.velor.core.domain.model.auth

data class AccountNotices(
    val pendingEmailChange: PendingEmailChange? = null,
    val passwordChanged: Boolean = false,
    val passwordMaybeChanged: Boolean = false,
    val accountGone: Boolean = false,
    val deletion: DeletionRequest? = null,
) {
    override fun toString() = "AccountNotices"
}

class PendingEmailChange(val userId: String, val newEmail: String) {
    override fun toString() = "PendingEmailChange"
}

class DeletionRequest(val userId: String, val stage: DeletionStage) {
    override fun toString() = "DeletionRequest"
}

enum class DeletionStage { InFlight, Uncertain, Confirmed }
