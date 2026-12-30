package modularization

import appconfig.AppConfig
import enums.Flavor
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

internal abstract class GenerateEnvironmentConfigTask : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val developBffUrl: Property<String>

    @get:Input
    abstract val productionBffUrl: Property<String>

    @get:Input
    abstract val productionBffSyncUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val developGoogleWebClientId: Property<String>

    @get:Input
    @get:Optional
    abstract val productionGoogleWebClientId: Property<String>

    @get:Input
    abstract val developTermsVersion: Property<String>

    @get:Input
    abstract val productionTermsVersion: Property<String>

    @get:Input
    abstract val developPrivacyVersion: Property<String>

    @get:Input
    abstract val productionPrivacyVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val developTermsUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val productionTermsUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val developPrivacyUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val productionPrivacyUrl: Property<String>

    @get:Input
    abstract val webVersionName: Property<String>

    @get:Input
    abstract val webVersionCode: Property<Int>

    @get:Input
    abstract val webEnvironment: Property<String>

    @get:Input
    abstract val webDebuggable: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val developFirebaseApiKey: Property<String>

    @get:Input
    @get:Optional
    abstract val developFirebaseApplicationId: Property<String>

    @get:Input
    @get:Optional
    abstract val firebaseApiKey: Property<String>

    @get:Input
    @get:Optional
    abstract val firebaseApplicationId: Property<String>

    @get:Input
    @get:Optional
    abstract val firebaseProjectId: Property<String>

    @get:Input
    @get:Optional
    abstract val firebaseMeasurementId: Property<String>

    @get:Input
    @get:Optional
    abstract val developRecaptchaSiteKey: Property<String>

    @get:Input
    @get:Optional
    abstract val productionRecaptchaSiteKey: Property<String>

    @get:OutputDirectory
    abstract val commonOutputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val wasmJsOutputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        if (webEnvironment.get() == Flavor.PRODUCTION.toString()) checkProductionWebConfig()
        val developGoogle = developGoogleWebClientId.orNull.asNullableKotlinLiteral()
        val productionGoogle = productionGoogleWebClientId.orNull.asNullableKotlinLiteral()
        val developTermsUrl = developTermsUrl.orNull.asNullableKotlinLiteral()
        val productionTermsUrl = productionTermsUrl.orNull.asNullableKotlinLiteral()
        val developPrivacyUrl = developPrivacyUrl.orNull.asNullableKotlinLiteral()
        val productionPrivacyUrl = productionPrivacyUrl.orNull.asNullableKotlinLiteral()
        write(
            commonOutputDirectory.get().asFile,
            "EnvironmentConfig",
            """
            |import app.velor.core.domain.enums.Flavor
            |
            |object EnvironmentConfig {
            |    const val DEVELOP_BFF_URL = ${developBffUrl.get().asKotlinLiteral()}
            |    const val PRODUCTION_BFF_URL = ${productionBffUrl.get().asKotlinLiteral()}
            |
            |    val DEVELOP_GOOGLE_WEB_CLIENT_ID: String? = $developGoogle
            |    val PRODUCTION_GOOGLE_WEB_CLIENT_ID: String? = $productionGoogle
            |
            |    const val DEVELOP_TERMS_VERSION = ${developTermsVersion.get().asKotlinLiteral()}
            |    const val PRODUCTION_TERMS_VERSION = ${productionTermsVersion.get().asKotlinLiteral()}
            |    const val DEVELOP_PRIVACY_VERSION = ${developPrivacyVersion.get().asKotlinLiteral()}
            |    const val PRODUCTION_PRIVACY_VERSION = ${productionPrivacyVersion.get().asKotlinLiteral()}
            |
            |    val DEVELOP_TERMS_URL: String? = $developTermsUrl
            |    val PRODUCTION_TERMS_URL: String? = $productionTermsUrl
            |    val DEVELOP_PRIVACY_URL: String? = $developPrivacyUrl
            |    val PRODUCTION_PRIVACY_URL: String? = $productionPrivacyUrl
            |
            |    fun bffUrl(flavor: Flavor): String = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_BFF_URL
            |        Flavor.PRODUCTION -> PRODUCTION_BFF_URL
            |    }
            |
            |    fun googleWebClientId(flavor: Flavor): String? = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_GOOGLE_WEB_CLIENT_ID
            |        Flavor.PRODUCTION -> PRODUCTION_GOOGLE_WEB_CLIENT_ID
            |    }
            |
            |    fun termsVersion(flavor: Flavor): String = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_TERMS_VERSION
            |        Flavor.PRODUCTION -> PRODUCTION_TERMS_VERSION
            |    }
            |
            |    fun privacyVersion(flavor: Flavor): String = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_PRIVACY_VERSION
            |        Flavor.PRODUCTION -> PRODUCTION_PRIVACY_VERSION
            |    }
            |
            |    fun termsUrl(flavor: Flavor): String? = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_TERMS_URL
            |        Flavor.PRODUCTION -> PRODUCTION_TERMS_URL
            |    }
            |
            |    fun privacyUrl(flavor: Flavor): String? = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_PRIVACY_URL
            |        Flavor.PRODUCTION -> PRODUCTION_PRIVACY_URL
            |    }
            |}
            """.trimMargin(),
        )
        val developSiteKey = developRecaptchaSiteKey.orNull.asNullableKotlinLiteral()
        val productionSiteKey = productionRecaptchaSiteKey.orNull.asNullableKotlinLiteral()
        val wasmJsDirectory = wasmJsOutputDirectory.get().asFile
        val isWebProduction = webEnvironment.get() == Flavor.PRODUCTION.toString()
        val bffSyncUrl = if (isWebProduction) productionBffSyncUrl.get() else ""
        write(
            wasmJsDirectory,
            "WebBuildConfig",
            """
            |object WebBuildConfig {
            |    const val VERSION_NAME = ${webVersionName.get().asKotlinLiteral()}
            |    const val VERSION_CODE = ${webVersionCode.get()}
            |    const val ENVIRONMENT = ${webEnvironment.get().asKotlinLiteral()}
            |    const val IS_DEBUG = ${webDebuggable.get()}
            |    const val BFF_SYNC_URL = ${bffSyncUrl.asKotlinLiteral()}
            |}
            """.trimMargin(),
            clean = true,
        )
        write(
            wasmJsDirectory,
            "WebFirebaseConfig",
            """
            |object WebFirebaseConfig {
            |    val API_KEY: String? = ${firebaseApiKey.orNull.asNullableKotlinLiteral()}
            |    val APPLICATION_ID: String? = ${firebaseApplicationId.orNull.asNullableKotlinLiteral()}
            |    val PROJECT_ID: String? = ${firebaseProjectId.orNull.asNullableKotlinLiteral()}
            |    val MEASUREMENT_ID: String? = ${firebaseMeasurementId.orNull.asNullableKotlinLiteral()}
            |}
            """.trimMargin(),
            clean = false,
        )
        write(
            wasmJsDirectory,
            "WebAppCheckConfig",
            """
            |import app.velor.core.domain.enums.Flavor
            |
            |object WebAppCheckConfig {
            |    val DEVELOP_RECAPTCHA_SITE_KEY: String? = $developSiteKey
            |    val PRODUCTION_RECAPTCHA_SITE_KEY: String? = $productionSiteKey
            |
            |    fun recaptchaSiteKey(flavor: Flavor): String? = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_RECAPTCHA_SITE_KEY
            |        Flavor.PRODUCTION -> PRODUCTION_RECAPTCHA_SITE_KEY
            |    }
            |}
            """.trimMargin(),
            clean = false,
        )
    }

    private fun checkProductionWebConfig() {
        val missing = listOf(
            "velor.firebase.web.apiKey.prod" to firebaseApiKey,
            "velor.firebase.web.applicationId.prod" to firebaseApplicationId,
            "velor.firebase.web.projectId.prod" to firebaseProjectId,
            "velor.firebase.web.measurementId.prod" to firebaseMeasurementId,
            "velor.appcheck.recaptchaSiteKey.prod" to productionRecaptchaSiteKey,
        ).filterNot { (_, value) -> value.isPresent }.map { (name, _) -> name } +
            listOfNotNull(
                "velor.bff.prodUrl".takeIf { productionBffUrl.get().isEmpty() },
                "velor.bff.prodSyncUrl".takeIf { productionBffSyncUrl.get().isEmpty() },
            )
        if (missing.isNotEmpty()) {
            throw GradleException("Web production build is missing: ${missing.joinToString()}")
        }
        if (!productionBffSyncUrl.get().startsWith("https://")) {
            throw GradleException("Web production build requires an https velor.bff.prodSyncUrl")
        }
        val mixed = firebaseProjectId.get() != AppConfig.FIREBASE_PRODUCTION_PROJECT_ID ||
            firebaseApiKey.get() == developFirebaseApiKey.orNull ||
            firebaseApplicationId.get() == developFirebaseApplicationId.orNull
        if (mixed) {
            throw GradleException(
                "Web production build mixes environments: velor.firebase.web.*.prod must come from the web app " +
                    "of ${AppConfig.FIREBASE_PRODUCTION_PROJECT_ID} and differ from the develop values.",
            )
        }
    }

    private fun write(directory: File, name: String, body: String, clean: Boolean = true) {
        if (clean) directory.deleteRecursively()
        val file = directory.resolve(packageName.get().replace('.', '/')).resolve("$name.kt")
        file.parentFile.mkdirs()
        file.writeText("package ${packageName.get()}\n\n$body\n")
    }
}

internal fun String.asKotlinLiteral(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").replace("\n", "").replace("\r", "") + "\""

private fun String?.asNullableKotlinLiteral(): String = this?.asKotlinLiteral() ?: "null"
