package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import kotlinx.datetime.LocalDate

internal sealed interface TransactionEditIntent : Intent<TransactionEditIntentReceiver> {
    data class SetType(private val type: TransactionType) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setType(type)
    }

    data class SetAmount(private val amount: AmountInput) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setAmount(amount)
        override fun toString() = "SetAmount"
    }

    data class SetCounterAmount(private val amount: AmountInput) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setCounterAmount(amount)
        override fun toString() = "SetCounterAmount"
    }

    data class SetDescription(private val value: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setDescription(value)
        override fun toString() = "SetDescription"
    }

    data class SubmitDescription(private val value: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.submitDescription(value)
        override fun toString() = "SubmitDescription"
    }

    data class SetDate(private val date: LocalDate) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setDate(date)
    }

    data class StepDate(private val forward: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.stepDate(forward)
    }

    data class SetSettled(private val value: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setSettled(value)
    }

    data class SetAutoSettle(private val value: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setAutoSettle(value)
    }

    data class SetFirstOnStatement(private val value: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.setFirstOnStatement(value)
    }

    data class SetRepeat(private val repeat: EntryRepeat) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setRepeat(repeat)
    }

    data class SelectDayOfMonth(private val day: Int) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.selectDayOfMonth(day)
    }

    data class SelectScope(private val scope: SeriesScope) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.selectScope(scope)
    }

    data class SetInstallmentCount(private val value: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.setInstallmentCount(value)
    }

    data class StepInstallments(private val forward: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.stepInstallments(forward)
    }

    data class SetInstallmentMode(private val mode: InstallmentAmountMode) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.setInstallmentMode(mode)
    }

    data class SetExcludedFromTotals(private val value: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.setExcludedFromTotals(value)
    }

    data class SetOptionsVisible(private val visible: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setOptionsVisible(visible)
    }

    data class SetPicker(private val picker: EntryPicker?) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setPicker(picker)
    }

    data class SetCategoryQuery(private val query: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setCategoryQuery(query)
        override fun toString() = "SetCategoryQuery"
    }

    data class SelectCategory(private val id: String, private val fromTile: Boolean = false) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.selectCategory(id, fromTile)
    }

    data class SelectAccount(private val id: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.selectAccount(id)
    }

    data class SetDatePickerVisible(private val visible: Boolean) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) =
            intentReceiver.setDatePickerVisible(visible)
    }

    data object SwapAccounts : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.swapAccounts()
    }

    data object CreateCategory : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.createCategory()
    }

    data object CreateAccount : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.createAccount()
    }

    data class SetTagQuery(private val query: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.setTagQuery(query)
        override fun toString() = "SetTagQuery"
    }

    data class ToggleTag(private val id: String) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.toggleTag(id)
    }

    data object CreateTag : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.createTag()
    }

    data object ApplyQuickEntry : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.applyQuickEntry()
    }

    data class ApplyRepeat(val entry: RepeatableEntry) : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.applyRepeat(entry)

        override fun toString() = "ApplyRepeat"
    }

    data object Save : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.save()
    }

    data object Retry : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.retry()
    }

    data object RequestClose : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.requestClose()
    }

    data object KeepEditing : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.keepEditing()
    }

    data object Discard : TransactionEditIntent {
        override fun execute(intentReceiver: TransactionEditIntentReceiver) = intentReceiver.discard()
    }
}
