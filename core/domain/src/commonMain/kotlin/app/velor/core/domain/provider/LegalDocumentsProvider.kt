package app.velor.core.domain.provider

import app.velor.core.domain.model.consent.LegalDocuments

interface LegalDocumentsProvider {
    val documents: LegalDocuments
}
