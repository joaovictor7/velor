plugins {
    alias(libs.plugins.velor.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlin.test)
            api(libs.kotlin.coroutines.test)
            api(libs.turbine)
            api(libs.kermit)
        }
        androidMain.dependencies {
            api(libs.kotlin.test.junit)
        }
    }
}
