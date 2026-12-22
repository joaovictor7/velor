package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.ui.interfaces.IntentReceiver

internal interface AccountEditIntentReceiver : IntentReceiver<AccountEditIntentReceiver> {
    fun setName(value: String)
    fun setSigla(value: String)
    fun setKind(kind: AccountKind)
    fun setCurrencySheetVisible(visible: Boolean)
    fun selectCurrency(currency: String)
    fun pressBalanceKey(key: AmountKey)
    fun setIncludeInTotal(value: Boolean)
    fun setClosingSheetVisible(visible: Boolean)
    fun selectClosingDay(day: Int)
    fun clearStatement()
    fun setBalanceSheetVisible(visible: Boolean)
    fun setInstitutionPickerVisible(visible: Boolean)
    fun setInstitutionQuery(query: String)
    fun selectInstitution(ispb: String?)
    fun useTypedName()
    fun save()
    fun toggleArchive()
    fun requestDelete()
    fun dismissDelete()
    fun confirmDelete()
    fun retry()
    fun requestClose()
    fun keepEditing()
    fun discard()
}
