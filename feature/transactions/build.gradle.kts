plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
}

kotlin {
    wasmJs {
        // Compose plugin check for wasmJs tests of Compose modules requires an executable (CMP-4906).
        binaries.executable()
    }
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)
            implementation(projects.core.router)
            implementation(projects.core.designsystem)
            implementation(projects.core.ui)
            implementation(projects.core.analytic)
            implementation(projects.core.domain)
            implementation(libs.koin.compose.viewmodel)
        }
        wasmJsTest {
            kotlin.srcDir(rootProject.file("core/testing/src/uiTest/kotlin"))
            dependencies {
                implementation(libs.cmp.ui.test)
                implementation(libs.jb.navigationevent.compose)
            }
        }
    }
}
