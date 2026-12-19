plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.test)
    alias(libs.plugins.velor.web.firebase)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.domain)
            implementation(projects.core.common)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.firebase.config)
            implementation(libs.kotlin.json.serializable)
            implementation(libs.okio)
            api(libs.androidx.datastore.preferences.core)
        }
        matching { it.name == "mobileMain" }.configureEach {
            dependencies {
                implementation(libs.kmpworkmanager)
                implementation(projects.core.database)
                implementation(projects.core.analytic)
            }
        }
        androidMain.dependencies {
            runtimeOnly(libs.androidx.work.manager)
            implementation(projects.core.security)
        }
        wasmJsMain.dependencies {
            implementation(libs.androidx.datastore.core.okio)
        }
    }
}
