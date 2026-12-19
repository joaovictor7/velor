package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CategoryRulesTest : BaseTest() {

    private val categories = defaultCategories(FakeIdGenerator(), NOW) { it.key }

    private fun category(id: String, sigla: String, flow: CategoryFlow = CategoryFlow.EXPENSE) =
        Category(id, "Name", sigla, flow, createdAt = NOW, updatedAt = NOW)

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
    fun `GIVEN a sigla used by a category of the other flow WHEN checking conflict THEN it conflicts regardless of case`() {
        val list = listOf(category("1", "AB", CategoryFlow.INCOME))

        assertTrue(hasSiglaConflict(" ab ", list))
        assertFalse(hasSiglaConflict("AB", list, ignoreId = "1"))
        assertFalse(hasSiglaConflict("CD", list))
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
}
