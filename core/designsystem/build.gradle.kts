plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)
            api(projects.core.domain)
            implementation(projects.core.ui)
            implementation(libs.coil)
            implementation(libs.coil.network)
            implementation(libs.coil.svg)
            implementation(libs.jb.navigation3.ui)
            implementation(libs.jb.navigationevent.compose)
            implementation(libs.navigation3.runtime)
            implementation(libs.koin.core)
        }
    }
}
