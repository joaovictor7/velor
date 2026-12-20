import appconfig.AppConfig
import extension.findVersion
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

internal class KoverConventionPlugin : Plugin<Project> {

    private val Project.koverDirectoryByModule
        get() = project.takeIf {
            it != project.rootProject
        }?.path?.replace(":", "/") ?: project.name

    private val Project.fixedVariantName: String?
        get() = when {
            plugins.hasPlugin("com.android.application") -> "developDebug"
            else -> null
        }

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlinx.kover")
            }
            val fixedVariant = fixedVariantName
            val htmlDirectory = file("$rootDir/kover/$koverDirectoryByModule")
            extensions.configure<KoverProjectExtension> {
                useJacoco(findVersion("jacoco"))
                if (fixedVariant != null) {
                    currentProject {
                        createVariant(KOVER_VARIANT_NAME_REPORT) {
                            add(fixedVariant)
                        }
                    }
                }
                reports {
                    if (fixedVariant != null) {
                        variant(KOVER_VARIANT_NAME_REPORT) {
                            html { htmlDir.set(htmlDirectory) }
                        }
                    } else {
                        total {
                            html { htmlDir.set(htmlDirectory) }
                        }
                    }
                    filters {
                        excludes {
                            androidGeneratedClasses()
                        }
                        includes {
                            COVERED_CLASS_SUFFIXES.forEach { classes("${AppConfig.APPLICATION_ID}.*$it") }
                            classes("${AppConfig.APPLICATION_ID}.core.domain.finance.*")
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val KOVER_VARIANT_NAME_REPORT = "all"
        val COVERED_CLASS_SUFFIXES =
            listOf("Provider", "Utils", "Extensions", "ViewModel", "UseCase", "Repository", "Impl")
    }
}
