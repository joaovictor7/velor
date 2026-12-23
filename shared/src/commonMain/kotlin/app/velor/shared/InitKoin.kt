package app.velor.shared

import app.velor.shared.di.platformModules
import app.velor.shared.di.sharedModules
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration

/** Starts Koin with [modules] (the shared and platform ones by default); throws when Koin is already started. */
fun initKoin(
    modules: List<Module> = sharedModules + platformModules,
    declaration: KoinAppDeclaration,
): KoinApplication = startKoin {
    declaration()
    modules(modules)
}
