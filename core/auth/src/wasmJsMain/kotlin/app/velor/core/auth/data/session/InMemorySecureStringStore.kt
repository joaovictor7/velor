package app.velor.core.auth.data.session

internal class InMemorySecureStringStore : SecureStringStore {
    private var value: String? = null

    override val isPersistent = false

    override fun get() = value

    override fun put(value: String) {
        this.value = value
    }

    override fun remove() {
        value = null
    }
}
