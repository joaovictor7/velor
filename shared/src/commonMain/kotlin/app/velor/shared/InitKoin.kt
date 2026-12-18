package app.velor.shared

import app.velor.shared.di.platformModules
import app.velor.shared.di.sharedModules
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

/** Starts Koin with the shared and platform modules; throws when Koin is already started. */
fun initKoin(declaration: KoinAppDeclaration): KoinApplication = startKoin {
    declaration()
    modules(sharedModules + platformModules)
}
