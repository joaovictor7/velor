import appconfig.AppConfig
import com.android.build.api.dsl.ApplicationExtension
import enums.Flavor
import modularization.bffBaseUrl
import modularization.configureReleaseSigning
import modularization.disableCrashlyticsMappingUpload
import modularization.hasGoogleServicesJson
import modularization.hasReleaseGoogleServicesJson
import modularization.velorVersionCode
import modularization.velorVersionName
import modularization.toBuildConfigLiteral
import modularization.warnOnMissingGoogleServices
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal class AndroidApplicationConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.application")
                apply("org.jetbrains.kotlin.plugin.compose")
            }
            val firebaseEnabled = hasGoogleServicesJson()
            if (firebaseEnabled) {
                with(pluginManager) {
                    apply("com.google.gms.google-services")
                    apply("com.google.firebase.crashlytics")
                }
                warnOnMissingGoogleServices()
            }
            extensions.configure<KotlinAndroidProjectExtension> {
                jvmToolchain(AppConfig.JDK_TARGET)
            }
            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(AppConfig.COMPILE_SDK_VERSION) {
                        minorApiLevel = AppConfig.COMPILE_SDK_MINOR_VERSION
                    }
                }
                defaultConfig {
                    minSdk = AppConfig.MIN_SDK_VERSION
                    targetSdk = AppConfig.TARGET_SDK_VERSION
                    versionCode = velorVersionCode().get()
                    versionName = velorVersionName().get()
                    manifestPlaceholders["appName"] = AppConfig.APP_NAME
                    manifestPlaceholders["usesCleartextTraffic"] = false
                }
                buildFeatures {
                    buildConfig = true
                    compose = true
                }
                packaging {
                    resources {
                        excludes += "/META-INF/{AL2.0,LGPL2.1}"
                        excludes += "/META-INF/LICENSE*"
                    }
                }
                flavorDimensions += ENVIRONMENT_DIMENSION
                productFlavors {
                    Flavor.entries.forEach { flavor ->
                        create(flavor.toString()) {
                            dimension = ENVIRONMENT_DIMENSION
                            isDefault = flavor.isDefault
                            buildConfigField(
                                "String",
                                "BFF_URL",
                                bffBaseUrl(flavor, ANDROID_DEVELOP_BFF_URL).get().toBuildConfigLiteral(),
                            )
                            if (flavor != Flavor.PRODUCTION) {
                                applicationIdSuffix = ".$flavor"
                                versionNameSuffix = "-$flavor"
                                manifestPlaceholders["appName"] = "${AppConfig.APP_NAME} Dev"
                                manifestPlaceholders["usesCleartextTraffic"] = true
                            }
                            if (firebaseEnabled && !hasReleaseGoogleServicesJson(flavor.toString())) {
                                disableCrashlyticsMappingUpload(this)
                            }
                        }
                    }
                }
                buildTypes {
                    getByName("debug") {
                        isDefault = true
                        isDebuggable = true
                    }
                    getByName("release") {
                        isDebuggable = false
                        isMinifyEnabled = true
                        isShrinkResources = true
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro",
                        )
                    }
                }
                configureReleaseSigning(this)
            }
        }
    }

    private companion object {
        const val ENVIRONMENT_DIMENSION = "environment"
        const val ANDROID_DEVELOP_BFF_URL = "http://10.0.2.2:8080"
    }
}
