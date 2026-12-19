package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.InstitutionCatalog
import kotlinx.coroutines.flow.Flow

interface InstitutionRepository {

    /** Emits [InstitutionCatalog.Unavailable] while no list of institutions can be offered, and the list otherwise. */
    fun observeCatalog(): Flow<InstitutionCatalog>
}
