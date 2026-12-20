package app.velor.core.designsystem.component.account

import androidx.compose.runtime.Immutable
import app.velor.core.designsystem.component.chart.enums.DeltaTrend

@Immutable
class AccountTrend(val text: String, val trend: DeltaTrend, val description: String? = null)

@Immutable
class AccountWeight(val fraction: Float, val label: String, val description: String? = null)
