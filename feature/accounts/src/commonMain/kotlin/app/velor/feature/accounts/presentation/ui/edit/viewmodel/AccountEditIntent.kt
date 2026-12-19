package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.ui.interfaces.Intent
import kotlinx.datetime.LocalDate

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

    data class PressBalanceKey(private val key: AmountKey) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.pressBalanceKey(key)
        override fun toString() = "PressBalanceKey"
    }

    data class SetOpeningDate(private val date: LocalDate) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setOpeningDate(date)
    }

    data class SetIncludeInTotal(private val value: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setIncludeInTotal(value)
    }

    data class SetSettleInstallments(private val value: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.setSettleInstallments(value)
    }

    data class SetBalanceSheetVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setBalanceSheetVisible(visible)
    }

    data class SetDatePickerVisible(private val visible: Boolean) : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) =
            intentReceiver.setDatePickerVisible(visible)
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

    data object Save : AccountEditIntent {
        override fun execute(intentReceiver: AccountEditIntentReceiver) = intentReceiver.save()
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
