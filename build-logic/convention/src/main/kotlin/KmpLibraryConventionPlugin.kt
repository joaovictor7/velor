import appconfig.AppConfig
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import extension.getLibrary
import extension.velorNamespace
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

internal class KmpLibraryConventionPlugin : Plugin<Project> {

    @OptIn(ExperimentalWasmDsl::class, ExperimentalKotlinGradlePluginApi::class)
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlin.multiplatform")
                apply("com.android.kotlin.multiplatform.library")
                apply("org.jetbrains.kotlin.plugin.serialization")
            }
            val androidNamespace = velorNamespace
            val coroutines = getLibrary("kotlin.coroutines.core")
            val datetime = getLibrary("kotlin.datetime")
            extensions.configure<KotlinMultiplatformExtension> {
                jvmToolchain(AppConfig.JDK_TARGET)
                applyDefaultHierarchyTemplate {
                    common {
                        group("mobile") {
                            withCompilations { it.target.platformType == KotlinPlatformType.androidJvm }
                            group("ios")
                        }
                    }
                }
                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    namespace = androidNamespace
                    compileSdk {
                        version = release(AppConfig.COMPILE_SDK_VERSION) {
                            minorApiLevel = AppConfig.COMPILE_SDK_MINOR_VERSION
                        }
                    }
                    minSdk = AppConfig.MIN_SDK_VERSION
                    withHostTest { }
                }
                iosArm64()
                iosSimulatorArm64()
                wasmJs { browser() }
                sourceSets.getByName("commonMain").dependencies {
                    api(coroutines)
                    api(datetime)
                }
            }
            tasks.withType<Test>().configureEach {
                failOnNoDiscoveredTests.set(false)
            }
        }
    }
}
