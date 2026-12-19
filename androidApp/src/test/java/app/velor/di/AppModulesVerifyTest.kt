package app.velor.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.common.messaging.Messenger
import app.velor.core.ui.util.AsyncTaskUtils
import kotlinx.coroutines.CoroutineDispatcher
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.reflect.KClass
import kotlin.test.Test

internal class AppModulesVerifyTest {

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
            Messenger::class,
        )

        val passedAsParameter: List<KClass<*>> = listOf(
            Boolean::class,
            CategoryEditNavKey::class,
            TransactionEditNavKey::class,
        )

        val collectedWithGetAll: List<KClass<*>> = listOf(RootFeatureNavGraph::class)
    }
}
