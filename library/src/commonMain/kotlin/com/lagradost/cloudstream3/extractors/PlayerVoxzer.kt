package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.M3u8Helper
import kotlin.coroutines.cancellation.CancellationException


open class PlayerVoxzer : ExtractorApi() {
    override var name = "Voxzer"
    override var mainUrl = "https://player.voxzer.org"
    override val requiresReferer = false

    override suspend fun getUrl(url: String, referer: String?): List<ExtractorLink>? {
        return try {
            val listurl = url.replace("/view/", "/list/")
            val urltext = app.get(listurl, referer = url).text
            val m3u8regex = Regex("""https?://[^"'\s<>]+\.m3u8""")
            val sources = mutableListOf<ExtractorLink>()
            val listm3 = m3u8regex.find(urltext)?.value
            if (listm3?.contains("m3u8") == true) {
                val head = runCatching { app.get(url).headers.toMap() }.getOrDefault(emptyMap())
                M3u8Helper.generateM3u8(
                    name,
                    listm3,
                    url,
                    headers = head
                ).forEach { link ->
                    sources.add(link)
                }
            }
            sources
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}