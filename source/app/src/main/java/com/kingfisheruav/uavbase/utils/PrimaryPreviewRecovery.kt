package com.kingfisheruav.uavbase.utils

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun primaryStreamBlocked(primaryEnabled: Boolean?, assistEnabled: Boolean?,
                                  fpvEnabled: Boolean? = null, hasM400Payload: Boolean = false): Boolean =
    (primaryEnabled == false && assistEnabled == true) ||
        (hasM400Payload && fpvEnabled == true && primaryEnabled != true)

/** Called only while the primary preview has a Surface and its page is resumed. */
internal suspend fun monitorPrimaryPreview(
    conflict: Flow<Boolean>,
    showWaiting: (Boolean) -> Unit,
    requestStream: () -> Unit
) {
    conflict.distinctUntilChanged().collectLatest { blocked ->
        if (!blocked) return@collectLatest
        // Pilot may briefly disable all streams when the preview is attached.
        delay(1_500)
        showWaiting(true)
        try {
            requestStream()
            delay(3_000)
            requestStream()
            // Leave the status visible until Pilot changes the state or the preview closes.
            awaitCancellation()
        } finally {
            showWaiting(false)
        }
    }
}
