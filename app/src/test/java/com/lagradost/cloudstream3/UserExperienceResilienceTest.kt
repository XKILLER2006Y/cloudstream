package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.plugins.RepositoryManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.result.VideoWatchState
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.ui.result.getWatchProgress
import com.lagradost.cloudstream3.ui.result.getDisplayPosition
import com.lagradost.cloudstream3.ui.result.getRealPosition
import androidx.media3.common.MimeTypes
import com.lagradost.cloudstream3.ui.player.PlayerSubtitleHelper.Companion.toSubtitleMimeType
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin

import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.BackupUtils
import com.lagradost.cloudstream3.utils.DataStoreHelper.PosDur
import com.lagradost.cloudstream3.utils.DataStoreHelper.fixVisual
import org.junit.Assert.assertThrows


/**
 * Validates resilience against common user mistakes, malformed inputs,
 * copy-paste accidents, and protocol variations.
 */
class UserExperienceResilienceTest {

    @Test
    fun parseRepoUrl_handles_normal_https_url() = runBlocking {
        val input = "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json"
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_handles_missing_protocol_scheme() = runBlocking {
        // Users frequently copy URLs without the https:// prefix
        val input = "raw.githubusercontent.com/recloudstream/extensions/master/repo.json"
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_converts_github_blob_web_link_to_raw() = runBlocking {
        // Users often copy the URL directly from GitHub's web browser view
        val input = "https://github.com/recloudstream/extensions/blob/master/repo.json"
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_converts_github_blob_web_link_without_protocol() = runBlocking {
        val input = "github.com/recloudstream/extensions/blob/main/repo.json"
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/main/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_handles_cloudstream_custom_scheme() = runBlocking {
        val input = "cloudstreamrepo://raw.githubusercontent.com/recloudstream/extensions/master/repo.json"
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_strips_accidental_whitespace_and_newlines() = runBlocking {
        val input = "  \r\n  https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json \t \n "
        val parsed = RepositoryManager.parseRepoUrl(input)
        assertEquals("https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json", parsed)
    }

    @Test
    fun parseRepoUrl_rejects_empty_or_whitespace_only() = runBlocking {
        assertNull(RepositoryManager.parseRepoUrl(""))
        assertNull(RepositoryManager.parseRepoUrl("   \n\t "))
    }

    @Test
    fun backupUtils_parses_partial_backup_with_only_datastore() {
        val json = """{"datastore":{"_Bool":{"test_bool":true},"_Int":{"test_int":42}}}"""
        val backup = parseJson<BackupUtils.BackupFile>(json)
        assertNotNull(backup.datastore)
        assertNull(backup.settings)
        assertEquals(true, backup.datastore?.bool?.get("test_bool"))
        assertEquals(42, backup.datastore?.int?.get("test_int"))
    }

    @Test
    fun backupUtils_parses_partial_backup_with_only_settings() {
        val json = """{"settings":{"_String":{"theme":"dark"}}}"""
        val backup = parseJson<BackupUtils.BackupFile>(json)
        assertNull(backup.datastore)
        assertNotNull(backup.settings)
        assertEquals("dark", backup.settings?.string?.get("theme"))
    }

    @Test
    fun backupUtils_parses_empty_json_object() {
        val json = "{}"
        val backup = parseJson<BackupUtils.BackupFile>(json)
        assertNull(backup.datastore)
        assertNull(backup.settings)
    }

    @Test
    fun backupUtils_restore_rejects_empty_backup_file() {
        val emptyBackup = BackupUtils.BackupFile(null, null)
        assertThrows(IllegalArgumentException::class.java) {
            BackupUtils.restore(null, emptyBackup, restoreSettings = true, restoreDataStore = true)
        }
    }

    @Test
    fun toSubtitleMimeType_resolves_vtt_with_query_params() {
        val url = "https://example.com/subtitles/english.vtt?token=xyz123&expires=99999"
        assertEquals(MimeTypes.TEXT_VTT, url.toSubtitleMimeType())
    }

    @Test
    fun toSubtitleMimeType_resolves_ass_and_ssa_subtitles() {
        val assUrl = "https://example.com/subs/anime.ass"
        val ssaUrl = "https://example.com/subs/anime.ssa?key=abc#t=0"
        assertEquals(MimeTypes.TEXT_SSA, assUrl.toSubtitleMimeType())
        assertEquals(MimeTypes.TEXT_SSA, ssaUrl.toSubtitleMimeType())
    }

    @Test
    fun toSubtitleMimeType_resolves_srt_with_token_and_fragment() {
        val srtUrl = "https://example.com/subs/movie.srt?auth=bearer_token#section1"
        assertEquals(MimeTypes.APPLICATION_SUBRIP, srtUrl.toSubtitleMimeType())
    }

    @Test
    fun subtitleData_getFixedUrl_handles_missing_protocol_and_whitespace() {
        val sub1 = SubtitleData(
            originalName = "English",
            nameSuffix = "",
            url = "//example.com/sub.vtt",
            origin = SubtitleOrigin.URL,
            mimeType = MimeTypes.TEXT_VTT,
            headers = emptyMap(),
            languageCode = "en"
        )
        assertEquals("https://example.com/sub.vtt", sub1.getFixedUrl())

        val sub2 = SubtitleData(
            originalName = "English",
            nameSuffix = "",
            url = "   example.com/sub.vtt \n\t ",
            origin = SubtitleOrigin.URL,
            mimeType = MimeTypes.TEXT_VTT,
            headers = emptyMap(),
            languageCode = "en"
        )
        assertEquals("https://example.com/sub.vtt", sub2.getFixedUrl())
    }

    @Test
    fun getWatchProgress_handles_zero_duration_without_NaN() {
        val zeroDurationEp = ResultEpisode(
            headerName = "Test",
            name = "Ep 1",
            poster = null,
            episode = 1,
            seasonIndex = 1,
            season = 1,
            data = "data",
            apiName = "api",
            id = 1,
            index = 0,
            position = 5000L,
            duration = 0L,
            score = null,
            description = null,
            isFiller = false,
            tvType = TvType.TvSeries,
            parentId = 100,
            videoWatchState = VideoWatchState.None,
            totalEpisodeIndex = null,
            airDate = null,
            runTime = null,
            seasonData = null
        )
        val progress = zeroDurationEp.getWatchProgress()
        assertFalse(progress.isNaN())
        assertFalse(progress.isInfinite())
        assertEquals(0.0f, progress, 0.001f)
    }

    private fun createDummyEpisode(position: Long, duration: Long): ResultEpisode {
        return ResultEpisode(
            headerName = "Header",
            name = "Episode",
            poster = null,
            episode = 1,
            seasonIndex = 1,
            season = 1,
            data = "https://data.url",
            apiName = "TestApi",
            id = 42,
            index = 0,
            position = position,
            duration = duration,
            score = null,
            description = null,
            isFiller = false,
            tvType = TvType.TvSeries,
            parentId = 10,
            videoWatchState = VideoWatchState.None
        )
    }

    @Test
    fun getWatchProgress_comprehensive_edge_cases() {
        // Negative duration -> 0.0f
        val negDuration = createDummyEpisode(position = 1000L, duration = -5000L)
        assertEquals(0.0f, negDuration.getWatchProgress(), 0.001f)

        // Zero position, positive duration -> 0.0f
        val startEp = createDummyEpisode(position = 0L, duration = 60000L)
        assertEquals(0.0f, startEp.getWatchProgress(), 0.001f)

        // Exactly halfway (30s / 60s) -> 0.5f
        val halfEp = createDummyEpisode(position = 30000L, duration = 60000L)
        assertEquals(0.5f, halfEp.getWatchProgress(), 0.001f)

        // Beyond 95% threshold (58s / 60s = 96.6%) -> getDisplayPosition snaps to full duration
        val nearEndEp = createDummyEpisode(position = 58000L, duration = 60000L)
        assertEquals(1.0f, nearEndEp.getWatchProgress(), 0.001f)

        // Between 1% and 5% threshold (2s / 100s = 2%) -> snaps to 5% display position
        val earlyEp = createDummyEpisode(position = 2000L, duration = 100000L)
        assertEquals(0.05f, earlyEp.getWatchProgress(), 0.001f)

        // Below 1% threshold (500ms / 100s = 0.5%) -> snaps to 0
        val veryEarlyEp = createDummyEpisode(position = 500L, duration = 100000L)
        assertEquals(0.0f, veryEarlyEp.getWatchProgress(), 0.001f)
    }

    @Test
    fun getRealPosition_comprehensive_boundary_cases() {
        // Zero or negative duration returns 0
        assertEquals(0L, createDummyEpisode(1000L, 0L).getRealPosition())
        assertEquals(0L, createDummyEpisode(1000L, -100L).getRealPosition())

        // <= 5% returns 0
        assertEquals(0L, createDummyEpisode(5000L, 100000L).getRealPosition()) // 5%
        assertEquals(0L, createDummyEpisode(4000L, 100000L).getRealPosition()) // 4%

        // >= 95% returns 0
        assertEquals(0L, createDummyEpisode(95000L, 100000L).getRealPosition()) // 95%
        assertEquals(0L, createDummyEpisode(98000L, 100000L).getRealPosition()) // 98%

        // Within normal playback (6% to 94%) returns exact position
        assertEquals(6000L, createDummyEpisode(6000L, 100000L).getRealPosition())
        assertEquals(50000L, createDummyEpisode(50000L, 100000L).getRealPosition())
        assertEquals(94000L, createDummyEpisode(94000L, 100000L).getRealPosition())
    }

    @Test
    fun getDisplayPosition_comprehensive_boundary_cases() {
        // Zero or negative duration returns 0
        assertEquals(0L, createDummyEpisode(1000L, 0L).getDisplayPosition())
        assertEquals(0L, createDummyEpisode(1000L, -10L).getDisplayPosition())

        // <= 1% returns 0
        assertEquals(0L, createDummyEpisode(1000L, 100000L).getDisplayPosition()) // 1%
        assertEquals(0L, createDummyEpisode(500L, 100000L).getDisplayPosition())  // 0.5%

        // > 1% and <= 5% snaps to 5% of duration
        assertEquals(5000L, createDummyEpisode(2000L, 100000L).getDisplayPosition()) // 2% -> 5000L
        assertEquals(5000L, createDummyEpisode(5000L, 100000L).getDisplayPosition()) // 5% -> 5000L

        // >= 95% returns duration
        assertEquals(100000L, createDummyEpisode(95000L, 100000L).getDisplayPosition())
        assertEquals(100000L, createDummyEpisode(99000L, 100000L).getDisplayPosition())

        // In between returns exact position
        assertEquals(50000L, createDummyEpisode(50000L, 100000L).getDisplayPosition())
    }

    @Test
    fun subtitle_mime_type_comprehensive_matrix() {
        // ASS / SSA variants with casing and parameters
        assertEquals(MimeTypes.TEXT_SSA, "https://example.com/subs.ass".toSubtitleMimeType())
        assertEquals(MimeTypes.TEXT_SSA, "https://example.com/subs.SSA".toSubtitleMimeType())
        assertEquals(MimeTypes.TEXT_SSA, "https://example.com/subs.ass?token=xyz#title".toSubtitleMimeType())

        // VTT variants
        assertEquals(MimeTypes.TEXT_VTT, "https://example.com/subs.vtt".toSubtitleMimeType())
        assertEquals(MimeTypes.TEXT_VTT, "https://example.com/subs.VTT?auth=123".toSubtitleMimeType())

        // SRT variants
        assertEquals(MimeTypes.APPLICATION_SUBRIP, "https://example.com/sub.srt".toSubtitleMimeType())
        assertEquals(MimeTypes.APPLICATION_SUBRIP, "https://example.com/sub.SRT?dl=1".toSubtitleMimeType())

        // XML / TTML variants
        assertEquals(MimeTypes.APPLICATION_TTML, "https://example.com/sub.xml".toSubtitleMimeType())
        assertEquals(MimeTypes.APPLICATION_TTML, "https://example.com/sub.ttml".toSubtitleMimeType())

        // Fallback / Unknown extensions
        assertEquals(MimeTypes.APPLICATION_SUBRIP, "https://example.com/sub.unknown".toSubtitleMimeType())
        assertEquals(MimeTypes.APPLICATION_SUBRIP, "https://example.com/".toSubtitleMimeType())
    }

    @Test
    fun posdur_fixvisual_boundary_matrix() {
        // Zero and negative durations return (0, 0)
        assertEquals(PosDur(0L, 0L), PosDur(0L, 0L).fixVisual())
        assertEquals(PosDur(0L, 0L), PosDur(100L, -500L).fixVisual())

        // Under 1% snaps to 0
        assertEquals(PosDur(0L, 100000L), PosDur(500L, 100000L).fixVisual())

        // Between 1% and 5% snaps to 5%
        assertEquals(PosDur(5000L, 100000L), PosDur(2000L, 100000L).fixVisual())
        assertEquals(PosDur(5000L, 100000L), PosDur(5000L, 100000L).fixVisual())

        // Over 95% snaps to duration (100%)
        assertEquals(PosDur(100000L, 100000L), PosDur(96000L, 100000L).fixVisual())
        assertEquals(PosDur(100000L, 100000L), PosDur(120000L, 100000L).fixVisual())

        // Normal range unchanged
        assertEquals(PosDur(50000L, 100000L), PosDur(50000L, 100000L).fixVisual())
    }
}
