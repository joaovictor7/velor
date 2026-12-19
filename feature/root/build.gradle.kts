plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.router)
            implementation(projects.core.designsystem)
            implementation(projects.core.ui)
            implementation(projects.core.analytic)
            implementation(projects.core.auth)
            implementation(libs.jb.navigation3.ui)
            implementation(libs.jb.lifecycle.viewmodel.navigation3)
            implementation(libs.jb.navigationevent.compose)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.core.viewmodel)
            implementation(libs.koin.compose.viewmodel)
        }
    }
}
