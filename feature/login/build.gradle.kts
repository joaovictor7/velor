plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.router)
            implementation(projects.core.designsystem)
            implementation(projects.core.ui)
            implementation(projects.core.analytic)
            implementation(projects.core.auth)
            implementation(projects.core.common)
            implementation(projects.core.domain)
            implementation(projects.core.security)
            implementation(libs.koin.compose.viewmodel)
        }
    }
}
