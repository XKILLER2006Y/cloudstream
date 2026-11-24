package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.M3u8Helper
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

open class StreamEmbed : ExtractorApi() {
    override val name = "StreamEmbed"
    override val mainUrl = "https://watch.gxplayer.xyz"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        try {
            val jsonString = app.get(url, referer = mainUrl).text
                .substringAfter("var video = ").substringBefore(";")
            val video = parseJson<Details>(jsonString)
            val uid = video.uid ?: return
            val md5 = video.md5 ?: return
            val id = video.id ?: ""
            val status = video.status ?: ""
            M3u8Helper.generateM3u8(
                this.name,
                "$mainUrl/m3u8/$uid/$md5/master.txt?s=1&id=$id&cache=$status",
                referer = "$mainUrl/",
            ).forEach(callback)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class Details(
        @JsonProperty("id") @SerialName("id") val id: String? = null,
        @JsonProperty("uid") @SerialName("uid") val uid: String? = null,
        @JsonProperty("slug") @SerialName("slug") val slug: String? = null,
        @JsonProperty("title") @SerialName("title") val title: String? = null,
        @JsonProperty("quality") @SerialName("quality") val quality: String? = null,
        @JsonProperty("type") @SerialName("type") val type: String? = null,
        @JsonProperty("status") @SerialName("status") val status: String? = null,
        @JsonProperty("md5") @SerialName("md5") val md5: String? = null,
    )
}
