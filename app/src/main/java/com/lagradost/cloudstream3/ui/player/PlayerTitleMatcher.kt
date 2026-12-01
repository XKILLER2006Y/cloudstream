package com.lagradost.cloudstream3.ui.player

import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.isMovieType
import com.lagradost.cloudstream3.ui.result.ResultEpisode
import com.lagradost.cloudstream3.ui.result.buildResultEpisode
import com.lagradost.cloudstream3.utils.Levenshtein
import kotlin.math.abs

/**
 * Title normalization, candidate scoring, and episode-alignment helpers used
 * during cross-provider playback failover.
 */
internal object PlayerTitleMatcher {
    private val YEAR_EXTRACT_REGEX = Regex("""\b(19\d\d|20\d\d)\b""")
    private val YEAR_STRIP_REGEX = Regex("""\s*[\(\[]?(?:19\d\d|20\d\d)[\)\]]?""")
    private val QUALITY_TAG_REGEX = Regex("""\b(?i)(4k|1080p|720p|hdr|web-dl|hdrip|bluray|remux)\b""")
    private val ROMAN_II_REGEX = Regex("""\bii\b""")
    private val ROMAN_III_REGEX = Regex("""\biii\b""")
    private val ROMAN_IV_REGEX = Regex("""\biv\b""")
    private val ROMAN_V_REGEX = Regex("""\bv\b""")
    private val ROMAN_VI_REGEX = Regex("""\bvi\b""")
    private val NON_ALNUM_SPACE_REGEX = Regex("""[^a-z0-9\s]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val NUMBER_TOKEN_REGEX = Regex("""\b\d+\b""")
    private val STOP_WORDS = setOf("the", "a", "an", "and", "or", "of", "in", "to", "for", "with", "on", "at")

    fun extractYear(title: String, explicitYear: Int?): Int? {
        if (explicitYear != null && explicitYear in 1900..2099) return explicitYear
        return YEAR_EXTRACT_REGEX.find(title)?.groupValues?.get(1)?.toIntOrNull()
    }

    fun sanitizeSearchQuery(raw: String): String {
        return raw.replace(YEAR_STRIP_REGEX, "")
            .replace(QUALITY_TAG_REGEX, "")
            .trim()
            .takeIf { it.isNotBlank() } ?: raw.trim()
    }

    fun normalizeTitleForComparison(title: String): String {
        fun clean(input: String): String = input
            .replace(QUALITY_TAG_REGEX, " ")
            .replace(ROMAN_II_REGEX, "2")
            .replace(ROMAN_III_REGEX, "3")
            .replace(ROMAN_IV_REGEX, "4")
            .replace(ROMAN_V_REGEX, "5")
            .replace(ROMAN_VI_REGEX, "6")
            .replace(NON_ALNUM_SPACE_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        val lower = title.lowercase()
        return clean(lower.replace(YEAR_STRIP_REGEX, " ")).ifBlank { clean(lower) }
    }

    fun extractNumbers(s: String): Set<String> {
        return NUMBER_TOKEN_REGEX.findAll(s).map { it.value }.toSet()
    }

    fun scoreCandidateMatch(
        candidate: SearchResponse,
        targetTitle: String,
        targetYear: Int?,
        targetType: TvType?
    ): Int {
        // 1. Type compatibility: A Movie should never match a TV show or vice-versa
        if (targetType != null && candidate.type != null) {
            val targetIsMovie = targetType.isMovieType()
            val candidateIsMovie = candidate.type?.isMovieType() == true
            if (targetIsMovie != candidateIsMovie) {
                return 0
            }
        }

        // 2. Year validation: If both specify years, reject immediately on release year mismatch
        @Suppress("DEPRECATION")
        val candidateExplicitYear = (candidate as? MovieSearchResponse)?.year
            ?: (candidate as? TvSeriesSearchResponse)?.year
        val candidateYear = extractYear(candidate.name, candidateExplicitYear)
        if (targetYear != null && candidateYear != null) {
            val yearDiff = abs(targetYear - candidateYear)
            if (yearDiff > 1) {
                return 0
            }
        }

        // 3. Normalized string comparison
        val normTarget = normalizeTitleForComparison(targetTitle)
        val normCandidate = normalizeTitleForComparison(candidate.name)

        if (normTarget.isEmpty() || normCandidate.isEmpty()) return 0
        if (normTarget == normCandidate) {
            return if (targetYear != null && candidateYear != null && targetYear == candidateYear) 100 else 95
        }

        // 4. Sequel / Edition number safety check (Avatar 1 vs Avatar 2, Iron Man 2 vs Iron Man 3)
        val targetNums = extractNumbers(normTarget)
        val candidateNums = extractNumbers(normCandidate)
        if (targetNums != candidateNums) {
            return 0
        }

        // 5. Levenshtein ratio and partial ratio scoring
        val ratio = Levenshtein.ratio(normTarget, normCandidate)
        val partialRatio = Levenshtein.partialRatio(normTarget, normCandidate)

        val targetWords = normTarget.split(" ").filter { it.length > 2 && it !in STOP_WORDS }
        val candidateWords = normCandidate.split(" ").filter { it.isNotBlank() }.toSet()
        val allWordsPresent = targetWords.isNotEmpty() && targetWords.all { it in candidateWords }

        var score = (ratio * 0.6 + partialRatio * 0.4).toInt()
        if (allWordsPresent) {
            score = maxOf(score, 85)
        }
        if (targetYear != null && candidateYear != null && targetYear == candidateYear) {
            score = minOf(100, score + 10)
        }

        return score
    }

    fun buildFailoverEpisodes(data: LoadResponse, apiName: String): List<ResultEpisode> {
        return when (data) {
            is MovieLoadResponse -> listOf(
                buildResultEpisode(
                    data.name,
                    data.name,
                    null,
                    0,
                    null,
                    null,
                    data.dataUrl,
                    apiName,
                    id = 0,
                    index = 0,
                    tvType = data.type,
                    parentId = 0
                )
            )

            is TvSeriesLoadResponse -> data.episodes.mapIndexed { i, ep ->
                buildResultEpisode(
                    data.name,
                    ep.name,
                    ep.posterUrl,
                    ep.episode ?: (i + 1),
                    ep.season,
                    ep.season,
                    ep.data,
                    apiName,
                    id = i,
                    index = i,
                    tvType = data.type,
                    parentId = 0
                )
            }

            is AnimeLoadResponse -> data.episodes.values.flatten().mapIndexed { i, ep ->
                buildResultEpisode(
                    data.name,
                    ep.name,
                    ep.posterUrl,
                    ep.episode ?: (i + 1),
                    ep.season,
                    ep.season,
                    ep.data,
                    apiName,
                    id = i,
                    index = i,
                    tvType = data.type,
                    parentId = 0
                )
            }

            else -> emptyList()
        }
    }

    fun findMatchingEpisodeIndex(
        episodes: List<ResultEpisode>,
        seasonNum: Int?,
        episodeNum: Int?,
    ): Int? {
        if (episodes.isEmpty()) return null
        return if (seasonNum != null && episodeNum != null) {
            episodes.indexOfFirst { it.season == seasonNum && it.episode == episodeNum }
                .takeIf { it >= 0 }
                ?: episodes.indexOfFirst { it.episode == episodeNum }.takeIf { it >= 0 }
        } else if (episodeNum != null) {
            episodes.indexOfFirst { it.episode == episodeNum }.takeIf { it >= 0 }
        } else {
            0
        }
    }
}
