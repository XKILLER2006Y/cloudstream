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
import androidx.media3.common.MimeTypes
import com.lagradost.cloudstream3.ui.player.PlayerSubtitleHelper.Companion.toSubtitleMimeType
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin

import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.BackupUtils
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
}
