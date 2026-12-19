package app.velor.core.security.provider

import java.security.KeyStoreException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class SecretKeyProviderTest {

    private class FakeVault : KeyVault {
        val keys = mutableMapOf<String, SecretKey>()
        var failContains: Exception? = null
        var failGet: Exception? = null
        var created = 0

        override fun contains(alias: String): Boolean {
            failContains?.let { throw it }
            return alias in keys
        }

        override fun get(alias: String): SecretKey {
            failGet?.let { throw it }
            return keys.getValue(alias)
        }

        override fun create(alias: String): SecretKey {
            created++
            return SecretKeySpec(ByteArray(16) { created.toByte() }, "AES").also { keys[alias] = it }
        }
    }

    private val vault = FakeVault()

    @Test
    fun `GIVEN no key WHEN encrypting THEN one is created once and reused`() {
        val provider = SecretKeyProvider(vault, "alias")

        val first = provider.forEncrypt()

        assertSame(first, provider.forEncrypt())
        assertEquals(1, vault.created)
    }

    @Test
    fun `GIVEN no key WHEN decrypting THEN it fails as missing and never creates one`() {
        assertFailsWith<CipherKeyMissingException> { SecretKeyProvider(vault, "alias").forDecrypt() }
        assertEquals(0, vault.created)
    }

    @Test
    fun `GIVEN a keystore that cannot answer WHEN encrypting or decrypting THEN no key is created`() {
        vault.failContains = KeyStoreException("busy")
        val provider = SecretKeyProvider(vault, "alias")

        assertFailsWith<KeyStoreException> { provider.forEncrypt() }
        assertFailsWith<KeyStoreException> { provider.forDecrypt() }
        assertEquals(0, vault.created)
    }

    @Test
    fun `GIVEN an existing key that fails to load WHEN encrypting THEN it is not replaced`() {
        SecretKeyProvider(vault, "alias").forEncrypt()
        vault.failGet = KeyStoreException("busy")

        assertFailsWith<KeyStoreException> { SecretKeyProvider(vault, "alias").forEncrypt() }
        assertEquals(1, vault.created)
    }

    @Test
    fun `GIVEN a key WHEN another alias asks THEN each alias has its own key`() {
        val session = SecretKeyProvider(vault, "session").forEncrypt()
        val database = SecretKeyProvider(vault, "database").forEncrypt()

        assertEquals(2, vault.created)
        assertEquals(false, session.encoded.contentEquals(database.encoded))
    }
}
