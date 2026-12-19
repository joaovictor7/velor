package app.velor.core.designsystem.di

import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.designsystem.navigation.NavGraphImpl
import app.velor.core.router.interfaces.NavGraph
import org.koin.core.qualifier.named
import org.koin.dsl.module

val coreDesignSystemModule = module {
    factory<NavGraph>(named("designsystem")) { NavGraphImpl() }
    single { ToastCenter() }
}
