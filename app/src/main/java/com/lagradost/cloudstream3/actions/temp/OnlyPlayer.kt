package com.lagradost.cloudstream3.actions.temp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import com.lagradost.cloudstream3.actions.OpenInAppAction
import com.lagradost.cloudstream3.ui.result.LinkLoadingResult
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.txt

/** https://github.com/Kindness-Kismet/only_player/tree/main
 * https://github.com/Kindness-Kismet/only_player/blob/main/feature/player/src/main/java/one/only/player/feature/player/PlayerActivity.kt */
class OnlyPlayer : OpenInAppAction(
    txt("Only Player"),
    "one.only.player",
    intentClass = "one.only.player.feature.player.PlayerActivity"
) {
    override val oneSource = true
    override suspend fun putExtra(
        context: Context,
        intent: Intent,
        video: ResultEpisode,
        result: LinkLoadingResult,
        index: Int?
    ) {
        val link = (if (index != null) result.links.getOrNull(index) else null) ?: result.links.firstOrNull() ?: return
        intent.apply {
            setData(link.url.toUri())

            putExtra("headers", Bundle().apply {
                for ((key, value) in link.headers) {
                    putString(key, value)
                }
            })
        }
    }

    override fun onResult(activity: Activity, intent: Intent?) {
        /* onResult does not get called */
    }
}