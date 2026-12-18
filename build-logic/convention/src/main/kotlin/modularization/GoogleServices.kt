package modularization

import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import java.io.File

private const val GOOGLE_SERVICES_JSON = "google-services.json"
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
    val extension = extensions.getByName("googleServices")
    val setter = extension.javaClass.methods.firstOrNull { it.name == "setMissingGoogleServicesStrategy" }
        ?: error("google-services: setMissingGoogleServicesStrategy not found")
    val warn = setter.parameterTypes.single().enumConstants.firstOrNull { (it as Enum<*>).name == "WARN" }
        ?: error("google-services: MissingGoogleServicesStrategy.WARN not found")
    setter.invoke(extension, warn)
}

internal fun disableCrashlyticsMappingUpload(flavor: Any) {
    val extension = (flavor as ExtensionAware).extensions.findByName(CRASHLYTICS_EXTENSION)
        ?: error("crashlytics: extension $CRASHLYTICS_EXTENSION not found on the product flavor")
    val setter = extension.javaClass.methods.firstOrNull { it.name == "setMappingFileUploadEnabled" }
        ?: error("crashlytics: setMappingFileUploadEnabled not found")
    setter.invoke(extension, false)
}
