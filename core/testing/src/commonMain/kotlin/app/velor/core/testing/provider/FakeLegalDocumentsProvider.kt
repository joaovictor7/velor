package app.velor.core.testing.provider

import app.velor.core.domain.model.consent.LegalDocuments
import app.velor.core.domain.provider.LegalDocumentsProvider

class FakeLegalDocumentsProvider(
    override val documents: LegalDocuments = LegalDocuments(termsVersion = "dev-1", privacyVersion = "dev-1"),
) : LegalDocumentsProvider
