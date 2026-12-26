package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.ui.interfaces.IntentReceiver
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import kotlinx.datetime.LocalDate

internal interface TransactionEditIntentReceiver : IntentReceiver<TransactionEditIntentReceiver> {
    fun setType(type: TransactionType)
    fun pressAmountKey(key: AmountKey)
    fun setDescription(value: String)
    fun setDate(date: LocalDate)
    fun stepDate(forward: Boolean)
    fun setSettled(value: Boolean)
    fun setAutoSettle(value: Boolean)
    fun setFirstOnStatement(value: Boolean)
    fun selectDayOfMonth(day: Int)
    fun setRepeat(repeat: EntryRepeat)
    fun setInstallmentCount(value: String)
    fun stepInstallments(forward: Boolean)
    fun setInstallmentMode(mode: InstallmentAmountMode)
    fun setExcludedFromTotals(value: Boolean)
    fun setOptionsVisible(visible: Boolean)
    fun setPicker(picker: EntryPicker?)
    fun setCategoryQuery(query: String)
    fun selectCategory(id: String, fromTile: Boolean = false)
    fun selectAccount(id: String)
    fun swapAccounts()
    fun setCounterAmountTargeted(targeted: Boolean)
    fun setDatePickerVisible(visible: Boolean)
    fun setKeypadVisible(visible: Boolean)
    fun createCategory()
    fun createAccount()
    fun applyQuickEntry()
    fun applyRepeat(entry: RepeatableEntry)
    fun save()
    fun retry()
    fun requestClose()
    fun keepEditing()
    fun discard()
}
