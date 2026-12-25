import appconfig.AppConfig
import enums.Flavor
import extension.velorNamespace
import modularization.GenerateEnvironmentConfigTask
import modularization.appCheckRecaptchaSiteKey
import modularization.bffBaseUrl
import modularization.googleWebClientId
import modularization.privacyUrl
import modularization.privacyVersion
import modularization.termsUrl
import modularization.termsVersion
import modularization.velorVersionCode
import modularization.velorVersionName
import modularization.webEnvironment
import modularization.webFirebaseApiKey
import modularization.webFirebaseApplicationId
import modularization.webFirebaseMeasurementId
import modularization.webFirebaseProjectId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

internal class EnvironmentConfigConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            val flavor = webEnvironment()
            val generate = tasks.register<GenerateEnvironmentConfigTask>("generateEnvironmentConfig") {
                packageName.set("$velorNamespace.config")
                developBffUrl.set(bffBaseUrl(Flavor.DEVELOP))
                productionBffUrl.set(bffBaseUrl(Flavor.PRODUCTION))
                developGoogleWebClientId.set(googleWebClientId(Flavor.DEVELOP))
                productionGoogleWebClientId.set(googleWebClientId(Flavor.PRODUCTION))
                developTermsVersion.set(termsVersion(Flavor.DEVELOP))
                productionTermsVersion.set(termsVersion(Flavor.PRODUCTION))
                developPrivacyVersion.set(privacyVersion(Flavor.DEVELOP))
                productionPrivacyVersion.set(privacyVersion(Flavor.PRODUCTION))
                developTermsUrl.set(termsUrl(Flavor.DEVELOP))
                productionTermsUrl.set(termsUrl(Flavor.PRODUCTION))
                developPrivacyUrl.set(privacyUrl(Flavor.DEVELOP))
                productionPrivacyUrl.set(privacyUrl(Flavor.PRODUCTION))
                webEnvironment.set(flavor.map { it.toString() })
                webDebuggable.set(flavor.map { it != Flavor.PRODUCTION })
                webApplicationId.set(flavor.map { it.suffixed(AppConfig.APPLICATION_ID, ".") })
                webVersionName.set(flavor.flatMap { env -> velorVersionName().map { env.suffixed(it, "-") } })
                webVersionCode.set(velorVersionCode())
                developFirebaseApiKey.set(webFirebaseApiKey(Flavor.DEVELOP))
                developFirebaseApplicationId.set(webFirebaseApplicationId(Flavor.DEVELOP))
                firebaseApiKey.set(flavor.flatMap { webFirebaseApiKey(it) })
                firebaseApplicationId.set(flavor.flatMap { webFirebaseApplicationId(it) })
                firebaseProjectId.set(flavor.flatMap { webFirebaseProjectId(it) })
                firebaseMeasurementId.set(flavor.flatMap { webFirebaseMeasurementId(it) })
                developRecaptchaSiteKey.set(appCheckRecaptchaSiteKey(Flavor.DEVELOP))
                productionRecaptchaSiteKey.set(appCheckRecaptchaSiteKey(Flavor.PRODUCTION))
                commonOutputDirectory.set(layout.buildDirectory.dir("generated/velor/environmentConfig/common"))
                wasmJsOutputDirectory.set(layout.buildDirectory.dir("generated/velor/environmentConfig/wasmJs"))
            }
            tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach { dependsOn(generate) }
            tasks.withType<KotlinCompilationTask<*>>().configureEach { dependsOn(generate) }
            pluginManager.withPlugin(KOTLIN_MULTIPLATFORM_ID) {
                extensions.configure<KotlinMultiplatformExtension> {
                    sourceSets.matching { it.name == "commonMain" }.configureEach {
                        kotlin.srcDir(generate.flatMap { it.commonOutputDirectory })
                    }
                    sourceSets.matching { it.name == "wasmJsMain" }.configureEach {
                        kotlin.srcDir(generate.flatMap { it.wasmJsOutputDirectory })
                    }
                }
            }
            afterEvaluate {
                check(pluginManager.hasPlugin(KOTLIN_MULTIPLATFORM_ID)) {
                    "velor.environment.config requires velor.kmp.library (Kotlin Multiplatform) in $path"
                }
            }
        }
    }

    private companion object {
        const val KOTLIN_MULTIPLATFORM_ID = "org.jetbrains.kotlin.multiplatform"
    }

    private fun Flavor.suffixed(base: String, separator: String) =
        if (this == Flavor.PRODUCTION) base else "$base$separator$this"
}
