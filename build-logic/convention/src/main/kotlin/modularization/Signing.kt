package modularization

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project
import java.io.File
import java.util.Properties

private const val ENV_STORE_FILE = "VELOR_SIGNING_STORE_FILE"
private const val ENV_STORE_PASSWORD = "VELOR_SIGNING_STORE_PASSWORD"
private const val ENV_KEY_ALIAS = "VELOR_SIGNING_KEY_ALIAS"
private const val ENV_KEY_PASSWORD = "VELOR_SIGNING_KEY_PASSWORD"

internal fun Project.configureReleaseSigning(extension: ApplicationExtension) {
    val properties = Properties()
    listOf(
        File(rootDir, "app-properties/release/signing-key.properties"),
        File(rootDir, "app-properties/signing-key.properties"),
    ).firstOrNull { it.isFile }?.inputStream()?.use { properties.load(it) }

    fun value(environmentName: String, propertyName: String) =
        providers.environmentVariable(environmentName).orNull ?: properties.getProperty(propertyName)

    val keystore = providers.environmentVariable(ENV_STORE_FILE).orNull
        ?.let { rootDir.resolve(it) }
        ?: File(rootDir, "signing-keys/release/key")
    val storePassword = value(ENV_STORE_PASSWORD, "key.store.password")
    val keyAlias = value(ENV_KEY_ALIAS, "key.alias")
    val keyPassword = value(ENV_KEY_PASSWORD, "key.alias.password")

    val missing = buildList {
        if (!keystore.isFile) add("keystore ($ENV_STORE_FILE or signing-keys/release/key)")
        if (storePassword == null) add("$ENV_STORE_PASSWORD / key.store.password")
        if (keyAlias == null) add("$ENV_KEY_ALIAS / key.alias")
        if (keyPassword == null) add("$ENV_KEY_PASSWORD / key.alias.password")
    }
    if (missing.isNotEmpty() || storePassword == null || keyAlias == null || keyPassword == null) {
        logger.warn("Release signing not configured; missing: ${missing.joinToString()}")
        return
    }

    with(extension) {
        val releaseSigning = with(signingConfigs) {
            create("release") {
                this.storeFile = keystore
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
        buildTypes.getByName("release").signingConfig = releaseSigning
    }
}
