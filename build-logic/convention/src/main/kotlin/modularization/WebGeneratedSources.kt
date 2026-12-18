package modularization

import enums.Flavor
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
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

internal fun Project.addCommonGeneratedSources(generator: TaskProvider<out Task>, directory: Provider<Directory>) {
    tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach { dependsOn(generator) }
    tasks.withType<KotlinCompilationTask<*>>().configureEach { dependsOn(generator) }
    extensions.configure<KotlinMultiplatformExtension> {
        sourceSets.matching { it.name == "commonMain" }.configureEach {
            kotlin.srcDir(directory)
        }
    }
}

internal fun Project.addWasmJsGeneratedSources(generator: TaskProvider<out Task>, directory: Provider<Directory>) {
    tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach { dependsOn(generator) }
    extensions.configure<KotlinMultiplatformExtension> {
        sourceSets.matching { it.name == "wasmJsMain" }.configureEach {
            kotlin.srcDir(directory)
        }
    }
}

internal fun String.asKotlinLiteral(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").replace("\n", "").replace("\r", "") + "\""

private fun String?.asNullableKotlinLiteral(): String = this?.asKotlinLiteral() ?: "null"

internal abstract class GenerateWebBuildConfigTask : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val versionName: Property<String>

    @get:Input
    abstract val versionCode: Property<Int>

    @get:Input
    abstract val environment: Property<String>

    @get:Input
    abstract val debuggable: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.deleteRecursively()
        val file = directory.resolve(packageName.get().replace('.', '/')).resolve("WebBuildConfig.kt")
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package ${packageName.get()}
            |
            |internal object WebBuildConfig {
            |    const val APPLICATION_ID = ${applicationId.get().asKotlinLiteral()}
            |    const val VERSION_NAME = ${versionName.get().asKotlinLiteral()}
            |    const val VERSION_CODE = ${versionCode.get()}
            |    const val ENVIRONMENT = ${environment.get().asKotlinLiteral()}
            |    const val IS_DEBUG = ${debuggable.get()}
            |}
            |
            """.trimMargin(),
        )
    }
}

internal abstract class GenerateWebFirebaseConfigTask : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    @get:Optional
    abstract val apiKey: Property<String>

    @get:Input
    @get:Optional
    abstract val applicationId: Property<String>

    @get:Input
    @get:Optional
    abstract val projectId: Property<String>

    @get:Input
    @get:Optional
    abstract val measurementId: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.deleteRecursively()
        val file = directory.resolve(packageName.get().replace('.', '/')).resolve("WebFirebaseConfig.kt")
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package ${packageName.get()}
            |
            |internal object WebFirebaseConfig {
            |    val API_KEY: String? = ${apiKey.orNull.asNullableKotlinLiteral()}
            |    val APPLICATION_ID: String? = ${applicationId.orNull.asNullableKotlinLiteral()}
            |    val PROJECT_ID: String? = ${projectId.orNull.asNullableKotlinLiteral()}
            |    val MEASUREMENT_ID: String? = ${measurementId.orNull.asNullableKotlinLiteral()}
            |}
            |
            """.trimMargin(),
        )
    }
}
