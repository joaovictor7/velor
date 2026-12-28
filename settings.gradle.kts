pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        exclusiveContent {
            forRepository {
                ivy("https://nodejs.org/dist") {
                    name = "Node.js distributions"
                    patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("org.nodejs", "node") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/yarnpkg/yarn/releases/download") {
                    name = "Yarn distributions"
                    patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("com.yarnpkg", "yarn") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/WebAssembly/binaryen/releases/download") {
                    name = "Binaryen distributions"
                    patternLayout { artifact("version_[revision]/binaryen-version_[revision]-[classifier].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("com.github.webassembly", "binaryen") }
        }
        exclusiveContent {
            forRepository {
                maven("https://maven.pkg.github.com/joaovictor7/velor-bff") {
                    name = "Velor BFF contract"
                    credentials {
                        username = providers.gradleProperty("gpr.user")
                            .orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                        password = providers.gradleProperty("gpr.key")
                            .orElse(providers.environmentVariable("PACKAGES_READ_TOKEN")).orNull
                    }
                }
            }
            filter { includeGroup("app.velor") }
        }
    }
}

rootProject.name = "Velor"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
include(":androidApp")
include(":core:common")
include(":core:testing")
include(":core:router")
include(":core:designsystem")
include(":core:ui")
include(":core:data")
include(":core:database")
include(":core:domain")
include(":core:security")
include(":core:network")
include(":core:auth")
include(":core:analytic")
include(":feature:accounts")
include(":feature:categories")
include(":feature:home")
include(":feature:insights")
include(":feature:login")
include(":feature:profile")
include(":feature:root")
include(":feature:settings")
include(":feature:transactions")
include(":shared")
include(":webApp")

providers.gradleProperty("velor.bff.path").orNull?.takeIf { it.isNotBlank() }?.let { includeBuild(it) }
