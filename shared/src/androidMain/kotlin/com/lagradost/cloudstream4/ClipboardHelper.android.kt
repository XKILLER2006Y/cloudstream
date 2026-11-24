package com.lagradost.cloudstream4

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import kotlinx.coroutines.CancellationException

actual suspend fun Clipboard.getPlainText(): String? =
    try {
        getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

actual suspend fun Clipboard.setPlainText(
    label: String,
    text: String
) {
    try {
        setClipEntry(
            ClipEntry(
                ClipData.newPlainText(
                    label,
                    text
                )
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {}
}