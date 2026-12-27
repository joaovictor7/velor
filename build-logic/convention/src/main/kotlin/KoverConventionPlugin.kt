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

    private val Project.isAndroidApplication: Boolean
        get() = plugins.hasPlugin("com.android.application")

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlinx.kover")
            }
            val isRoot = this == rootProject
            val isAndroidApplication = isAndroidApplication
            if (isRoot) aggregateModules()
            val htmlDirectory = file("$rootDir/kover/$koverDirectoryByModule")
            extensions.configure<KoverProjectExtension> {
                useJacoco(findVersion("jacoco"))
                currentProject {
                    createVariant(KOVER_VARIANT_NAME_REPORT) {
                        if (!isRoot) {
                            add(if (isAndroidApplication) APPLICATION_VARIANT else KMP_ANDROID_VARIANT)
                        }
                    }
                }
                reports {
                    if (isRoot || isAndroidApplication) {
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

    private fun Project.aggregateModules() {
        subprojects {
            val module = this
            pluginManager.withPlugin("org.jetbrains.kotlinx.kover") {
                val dependencies = module.rootProject.dependencies
                dependencies.add("kover", dependencies.project(mapOf("path" to module.path)))
            }
        }
    }

    private companion object {
        const val KOVER_VARIANT_NAME_REPORT = "all"
        const val APPLICATION_VARIANT = "developDebug"
        const val KMP_ANDROID_VARIANT = "android"
        val COVERED_CLASS_SUFFIXES =
            listOf("Provider", "Utils", "Extensions", "ViewModel", "UseCase", "Repository", "Impl")
    }
}
