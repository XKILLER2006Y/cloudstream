package com.lagradost.cloudstream3.extractors.helper

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.newExtractorLink

class VstreamhubHelper {
    companion object {
        private val baseUrl: String = "https://vstreamhub.com"
        private val baseName: String = "Vstreamhub"

        suspend fun getUrls(
            url: String,
            subtitleCallback: (SubtitleFile) -> Unit,
            callback: (ExtractorLink) -> Unit
        ) {
            if (url.startsWith(baseUrl)) {
                // Fetch links
                val doc = app.get(url).document.select("script")
                doc.forEach {
                    val innerText = it.toString()
                    if (!innerText.isNullOrEmpty()) {
                        val fileMatch = Regex("""file:\s*["']([^"']+)["']""").find(innerText)?.groupValues?.getOrNull(1)
                        if (!fileMatch.isNullOrBlank()) {
                            val exlink = newExtractorLink(
                                name = "$baseName m3u8",
                                source = baseName,
                                url = fileMatch.trim(),
                                type = ExtractorLinkType.M3U8
                            ) {
                                this.quality = Qualities.Unknown.value
                                this.referer = url
                            }
                            callback.invoke(exlink)
                        }
                        val openMatch = Regex("""playerInstance\.addButton[\s\S]*?window\.open\(\s*\[["']([^"']+)["']\]""").find(innerText)?.groupValues?.getOrNull(1)
                        if (!openMatch.isNullOrBlank()) {
                            loadExtractor(openMatch, url, subtitleCallback, callback)
                        }
                    }
                }
            }
        }
    }
}