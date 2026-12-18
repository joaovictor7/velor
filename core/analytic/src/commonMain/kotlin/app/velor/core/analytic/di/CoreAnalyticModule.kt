package app.velor.core.analytic.di

import app.velor.core.analytic.datasource.AnalyticsDataSource
import app.velor.core.analytic.datasource.FirebaseAnalyticsDataSource
import app.velor.core.analytic.datasource.NoOpAnalyticsDataSource
import app.velor.core.analytic.datasource.createNonFatalReporter
import app.velor.core.analytic.repository.AnalyticsRepository
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.analytic.sender.AnalyticSenderImpl
import app.velor.core.common.provider.FirebaseAvailability
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Requires `coreDataModule` in the same Koin graph, which provides the `FirebaseAvailability` it depends on. */
val coreAnalyticModule = module {
    single<AnalyticsDataSource> {
        if (get<FirebaseAvailability>().isAvailable) {
            FirebaseAnalyticsDataSource(createNonFatalReporter())
        } else {
            NoOpAnalyticsDataSource()
        }
    }
    singleOf(::AnalyticsRepository)
    singleOf(::AnalyticSenderImpl) bind AnalyticSender::class
}
