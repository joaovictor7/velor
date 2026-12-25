package app.velor.core.auth.data.session

internal class DiscardingSecureStringStore : SecureStringStore {
    override val isPersistent = false

    override suspend fun get(): String? = null

    override suspend fun put(value: String) = Unit

    override suspend fun remove() = Unit
}
