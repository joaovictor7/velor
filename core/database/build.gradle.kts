import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget

plugins {
    alias(libs.plugins.velor.kmp.library)
    alias(libs.plugins.velor.kmp.test)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        matching { it.name == "mobileMain" }.configureEach {
            dependencies {
                implementation(libs.room3.runtime)
                implementation(libs.okio)
            }
        }
        androidMain.dependencies {
            implementation(libs.sqlcipher.android)
        }
        iosMain.dependencies {
            implementation(libs.sqlite.bundled)
        }
        getByName("androidDeviceTest").apply {
            kotlin.srcDir("src/mobileTest/kotlin")
            dependencies {
                implementation(libs.kotlin.test.junit)
                implementation(libs.kotlin.coroutines.test)
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.ext.junit)
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.room3.compiler)
    add("kspIosArm64", libs.room3.compiler)
    add("kspIosSimulatorArm64", libs.room3.compiler)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}
