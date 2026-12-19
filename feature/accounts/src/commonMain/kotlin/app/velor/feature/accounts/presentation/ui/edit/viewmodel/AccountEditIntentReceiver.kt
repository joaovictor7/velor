package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.ui.interfaces.IntentReceiver
import kotlinx.datetime.LocalDate

internal interface AccountEditIntentReceiver : IntentReceiver<AccountEditIntentReceiver> {
    fun setName(value: String)
    fun setSigla(value: String)
    fun setKind(kind: AccountKind)
    fun pressBalanceKey(key: AmountKey)
    fun setOpeningDate(date: LocalDate)
    fun setIncludeInTotal(value: Boolean)
    fun setSettleInstallments(value: Boolean)
    fun setBalanceSheetVisible(visible: Boolean)
    fun setDatePickerVisible(visible: Boolean)
    fun setInstitutionPickerVisible(visible: Boolean)
    fun setInstitutionQuery(query: String)
    fun selectInstitution(ispb: String?)
    fun save()
    fun retry()
    fun requestClose()
    fun keepEditing()
    fun discard()
}
