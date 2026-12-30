package app.velor.feature.home.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertDay
import kotlinx.datetime.LocalDate

internal enum class NotificationsStatus { Loading, Ready, Error }

internal data class NotificationsUiState(
    val status: NotificationsStatus = NotificationsStatus.Loading,
    val today: LocalDate? = null,
    val days: List<AlertDay> = emptyList(),
    val unreadIds: Set<String> = emptySet(),
)
