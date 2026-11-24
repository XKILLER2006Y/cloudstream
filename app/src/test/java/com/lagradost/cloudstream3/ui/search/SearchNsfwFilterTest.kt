package com.lagradost.cloudstream3.ui.search

import com.lagradost.cloudstream3.Score
import com.lagradost.cloudstream3.SearchQuality
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchNsfwFilterTest {
    private data class FakeSearchResponse(
        override val name: String,
        override val url: String,
        override val apiName: String = "MixedProvider",
        override var type: TvType?,
        override var posterUrl: String? = null,
        override var posterHeaders: Map<String, String>? = null,
        override var id: Int? = null,
        override var quality: SearchQuality? = null,
        override var score: Score? = null,
    ) : SearchResponse

    @Test
    fun `filterSearchItems strips NSFW when allowNsfw is false`() {
        val items = listOf(
            FakeSearchResponse("Movie One", "https://example.com/1", type = TvType.Movie),
            FakeSearchResponse("Adult Clip", "https://example.com/2", type = TvType.NSFW),
            FakeSearchResponse("Series One", "https://example.com/3", type = TvType.TvSeries),
            FakeSearchResponse("Untyped Entry", "https://example.com/4", type = null),
        )

        val filtered = SearchViewModel.filterSearchItems(items, allowNsfw = false)
        assertEquals(
            listOf("Movie One", "Series One", "Untyped Entry"),
            filtered.map { it.name },
        )
    }

    @Test
    fun `filterSearchItems keeps NSFW when allowNsfw is true`() {
        val items = listOf(
            FakeSearchResponse("Movie One", "https://example.com/1", type = TvType.Movie),
            FakeSearchResponse("Adult Clip", "https://example.com/2", type = TvType.NSFW),
        )

        val unfiltered = SearchViewModel.filterSearchItems(items, allowNsfw = true)
        assertEquals(listOf("Movie One", "Adult Clip"), unfiltered.map { it.name })
    }
}
