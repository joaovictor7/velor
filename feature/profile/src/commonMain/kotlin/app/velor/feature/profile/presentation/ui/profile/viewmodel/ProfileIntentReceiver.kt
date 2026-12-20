package app.velor.feature.profile.presentation.ui.profile.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface ProfileIntentReceiver : IntentReceiver<ProfileIntentReceiver> {
    fun openSheet(sheet: ProfileSheet)
    fun closeSheet()
    fun clearError()
    fun saveName(name: String)
    fun submitEmail(newEmail: String, currentPassword: String)
    fun submitPassword(currentPassword: String, newPassword: String)
    fun submitReset()
    fun submitDelete(currentPassword: String?)
    fun confirmDelete()
    fun dismissDeleteConfirm()
    fun dismissPendingEmail()
    fun openExport()
}
