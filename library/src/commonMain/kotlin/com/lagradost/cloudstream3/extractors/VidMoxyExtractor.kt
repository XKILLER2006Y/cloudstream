// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için yazılmıştır.

package com.lagradost.cloudstream3.extractors

import com.lagradost.api.Log
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

open class VidMoxy : ExtractorApi() {
    override val name            = "VidMoxy"
    override val mainUrl         = "https://vidmoxy.com"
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

        var extractedValue = Regex("""file": "([^"]+)",""").find(videoReq)?.groupValues?.get(1)
        var decoded: String? = null

        if (extractedValue != null) {
            decoded = if (extractedValue.contains("\\x")) {
                val bytes = extractedValue.split("\\x").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
                bytes.decodeToString()
            } else {
                extractedValue
            }
        } else {
            val evaljwSetup = Regex("""\};\s*(eval\(function[\s\S]*?)var played = \d+;""").find(videoReq)?.groupValues?.get(1) ?: throw ErrorLoadingException("File not found")
            val jwSetup = getAndUnpack(getAndUnpack(evaljwSetup)).replace("\\\\", "\\")
            extractedValue = Regex("""file":"([^"]+)","label""").find(jwSetup)?.groupValues?.get(1)

            val hexCandidate = extractedValue?.replace("\\\\x", "\\x")
            decoded = when {
                hexCandidate == null -> null
                hexCandidate.contains("\\x") -> {
                    val bytes = hexCandidate.split("\\x").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
                    bytes.decodeToString().ifEmpty { null }
                }
                hexCandidate.length % 2 == 0 && hexCandidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } -> {
                    val bytes = hexCandidate.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
                    bytes.decodeToString().ifEmpty { null }
                }
                else -> extractedValue
            } ?: throw ErrorLoadingException("File not found")
        }

        callback.invoke(
            newExtractorLink(
                source  = this.name,
                name    = this.name,
                url     = decoded,
                type = ExtractorLinkType.M3U8
            ) {
                this.referer = extRef
                this.quality = Qualities.Unknown.value
            }
        )
    }
}