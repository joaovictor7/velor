plugins {
    alias(libs.plugins.velor.android.application)
    alias(libs.plugins.velor.kover)
}

android {
    val appPackage = "app.velor"
    namespace = appPackage
    defaultConfig {
        applicationId = appPackage
        testInstrumentationRunner = "app.velor.visual.VisualTestRunner"
    }
}

dependencies {
    implementation(projects.shared)
    implementation(projects.core.common)
    implementation(projects.core.domain)
    implementation(projects.core.router)
    implementation(projects.core.ui)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.androidx.splash.screen)
    implementation(libs.androidx.appcompat)
    implementation(libs.compose.activity)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.jb.lifecycle.viewmodel)
    implementation(libs.kotlin.coroutines.android)

    testImplementation(libs.koin.test)
    testImplementation(libs.kotlin.test.junit)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
