package app.velor.core.auth.data.repository

import app.velor.core.auth.data.session.SessionStorage
import app.velor.core.domain.repository.KeepSignedInRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class KeepSignedInRepositoryImpl(sessionStorage: SessionStorage) : KeepSignedInRepository {

    override val isAvailable = !sessionStorage.persistsRefreshToken

    private val _keepSignedIn = MutableStateFlow(false)
    override val keepSignedIn = _keepSignedIn.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    override val isLocked = _isLocked.asStateFlow()

    private var runningSignIns = 0

    override fun setKeepSignedIn(keep: Boolean) {
        if (!_isLocked.value) _keepSignedIn.value = keep && isAvailable
    }

    /** Runs a sign-in with the current choice, which cannot change until every running one has ended. */
    suspend fun <T> withLockedChoice(signIn: suspend (keepSignedIn: Boolean) -> T): T {
        if (!isAvailable) return signIn(false)
        runningSignIns++
        _isLocked.value = true
        try {
            return signIn(_keepSignedIn.value)
        } finally {
            runningSignIns--
            _isLocked.value = runningSignIns > 0
        }
    }

    fun uncheck() {
        _keepSignedIn.value = false
    }
}
