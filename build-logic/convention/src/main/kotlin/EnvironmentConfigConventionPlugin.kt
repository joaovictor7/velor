import enums.Flavor
import extension.velorNamespace
import modularization.GenerateEnvironmentConfigTask
import modularization.addCommonGeneratedSources
import modularization.bffBaseUrl
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

internal class EnvironmentConfigConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val generate = tasks.register<GenerateEnvironmentConfigTask>("generateEnvironmentConfig") {
                packageName.set("$velorNamespace.config")
                developBffUrl.set(bffBaseUrl(Flavor.DEVELOP))
                productionBffUrl.set(bffBaseUrl(Flavor.PRODUCTION))
                outputDirectory.set(layout.buildDirectory.dir("generated/velor/environmentConfig"))
            }
            addCommonGeneratedSources(generate, generate.flatMap { it.outputDirectory })
        }
    }
}
