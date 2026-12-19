package app.velor.core.domain.model.auth

data class AccountNotices(
    val pendingEmailChange: PendingEmailChange? = null,
    val passwordChanged: Boolean = false,
) {
    override fun toString() = "AccountNotices"
}

class PendingEmailChange(val userId: String, val newEmail: String) {
    override fun toString() = "PendingEmailChange"
}
