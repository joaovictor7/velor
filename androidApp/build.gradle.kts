plugins {
    alias(libs.plugins.velor.android.application)
    alias(libs.plugins.velor.kover)
}

dependencies {
    implementation(projects.shared)
    implementation(libs.koin.android)
    implementation(libs.androidx.splash.screen)
    implementation(libs.androidx.appcompat)
    implementation(libs.compose.activity)
    implementation(libs.jb.lifecycle.viewmodel)
    implementation(libs.kotlin.coroutines.android)

    "developImplementation"(platform(libs.firebase.android.bom))
    "developImplementation"(libs.firebase.android.appcheck.debug)

    testImplementation(projects.core.common)
    testImplementation(libs.koin.test)
    testImplementation(libs.kotlin.test.junit)
}
