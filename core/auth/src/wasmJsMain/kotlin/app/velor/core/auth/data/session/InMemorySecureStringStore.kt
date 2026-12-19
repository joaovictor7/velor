package app.velor.core.auth.data.session

internal class InMemorySecureStringStore : SecureStringStore {
    private var value: String? = null

    override val isPersistent = false

    override suspend fun get() = value

    override suspend fun put(value: String) {
        this.value = value
    }

    override suspend fun remove() {
        value = null
    }
}
