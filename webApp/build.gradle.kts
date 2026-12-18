plugins {
    alias(libs.plugins.velor.web.application)
}

kotlin {
    sourceSets {
        wasmJsMain.dependencies {
            implementation(projects.shared)
            implementation(libs.cmp.runtime)
            implementation(libs.cmp.ui)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
        }
    }
}
