package app.velor.core.auth.util

import app.velor.core.domain.model.auth.GoogleNonce
import okio.ByteString.Companion.encodeUtf8
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class GoogleNonceGenerator {

    /** One fresh nonce per attempt: 244 random bits from the platform's secure random source. */
    @OptIn(ExperimentalUuidApi::class)
    fun generate(): GoogleNonce = of(Uuid.random().toHexString() + Uuid.random().toHexString())

    companion object {

        /** Google receives the lowercase hexadecimal SHA-256 of the UTF-8 bytes of [raw]. */
        fun of(raw: String): GoogleNonce = GoogleNonce(raw = raw, hashed = raw.encodeUtf8().sha256().hex())
    }
}
