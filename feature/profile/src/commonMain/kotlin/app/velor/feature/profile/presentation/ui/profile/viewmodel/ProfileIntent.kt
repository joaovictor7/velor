package app.velor.feature.profile.presentation.ui.profile.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface ProfileIntent : Intent<ProfileIntentReceiver> {
    data class OpenSheet(private val sheet: ProfileSheet) : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.openSheet(sheet)
    }

    data object CloseSheet : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.closeSheet()
    }

    data object ClearError : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.clearError()
    }

    data class SaveName(private val name: String) : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.saveName(name)

        override fun toString() = "SaveName"
    }

    data class SubmitEmail(private val newEmail: String, private val currentPassword: String) : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) =
            intentReceiver.submitEmail(newEmail, currentPassword)

        override fun toString() = "SubmitEmail"
    }

    data class SubmitPassword(private val currentPassword: String, private val newPassword: String) : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) =
            intentReceiver.submitPassword(currentPassword, newPassword)

        override fun toString() = "SubmitPassword"
    }

    data object SubmitReset : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.submitReset()
    }

    data class SubmitDelete(private val currentPassword: String?) : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.submitDelete(currentPassword)

        override fun toString() = "SubmitDelete"
    }

    data object ConfirmDelete : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.confirmDelete()
    }

    data object DismissDeleteConfirm : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.dismissDeleteConfirm()
    }

    data object DismissPendingEmail : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.dismissPendingEmail()
    }

    data object OpenExport : ProfileIntent {
        override fun execute(intentReceiver: ProfileIntentReceiver) = intentReceiver.openExport()
    }
}
