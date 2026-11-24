// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için yazılmıştır.

package com.lagradost.cloudstream3.extractors

import com.lagradost.api.Log
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

open class RapidVid : ExtractorApi() {
    override val name            = "RapidVid"
    override val mainUrl         = "https://rapidvid.net"
    override val requiresReferer = true

    override suspend fun getUrl(url: String, referer: String?, subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit) {
        val extRef   = referer ?: ""
        val videoReq = app.get(url, referer=extRef).text

        val subUrls = mutableSetOf<String>()
        Regex("""captions\",\"file\":\"([^\"]+)\",\"label\":\"([^\"]+)\"""").findAll(videoReq).forEach {
            val (subUrl, subLang) = it.destructured

            if (subUrl in subUrls) { return@forEach }
            subUrls.add(subUrl)

            subtitleCallback.invoke(
                newSubtitleFile(
                    lang = subLang.replace("\\u0131", "ı").replace("\\u0130", "İ").replace("\\u00fc", "ü").replace("\\u00e7", "ç"),
                    url  = fixUrl(subUrl.replace("\\", ""))
                )
            )
        }

        var extractedValue = Regex("""file":\s*"([^"]+)",?""").find(videoReq)?.groupValues?.getOrNull(1)
        var decoded: String? = null

        if (extractedValue != null && extractedValue.contains("\\x")) {
            val bytes = extractedValue.split("\\x").filter { it.isNotEmpty() }.mapNotNull { runCatching { it.toInt(16).toByte() }.getOrNull() }.toByteArray()
            decoded = if (bytes.isNotEmpty()) bytes.decodeToString() else null
        }
        
        if (decoded == null) {
            val evalJWSsetup = Regex("""\};\s*(eval\(function[\s\S]*?)var played = \d+;""").find(videoReq)?.groupValues?.getOrNull(1) ?: throw ErrorLoadingException("File not found")
            val JWSsetup      = getAndUnpack(getAndUnpack(evalJWSsetup)).replace("\\\\", "\\")
            extractedValue  = Regex("""file":"([^"]+)","label""").find(JWSsetup)?.groupValues?.getOrNull(1)?.replace("\\\\x", "")

            val bytes = extractedValue?.chunked(2)?.mapNotNull { runCatching { it.toInt(16).toByte() }.getOrNull() }?.toByteArray()
            decoded   = bytes?.decodeToString() ?: throw ErrorLoadingException("File not found")
        }

        callback.invoke(
            newExtractorLink(
                source  = this.name,
                name    = this.name,
                url     = decoded,
                type    = ExtractorLinkType.M3U8
            ) {
                this.referer = extRef
                this.quality = Qualities.Unknown.value
            }
        )
    }
}