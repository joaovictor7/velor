package app.velor.feature.settings.presentation.component

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.feature.settings.presentation.model.LastSync
import app.velor.feature.settings.presentation.model.SyncStatusUi
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.sync_email_text
import app.velor.feature.settings.resources.sync_email_text_web
import app.velor.feature.settings.resources.sync_email_title
import app.velor.feature.settings.resources.sync_error_invalid_items
import app.velor.feature.settings.resources.sync_error_invalid_items_web
import app.velor.feature.settings.resources.sync_error_rate_limited
import app.velor.feature.settings.resources.sync_error_server
import app.velor.feature.settings.resources.sync_error_session
import app.velor.feature.settings.resources.sync_error_title
import app.velor.feature.settings.resources.sync_last_other
import app.velor.feature.settings.resources.sync_last_today
import app.velor.feature.settings.resources.sync_offline_text
import app.velor.feature.settings.resources.sync_offline_text_web
import app.velor.feature.settings.resources.sync_offline_title
import app.velor.feature.settings.resources.sync_ok_text
import app.velor.feature.settings.resources.sync_ok_title
import app.velor.feature.settings.resources.sync_pending_text
import app.velor.feature.settings.resources.sync_pending_text_web
import app.velor.feature.settings.resources.sync_pending_title
import app.velor.feature.settings.resources.sync_row_error
import app.velor.feature.settings.resources.sync_row_email
import app.velor.feature.settings.resources.sync_row_offline
import app.velor.feature.settings.resources.sync_row_offline_pending
import app.velor.feature.settings.resources.sync_row_ok
import app.velor.feature.settings.resources.sync_row_ok_never
import app.velor.feature.settings.resources.sync_row_pending
import app.velor.feature.settings.resources.sync_row_running
import app.velor.feature.settings.resources.sync_row_update
import app.velor.feature.settings.resources.sync_running_text
import app.velor.feature.settings.resources.sync_running_title
import app.velor.feature.settings.resources.sync_update_text
import app.velor.feature.settings.resources.sync_update_text_web
import app.velor.feature.settings.resources.sync_update_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val SyncStatusUi.isAlert get() = phase == SyncPhase.Failed || phase == SyncPhase.UpdateRequired

@Composable
internal fun lastSyncText(lastSync: LastSync): String {
    val time = "${lastSync.hour.toString().padStart(2, '0')}:${lastSync.minute.toString().padStart(2, '0')}"
    return if (lastSync.today) {
        stringResource(Res.string.sync_last_today, time)
    } else {
        stringResource(Res.string.sync_last_other, dayMonthText(lastSync.date), time)
    }
}

@Composable
internal fun syncRowSubtitle(status: SyncStatusUi): String = when (status.phase) {
    SyncPhase.Synced -> status.lastSync?.let { stringResource(Res.string.sync_row_ok, lastSyncText(it)) }
        ?: stringResource(Res.string.sync_row_ok_never)
    SyncPhase.Pending -> pluralStringResource(Res.plurals.sync_row_pending, status.sendable, status.sendable)
    SyncPhase.Running -> stringResource(Res.string.sync_row_running)
    SyncPhase.Offline -> if (status.sendable > 0) {
        pluralStringResource(Res.plurals.sync_row_offline_pending, status.sendable, status.sendable)
    } else {
        stringResource(Res.string.sync_row_offline)
    }
    SyncPhase.Failed -> stringResource(
        if (status.failure == SyncFailure.Network) Res.string.sync_row_offline else Res.string.sync_row_error,
    )
    SyncPhase.EmailNotVerified -> stringResource(Res.string.sync_row_email)
    SyncPhase.UpdateRequired -> stringResource(Res.string.sync_row_update)
}

@Composable
internal fun syncTitle(status: SyncStatusUi): String = stringResource(
    when (status.phase) {
        SyncPhase.Synced -> Res.string.sync_ok_title
        SyncPhase.Pending -> Res.string.sync_pending_title
        SyncPhase.Running -> Res.string.sync_running_title
        SyncPhase.Offline -> Res.string.sync_offline_title
        SyncPhase.Failed -> if (status.failure == SyncFailure.Network) {
            Res.string.sync_offline_title
        } else {
            Res.string.sync_error_title
        }
        SyncPhase.EmailNotVerified -> Res.string.sync_email_title
        SyncPhase.UpdateRequired -> Res.string.sync_update_title
    },
)

@Composable
internal fun syncText(status: SyncStatusUi, dataOnDevice: Boolean): String = when (status.phase) {
    SyncPhase.Synced -> stringResource(Res.string.sync_ok_text)
    SyncPhase.Pending -> pluralStringResource(
        if (dataOnDevice) Res.plurals.sync_pending_text else Res.plurals.sync_pending_text_web,
        status.sendable,
        status.sendable,
    )
    SyncPhase.Running -> stringResource(Res.string.sync_running_text)
    SyncPhase.Offline -> stringResource(
        if (dataOnDevice) Res.string.sync_offline_text else Res.string.sync_offline_text_web,
    )
    SyncPhase.Failed -> stringResource(
        when (status.failure) {
            SyncFailure.RateLimited -> Res.string.sync_error_rate_limited
            SyncFailure.Session -> Res.string.sync_error_session
            SyncFailure.InvalidItems ->
                if (dataOnDevice) Res.string.sync_error_invalid_items else Res.string.sync_error_invalid_items_web
            SyncFailure.Network -> Res.string.sync_offline_text_web
            SyncFailure.Server, null -> Res.string.sync_error_server
        },
    )
    SyncPhase.EmailNotVerified -> stringResource(
        if (dataOnDevice) Res.string.sync_email_text else Res.string.sync_email_text_web,
    )
    SyncPhase.UpdateRequired -> stringResource(
        if (dataOnDevice) Res.string.sync_update_text else Res.string.sync_update_text_web,
    )
}
