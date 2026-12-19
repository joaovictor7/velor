package app.velor.core.security.provider

import javax.crypto.SecretKey

internal interface KeyVault {
    /** Throws when the answer is not certain, so a failure is never read as "absent". */
    fun contains(alias: String): Boolean

    fun get(alias: String): SecretKey

    fun create(alias: String): SecretKey
}

/** Decrypting never creates a key; encrypting creates one only when the vault certainly has none. */
internal class SecretKeyProvider(private val vault: KeyVault, private val alias: String) {

    @Volatile
    private var cached: SecretKey? = null

    fun forEncrypt(): SecretKey = cached ?: synchronized(this) {
        cached ?: (if (vault.contains(alias)) vault.get(alias) else vault.create(alias)).also { cached = it }
    }

    fun forDecrypt(): SecretKey = cached ?: synchronized(this) {
        cached ?: (if (vault.contains(alias)) vault.get(alias) else throw CipherKeyMissingException())
            .also { cached = it }
    }
}
