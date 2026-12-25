@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.auth.data.session

import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

internal class LocalStorageTabStore : TabSharedStore {

    private val mutableChanges =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val changes = mutableChanges.asSharedFlow()

    init {
        listenToStorage { mutableChanges.tryEmit(Unit) }
    }

    override fun get(key: String): String? = runCatching { readItem(key) }.getOrNull()

    override fun put(key: String, value: String?) {
        runCatching { if (value == null) removeItem(key) else writeItem(key, value) }
    }
}

private fun readItem(key: String): String? = js("window.localStorage.getItem(key)")

private fun writeItem(key: String, value: String): Unit = js("window.localStorage.setItem(key, value)")

private fun removeItem(key: String): Unit = js("window.localStorage.removeItem(key)")

private fun listenToStorage(onChange: () -> Unit): Unit = js("window.addEventListener('storage', () => onChange())")
