package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

open class Tantifilm : ExtractorApi() {
    override val name = "Tantifilm"
    override val mainUrl = "https://cercafilm.net"
    override val requiresReferer = false

    override suspend fun getUrl(url: String, referer: String?): List<ExtractorLink>? {
        return try {
            val link = "$mainUrl/api/source/${url.substringAfterLast("/")}"
            val response = app.post(link).text.replace("""\""", "")
            val jsonVideoData = parseJson<TantifilmJsonData>(response)
            jsonVideoData.data?.mapNotNull { item ->
                val f = item.file ?: return@mapNotNull null
                val t = if (item.type != null) ".${item.type}" else ""
                val q = item.label?.filter { it.isDigit() }?.toIntOrNull() ?: Qualities.Unknown.value
                newExtractorLink(
                    this.name,
                    this.name,
                    f + t,
                ) {
                    this.referer = mainUrl
                    this.quality = q
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    @Serializable
    data class TantifilmJsonData(
        @JsonProperty("success") @SerialName("success") val success: Boolean? = null,
        @JsonProperty("data") @SerialName("data") val data: List<TantifilmData>? = null,
        @JsonProperty("captions") @SerialName("captions") val captions: List<String>? = null,
        @JsonProperty("is_vr") @SerialName("is_vr") val isVr: Boolean? = null,
    )

    @Serializable
    data class TantifilmData(
        @JsonProperty("file") @SerialName("file") val file: String? = null,
        @JsonProperty("label") @SerialName("label") val label: String? = null,
        @JsonProperty("type") @SerialName("type") val type: String? = null,
    )
}
