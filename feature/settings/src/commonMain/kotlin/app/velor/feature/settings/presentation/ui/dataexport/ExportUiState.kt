package app.velor.feature.settings.presentation.ui.dataexport

import app.velor.core.domain.finance.exchange.ExportedData
import app.velor.core.domain.finance.exchange.ImportIssue
import app.velor.core.ui.file.HandOffResult

internal class ExportFile(val name: String, val bytes: ByteArray) {
    override fun toString() = "ExportFile(size=${bytes.size})"
}

internal data class ExportCounts(
    val accounts: Int,
    val categories: Int,
    val tags: Int,
    val series: Int,
    val transactions: Int,
    val deletedOccurrences: Int,
)

internal enum class ExportStep { Intro, Preparing, Ready, Failed, Unavailable, Error }

internal enum class DeliveryKind { Save, Share }

internal data class DeliveryRequest(val kind: DeliveryKind)

internal data class ExportUiState(
    val step: ExportStep = ExportStep.Intro,
    val file: ExportFile? = null,
    val counts: ExportCounts? = null,
    val issues: List<ImportIssue> = emptyList(),
    val issueTotal: Int = 0,
    val request: DeliveryRequest? = null,
    val lastDelivery: HandOffResult? = null,
    val dataOnDevice: Boolean = true,
) {
    val delivering get() = request != null

    fun ready(data: ExportedData) = copy(
        step = ExportStep.Ready,
        file = ExportFile(data.fileName, data.bytes),
        counts = ExportCounts(
            data.accounts, data.categories, data.tags, data.series, data.transactions, data.deletedOccurrences,
        ),
    )
}
