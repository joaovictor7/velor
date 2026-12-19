package app.velor.core.domain.repository

import app.velor.core.domain.model.auth.Account

/** Every failing operation throws an [app.velor.core.domain.model.auth.AuthError]. */
interface AccountRepository {

    /** Creates or updates the account on the server and returns it. */
    suspend fun syncAccount(): Account

    /** Changes the display name and publishes it in the signed-in user. */
    suspend fun updateDisplayName(displayName: String)

    /**
     * Asks for a link to confirm [newEmail]; the address only changes after the link is opened, and the answer is the
     * same whether or not the address is available.
     */
    suspend fun changeEmail(newEmail: String, currentPassword: String)

    /**
     * Changes the password and replaces the session tokens at once. A refusal made with the old token while this
     * runs never ends the new session. Throws `PasswordChangedSignInRequired` after clearing the session when the
     * password changed but no new session came back.
     */
    suspend fun changePassword(currentPassword: String, newPassword: String)

    /** Deletes the account on the server; [currentPassword] is required only for accounts with a password. */
    suspend fun deleteAccount(currentPassword: String?)
}
