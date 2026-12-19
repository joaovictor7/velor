plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.android.tools.build.gradle)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.compose.gradle.plugin)
    implementation(libs.kotlin.kover)
    implementation(libs.compose.gradle.plugin)
    implementation(libs.mokkery.gradle.plugin)
}

gradlePlugin {
    plugins {
        fun registerPlugin(id: String, className: String) {
            register(id) {
                this.id = "velor.$id"
                this.implementationClass = className
            }
        }
        registerPlugin(
            id = "android.application",
            className = "AndroidApplicationConventionPlugin",
        )
        registerPlugin(
            id = "kover",
            className = "KoverConventionPlugin",
        )
        registerPlugin(
            id = "kmp.library",
            className = "KmpLibraryConventionPlugin",
        )
        registerPlugin(
            id = "kmp.compose",
            className = "KmpComposeConventionPlugin",
        )
        registerPlugin(
            id = "kmp.test",
            className = "KmpTestConventionPlugin",
        )
        registerPlugin(
            id = "web.application",
            className = "WebApplicationConventionPlugin",
        )
        registerPlugin(
            id = "web.buildconfig",
            className = "WebBuildConfigConventionPlugin",
        )
        registerPlugin(
            id = "environment.config",
            className = "EnvironmentConfigConventionPlugin",
        )
        registerPlugin(
            id = "web.firebase",
            className = "WebFirebaseConventionPlugin",
        )
    }
}