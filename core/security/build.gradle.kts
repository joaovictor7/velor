import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

@OptIn(ExperimentalKotlinGradlePluginApi::class, ExperimentalWasmDsl::class)
kotlin {
    wasmJs {
        // Compose plugin check for wasmJs tests of Compose modules requires an executable (CMP-4906).
        binaries.executable()
    }
    swiftPMDependencies {
        swiftPackage(
            url = "https://github.com/google/GoogleSignIn-iOS.git",
            version = "10.1.0",
            products = listOf("GoogleSignIn"),
        )
        swiftPackage(
            url = "https://github.com/firebase/firebase-ios-sdk.git",
            version = "13.1.1",
            products = listOf("FirebaseAppCheck"),
        )
        discoverClangModulesImplicitly = false
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
            implementation(projects.core.common)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.kotlin.json.serializable)
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.firebase.android.bom))
            implementation(libs.firebase.android.appcheck.playintegrity)
            implementation(libs.kotlin.coroutines.play.services)
            implementation(libs.androidx.biometric)
            implementation(libs.androidx.fragment)
            implementation(libs.androidx.core)
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.play.services.auth)
            implementation(libs.google.id)
        }
        wasmJsMain.dependencies {
            implementation(libs.firebase.app)
        }
    }
}
