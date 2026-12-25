package app.velor.core.auth.data.session

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow

/** Storage shared by the tabs of one browser, which also share the session cookie; only the Web has one. */
internal interface TabSharedStore {
    /** Emits when another tab changes the storage. */
    val changes: Flow<Unit>

    fun get(key: String): String?

    fun put(key: String, value: String?)
}

internal class TabSession(private val store: TabSharedStore) {

    private var loginId: String? = null

    val changes: Flow<Unit> get() = store.changes

    var signOutPending: Boolean
        get() = store.get(SIGN_OUT_PENDING_KEY) != null
        set(value) = store.put(SIGN_OUT_PENDING_KEY, "true".takeIf { value })

    fun follow() {
        loginId = store.get(LOGIN_KEY)
    }

    fun signedIn() {
        signOutPending = false
        renewLogin()
    }

    fun signedOut() = renewLogin()

    fun changedElsewhere() = store.get(LOGIN_KEY) != loginId

    private fun renewLogin() {
        val id = Uuid.random().toString()
        loginId = id
        store.put(LOGIN_KEY, id)
    }

    private companion object {
        const val LOGIN_KEY = "velor_login"
        const val SIGN_OUT_PENDING_KEY = "velor_sign_out_pending"
    }
}
