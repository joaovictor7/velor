package app.velor.feature.insights.presentation.ui.insights.viewmodel

import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.ui.interfaces.IntentReceiver
import kotlinx.datetime.LocalDate

internal interface InsightsIntentReceiver : IntentReceiver<InsightsIntentReceiver> {
    fun retry()
    fun selectTab(tab: InsightsTab)
    fun openFilters()
    fun closeFilters()
    fun selectPeriod(period: InsightsPeriod)
    fun setCustomStart(date: LocalDate)
    fun setCustomEnd(date: LocalDate)
    fun toggleAccount(id: String)
    fun clearAccounts()
    fun setIncludePending(includePending: Boolean)
    fun clearFilters()
    fun openCategory(id: String)
}
