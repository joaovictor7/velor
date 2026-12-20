package app.velor.feature.root.presentation.ui.root.component

import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.ic_nav_analytics
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.router.enums.RootTabSlot
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_tab_accounts
import app.velor.feature.root.resources.root_tab_analytics
import app.velor.feature.root.resources.root_tab_home
import app.velor.feature.root.resources.root_tab_ledger
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

internal val RootTabSlot.icon: DrawableResource
    get() = when (this) {
        RootTabSlot.HOME -> DesignSystemRes.drawable.ic_nav_home
        RootTabSlot.LEDGER -> DesignSystemRes.drawable.ic_nav_ledger
        RootTabSlot.ANALYTICS -> DesignSystemRes.drawable.ic_nav_analytics
        RootTabSlot.ACCOUNTS -> DesignSystemRes.drawable.ic_nav_accounts
    }

internal val RootTabSlot.label: StringResource
    get() = when (this) {
        RootTabSlot.HOME -> Res.string.root_tab_home
        RootTabSlot.LEDGER -> Res.string.root_tab_ledger
        RootTabSlot.ANALYTICS -> Res.string.root_tab_analytics
        RootTabSlot.ACCOUNTS -> Res.string.root_tab_accounts
    }
