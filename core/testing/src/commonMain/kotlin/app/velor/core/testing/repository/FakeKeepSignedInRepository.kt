package app.velor.core.testing.repository

import app.velor.core.domain.repository.KeepSignedInRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeKeepSignedInRepository(override val isAvailable: Boolean = false) : KeepSignedInRepository {

    private val state = MutableStateFlow(false)
    override val keepSignedIn = state.asStateFlow()

    private val locked = MutableStateFlow(false)
    override val isLocked = locked.asStateFlow()

    override fun setKeepSignedIn(keep: Boolean) {
        if (!locked.value) state.value = keep && isAvailable
    }

    fun setLocked(value: Boolean) {
        locked.value = value
    }
}
