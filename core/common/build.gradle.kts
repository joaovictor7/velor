plugins {
    alias(libs.plugins.velor.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlin.json.serializable)
        }
    }
}
