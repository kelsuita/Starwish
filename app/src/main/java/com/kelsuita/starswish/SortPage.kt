package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.*
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.SortCard
import com.kelsuita.starswish.ui.SortPageState
import com.kelsuita.starswish.ui.SortWriteQueue

internal data class SortRow(val title: String, val amount: Long, val currency: String = CNY)

@Composable
internal fun SortPage(
    state: SortPageState,
    queue: SortWriteQueue,
    scrollState: ScrollState,
    viewportTop: Float,
    viewportHeight: Float,
    row: (String) -> SortRow?,
    onPersist: (List<String>) -> Unit,
) {
    DisposableEffect(queue, state) {
        onDispose {
            state.finishDrag()
            queue.flush()
        }
    }
    state.order.value.forEach { id ->
        key(id) {
            val item = row(id)
            if (item != null) {
                SortCard(item.title, Money.display(item.amount, item.currency), id, state.order,
                    scrollState, viewportTop, viewportHeight, state.drag, onPersist = onPersist)
            }
        }
    }
}
