plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kover)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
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
