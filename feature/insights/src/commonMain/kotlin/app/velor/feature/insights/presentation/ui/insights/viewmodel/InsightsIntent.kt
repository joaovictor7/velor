package app.velor.feature.insights.presentation.ui.insights.viewmodel

import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.ui.interfaces.Intent
import kotlinx.datetime.LocalDate

internal sealed interface InsightsIntent : Intent<InsightsIntentReceiver> {
    data object Retry : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.retry()
    }

    data class SelectTab(private val tab: InsightsTab) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.selectTab(tab)
    }

    data class EntryAnimationShown(private val entry: InsightsEntry) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.entryAnimationShown(entry)
    }

    data object OpenFilters : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.openFilters()
    }

    data object CloseFilters : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.closeFilters()
    }

    data class SelectPeriod(private val period: InsightsPeriod) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.selectPeriod(period)
    }

    data class SetCustomRange(private val start: LocalDate, private val end: LocalDate) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.setCustomRange(start, end)
    }

    data class ToggleAccount(private val id: String) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.toggleAccount(id)
    }

    data object ClearAccounts : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.clearAccounts()
    }

    data class SetIncludePending(private val includePending: Boolean) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.setIncludePending(includePending)
    }

    data object ClearFilters : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.clearFilters()
    }

    data class OpenCategory(private val id: String) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.openCategory(id)
    }

    data class SelectCategory(private val id: String) : InsightsIntent {
        override fun execute(intentReceiver: InsightsIntentReceiver) = intentReceiver.selectCategory(id)
    }
}
