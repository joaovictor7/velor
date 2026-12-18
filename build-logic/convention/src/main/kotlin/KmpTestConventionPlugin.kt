import extension.getLibrary
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal class KmpTestConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("dev.mokkery")
                apply("velor.kover")
            }
            val testing = dependencies.project(mapOf("path" to ":core:testing"))
            val kotlinTest = getLibrary("kotlin.test")
            val coroutinesTest = getLibrary("kotlin.coroutines.test")
            val turbine = getLibrary("turbine")
            extensions.configure<KotlinMultiplatformExtension> {
                sourceSets.getByName("commonTest").dependencies {
                    implementation(kotlinTest)
                    implementation(coroutinesTest)
                    implementation(turbine)
                    implementation(testing)
                }
            }
        }
    }
}
