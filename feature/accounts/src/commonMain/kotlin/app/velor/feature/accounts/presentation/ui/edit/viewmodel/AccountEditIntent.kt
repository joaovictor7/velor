package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.ui.interfaces.Intent

internal sealed interface AccountEditIntent : Intent<AccountEditIntentReceiver> {
    data class SetName(private val value: String) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setName(value)
        override fun toString() = "SetName"
    }

    data class SetSigla(private val value: String) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setSigla(value)
        override fun toString() = "SetSigla"
    }

    data class SetKind(private val kind: AccountKind) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setKind(kind)
    }

    data class SetCurrencySheetVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setCurrencySheetVisible(visible)
    }

    data class SelectCurrency(private val currency: String) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.selectCurrency(currency)
    }

    data class PressBalanceKey(private val key: AmountKey) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.pressBalanceKey(key)
        override fun toString() = "PressBalanceKey"
    }

    data class SetIncludeInTotal(private val value: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setIncludeInTotal(value)
    }

    data class SetClosingSheetVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setClosingSheetVisible(visible)
    }

    data class SelectClosingDay(private val day: Int) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.selectClosingDay(day)
    }

    data object ClearStatement : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.clearStatement()
    }

    data class SetBalanceSheetVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setBalanceSheetVisible(visible)
    }

    data class SetInstitutionPickerVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setInstitutionPickerVisible(visible)
    }

    data class SetInstitutionQuery(private val query: String) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setInstitutionQuery(query)
    }

    data class SelectInstitution(private val ispb: String?) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.selectInstitution(ispb)
    }

    data object UseTypedName : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.useTypedName()
    }

    data object Save : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.save()
    }

    data object ToggleArchive : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.toggleArchive()
    }

    data object RequestDelete : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.requestDelete()
    }

    data object DismissDelete : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.dismissDelete()
    }

    data object ConfirmDelete : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.confirmDelete()
    }

    data object Retry : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.retry()
    }

    data object RequestClose : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.requestClose()
    }

    data object KeepEditing : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.keepEditing()
    }

    data object Discard : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.discard()
    }
}
