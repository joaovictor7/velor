import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget

plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.test)
    alias(libs.plugins.velor.web.firebase)
}

kotlin {
    targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.domain)
            implementation(projects.core.common)
            implementation(projects.core.network)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.firebase.config)
            implementation(libs.kotlin.json.serializable)
            implementation(libs.okio)
            api(libs.androidx.datastore.preferences.core)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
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
        getByName("androidDeviceTest").apply {
            kotlin.srcDir("src/databaseTest/kotlin")
            dependencies {
                implementation(projects.core.testing)
                implementation(libs.kotlin.test.junit)
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.ext.junit)
            }
        }
        getByName("iosTest").kotlin.srcDir("src/databaseTest/kotlin")
        wasmJsMain.dependencies {
            implementation(libs.androidx.datastore.core.okio)
        }
    }
}
