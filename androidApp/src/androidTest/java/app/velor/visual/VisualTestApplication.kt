package app.velor.visual

import android.app.Application
import app.velor.di.appModules
import app.velor.shared.initApp
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.dsl.module

/** Same startup as the real application, except that the session comes from [VisualHarness.auth]. */
class VisualTestApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        VisualHarness.snapshotStorage(this)
        startKoin {
            androidLogger(Level.ERROR)
            androidContext(this@VisualTestApplication)
            // The fake goes last: the shared modules would override it if it came first.
            modules(appModules + module { single<app.velor.core.domain.repository.AuthRepository> { VisualHarness.auth } })
        }
        VisualHarness.captureRealStorage()
        initApp()
    }
}
