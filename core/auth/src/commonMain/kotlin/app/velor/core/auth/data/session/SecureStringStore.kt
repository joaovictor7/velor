package app.velor.core.auth.data.session

internal interface SecureStringStore {
    val isPersistent: Boolean

    fun get(): String?

    fun put(value: String)

    fun remove()
}
