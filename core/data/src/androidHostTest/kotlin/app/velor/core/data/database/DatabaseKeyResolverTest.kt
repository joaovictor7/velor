package app.velor.core.data.database

import app.velor.core.security.provider.CipherKeyMissingException
import app.velor.core.security.provider.CipherProvider
import java.io.IOException
import javax.crypto.AEADBadTagException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DatabaseKeyResolverTest {

    private class FakeStore : KeyBlobStore {
        val values = linkedMapOf<String, String>()
        val memory = linkedMapOf<String, String>()
        var accepts = true
        var puts = 0

        override fun get(name: String) = memory[name]

        override fun put(name: String, value: String): Boolean {
            puts++
            memory[name] = value
            if (accepts) values[name] = value
            return accepts
        }

        override fun remove(name: String): Boolean {
            values.remove(name)
            memory.remove(name)
            return true
        }

        override fun names(): Set<String> = memory.keys.toSet()
    }

    private class FakeCipher(private val store: FakeStore) : CipherProvider {
        var decryptFailure: Exception? = null

        override fun encrypt(decryptedData: String): String = "enc:$decryptedData"

        override fun decrypt(encryptedData: String): String {
            decryptFailure?.takeIf { encryptedData in store.memory.values.take(1) }?.let { throw it }
            return encryptedData.removePrefix("enc:")
        }
    }

    private val store = FakeStore()
    private val cipher = FakeCipher(store)
    private val random = ByteArray(32) { it.toByte() }
    private val resolver = DatabaseKeyResolver(store, cipher) { random.copyOf() }

    @Test
    fun `GIVEN no file and no key WHEN resolving THEN a 32 byte key is stored encrypted and confirmed`() {
        val result = resolver.resolve("user", fileExists = false)

        assertContentEquals(random, assertIs<KeyResolution.Found>(result).key)
        assertEquals(1, store.values.size)
        assertFalse(store.values.values.single().contains(random.joinToString("")))
        assertTrue(store.values.values.single().startsWith("enc:"))
    }

    @Test
    fun `GIVEN the store does not confirm the write WHEN creating a key THEN no key is handed out`() {
        store.accepts = false

        assertIs<KeyResolution.Failed>(resolver.resolve("user", fileExists = false))
    }

    @Test
    fun `GIVEN a write that stayed only in memory WHEN retrying THEN no key is handed out until it is on disk`() {
        store.accepts = false
        assertIs<KeyResolution.Failed>(resolver.resolve("user", fileExists = false))

        assertIs<KeyResolution.Failed>(resolver.resolve("user", fileExists = false))
        assertTrue(store.values.isEmpty())

        store.accepts = true
        assertContentEquals(random, assertIs<KeyResolution.Found>(resolver.resolve("user", fileExists = false)).key)
        assertEquals(1, store.values.size)
    }

    @Test
    fun `GIVEN a key that the keystore certainly no longer has WHEN a file exists THEN it is unreadable`() {
        resolver.resolve("user", fileExists = false)
        cipher.decryptFailure = CipherKeyMissingException()

        assertIs<KeyResolution.Unreadable>(resolver.resolve("user", fileExists = true))
    }

    @Test
    fun `GIVEN a stored key WHEN resolving again THEN the same key is returned without writing`() {
        resolver.resolve("user", fileExists = false)
        val writes = store.puts

        val again = resolver.resolve("user", fileExists = true)

        assertContentEquals(random, assertIs<KeyResolution.Found>(again).key)
        assertEquals(writes, store.puts)
    }

    @Test
    fun `GIVEN a file and no key WHEN resolving THEN it is unreadable and no new key is created`() {
        val result = resolver.resolve("user", fileExists = true)

        assertIs<KeyResolution.Unreadable>(result)
        assertTrue(store.values.isEmpty())
    }

    @Test
    fun `GIVEN a file and a key that no longer decrypts WHEN resolving THEN it is unreadable and the key is kept`() {
        resolver.resolve("user", fileExists = false)
        val stored = store.values.toMap()
        cipher.decryptFailure = AEADBadTagException()

        val result = resolver.resolve("user", fileExists = true)

        assertIs<KeyResolution.Unreadable>(result)
        assertEquals(stored, store.values)
    }

    @Test
    fun `GIVEN a keystore failure that may pass WHEN resolving THEN it fails without treating the key as lost`() {
        resolver.resolve("user", fileExists = false)
        val stored = store.values.toMap()
        cipher.decryptFailure = IOException("keystore busy")

        assertIs<KeyResolution.Failed>(resolver.resolve("user", fileExists = true))
        assertIs<KeyResolution.Failed>(resolver.resolve("user", fileExists = false))
        assertEquals(stored, store.values)
    }

    @Test
    fun `GIVEN a lost key and no file WHEN resolving THEN the old entry is kept aside and a new key is created`() {
        resolver.resolve("user", fileExists = false)
        val (name, oldValue) = store.values.entries.single().toPair()
        cipher.decryptFailure = AEADBadTagException()
        val newKey = ByteArray(32) { 7 }

        val result = DatabaseKeyResolver(store, cipher) { newKey }.resolve("user", fileExists = false)

        assertContentEquals(newKey, assertIs<KeyResolution.Found>(result).key)
        assertEquals(oldValue, store.values.entries.single { it.key.startsWith("$name.unreadable-") }.value)
    }

    @Test
    fun `GIVEN a key WHEN archiving it THEN it moves to a preserved name and the next resolve creates a new key`() {
        resolver.resolve("user", fileExists = false)
        val old = store.values.values.single()

        assertTrue(resolver.archive("user", "123"))

        assertEquals(listOf(old), store.values.values.toList())
        assertTrue(store.values.keys.single().endsWith(".unreadable-123"))
        assertContentEquals(random, assertIs<KeyResolution.Found>(resolver.resolve("user", fileExists = false)).key)
        assertEquals(2, store.values.size)
    }

    @Test
    fun `GIVEN archived keys of two users WHEN deleting one THEN its current and archived keys go and the other stays`() {
        resolver.resolve("user", fileExists = false)
        resolver.archive("user", "1")
        resolver.resolve("user", fileExists = false)
        resolver.archive("user", "2")
        resolver.resolve("user", fileExists = false)
        resolver.resolve("other", fileExists = false)
        resolver.archive("other", "1")
        resolver.resolve("other", fileExists = false)
        assertEquals(5, store.memory.size)

        assertTrue(resolver.delete("user"))

        assertEquals(2, store.memory.size)
        assertIs<KeyResolution.Found>(resolver.resolve("other", fileExists = true))
        assertIs<KeyResolution.Unreadable>(resolver.resolve("user", fileExists = true))
    }
}
