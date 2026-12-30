package app.velor.core.data.alert

import android.content.Context

internal class AlertStore(context: Context) {

    private val preferences = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)

    fun <T> locked(block: () -> T): T = synchronized(lock, block)

    fun read(): Map<String, Int> = preferences.all
        .mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }
        .toMap()

    fun save(keys: List<String>, bootCount: Int) {
        val editor = preferences.edit().clear()
        keys.forEach { editor.putInt(it, bootCount) }
        editor.commit()
    }

    fun consume(key: String): Boolean = locked {
        val pending = preferences.contains(key)
        if (pending) preferences.edit().remove(key).commit()
        pending
    }

    private companion object {
        const val STORE_NAME = "velor_scheduled_alerts"
        val lock = Any()
    }
}
