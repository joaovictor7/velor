import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.compose)
    alias(libs.plugins.velor.kmp.test)
    alias(libs.plugins.velor.web.buildconfig)
}

@OptIn(ExperimentalWasmDsl::class)
kotlin {
    wasmJs {
        // Compose plugin check for wasmJs tests of Compose modules requires an executable (CMP-4906).
        binaries.executable()
    }
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "Shared"
            isStatic = true
            export(libs.kmpworkmanager)
        }
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
            api(projects.core.router)
            api(projects.core.ui)
            implementation(projects.core.common)
            implementation(projects.core.analytic)
            implementation(projects.core.auth)
            implementation(projects.core.data)
            implementation(projects.core.designsystem)
            implementation(projects.core.network)
            implementation(projects.core.security)
            implementation(projects.feature.accounts)
            implementation(projects.feature.categories)
            implementation(projects.feature.home)
            implementation(projects.feature.insights)
            implementation(projects.feature.login)
            implementation(projects.feature.profile)
            implementation(projects.feature.root)
            implementation(projects.feature.settings)
            implementation(projects.feature.transactions)
            implementation(libs.jb.navigation3.ui)
            implementation(libs.jb.lifecycle.viewmodel.navigation3)
            implementation(libs.kermit)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.core.viewmodel)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
        }
        iosMain.dependencies {
            api(libs.kmpworkmanager)
        }
    }
}
