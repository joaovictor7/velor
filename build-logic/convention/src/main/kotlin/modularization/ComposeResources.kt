package modularization

import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension

internal fun Project.configureComposeResources(action: ResourcesExtension.() -> Unit) {
    extensions.configure<ComposeExtension> {
        (this as ExtensionAware).extensions.configure<ResourcesExtension>(action)
    }
}
