package app.velor.core.security.appcheck

import app.velor.core.common.provider.FirebasePreconfiguration
import app.velor.core.domain.provider.BuildConfigProvider
import kotlinx.cinterop.ExperimentalForeignApi
import swiftPMImport.Velor.core.core.security.FIRAppAttestProviderFactory
import swiftPMImport.Velor.core.core.security.FIRAppCheck
import swiftPMImport.Velor.core.core.security.FIRAppCheckDebugProviderFactory
import swiftPMImport.Velor.core.core.security.FIRAppCheckProviderFactoryProtocol

@OptIn(ExperimentalForeignApi::class)
internal class IosAppCheckPreconfiguration(
    private val buildConfigProvider: BuildConfigProvider,
) : FirebasePreconfiguration {

    override fun apply() {
        val factory: FIRAppCheckProviderFactoryProtocol =
            when (AppCheckAttestation.of(buildConfigProvider.buildConfig.flavor)) {
                AppCheckAttestation.DEBUG -> FIRAppCheckDebugProviderFactory()
                AppCheckAttestation.APP_ATTEST -> FIRAppAttestProviderFactory()
            }
        FIRAppCheck.setAppCheckProviderFactory(factory)
    }
}
