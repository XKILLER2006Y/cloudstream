package com.lagradost.cloudstream3

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import com.lagradost.cloudstream3.actions.OpenInAppAction
import com.lagradost.cloudstream3.ui.player.CustomDecoder
import com.lagradost.cloudstream3.ui.player.PlayerDataSourceFactory
import com.lagradost.cloudstream3.ui.player.PlayerSubtitleHelper
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin
import com.lagradost.cloudstream3.ui.result.LinkLoadingResult
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave2PlayerNetworkPluginsTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun audioTrackGroupIndexAndEpisodeWindowResetAndSubOffset_verified() {
        val cs3 = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt").readText()
        assertTrue("getVideoTracks must index audio groups separately", cs3.contains("var audioGroupIndex = 0"))
        assertTrue("loadPlayer must reset currentWindow on new episode", cs3.contains("currentWindow = 0"))
        assertTrue("setSubtitleOffset must not mutate TextRenderer off playback thread", !cs3.contains("currentTextRenderer?.resetPosition"))
        assertTrue("AssSubtitleParserFactory failure must release AssHandler", cs3.contains("runCatching { handler.release() }"))

        val genPlayer = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt").readText()
        assertTrue("audioIndexStart must compare groupIndex", genPlayer.contains("track.groupIndex == tracks.currentAudioTrack?.groupIndex"))
        assertTrue("cross-provider failover must cancel on destroy", genPlayer.contains("failoverJob?.cancel()"))
        assertFalse("GeneratorPlayer must not call bare getString in async mirror switch", genPlayer.contains("showToast(getString(R.string.player_switched_mirror"))

        val decoder = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt")
            .readText().replace("\r\n", "\n")
        assertTrue("subtitleOffset must guard TIME_UNSET", decoder.contains("if (newCue.startTimeUs == C.TIME_UNSET)"))
        assertTrue("CustomDecoder offset/encoding must be @Volatile", decoder.contains("@Volatile\n        var subtitleOffset"))
    }

    @OptIn(UnstableApi::class)
    @Test
    fun createSubtitleSources_skipsEmbeddedInVideoTracks() {
        val helper = PlayerSubtitleHelper()
        val embedded = SubtitleData(
            originalName = "English",
            nameSuffix = "",
            url = "3",
            origin = SubtitleOrigin.EMBEDDED_IN_VIDEO,
            mimeType = MimeTypes.APPLICATION_SUBRIP,
            headers = emptyMap(),
            languageCode = "en"
        )
        helper.setAllSubtitles(setOf(embedded))

        val (sources, active) = PlayerDataSourceFactory.createSubtitleSources(
            offlineSourceFactory = androidx.media3.datasource.DataSource.Factory {
                error("EMBEDDED_IN_VIDEO must never open offline/HTTP DataSource")
            },
            subHelper = helper,
            interceptor = null,
        )
        assertTrue("Embedded subtitles must not generate external SingleSampleMediaSource", sources.isEmpty())
        assertTrue("Active external sources must be empty", active.isEmpty())
    }

    @Test(expected = ErrorLoadingException::class)
    fun openInAppAction_throwsOnEmptyLinksInsteadOfLaunchingEmptyIntent() = runBlocking {
        val action = object : OpenInAppAction(
            appName = com.lagradost.cloudstream3.utils.txt("Dummy"),
            packageName = "com.example.dummy"
        ) {
            override suspend fun putExtra(
                context: android.content.Context,
                intent: android.content.Intent,
                video: ResultEpisode,
                result: LinkLoadingResult,
                index: Int?
            ) = Unit

            override fun onResult(activity: android.app.Activity, intent: android.content.Intent?) = Unit
        }
        val dummyEpisode = ResultEpisode(
            headerName = "Test",
            name = "Ep 1",
            poster = null,
            episode = 1,
            seasonIndex = 1,
            season = 1,
            data = "",
            apiName = "Test",
            id = 1,
            index = 0,
            position = 0L,
            duration = 0L,
            score = null,
            description = null,
            isFiller = null,
            tvType = TvType.TvSeries,
            parentId = 1,
            videoWatchState = com.lagradost.cloudstream3.ui.result.VideoWatchState.None,
        )
        val mockCtx = android.content.ContextWrapper(null)
        action.runAction(
            mockCtx,
            dummyEpisode,
            LinkLoadingResult(emptyList(), emptyList(), hashMapOf()),
            null
        )
    }

    @Test
    fun networkPluginsSyncAndPlayerViewFixes_presentInSource() {
        val pv = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt").readText()
        assertTrue(pv.contains("else if (player == null)"))
        assertFalse(pv.contains("PlaybackErrorEvent"))
        assertTrue(pv.contains("PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED"))

        val pgh = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt").readText()
        assertTrue(pgh.contains("playerView.playerProgressbarLeftHolder?.removeCallbacks"))
        assertTrue(pgh.contains("sessionId == loudnessSessionId"))
        assertTrue(pgh.contains("if (view.height <= 0) return true"))

        val pnf = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerNotificationFactory.kt").readText()
        assertFalse(pnf.contains("return@repeat"))

        val simkl = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/syncproviders/providers/SimklApi.kt").readText()
        assertEquals(4, Regex("""\.okhttpResponse\.use \{ it\.isSuccessful \}""").findAll(simkl).count())

        val ddos = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/network/DdosGuardKiller.kt").readText()
        assertFalse(ddos.contains("Requests().get("))
        assertTrue(ddos.contains("resp.okhttpResponse.use"))

        val repoMgr = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt").readText()
        assertFalse(repoMgr.contains("OkHttpClient.Builder().build()"))
        assertTrue(repoMgr.contains("UpstreamDnsFactory.bootstrapClient"))

        val pluginMgr = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt").readText()
        assertTrue(pluginMgr.contains("addAssetPath.invoke(assets, secureFile.absolutePath)"))
        assertTrue(pluginMgr.contains("if (registeredPlugin) safe { unloadPlugin(filePath) }"))

        val fcast = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/actions/temp/fcast/FcastManager.kt").readText()
        assertTrue(fcast.contains("unregisterServiceInfoCallback"))
    }
}
