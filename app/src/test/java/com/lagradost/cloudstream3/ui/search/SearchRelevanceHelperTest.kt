@file:Suppress("DEPRECATION_ERROR")

package com.lagradost.cloudstream3.ui.search

import com.lagradost.cloudstream3.MovieSearchResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRelevanceHelperTest {

    private fun movie(name: String, url: String, year: Int? = null) = MovieSearchResponse(
        name = name,
        url = url,
        apiName = "TestProvider",
        year = year,
    )

    @Test
    fun `deduplicateItems collapses twin title and year entries with different URLs while keeping distinct unyear entries`() {
        val items = listOf(
            movie("The Odyssey (2026)", "https://uhdmovies.example/post-1"),
            movie("The Odyssey (2026)", "https://uhdmovies.example/post-2"),
            movie("A Korean Odyssey (2017)", "https://uhdmovies.example/korean"),
            // Distinct movies without year metadata must be preserved
            movie("The Odyssey", "https://superstream.example/movie-1", year = null),
            movie("The Odyssey", "https://superstream.example/movie-2", year = null),
            // Exact duplicate URL always collapsed
            movie("The Odyssey", "https://superstream.example/movie-2", year = null),
        )

        val deduped = SearchRelevanceHelper.deduplicateItems(items)
        assertEquals(4, deduped.size)
        assertEquals(
            listOf(
                "https://uhdmovies.example/post-1",
                "https://uhdmovies.example/korean",
                "https://superstream.example/movie-1",
                "https://superstream.example/movie-2",
            ),
            deduped.map { it.url }
        )
    }

    @Test
    fun `providerRelevanceTier separates exact and token matches from off-query fallback catalogs`() {
        val exactMatch = listOf(
            movie("The Odyssey (2026)", "https://example.com/1"),
            movie("A Korean Odyssey (2017)", "https://example.com/2"),
        )
        assertEquals(3, SearchRelevanceHelper.providerRelevanceTier("The Odyssey", exactMatch))

        val partialMatch = listOf(
            movie("A Korean Odyssey (2017)", "https://example.com/2"),
        )
        assertEquals(2, SearchRelevanceHelper.providerRelevanceTier("The Odyssey", partialMatch))

        // Stop-word "the" must not produce false relevance matches for AllMovieLand-style noise
        val unrelatedCatalog = listOf(
            movie("The Threesome", "https://allmovieland.example/1"),
            movie("The Glory", "https://allmovieland.example/2"),
            movie("The Gorge", "https://allmovieland.example/3"),
            movie("The Nun", "https://allmovieland.example/4"),
        )
        assertEquals(0, SearchRelevanceHelper.providerRelevanceTier("The Odyssey", unrelatedCatalog))
    }
}
