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
                api(libs.room3.runtime)
                implementation(libs.okio)
            }
        }
        androidMain.dependencies {
            implementation(libs.sqlcipher.android)
        }
        iosMain.dependencies {
            implementation(libs.sqlite.bundled)
        }
        getByName("iosTest").kotlin.srcDir("src/databaseTest/kotlin")
        getByName("androidDeviceTest").apply {
            kotlin.srcDir("src/databaseTest/kotlin")
            dependencies {
                implementation(projects.core.testing)
                implementation(libs.kotlin.test.junit)
                implementation(libs.androidx.test.runner)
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
