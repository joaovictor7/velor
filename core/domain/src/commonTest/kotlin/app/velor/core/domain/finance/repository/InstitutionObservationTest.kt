package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeInstitutionRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

class InstitutionObservationTest : BaseTest() {

    private val itau = Institution("60701190", 341, "Itau", "Itau Unibanco", "https://logo/itau.png")
    private val noLogo = Institution("00000000", 1, "Sem logo", "Sem logo S.A.", null)

    @Test
    fun `GIVEN a catalog WHEN observing logos THEN it starts empty and then gives only the institutions with a logo`() =
        runTest {
            val repository = FakeInstitutionRepository(InstitutionCatalog.Available(listOf(itau, noLogo)))

            val seen = repository.observeLogos().take(2).toList()

            assertEquals(listOf(emptyMap(), mapOf("60701190" to "https://logo/itau.png")), seen)
        }

    @Test
    fun `GIVEN a catalog WHEN observing by ISPB THEN it starts empty and then gives each institution`() = runTest {
        val repository = FakeInstitutionRepository(InstitutionCatalog.Available(listOf(itau, noLogo)))

        val seen = repository.observeByIspb().take(2).toList()

        assertEquals(listOf(emptyMap(), mapOf("60701190" to itau, "00000000" to noLogo)), seen)
    }

    @Test
    fun `GIVEN an unavailable catalog WHEN observing THEN the map stays empty`() = runTest {
        val repository = FakeInstitutionRepository(InstitutionCatalog.Unavailable)

        assertEquals(listOf(emptyMap(), emptyMap()), repository.observeLogos().take(2).toList())
    }

    @Test
    fun `GIVEN a catalog that fails WHEN observing THEN the flow ends quietly with the empty map`() = runTest {
        val failing = object : InstitutionRepository {
            override fun observeCatalog(): Flow<InstitutionCatalog> = flow { throw IllegalStateException("read") }
        }

        assertEquals(listOf(emptyMap()), failing.observeLogos().toList())
        assertEquals(listOf(emptyMap()), failing.observeByIspb().toList())
    }
}
