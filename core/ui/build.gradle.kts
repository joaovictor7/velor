plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kover)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
    wasmJs {
        // Compose plugin check for wasmJs tests of Compose modules requires an executable (CMP-4906).
        binaries.executable()
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.core.analytic)
            implementation(libs.kermit)
            api(libs.jb.lifecycle.viewmodel)
        }
        androidMain.dependencies {
            implementation(libs.compose.activity)
            implementation(libs.androidx.core)
        }
        iosMain.dependencies {
            implementation(projects.core.common)
        }
    }
}
