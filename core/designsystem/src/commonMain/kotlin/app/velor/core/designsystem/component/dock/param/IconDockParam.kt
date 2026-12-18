package app.velor.core.designsystem.component.dock.param

import org.jetbrains.compose.resources.DrawableResource

data class IconDockParam(
    val index: Int,
    val iconId: DrawableResource,
    val contentDescription: String? = null
)
