package app.velor.core.designsystem.component.topbar.enums

import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.resources.ic_menu
import app.velor.core.designsystem.resources.ic_refresh_medium
import org.jetbrains.compose.resources.DrawableResource

enum class TopBarAction(val iconId: DrawableResource) {
    EDIT(Res.drawable.ic_edit),
    MENU(Res.drawable.ic_menu),
    REFRESH(Res.drawable.ic_refresh_medium),
}
