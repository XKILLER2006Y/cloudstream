package com.lagradost.cloudstream3.extractors

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.api.Log
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

class Hexload: ExtractorApi() {
    override val name: String = "Hexload"
    override val mainUrl: String = "https://hexload.com"
    override val requiresReferer: Boolean = false

    private val jsDictEntryRegex = Regex("""(\w+):\s*['"](\w+)['"]""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            val respData = app.get(url).text.substringAfter("data: {").substringBefore("success")
            val requestArgs = jsDictEntryRegex.findAll(respData).associate {
                it.groupValues[1] to it.groupValues[2]
            }
            Log.d("requestArgs", requestArgs.toString())
            val streamResponse = app.post("$mainUrl/download", data = requestArgs)
                .parsedSafe<StreamResponse>()

            val streamUrl = streamResponse?.result?.url ?: return
            callback.invoke(newExtractorLink(
                name = name,
                source = name,
                url = streamUrl
            ) {
                this.referer = mainUrl
            })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class StreamResponse(
        val result: StreamResult? = null,
        @JsonProperty("server_time")
        @SerialName("server_time")
        val serverTime: String? = null,
        val msg: String? = null,
        val status: Long? = null,
    )

    @Serializable
    private data class StreamResult(
        val size: String? = null,
        val url: String? = null,
        @JsonProperty("content_type")
        @SerialName("content_type")
        val contentType: String? = null,
        @JsonProperty("thumb_url")
        @SerialName("thumb_url")
        val thumbUrl: String? = null,
        @JsonProperty("image_url")
        @SerialName("image_url")
        val imageUrl: String? = null,
        @JsonProperty("file_name")
        @SerialName("file_name")
        val fileName: String? = null,
        val md5: String? = null,
    )
}
