plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.navigation3.runtime)
            api(libs.androidx.savedstate)
            api(libs.kotlin.json.serializable)
        }
    }
}
