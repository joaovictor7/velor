import extension.velorNamespace
import modularization.GenerateWebFirebaseConfigTask
import modularization.addWasmJsGeneratedSources
import modularization.optionalProperty
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

internal class WebFirebaseConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val generate = tasks.register<GenerateWebFirebaseConfigTask>("generateWebFirebaseConfig") {
                packageName.set("$velorNamespace.firebase")
                apiKey.set(optionalProperty("velor.firebase.web.apiKey", "VELOR_FIREBASE_WEB_API_KEY"))
                applicationId.set(
                    optionalProperty("velor.firebase.web.applicationId", "VELOR_FIREBASE_WEB_APPLICATION_ID"),
                )
                projectId.set(optionalProperty("velor.firebase.web.projectId", "VELOR_FIREBASE_WEB_PROJECT_ID"))
                measurementId.set(
                    optionalProperty("velor.firebase.web.measurementId", "VELOR_FIREBASE_WEB_MEASUREMENT_ID"),
                )
                outputDirectory.set(layout.buildDirectory.dir("generated/velor/webFirebaseConfig"))
            }
            addWasmJsGeneratedSources(generate, generate.flatMap { it.outputDirectory })
        }
    }
}
