package app.velor.feature.insights.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.analytic.screen.CategoryInsightScreenAnalytic
import app.velor.feature.insights.analytic.screen.InsightsScreenAnalytic
import app.velor.feature.insights.analytic.screen.TagReportScreenAnalytic
import app.velor.feature.insights.navigation.InsightsNavGraph
import app.velor.feature.insights.navigation.InsightsTabNavGraph
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightViewModel
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsViewModel
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureInsightsModule = module {
    factory<RootFeatureNavGraph>(named("feature_insights_tab")) {
        InsightsTabNavGraph()
    }
    factory<NavGraph>(named("feature_insights")) { InsightsNavGraph() }
    viewModel {
        InsightsViewModel(
            analyticSender = get(),
            observeLedger = get(),
            categories = get(),
            tags = get<ObserveTagsUseCase>().invoke(),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), InsightsScreenAnalytic),
        )
    }
    viewModel { params ->
        CategoryInsightViewModel(
            key = params.get<CategoryInsightNavKey>(),
            analyticSender = get(),
            observeLedger = get(),
            categories = get(),
            series = get(),
            institutionRepository = get(),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), CategoryInsightScreenAnalytic),
        )
    }
    viewModel { params ->
        TagReportViewModel(
            key = params.get<TagReportNavKey>(),
            analyticSender = get(),
            observeLedger = get(),
            tags = get<ObserveTagsUseCase>().invoke(),
            categories = get(),
            series = get(),
            institutionRepository = get(),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), TagReportScreenAnalytic),
        )
    }
}
