package app.velor.core.domain.model.auth

class GoogleNonce(val raw: String, val hashed: String) {
    override fun toString() = "GoogleNonce"
}
