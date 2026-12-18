import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import extension.getLibrary
import extension.velorNamespace
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal class KmpComposeConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.compose")
                apply("org.jetbrains.kotlin.plugin.compose")
            }
            val resourcesPackage = "$velorNamespace.resources"
            val hasResources = layout.projectDirectory.dir("src/commonMain/composeResources").asFile.exists()
            val commonDependencies = listOf(
                "cmp.runtime",
                "cmp.foundation",
                "cmp.ui",
                "cmp.material3",
                "cmp.ui.tooling.preview",
                "jb.lifecycle.runtime.compose",
                "jb.lifecycle.viewmodel.compose",
            ).map { getLibrary(it) }
            val resourcesLibrary = getLibrary("cmp.components.resources")
            extensions.configure<KotlinMultiplatformExtension> {
                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    androidResources { enable = true }
                }
                sourceSets.getByName("commonMain").dependencies {
                    commonDependencies.forEach { implementation(it) }
                    api(resourcesLibrary)
                }
            }
            dependencies {
                add("androidRuntimeClasspath", getLibrary("cmp.ui.tooling"))
            }
            extensions.configure<ComposeExtension> {
                (this as ExtensionAware).extensions.configure<ResourcesExtension> {
                    publicResClass = true
                    packageOfResClass = resourcesPackage
                    generateResClass = if (hasResources) auto else never
                }
            }
        }
    }
}
