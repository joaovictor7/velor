package app.velor.core.domain.model.auth

data class AccountNotices(
    val pendingEmailChange: PendingEmailChange? = null,
    val passwordChanged: Boolean = false,
    val passwordMaybeChanged: Boolean = false,
    val accountGone: Boolean = false,
    val unsentChanges: Int = 0,
    val deletions: List<DeletionRequest> = emptyList(),
) {
    fun deletionOf(userId: String): DeletionRequest? = deletions.firstOrNull { it.userId == userId }

    override fun toString() = "AccountNotices"
}

class PendingEmailChange(val userId: String, val newEmail: String) {
    override fun toString() = "PendingEmailChange"
}

class DeletionRequest(val userId: String, val stage: DeletionStage) {
    override fun toString() = "DeletionRequest"
}

enum class DeletionStage { InFlight, Uncertain, Confirmed }
