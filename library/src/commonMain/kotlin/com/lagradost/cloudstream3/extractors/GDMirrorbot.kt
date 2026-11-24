package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.api.Log
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.base64Decode
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class Techinmind : GDMirrorbot() {
    override val name = "Techinmind Cloud AIO"
    override val mainUrl = "https://stream.techinmind.space"
    override val requiresReferer = true
}

open class GDMirrorbot : ExtractorApi() {
    override val name = "GDMirrorbot"
    override val mainUrl = "https://gdmirrorbot.nl"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        val (sid, host) = if (!url.contains("key=")) {
            Pair(url.substringAfterLast("embed/"), getBaseUrl(app.get(url).url))
        } else {
            var pageText = app.get(url).text
            val finalId = Regex("""FinalID\s*=\s*"([^"]+)"""").find(pageText)?.groupValues?.get(1)
            val myKey = Regex("""myKey\s*=\s*"([^"]+)"""").find(pageText)?.groupValues?.get(1)
            val idType = Regex("""idType\s*=\s*"([^"]+)"""").find(pageText)?.groupValues?.get(1) ?: "imdbid"
            val baseUrl = Regex("""let\s+baseUrl\s*=\s*"([^"]+)"""").find(pageText)?.groupValues?.get(1)
            val hostUrl = baseUrl?.let { getBaseUrl(it) }
            if (finalId != null && myKey != null) {
                val apiUrl = if (url.contains("/tv/")) {
                    val season = Regex("""/tv/\d+/(\d+)/""").find(url)?.groupValues?.get(1) ?: "1"
                    val episode = Regex("""/tv/\d+/\d+/(\d+)""").find(url)?.groupValues?.get(1) ?: "1"
                    "$mainUrl/myseriesapi?tmdbid=$finalId&season=$season&epname=$episode&key=$myKey"
                } else "$mainUrl/mymovieapi?$idType=$finalId&key=$myKey"
                pageText = app.get(apiUrl).text
            }

            val embedData = tryParseJson<EmbedData>(pageText)
            val embedId = url.substringAfterLast("/")
            val sidValue = embedData?.data?.firstOrNull()?.fileSlug
                ?.takeIf { it.isNotBlank() } ?: embedId
            Pair(sidValue, hostUrl)
        }

        if (host.isNullOrBlank()) return
        val postData = mapOf("sid" to sid)
        val responseText = app.post("$host/embedhelper.php", data = postData).text

        val root = tryParseJson<EmbedHelper>(responseText) ?: return
        val siteUrls = root.siteUrls ?: return
        val siteFriendlyNames = root.siteFriendlyNames

        // mresult can arrive as a JSON object or a base64-encoded string
        val mresult: Map<String, String>? = run {
            val mresultElement = try {
                (Json.parseToJsonElement(responseText) as? JsonObject)?.get("mresult")
            } catch (_: Exception) {
                null
            }
            when (mresultElement) {
                is JsonPrimitive -> {
                    if (!mresultElement.isString) return@run null
                    tryParseJson<Map<String, String>>(
                        try { base64Decode(mresultElement.content) } catch (_: Exception) { return@run null }
                    )
                }
                is JsonObject -> {
                    mresultElement.mapNotNull { (k, v) ->
                        (v as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { k to it }
                    }.toMap()
                }
                else -> null
            }
        }

        if (mresult == null) return
        siteUrls.keys.intersect(mresult.keys).forEach { key ->
            val base = siteUrls[key]?.trimEnd('/') ?: return@forEach
            val path = mresult[key]?.trimStart('/') ?: return@forEach
            val fullUrl = "$base/$path"
            val friendlyName = siteFriendlyNames?.get(key) ?: key
            try {
                when (friendlyName) {
                    "StreamHG", "EarnVids" -> VidHidePro().getUrl(fullUrl, referer, subtitleCallback, callback)
                    "RpmShare", "UpnShare", "StreamP2p" -> VidStack().getUrl(fullUrl, referer, subtitleCallback, callback)
                    else -> loadExtractor(fullUrl, referer ?: mainUrl, subtitleCallback, callback)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("GDMirrorbot", "Failed to extract from $friendlyName at $fullUrl: $e")
            }
        }
    }

    private fun getBaseUrl(url: String): String {
        return Url(url).let { "${it.protocol.name}://${it.host}" }
    }

    @Serializable
    private data class EmbedData(
        @JsonProperty("data") @SerialName("data") val data: List<FileSlug>? = null,
    )

    @Serializable
    private data class FileSlug(
        @JsonProperty("fileslug") @SerialName("fileslug") val fileSlug: String? = null,
    )

    @Serializable
    private data class EmbedHelper(
        @JsonProperty("siteUrls") @SerialName("siteUrls") val siteUrls: Map<String, String>? = null,
        @JsonProperty("siteFriendlyNames") @SerialName("siteFriendlyNames") val siteFriendlyNames: Map<String, String>? = null,
    )
}
