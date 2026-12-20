package app.velor.core.router.navstack

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.subclass
import kotlin.test.Test
import kotlin.test.assertEquals

class SavedStateConfigurationTest {

    @Serializable
    private data class FakeNavKey(val id: Int) : NavKey

    private val fakeNavGraph = object : NavGraph {
        override fun EntryProviderScope<NavKey>.registerEntries() = Unit

        override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
            subclass(RootNavKey::class)
            subclass(SettingsNavKey::class)
            subclass(FakeNavKey::class)
        }
    }

    @Test
    fun `back stack with registered nav keys survives a saved state round trip`() {
        val configuration = savedStateConfiguration(listOf(fakeNavGraph))
        val serializer = ListSerializer(PolymorphicSerializer(NavKey::class))
        val original: List<NavKey> = listOf(
            RootNavKey,
            FakeNavKey(id = 7),
            SettingsNavKey,
        )

        val saved = encodeToSavedState(serializer, original, configuration)
        val restored = decodeFromSavedState(serializer, saved, configuration)

        assertEquals(original, restored)
    }
}
