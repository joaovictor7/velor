package app.velor.core.designsystem.component.textfield.enums

import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_calendar
import app.velor.core.designsystem.resources.ic_cancel
import app.velor.core.designsystem.resources.ic_error
import app.velor.core.designsystem.resources.ic_search
import org.jetbrains.compose.resources.DrawableResource

enum class TextFieldIcon(val iconId: DrawableResource) {
    CLEAR_TEXT(Res.drawable.ic_cancel),
    ERROR(Res.drawable.ic_error),
    SEARCH(Res.drawable.ic_search),
    CALENDAR(Res.drawable.ic_calendar)
}
