package app.velor.core.auth.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GoogleNonceGeneratorTest {

    @Test
    fun `GIVEN a known nonce WHEN hashing THEN it is the lowercase hex of the SHA-256 of its UTF-8 bytes`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            GoogleNonceGenerator.of("abc").hashed,
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            GoogleNonceGenerator.of("").hashed,
        )
    }

    @Test
    fun `GIVEN a nonce with accents WHEN hashing THEN the UTF-8 bytes are hashed`() {
        assertEquals(
            "0664077f33cc3ebbaa4bbdacac0eb70e740983080f01dce29929e73b7785a7ad",
            GoogleNonceGenerator.of("a\u00e7\u00e3o").hashed,
        )
    }

    @Test
    fun `GIVEN a generated nonce WHEN reading it THEN the raw value is long hex and the hash matches it`() {
        val nonce = GoogleNonceGenerator().generate()

        assertEquals(64, nonce.raw.length)
        assertTrue(nonce.raw.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(GoogleNonceGenerator.of(nonce.raw).hashed, nonce.hashed)
        assertEquals(64, nonce.hashed.length)
        assertEquals(nonce.hashed.lowercase(), nonce.hashed)
    }

    @Test
    fun `GIVEN two attempts WHEN generating THEN the nonces differ`() {
        val generator = GoogleNonceGenerator()

        val nonces = List(20) { generator.generate().raw }

        assertEquals(nonces.size, nonces.toSet().size)
        assertNotEquals(nonces.first(), nonces.last())
    }

    @Test
    fun `GIVEN a nonce WHEN printing it THEN the value is not shown`() {
        val nonce = GoogleNonceGenerator.of("secret-value")

        assertTrue("secret-value" !in nonce.toString())
        assertTrue(nonce.hashed !in nonce.toString())
    }
}
