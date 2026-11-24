package com.lagradost.cloudstream3.actions.temp

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.lagradost.cloudstream3.actions.OpenInAppAction
import com.lagradost.cloudstream3.actions.updateDurationAndPosition
import com.lagradost.cloudstream3.ui.result.LinkLoadingResult
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.DataStoreHelper.getViewPos
import com.lagradost.cloudstream3.utils.txt

class NovaPlayer : OpenInAppAction(
    appName = txt("NOVA Video Player"),
    packageName = "org.courville.nova",
    intentClass = "com.archos.mediacenter.video.player.PlayerActivity"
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
        intent.setDataAndType(link.url.toUri(), "video/*")
        intent.putExtra("title", video.name)
        intent.putExtra("return_result", true)
        val position = getViewPos(video.id)?.position ?: 0L
        intent.putExtra("position", position)
    }

    override fun onResult(activity: Activity, intent: Intent?) {
        if (intent == null) return
        val position = intent.getLongExtra("position", -1L).takeIf { it >= 0L }
            ?: intent.getIntExtra("position", -1).toLong()
        val duration = intent.getLongExtra("duration", -1L).takeIf { it >= 0L }
            ?: intent.getIntExtra("duration", -1).toLong()
        updateDurationAndPosition(position, duration)
    }
}
