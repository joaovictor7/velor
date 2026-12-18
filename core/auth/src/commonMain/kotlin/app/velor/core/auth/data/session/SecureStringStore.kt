package app.velor.core.auth.data.session

internal interface SecureStringStore {
    val isPersistent: Boolean

    suspend fun get(): String?

    suspend fun put(value: String)

    suspend fun remove()
}
