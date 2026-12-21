package app.velor.di

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import org.koin.dsl.module

internal val appCheckModule = module {
    single<AppCheckProviderFactory> { DebugAppCheckProviderFactory.getInstance() }
}
