package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.syncproviders.AuthToken
import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.ui.library.ListSorting
import com.lagradost.cloudstream3.utils.txt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.OffsetDateTime

class Wave3HomeSearchLibrarySyncTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun homeViewModel_outerFinallyAndOnClearedAndAutoloadSafe_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeViewModel.kt")
            .readText().replace("\r\n", "\n")

        assertTrue("autoloadRepo must use firstOrNull with noneApi fallback", src.contains("apis.firstOrNull { it.hasMainPage } } ?: noneApi"))
        assertTrue("onCleared must cancel onGoingLoad", src.contains("onGoingLoad?.cancel()"))
        assertTrue("onCleared must cancel addJob", src.contains("addJob?.cancel()"))

        val loadStart = src.indexOf("private fun load(api: MainAPI")
        val loadEnd = src.indexOf("fun click(callback: SearchClickCallback)")
        assertTrue(loadStart > 0 && loadEnd > loadStart)
        val loadBlock = src.substring(loadStart, loadEnd)
        assertTrue("load() must wrap body in try/finally", loadBlock.contains("} finally {\n            if (isCurrentlyLoadingName == api.name)"))
        assertEquals(1, Regex("""isCurrentlyLoadingName = null""").findAll(loadBlock).count())
    }

    @Test
    fun searchViewModel_volatileIndexAndSnapshotPosting_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchViewModel.kt")
            .readText().replace("\r\n", "\n")

        assertTrue("currentSearchIndex must be @Volatile", src.contains("@Volatile\n    private var currentSearchIndex = 0"))
        assertTrue("search() must snapshot expandableSearches under searchMutex", src.contains("val finalSnapshot = synchronized(searchMutex) { HashMap(expandableSearches) }"))
        assertFalse("search() must not allocate a separate local lock object", src.contains("val lock = Any()"))
    }

    @Test
    fun libraryViewModel_copyPagesOnSortAndCancelInOnCleared_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryViewModel.kt")
            .readText().replace("\r\n", "\n")

        assertTrue("switchList must look up target directly", src.contains("availableSyncApis.firstOrNull { it.name == name }"))
        assertTrue("sort must create copied SyncAPI.Page instances", src.contains("val sortedPages = items.map { page ->\n            SyncAPI.Page(page.title, page.items.toList())"))
        assertTrue("onCleared must cancel reloadJob", src.contains("reloadJob?.cancel()"))
        assertTrue("onCleared must cancel sortJob", src.contains("sortJob?.cancel()"))

        val original = SyncAPI.Page(
            txt("Watching"),
            listOf(
                SyncAPI.LibraryItem("Zebra", "u1", "1", 0, 12, null, 1L, "MAL", TvType.Anime, null, null, null, null),
                SyncAPI.LibraryItem("Alpha", "u2", "2", 0, 12, null, 2L, "MAL", TvType.Anime, null, null, null, null),
            )
        )
        val sortedCopy = SyncAPI.Page(original.title, original.items.toList()).apply {
            sort(ListSorting.AlphabeticalA, null)
        }
        assertEquals("Zebra", original.items.first().name)
        assertEquals("Alpha", sortedCopy.items.first().name)
    }

    @Test
    fun authRepo_handlesNotImplementedRefreshAndRethrowsCancellation_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthRepo.kt")
            .readText().replace("\r\n", "\n")

        assertTrue("freshAuth must catch NotImplementedError", src.contains("catch (_: NotImplementedError)"))
        assertTrue("logout must rethrow CancellationException", src.contains("catch (e: kotlinx.coroutines.CancellationException) {\n                throw e"))
    }

    @Test
    fun malApi_iso8601TimestampsAndRootLocale_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/syncproviders/providers/MALApi.kt")
            .readText().replace("\r\n", "\n")

        assertFalse("MALApi must not use Locale.getDefault()", src.contains("Locale.getDefault()"))
        assertTrue("parseDateLong must handle ISO-8601 OffsetDateTime", src.contains("OffsetDateTime.parse(string).toEpochSecond()"))
        assertNotNull(OffsetDateTime.parse("2026-11-29T08:15:30+00:00").toEpochSecond())
        assertNotNull(OffsetDateTime.parse("2026-11-29T08:15:30Z").toEpochSecond())
    }

    @Test
    fun cloudStreamApp_delegatesUncaughtExceptionHandler_verified() {
        val src = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/CloudStreamApp.kt")
            .readText().replace("\r\n", "\n")

        assertTrue("CloudStreamApp must capture prior handler", src.contains("Thread.getDefaultUncaughtExceptionHandler()"))
        assertTrue("ExceptionHandler must delegate on non-restart", src.contains("defaultHandler.uncaughtException(thread, error)"))
    }

    @Test
    fun localizedStrings_haveFormattedFalseForPercentLiteral() {
        val targets = listOf(
            "app/src/main/res/values-b+hu/strings.xml" to "extra_brightness_settings_des",
            "app/src/main/res/values-b+nl/strings.xml" to "volume_exceeded_100",
            "app/src/main/res/values-b+de/strings.xml" to "extra_brightness_settings_des",
            "app/src/main/res/values-b+es/strings.xml" to "extra_brightness_settings_des",
            "app/src/main/res/values-b+hr/strings.xml" to "extra_brightness_settings_des",
            "app/src/main/res/values-b+pt+BR/strings.xml" to "extra_brightness_settings_des",
            "app/src/main/res/values-b+it/strings.xml" to "extra_brightness_settings_des",
        )
        targets.forEach { (path, key) ->
            val content = resolveProjectFile(path).readText()
            assertTrue(
                "$path missing formatted=\"false\" on $key",
                content.contains("""<string name="$key" formatted="false">""")
            )
        }
    }
}
