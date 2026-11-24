package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.base64Decode
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.newExtractorLink
import com.lagradost.nicehttp.NiceResponse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

open class Vixeo : Vidsonic() {
    override val name: String = "Vixeo"
    override val mainUrl: String = "https://vixeo.io"

    override fun extractEncodedVideoUrl(response: NiceResponse): String? {
        // Vixeo encodes the stream URL as Base64 instead of inlining it into JavaScript
        val dataConfigBase64 = response.document.select("#streamsonic-player-root").attr("data-config")
        if (dataConfigBase64.isBlank()) return null
        return try {
            val dataConfigRaw = base64Decode(dataConfigBase64)
            if (dataConfigRaw.isBlank()) return null
            val dataConfig = AppUtils.tryParseJson<JsonObject>(dataConfigRaw)
            dataConfig?.get("source")?.jsonPrimitive?.content
        } catch (_: Throwable) {
            null
        }
    }
}

open class Vidsonic : ExtractorApi() {
    override val name: String = "Vidsonic"
    override val mainUrl: String = "https://vidsonic.net"
    override val requiresReferer: Boolean = false

    open fun extractEncodedVideoUrl(response: NiceResponse): String? {
        return try {
            val text = response.text
            if (!text.contains("const _0x1 = ")) return null
            text.substringAfter("const _0x1 = ")
                .substringBefore(";")
                .replace("'", "")
                .trim()
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            val response = app.get(url)
            val encodedStreamUrl = extractEncodedVideoUrl(response) ?: return

            // (improved) Kotlin implementation of the JavaScript code from above
            val streamUrl = encodedStreamUrl
                .replace("|", "")
                // always two base16 digits together build one ASCII char
                .chunked(2)
                .mapNotNull {
                    it.toIntOrNull(16)?.toChar()
                }
                .joinToString("")
                .reversed()

            if (streamUrl.isBlank()) return

            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = name,
                    url = streamUrl,
                    type = ExtractorLinkType.M3U8
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}