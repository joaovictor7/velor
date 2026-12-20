package modularization

import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import com.google.gms.googleservices.GoogleServicesPlugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import java.io.File

private const val GOOGLE_SERVICES_JSON = "google-services.json"
private const val GOOGLE_SERVICES_EXTENSION = "googleServices"
private const val CRASHLYTICS_EXTENSION = "firebaseCrashlytics"
private const val MAX_SOURCE_DEPTH = 3

internal fun Project.hasGoogleServicesJson(): Boolean {
    if (File(projectDir, GOOGLE_SERVICES_JSON).isFile) return true
    return File(projectDir, "src").walkTopDown()
        .maxDepth(MAX_SOURCE_DEPTH)
        .any { it.isFile && it.name == GOOGLE_SERVICES_JSON }
}

internal fun Project.hasReleaseGoogleServicesJson(flavor: String): Boolean {
    val locations = listOf(
        "",
        "src/release",
        "src/$flavor",
        "src/${flavor}Release",
        "src/$flavor/release",
        "src/release/$flavor",
    )
    return locations.any { File(File(projectDir, it), GOOGLE_SERVICES_JSON).isFile }
}

internal fun Project.warnOnMissingGoogleServices() {
    extensions.configure<GoogleServicesPlugin.GoogleServicesPluginConfig>(GOOGLE_SERVICES_EXTENSION) {
        missingGoogleServicesStrategy = GoogleServicesPlugin.MissingGoogleServicesStrategy.WARN
    }
}

internal fun disableCrashlyticsMappingUpload(flavor: Any) {
    (flavor as ExtensionAware).extensions.configure<CrashlyticsExtension>(CRASHLYTICS_EXTENSION) {
        mappingFileUploadEnabled = false
    }
}
