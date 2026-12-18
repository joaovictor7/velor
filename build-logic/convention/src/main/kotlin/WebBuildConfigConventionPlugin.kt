import appconfig.AppConfig
import enums.Flavor
import extension.velorNamespace
import modularization.GenerateWebBuildConfigTask
import modularization.addWasmJsGeneratedSources
import modularization.bffBaseUrl
import modularization.velorVersionCode
import modularization.velorVersionName
import modularization.webEnvironment
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

internal class WebBuildConfigConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val flavor = webEnvironment()
            val generate = tasks.register<GenerateWebBuildConfigTask>("generateWebBuildConfig") {
                packageName.set("$velorNamespace.data.provider")
                environment.set(flavor.map { it.toString() })
                bffUrl.set(flavor.flatMap { bffBaseUrl(it, WEB_DEVELOP_BFF_URL) })
                debuggable.set(flavor.map { it != Flavor.PRODUCTION })
                applicationId.set(flavor.map { it.suffixed(AppConfig.APPLICATION_ID, ".") })
                versionName.set(flavor.flatMap { env -> velorVersionName().map { env.suffixed(it, "-") } })
                versionCode.set(velorVersionCode())
                outputDirectory.set(layout.buildDirectory.dir("generated/velor/webBuildConfig"))
            }
            addWasmJsGeneratedSources(generate, generate.flatMap { it.outputDirectory })
        }
    }

    private companion object {
        const val WEB_DEVELOP_BFF_URL = "http://localhost:8080"
    }

    private fun Flavor.suffixed(base: String, separator: String) =
        if (this == Flavor.PRODUCTION) base else "$base$separator$this"
}
