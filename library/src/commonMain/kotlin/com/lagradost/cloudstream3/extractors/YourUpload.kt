package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.getQualityFromName
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

open class YourUpload : ExtractorApi() {
    override val name = "Yourupload"
    override val mainUrl = "https://www.yourupload.com"
    override val requiresReferer = false

    override suspend fun getUrl(url: String, referer: String?): List<ExtractorLink> {
        val sources = mutableListOf<ExtractorLink>()
        try {
            with(app.get(url).document) {
                val quality = Regex("\\d{3,4}p").find(this.select("title").text())?.groupValues?.get(0)
                this.select("script").map { script ->
                    if (script.data().contains("var jwplayerOptions = {")) {
                        val data = script.data().substringAfter("var jwplayerOptions = {").substringBefore(",\n")
                        val link = tryParseJson<ResponseSource>(
                            "{${data.replace("file", "\"file\"").replace("'", "\"")}}"
                        )

                        link?.file?.let { fileUrl ->
                            sources.add(
                                newExtractorLink(
                                    source = name,
                                    name = name,
                                    url = fileUrl,
                                ) {
                                    this.referer = url
                                    this.quality = getQualityFromName(quality)
                                }
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        return sources
    }

    @Serializable
    private data class ResponseSource(
        @JsonProperty("file") @SerialName("file") val file: String,
    )
}
