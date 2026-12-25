plugins {
    alias(libs.plugins.velor.web.application)
}

kotlin {
    sourceSets {
        wasmJsMain.dependencies {
            implementation(projects.shared)
            implementation(libs.cmp.ui)
            implementation(libs.jb.navigationevent.compose)
            implementation(libs.koin.core)
        }
    }
}
