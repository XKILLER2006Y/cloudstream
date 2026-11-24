package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.api.Log
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.getQualityFromName
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class Videzz : Vidoza() {
    override val mainUrl = "https://videzz.net"
}

open class Vidoza : ExtractorApi() {
    override val name = "Vidoza"
    override val mainUrl = "https://vidoza.net"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        try {
            val response = app.get(url).document
            val script = response.selectFirst("script:containsData(sourcesCode)")?.data() ?: return

            val arrayContent = Regex("""sourcesCode\s*:\s*(\[[^\]]+\])""", setOf(RegexOption.DOT_MATCHES_ALL))
                .find(script)?.groupValues?.getOrNull(1)
                ?: script.substringAfter("sourcesCode:").substringBefore("]").let { "$it]" }

            var sourcesArray = arrayContent
            arrayOf("src", "type", "label", "res").forEach {
                sourcesArray = sourcesArray.replace(Regex(""""?$it"?:"""), """"$it":""")
            }

            val videoData = tryParseJson<List<VinovoVideoData>>(sourcesArray) ?: return
            for (stream in videoData) {
                val streamUrl = stream.source ?: continue
                callback.invoke(
                    newExtractorLink(
                        source = name,
                        name = name,
                        url = streamUrl,
                    ) {
                        this.referer = mainUrl
                        quality = getQualityFromName(stream.resolution)
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class VinovoVideoData(
        @JsonProperty("src") @SerialName("src") val source: String? = null,
        @JsonProperty("type") @SerialName("type") val type: String? = null,
        @JsonProperty("label") @SerialName("label") val label: String? = null,
        @JsonProperty("res") @SerialName("res") val resolution: String? = null,
    )
}
