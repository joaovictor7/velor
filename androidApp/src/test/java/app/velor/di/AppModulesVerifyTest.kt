package app.velor.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.navkey.categories.CategoriesNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.common.messaging.Messenger
import app.velor.core.ui.util.AsyncTaskUtils
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.qualifier.StringQualifier
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

internal class AppModulesVerifyTest {

    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `GIVEN all aggregated modules WHEN verify THEN every definition is resolvable`() {
        module { includes(appModules) }.verify(
            extraTypes = providedByTheSystem + builtInline + collectedWithGetAll + passedAsParameter,
        )
    }

    @Test
    fun `GIVEN all aggregated modules WHEN loading without overrides THEN no registration replaces another`() {
        val koinApp = koinApplication {
            allowOverride(false)
            modules(appModules)
        }
        koinApp.close()
    }

    @OptIn(KoinInternalApi::class)
    @Test
    fun `GIVEN the real graph WHEN reading the registrations THEN tabs launch settings and nav graphs are all there`() {
        val koinApp = koinApplication { modules(appModules) }
        try {
            val koin = koinApp.koin
            val rootGraphs = koin.getAll<RootFeatureNavGraph>()
            val slots = rootGraphs.flatMap { it.tabs }.map { it.slot }
            assertTrue(slots.containsAll(RootTabSlot.entries), "tabs: $slots")
            assertTrue(rootGraphs.any { graph ->
                TransactionEntryKind.entries.all { graph.launchNavKey(it) is TransactionEditNavKey }
            }, "launch screens")
            val settingsKeys = koin.getAll<SettingsEntryProvider>().flatMap { it.entries }.map { it.navKey }
            assertTrue(CategoriesNavKey in settingsKeys, "settings rows: $settingsKeys")
            val graphs = koin.instanceRegistry.instances.values
                .filter { it.beanDefinition.primaryType == NavGraph::class }
                .mapNotNull { (it.beanDefinition.qualifier as? StringQualifier)?.value }
                .toSet()
            assertEquals(emptySet(), expectedNavGraphs - graphs, "missing nav graphs")
            val boundTypes = koin.instanceRegistry.instances.values
                .flatMap { listOf(it.beanDefinition.primaryType) + it.beanDefinition.secondaryTypes }
            assertTrue(GoogleSignInSupport::class in boundTypes, "google sign-in support")
            assertTrue(AppCheckTokenProvider::class in boundTypes, "app check token provider")
        } finally {
            koinApp.close()
        }
    }

    private companion object {
        val providedByTheSystem: List<KClass<*>> = listOf(
            Context::class,
            Application::class,
            SavedStateHandle::class,
            List::class,
        )

        val builtInline: List<KClass<*>> = listOf(
            AsyncTaskUtils::class,
            CoroutineDispatcher::class,
            CoroutineScope::class,
            Duration::class,
            Flow::class,
            Function0::class,
            Function1::class,
            Function3::class,
            Messenger::class,
            StateFlow::class,
        )

        val passedAsParameter: List<KClass<*>> = listOf(
            Boolean::class,
            CategoryEditNavKey::class,
            CategoryInsightNavKey::class,
            LedgerNavKey::class,
            TagEditNavKey::class,
            TagReportNavKey::class,
            TransactionEditNavKey::class,
        )

        val expectedNavGraphs: Set<String> = setOf(
            "feature_accounts",
            "feature_categories",
            "feature_login",
            "feature_profile",
            "feature_root",
            "feature_settings",
            "feature_transactions",
        )

        val collectedWithGetAll: List<KClass<*>> = listOf(RootFeatureNavGraph::class)
    }
}
