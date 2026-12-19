package app.velor.application

import android.app.Application
import app.velor.BuildConfig
import app.velor.core.ui.file.clearSharedFileCopies
import app.velor.di.appModule
import app.velor.shared.initApp
import app.velor.shared.initKoin
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

internal class VelorApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        initKoin {
            if (BuildConfig.DEBUG) androidLogger(Level.ERROR)
            androidContext(this@VelorApplication)
            modules(appModule)
        }
        initApp()
        clearSharedFileCopies(this)
    }
}
