package modularization

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

internal abstract class GenerateEnvironmentConfigTask : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val developBffUrl: Property<String>

    @get:Input
    abstract val productionBffUrl: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val directory = outputDirectory.get().asFile
        directory.deleteRecursively()
        val file = directory.resolve(packageName.get().replace('.', '/')).resolve("EnvironmentConfig.kt")
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package ${packageName.get()}
            |
            |import app.velor.core.domain.enums.Flavor
            |
            |object EnvironmentConfig {
            |    const val DEVELOP_BFF_URL = ${developBffUrl.get().asKotlinLiteral()}
            |    const val PRODUCTION_BFF_URL = ${productionBffUrl.get().asKotlinLiteral()}
            |
            |    fun bffUrl(flavor: Flavor): String = when (flavor) {
            |        Flavor.DEVELOP -> DEVELOP_BFF_URL
            |        Flavor.PRODUCTION -> PRODUCTION_BFF_URL
            |    }
            |}
            |
            """.trimMargin(),
        )
    }
}
