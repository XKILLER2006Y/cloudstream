package com.lagradost.cloudstream4

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.asAwtTransferable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection

@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.getPlainText(): String? = withContext(Dispatchers.IO) {
    try {
        val transferable = this@getPlainText.getClipEntry()?.asAwtTransferable
        if (transferable != null && transferable.isDataFlavorSupported(DataFlavor.stringFlavor))
            transferable.getTransferData(DataFlavor.stringFlavor) as? String
        else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}

@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.setPlainText(
    label: String,
    text: String
) {
    try {
        this.setClipEntry(ClipEntry(StringSelection(text)))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {}
}