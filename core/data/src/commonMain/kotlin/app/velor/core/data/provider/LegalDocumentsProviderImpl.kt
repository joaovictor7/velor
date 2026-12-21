package app.velor.core.data.provider

import app.velor.core.domain.config.EnvironmentConfig
import app.velor.core.domain.model.consent.LegalDocuments
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.provider.LegalDocumentsProvider

internal class LegalDocumentsProviderImpl(buildConfigProvider: BuildConfigProvider) : LegalDocumentsProvider {

    override val documents = buildConfigProvider.buildConfig.flavor.let { flavor ->
        LegalDocuments(
            termsVersion = EnvironmentConfig.termsVersion(flavor),
            privacyVersion = EnvironmentConfig.privacyVersion(flavor),
            termsUrl = EnvironmentConfig.termsUrl(flavor),
            privacyUrl = EnvironmentConfig.privacyUrl(flavor),
        )
    }
}
