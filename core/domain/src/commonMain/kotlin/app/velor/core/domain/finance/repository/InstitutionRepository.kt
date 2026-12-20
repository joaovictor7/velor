package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.byIspb
import app.velor.core.domain.finance.model.logosByIspb
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

interface InstitutionRepository {

    /** Emits [InstitutionCatalog.Unavailable] while no list of institutions can be offered, and the list otherwise. */
    fun observeCatalog(): Flow<InstitutionCatalog>
}

/**
 * The institutions by ISPB, ready to go into a `combine`: it starts empty so the screen never waits for the
 * catalog, and a failure reading it leaves the last map in place, since logos and names are only decoration.
 */
fun InstitutionRepository.observeByIspb(): Flow<Map<String, Institution>> =
    observeCatalog().map { it.byIspb() }.decorationOnly()

/** The logo address of each institution by ISPB, with the same guarantees as [observeByIspb]. */
fun InstitutionRepository.observeLogos(): Flow<Map<String, String>> =
    observeCatalog().map { it.logosByIspb() }.decorationOnly()

private fun <V> Flow<Map<String, V>>.decorationOnly(): Flow<Map<String, V>> =
    onStart { emit(emptyMap()) }.catch { }
