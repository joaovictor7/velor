import appconfig.AppConfig
import modularization.HashedBundleIndexAction
import modularization.configureComposeResources
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Sync
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.named
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal class WebApplicationConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlin.multiplatform")
                apply("org.jetbrains.compose")
                apply("org.jetbrains.kotlin.plugin.compose")
            }
            extensions.configure<KotlinMultiplatformExtension> {
                jvmToolchain(AppConfig.JDK_TARGET)
                wasmJs {
                    browser {
                        commonWebpackConfig {
                            outputFileName = WEB_BUNDLE_NAME
                        }
                    }
                    binaries.executable()
                }
            }
            tasks.named<Sync>(WEB_DISTRIBUTION_TASK) {
                doLast(HashedBundleIndexAction())
            }
            configureComposeResources {
                generateResClass = never
            }
        }
    }

    private companion object {
        const val WEB_BUNDLE_NAME = "webApp.js"
        const val WEB_DISTRIBUTION_TASK = "wasmJsBrowserDistribution"
    }
}
