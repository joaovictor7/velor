package modularization

import appconfig.AppConfig
import com.android.build.api.dsl.CompileSdkSpec

internal val velorCompileSdk: CompileSdkSpec.() -> Unit = {
    version = release(AppConfig.COMPILE_SDK_VERSION) {
        minorApiLevel = AppConfig.COMPILE_SDK_MINOR_VERSION
    }
}
