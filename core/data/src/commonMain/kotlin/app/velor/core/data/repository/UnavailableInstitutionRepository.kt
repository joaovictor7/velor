package app.velor.core.data.repository

import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.repository.InstitutionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Stand-in until the BFF serves the institutions: the single binding to replace is in `CoreDataModule`. */
internal class UnavailableInstitutionRepository : InstitutionRepository {
    override fun observeCatalog(): Flow<InstitutionCatalog> = flowOf(InstitutionCatalog.Unavailable)
}
