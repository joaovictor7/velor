plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kover)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlin.json.serializable)
        }
    }
}
