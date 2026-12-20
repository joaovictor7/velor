package modularization

import enums.Flavor
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import java.io.StringReader
import java.util.Properties

private const val ENVIRONMENT_PROPERTY = "velor.env"

internal fun Project.webEnvironment(): Provider<Flavor> =
    providers.gradleProperty(ENVIRONMENT_PROPERTY)
        .map { value ->
            Flavor.entries.firstOrNull { it.toString() == value.trim().lowercase() }
                ?: throw GradleException(
                    "Invalid -P$ENVIRONMENT_PROPERTY='$value'. Use one of: ${Flavor.entries.joinToString()}",
                )
        }
        .orElse(Flavor.DEVELOP)

internal fun Project.optionalProperty(propertyName: String, environmentName: String): Provider<String> =
    providers.gradleProperty(propertyName)
        .orElse(localProperty(propertyName))
        .orElse(providers.environmentVariable(environmentName))
        .map { it.trim() }
        .filter { it.isNotEmpty() }

private fun Project.localProperty(propertyName: String): Provider<String> =
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
        .map { text -> Properties().apply { load(StringReader(text)) }.getProperty(propertyName).orEmpty() }
        .filter { it.isNotEmpty() }
