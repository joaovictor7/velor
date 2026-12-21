package app.velor.feature.transactions.domain.quickentry

import app.velor.core.designsystem.component.textfield.capitalizeFirst
import app.velor.core.domain.finance.model.DefaultCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuickEntrySuggestionsTest {

    private val groceries = DefaultCategory.GROCERIES.key

    private fun texts(text: String, context: QuickEntryContext = qeContext()) =
        suggestQuickEntry(text, context).map { it.text }

    @Test
    fun `GIVEN a short prefix of a date word WHEN suggesting THEN the date word comes`() {
        assertEquals(listOf("ontem"), texts("mercado ont"))
        assertTrue("segunda" in texts("mercado seg"))
        assertEquals(QuickSuggestionKind.Date, suggestQuickEntry("ont", qeContext()).single().kind)
    }

    @Test
    fun `GIVEN one letter or a finished word or a trailing space WHEN suggesting THEN nothing comes`() {
        assertEquals(emptyList(), texts("mercado o"))
        assertEquals(emptyList(), texts("mercado ontem"))
        assertEquals(emptyList(), texts("mercado ont "))
        assertEquals(emptyList(), texts(""))
        assertEquals(emptyList(), texts("mercado 16"))
    }

    @Test
    fun `GIVEN a prefix without accent WHEN suggesting THEN accented words match`() {
        val context = qeContext(transactions = listOf(qeTransaction("t1", "Café da manhã", groceries)))
        assertEquals(listOf("Café"), texts("caf", context))
        assertTrue("terça" in texts("ter"))
    }

    @Test
    fun `GIVEN accounts and categories WHEN suggesting THEN their names come`() {
        assertEquals(QuickSuggestionKind.Account, suggestQuickEntry("nub", qeContext()).single().kind)
        assertEquals(listOf("Supermercado"), texts("supe"))
    }

    @Test
    fun `GIVEN past descriptions WHEN suggesting THEN the most recent use comes first`() {
        val context = qeContext(
            transactions = listOf(
                qeTransaction("t1", "Padaria", groceries, updatedAtSeconds = 10),
                qeTransaction("t2", "Pastel", groceries, updatedAtSeconds = 20),
            ),
        )
        assertEquals(listOf("Pastel", "Padaria", "Pagamentos"), texts("pa", context))
    }

    @Test
    fun `GIVEN equal recency WHEN suggesting THEN the closest length comes first`() {
        assertEquals(listOf("Saúde", "sábado", "Salário"), texts("sa"))
    }

    @Test
    fun `GIVEN installment nouns WHEN suggesting THEN they come only after a number`() {
        assertTrue("parcela" in texts("mercado 3 parc"))
        assertEquals(emptyList(), texts("mercado parc"))
    }

    @Test
    fun `GIVEN a suggestion WHEN completing THEN the last word is replaced and a space follows`() {
        val ontem = QuickSuggestion("ontem", QuickSuggestionKind.Date)
        assertEquals("Mercado ontem ", completeLastWord("mercado ont", ontem))
        assertEquals("Ontem ", completeLastWord("ont", ontem))
    }

    @Test
    fun `GIVEN a suggestion WHEN completing THEN only the first letter is upper case`() {
        val name = QuickSuggestion("iFood", QuickSuggestionKind.History)
        assertEquals("Almoço iFood ", completeLastWord("almoço if", name))
        assertEquals("Pão de Açúcar", "pão de Açúcar".capitalizeFirst())
        assertEquals("McDonald", "McDonald".capitalizeFirst())
        assertEquals("Ábaco", "ábaco".capitalizeFirst())
        assertEquals("", "".capitalizeFirst())
    }
}
