import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnPlugin
import org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnRootEnvSpec

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.velor.android.application) apply false
    alias(libs.plugins.velor.kover) apply false
    alias(libs.plugins.velor.kmp.library) apply false
    alias(libs.plugins.velor.kmp.compose) apply false
    alias(libs.plugins.velor.kmp.test) apply false
    alias(libs.plugins.velor.web.application) apply false
    alias(libs.plugins.velor.web.buildconfig) apply false
    alias(libs.plugins.velor.web.firebase) apply false
    alias(libs.plugins.velor.environment.config) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.mokkery) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room3) apply false
}

plugins.withType<WasmNodeJsPlugin> {
    rootProject.the<WasmNodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}
plugins.withType<WasmYarnPlugin> {
    rootProject.the<WasmYarnRootEnvSpec>().downloadBaseUrl.set(null as String?)
}
allprojects {
    plugins.withType<BinaryenPlugin> {
        the<BinaryenEnvSpec>().downloadBaseUrl.set(null as String?)
    }
}
