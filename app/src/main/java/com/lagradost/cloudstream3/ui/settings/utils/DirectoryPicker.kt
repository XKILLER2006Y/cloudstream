package com.lagradost.cloudstream3.ui.settings.utils

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.fragment.app.Fragment
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.safefile.SafeFile

@Composable
fun rememberDirectoryPicker(
    logTag: String = "DirectoryPicker",
    onSelected: (uri: String, visualPath: String) -> Unit
) = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    // It lies, it can be null if file manager quits.
    if (uri == null) return@rememberLauncherForActivityResult
    val context = CloudStreamApp.context ?: return@rememberLauncherForActivityResult

    try {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: SecurityException) {
            logError(e)
        }

        val filePath = SafeFile.fromUri(context, uri)?.filePath()
        Log.d(logTag, "Selected URI path: $uri - Full path: $filePath")

        // Store the actual URI instead of the path due to permissions; filePath is display-only.
        onSelected(uri.toString(), filePath ?: uri.toString())
    } catch (t: Throwable) {
        logError(t)
    }
}

fun Fragment.getChooseFolderLauncher(dirSelected: (uri: Uri?, path: String?) -> Unit) =
    registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        // It lies, it can be null if file manager quits.
        if (uri == null) {
            dirSelected(null, null)
            return@registerForActivityResult
        }
        val context = context ?: CloudStreamApp.context ?: return@registerForActivityResult
        // RW perms for the path
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: SecurityException) {
            // Some non-system SAF providers grant temporary access but do not expose a
            // persistable grant. Keep the returned URI usable for this session instead
            // of crashing while delivering the picker result.
            logError(e)
        }

        val filePath = SafeFile.fromUri(context, uri)?.filePath()
        Log.d("DirectoryPicker", "Selected URI path: $uri - Full path: $filePath")

        // store the actual URI instead of the path due to permissions.
        // filePath should only be used for cosmetic purposes.
        dirSelected(uri, filePath)
    }
