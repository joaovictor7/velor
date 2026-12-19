package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Institution
import kotlin.test.Test
import kotlin.test.assertEquals

class InstitutionSearchTest {

    private fun institution(ispb: String, name: String, code: Int? = null, fullName: String = name) =
        Institution(ispb = ispb, code = code, name = name, fullName = fullName, logoUrl = null)

    private val itau = institution("60701190", "Itaú", 341, "Itaú Unibanco S.A.")
    private val bradesco = institution("60746948", "Bradesco", 237, "Banco Bradesco S.A.")
    private val bb = institution("00000000", "Banco do Brasil", 1, "Banco do Brasil S.A.")
    private val noCode = institution("12345678", "Fintech Sem Codigo", null)
    private val all = listOf(bradesco, itau, bb, noCode)

    private fun List<Institution>.names() = map { it.name }

    @Test
    fun `GIVEN an empty or blank query WHEN searching THEN every institution comes back untouched`() {
        assertEquals(all, all.search(""))
        assertEquals(all, all.search("   "))
    }

    @Test
    fun `GIVEN an unaccented query WHEN searching THEN accented names match`() {
        assertEquals(listOf("Itaú"), all.search("itau").names())
        assertEquals(listOf("Itaú"), all.search("ITAÚ").names())
    }

    @Test
    fun `GIVEN a word of the full name WHEN searching THEN the institution matches`() {
        assertEquals(listOf("Itaú"), all.search("unibanco").names())
    }

    @Test
    fun `GIVEN a numeric query WHEN searching THEN codes match by prefix with or without leading zeros`() {
        assertEquals(listOf("Itaú"), all.search("341").names())
        assertEquals(listOf("Itaú"), all.search("34").names())
        assertEquals(listOf("Banco do Brasil"), all.search("001").names())
        assertEquals(listOf("Banco do Brasil"), all.search("1").names())
    }

    @Test
    fun `GIVEN a numeric query WHEN an institution has no code THEN it never matches by code`() {
        assertEquals(emptyList(), all.search("999"))
    }

    @Test
    fun `GIVEN a query that no institution has WHEN searching THEN the result is empty`() {
        assertEquals(emptyList(), all.search("zzz"))
    }

    @Test
    fun `GIVEN matches by name start and by full name WHEN searching THEN the names that start with it come first`() {
        val result = all.search("banco")

        assertEquals(listOf("Banco do Brasil", "Bradesco", "Itaú"), result.names())
    }

    @Test
    fun `GIVEN a long institution name WHEN suggesting THEN the name is cut to the name limit and the sigla has two letters`() {
        val long = institution("11111111", "  Álvaro ".padEnd(60, 'x'))

        assertEquals(40, long.suggestedName().length)
        assertEquals("AL", long.suggestedSigla())
        assertEquals("IT", itau.suggestedSigla())
    }

    @Test
    fun `GIVEN a name with fewer than two letters WHEN suggesting the sigla THEN it has what it can`() {
        assertEquals("X", institution("22222222", "X 1").suggestedSigla())
    }
}
