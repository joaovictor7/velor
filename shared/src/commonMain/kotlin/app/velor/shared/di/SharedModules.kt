package app.velor.shared.di

import app.velor.core.analytic.di.coreAnalyticModule
import app.velor.core.auth.di.coreAuthModule
import app.velor.core.data.di.coreDataModule
import app.velor.core.designsystem.di.coreDesignSystemModule
import app.velor.core.network.di.coreNetworkModule
import app.velor.core.security.di.coreSecurityModule
import app.velor.feature.accounts.di.featureAccountsModule
import app.velor.feature.categories.di.featureCategoriesModule
import app.velor.feature.home.di.featureHomeModule
import app.velor.feature.insights.di.featureInsightsModule
import app.velor.feature.login.di.featureLoginModule
import app.velor.feature.profile.di.featureProfileModule
import app.velor.feature.root.di.featureRootModule
import app.velor.feature.settings.di.featureSettingsModule
import app.velor.feature.transactions.di.featureTransactionsModule
import org.koin.core.module.Module

/**
 * Modules shared by every platform. [coreAnalyticModule] and, on Android and iOS, [coreSecurityModule] resolve
 * their Firebase guard from [coreDataModule], which on iOS gets the setup that precedes Firebase from
 * [coreSecurityModule]. [coreNetworkModule] gets its ID token provider from [coreAuthModule] and its App Check
 * token provider from [coreSecurityModule]. They must always be loaded together.
 */
val sharedModules: List<Module> = listOf(
    sharedModule,
    coreAnalyticModule,
    coreAuthModule,
    coreDataModule,
    coreDesignSystemModule,
    coreNetworkModule,
    coreSecurityModule,
    featureAccountsModule,
    featureCategoriesModule,
    featureHomeModule,
    featureInsightsModule,
    featureLoginModule,
    featureProfileModule,
    featureRootModule,
    featureSettingsModule,
    featureTransactionsModule,
)

/** Modules that bind the platform specific contracts, such as `BuildConfigProvider` on iOS and Web. */
expect val platformModules: List<Module>
