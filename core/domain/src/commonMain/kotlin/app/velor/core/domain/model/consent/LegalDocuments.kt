package app.velor.core.domain.model.consent

data class LegalDocuments(
    val termsVersion: String,
    val privacyVersion: String,
    val termsUrl: String? = null,
    val privacyUrl: String? = null,
) {
    val versions get() = ConsentDocument.entries.map { ConsentVersion(it, version(it)) }

    fun version(document: ConsentDocument) = when (document) {
        ConsentDocument.TERMS -> termsVersion
        ConsentDocument.PRIVACY -> privacyVersion
    }

    fun url(document: ConsentDocument) = when (document) {
        ConsentDocument.TERMS -> termsUrl
        ConsentDocument.PRIVACY -> privacyUrl
    }
}
