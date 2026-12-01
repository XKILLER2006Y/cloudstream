package com.lagradost.cloudstream3.actions.temp.fcast

import android.content.Context
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getActivity
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.actions.VideoClickAction
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.result.LinkLoadingResult
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.txt
import com.lagradost.cloudstream3.utils.DataStoreHelper.getViewPos
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showBottomDialog

class FcastAction: VideoClickAction() {
    override val name = txt("Fcast to device")

    override val oneSource = true

    override val sourceTypes = setOf(
        ExtractorLinkType.VIDEO,
        ExtractorLinkType.DASH,
        ExtractorLinkType.M3U8
    )

    override fun shouldShow(context: Context?, video: ResultEpisode?) = FcastManager.currentDevices.isNotEmpty()

    override suspend fun runAction(
        context: Context?,
        video: ResultEpisode,
        result: LinkLoadingResult,
        index: Int?
    ) {
        val link = result.links.getOrNull(index ?: 0) ?: return
        val devices = FcastManager.currentDevices.toList()
        uiThread {
            context?.getActivity()?.showBottomDialog(
                devices.map { it.name },
                -1,
                txt(R.string.player_settings_select_cast_device).asString(context),
                false,
                {}) { selectedIndex ->
                ioSafe {
                    val position = getViewPos(video.id)?.position
                    castTo(devices.getOrNull(selectedIndex), link, position)
                }
            }
        }
    }

    private fun castTo(device: PublicDeviceInfo?, link: ExtractorLink, position: Long?) {
        val host = device?.host ?: return
        try {
            val mergedHeaders = buildMap {
                if (link.headers.keys.none { it.equals("user-agent", ignoreCase = true) }) {
                    put("user-agent", USER_AGENT)
                }
                if (link.referer.isNotBlank() && link.headers.keys.none { it.equals("referer", ignoreCase = true) }) {
                    put("referer", link.referer)
                }
                putAll(link.headers)
            }
            FcastSession(host).use { session ->
                session.sendMessageSync(
                    Opcode.Play,
                    PlayMessage(
                        link.type.getMimeType(),
                        link.url,
                        time = position?.let { it / 1000.0 },
                        headers = mergedHeaders
                    )
                )
            }
        } catch (e: Exception) {
            logError(e)
            showToast(e.localizedMessage ?: "Failed to cast to ${device.name}")
        }
    }
}
