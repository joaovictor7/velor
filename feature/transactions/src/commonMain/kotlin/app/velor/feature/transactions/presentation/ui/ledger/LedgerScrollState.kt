package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget

private const val LEADING_ITEMS = 1

@Composable
internal fun rememberLedgerScrollState(): LedgerScrollState {
    val list = rememberLazyListState()
    return remember(list) { LedgerScrollState(list) }
}

internal class LedgerScrollState(val list: LazyListState) {
    fun todayIndex(items: List<LedgerListItem>): Int? =
        items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
            .takeIf { it >= 0 }?.plus(LEADING_ITEMS)

    fun nextHeaderIndex(items: List<LedgerListItem>): Int? {
        val today = items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
        val next = if (today < 0) -1 else items.drop(today + 1).indexOfFirst {
            it is LedgerListItem.DayHeader || it is LedgerListItem.GroupHeader
        }
        return next.takeIf { it >= 0 }?.plus(today + 1 + LEADING_ITEMS)
    }

    @Composable
    fun todayAbove(todayIndex: Int?, nextHeaderIndex: Int?): State<Boolean?> =
        remember(todayIndex, nextHeaderIndex) {
            derivedStateOf {
                when {
                    todayIndex == null -> null
                    nextHeaderIndex != null && list.firstVisibleItemIndex >= nextHeaderIndex -> true
                    (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) < todayIndex -> false
                    else -> null
                }
            }
        }

    suspend fun scrollTo(items: List<LedgerListItem>, target: ScrollTarget) {
        val index = scrollIndexOf(items, target)
        list.scrollToItem(if (index < 0) 0 else index + LEADING_ITEMS)
    }

    suspend fun animateTo(index: Int) {
        list.animateScrollToItem(index)
    }

    suspend fun keepVisible(items: List<LedgerListItem>, entryId: String?) {
        val index = items.indexOfFirst {
            entryId != null &&
                ((it as? LedgerListItem.Entry)?.entry?.id == entryId ||
                    (it as? LedgerListItem.GroupEntry)?.entry?.id == entryId)
        }
        if (index < 0) return
        withFrameNanos {}
        val layout = list.layoutInfo
        val visible = layout.visibleItemsInfo.any {
            it.key == items[index].key && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!visible) list.scrollToItem(index + LEADING_ITEMS, -layout.viewportSize.height / 2)
    }
}

internal fun scrollIndexOf(items: List<LedgerListItem>, target: ScrollTarget): Int = when (target) {
    ScrollTarget.Top -> -1
    ScrollTarget.Today -> items.indexOfFirst { it is LedgerListItem.DayHeader && it.today }
    is ScrollTarget.Day -> {
        val group = items.indexOfFirst { it is LedgerListItem.GroupHeader }
        if (target.date.day == 1 && group >= 0) {
            group
        } else {
            val headers = items.withIndex().filter { it.value is LedgerListItem.DayHeader }
            val hit = headers.firstOrNull { (it.value as LedgerListItem.DayHeader).date <= target.date }
                ?: headers.lastOrNull()
            hit?.index ?: -1
        }
    }
}
