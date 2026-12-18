package app.velor.core.designsystem.component.switches.enums

import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_close
import org.jetbrains.compose.resources.DrawableResource

enum class SwitchType(
    internal val checkedThumb: DrawableResource,
    internal val uncheckedThumb: DrawableResource
) {
    CHECK(Res.drawable.ic_check, Res.drawable.ic_close)
}
