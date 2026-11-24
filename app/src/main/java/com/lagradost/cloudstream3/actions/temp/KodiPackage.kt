package com.lagradost.cloudstream3.actions.temp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.lagradost.cloudstream3.actions.OpenInAppAction
import com.lagradost.cloudstream3.ui.result.LinkLoadingResult
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.txt

class KodiPackage : OpenInAppAction(
    appName = txt("Kodi"),
    packageName = "org.xbmc.kodi",
    intentClass = "org.xbmc.kodi.Splash"
) {
    override val oneSource: Boolean = true

    override suspend fun putExtra(
        context: Context,
        intent: Intent,
        video: ResultEpisode,
        result: LinkLoadingResult,
        index: Int?
    ) {
        val link = (if (index != null) result.links.getOrNull(index) else null)
            ?: result.links.firstOrNull()
            ?: return
        val headers = link.getAllHeaders()
        if (headers.isNotEmpty()) {
            val query = headers.entries.joinToString(separator = "&") {
                "${Uri.encode(it.key)}=${Uri.encode(it.value)}"
            }
            intent.data = "${link.url}|$query".toUri()
        } else {
            intent.data = link.url.toUri()
        }
    }

    override fun onResult(activity: Activity, intent: Intent?) = Unit
}
