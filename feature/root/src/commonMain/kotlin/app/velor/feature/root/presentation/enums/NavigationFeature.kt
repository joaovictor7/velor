package app.velor.feature.root.presentation.enums

import androidx.navigation3.runtime.NavKey
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

internal enum class NavigationFeature(
    val navKey: NavKey,
    val iconId: DrawableResource,
    val textId: StringResource? = null,
) {
    ;

    companion object {
        val bottomNavigationFeatures get() = entries.toList()
    }
}
