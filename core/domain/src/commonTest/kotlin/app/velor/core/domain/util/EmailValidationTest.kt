package app.velor.core.domain.util

import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmailValidationTest : BaseTest() {

    @Test
    fun `GIVEN well formed addresses WHEN validating the email THEN accepts them even with outer spaces`() {
        assertTrue("a@b.co".isValidEmail())
        assertTrue("  first.last+tag@mail.example.com ".isValidEmail())
    }

    @Test
    fun `GIVEN malformed addresses WHEN validating the email THEN rejects them`() {
        listOf("", "plain", "a@b", "@b.co", "a@.co", "a b@c.de", "a@@b.co", "a@b c.de").forEach {
            assertFalse(it.isValidEmail(), it)
        }
    }

    @Test
    fun `GIVEN display names WHEN validating THEN needs at least two characters after trimming`() {
        assertTrue("Jo".isValidDisplayName())
        assertTrue("  Jo ".isValidDisplayName())
        assertFalse("J".isValidDisplayName())
        assertFalse("  J  ".isValidDisplayName())
        assertFalse("".isValidDisplayName())
    }
}
