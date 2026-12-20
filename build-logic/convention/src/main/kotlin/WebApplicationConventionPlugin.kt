import appconfig.AppConfig
import modularization.configureComposeResources
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal class WebApplicationConventionPlugin : Plugin<Project> {

    @OptIn(ExperimentalWasmDsl::class)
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
            configureComposeResources {
                generateResClass = never
            }
        }
    }

    private companion object {
        const val WEB_BUNDLE_NAME = "webApp.js"
    }
}
