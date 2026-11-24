package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.CancellationException

open class Vids : ExtractorApi() {
    override val name: String = "Vids"
    override val mainUrl: String = "https://vids.st"
    override val requiresReferer: Boolean = false

    private val streamUrlRegex = Regex("""const url = "(.*?)";""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val doc = try {
            app.get(url).text
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        val streamUrlMatch = streamUrlRegex.find(doc) ?: return
        val streamUrl = streamUrlMatch.groupValues.getOrNull(1)?.replace("\\", "") ?: return

        callback.invoke(
            newExtractorLink(
                source = name,
                name = name,
                url = streamUrl
            ) {
                this.referer = mainUrl
            }
        )
    }
}