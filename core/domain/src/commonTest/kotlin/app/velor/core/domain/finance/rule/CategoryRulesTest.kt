package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CategoryRulesTest : BaseTest() {

    private val categories = defaultCategories(FakeIdGenerator(), NOW) { it.key }

    @Test
    fun `GIVEN the default categories WHEN seeding THEN creates the 13 with ids derived from the key`() {
        assertEquals(13, categories.size)
        assertEquals("category-groceries", categories.first { it.systemKey == "groceries" }.id)
        assertEquals(13, categories.map { it.sigla }.toSet().size)
    }

    @Test
    fun `GIVEN an expense of a deleted category WHEN resolving THEN shows Outros of expenses`() {
        val resolved = resolveCategory(transaction("t", categoryId = "gone"), categories)

        assertEquals(DefaultCategory.OTHER_EXPENSE.key, resolved?.systemKey)
    }

    @Test
    fun `GIVEN an income of a deleted category WHEN resolving THEN shows Outros of income`() {
        val resolved = resolveCategory(
            transaction("t", TransactionType.INCOME, 1_000L, categoryId = "gone"),
            categories,
        )

        assertEquals(DefaultCategory.OTHER_INCOME.key, resolved?.systemKey)
    }

    @Test
    fun `GIVEN an existing category WHEN resolving THEN keeps it`() {
        val food = categories.first { it.systemKey == "food" }

        assertEquals(food, resolveCategory(transaction("t", categoryId = food.id), categories))
    }

    @Test
    fun `GIVEN a transfer or an adjustment WHEN resolving THEN there is no category`() {
        assertNull(resolveCategory(transaction("t", TransactionType.TRANSFER, counterAccountId = "b"), categories))
        assertNull(resolveCategory(transaction("t", TransactionType.ADJUSTMENT), categories))
    }

    @Test
    fun `GIVEN the default categories WHEN asking which are protected THEN only the two Outros`() {
        assertEquals(
            setOf("other_expense", "other_income"),
            categories.filter { it.isProtected }.mapNotNull { it.systemKey }.toSet(),
        )
    }

    @Test
    fun `GIVEN a name WHEN suggesting the sigla THEN uses the initials of two words or the first two letters`() {
        assertEquals("CM", suggestedSigla("Cartao de mercado"))
        assertEquals("PE", suggestedSigla("  pets "))
        assertEquals("S", suggestedSigla("s"))
        assertEquals("", suggestedSigla(" "))
    }

    @Test
    fun `GIVEN linking words and accents WHEN suggesting THEN linking words are skipped and accents dropped`() {
        assertEquals("BB", suggestedSigla("Banco do Brasil"))
        assertEquals("CM", suggestedSigla("Cartão de mercado"))
        assertEquals("NU", suggestedSigla("Nubank"))
        assertEquals("C6", suggestedSigla("C6"))
        assertEquals("AG", suggestedSigla("Água"))
        assertEquals("BA", suggestedSigla("Banco de"))
        assertEquals("DE", suggestedSigla("de"))
        assertEquals("BS", suggestedSigla("Bank of Sao Paulo"))
    }

    @Test
    fun `GIVEN a suggestion already in use WHEN suggesting THEN the first letter pairs with the next free letter`() {
        assertEquals("IN", suggestedSigla("Inter", takenSiglas = listOf("XX")))
        assertEquals("IT", suggestedSigla("Inter", takenSiglas = listOf("in")))
        assertEquals("IE", suggestedSigla("Inter", takenSiglas = listOf("IN", "IT")))
        assertEquals("IN", suggestedSigla("Inter", takenSiglas = listOf("IN", "IT", "IE", "IR")))
        assertEquals("BA", suggestedSigla("Banco do Brasil", takenSiglas = listOf("BB")))
    }

    @Test
    fun `GIVEN a name that starts with an emoji WHEN suggesting THEN only letters and digits are used`() {
        assertEquals("PE", suggestedSigla("\uD83D\uDC36 Pets"))
        assertEquals("PE", suggestedSigla("\uD83D\uDC36Pets"))
        assertEquals("PC", suggestedSigla("\uD83D\uDC36 Pet Care"))
        assertEquals("", suggestedSigla("\uD83D\uDC36"))
    }

    @Test
    fun `GIVEN a series and simple entries WHEN counting category uses THEN the series counts once per category`() {
        val entries = listOf(
            transaction("1", categoryId = "food"),
            transaction("2", categoryId = "food"),
            transaction("s1", categoryId = "phone", seriesId = "s"),
            transaction("s2", categoryId = "phone", seriesId = "s"),
            transaction("s3", categoryId = "food", seriesId = "s"),
            transaction("t", TransactionType.TRANSFER, counterAccountId = "b"),
        )

        assertEquals(mapOf("food" to 3, "phone" to 1), categoryUseCounts(entries))
        assertEquals(emptyMap(), categoryUseCounts(emptyList()))
    }
}
