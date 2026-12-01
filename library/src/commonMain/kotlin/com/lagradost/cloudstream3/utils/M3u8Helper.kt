package com.lagradost.cloudstream3.utils

import com.lagradost.api.Log
import com.lagradost.cloudstream3.ErrorLoadingException
import com.lagradost.cloudstream3.app
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.DelicateCryptographyApi
import dev.whyoleg.cryptography.algorithms.AES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.pow

/** backwards api surface */
class M3u8Helper {
    companion object {
        suspend fun generateM3u8(
            source: String,
            streamUrl: String,
            referer: String,
            quality: Int? = null,
            headers: Map<String, String> = mapOf(),
            name: String = source
        ): List<ExtractorLink> {
            return M3u8Helper2.generateM3u8(source, streamUrl, referer, quality, headers, name)
        }
    }


    data class M3u8Stream(
        val streamUrl: String,
        val quality: Int? = null,
        val headers: Map<String, String> = mapOf()
    )

    suspend fun m3u8Generation(m3u8: M3u8Stream, returnThis: Boolean? = true): List<M3u8Stream> {
        return M3u8Helper2.m3u8Generation(m3u8, returnThis ?: true)
    }
}


object M3u8Helper2 {
    private val TAG = "M3u8Helper"

    private val aesCbc = CryptographyProvider.Default.get(AES.CBC)

    suspend fun generateM3u8(
        source: String,
        streamUrl: String,
        referer: String,
        quality: Int? = null,
        headers: Map<String, String> = mapOf(),
        name: String = source
    ): List<ExtractorLink> {
        val effectiveHeaders = if (referer.isNotBlank() && headers.keys.none { it.equals("referer", ignoreCase = true) }) {
            headers + ("referer" to referer)
        } else {
            headers
        }
        return m3u8Generation(
            M3u8Helper.M3u8Stream(
                streamUrl = streamUrl,
                quality = quality,
                headers = effectiveHeaders,
            ), true
        )
            .map { stream ->
                newExtractorLink(
                    source,
                    name = name,
                    stream.streamUrl,
                    type = ExtractorLinkType.M3U8
                ) {
                    this.referer = referer
                    this.quality = stream.quality ?: Qualities.Unknown.value
                    this.headers = stream.headers
                }
            }
    }

    private val ENCRYPTION_DETECTION_REGEX = Regex("""#EXT-X-KEY:.*?\bMETHOD=([^,]+)""")
    private val ENCRYPTION_URL_IV_REGEX =
        Regex("""#EXT-X-KEY:.*?\bMETHOD=([^,]+).*?\bURI="([^"]+)".*?(?:,IV=([^\s,]+))?""")
    private val QUALITY_REGEX =
        Regex("""#EXT-X-STREAM-INF:(?:(?:.*?(?:RESOLUTION=\d+x(\d+)).*?\s+(.*))|(?:.*?\s+(.*)))""")
    private val TS_EXTENSION_REGEX =
        Regex("""#EXTINF:(([0-9]*[.])?[0-9]+|).*\n(.+?\n)""") // fuck it we ball, who cares about the type anyways
    private val KEY_METHOD_REGEX = Regex("""METHOD=([^,]+)""")
    private val KEY_URI_REGEX = Regex("""URI="?([^",]+)"?""")
    private val KEY_IV_REGEX = Regex("""IV=([^,\s]+)""")

    private fun absoluteExtensionDetermination(url: String): String? {
        val split = url.split("/")
        val gg: String = split[split.size - 1].split("?")[0]
        return if (gg.contains(".")) {
            gg.split(".").ifEmpty { null }?.last()
        } else null
    }

    private fun toBytes16Big(n: Int): ByteArray {
        return ByteArray(16) {
            val fixed = n / 256.0.pow((15 - it))
            (maxOf(0, fixed.toInt()) % 256).toByte()
        }
    }

    private fun defaultIv(index: Int): ByteArray {
        return toBytes16Big(index + 1)
    }

    @OptIn(DelicateCryptographyApi::class)
    fun getDecrypted(
        secretKey: ByteArray,
        data: ByteArray,
        iv: ByteArray = byteArrayOf(),
        index: Int,
    ): ByteArray {
        val ivKey = if (iv.isEmpty()) defaultIv(index) else iv
        val aesKey = aesCbc.keyDecoder().decodeFromByteArrayBlocking(AES.Key.Format.RAW, secretKey)
        return aesKey.cipher(padding = true).decryptWithIvBlocking(ivKey, data)
    }

    private fun getParentLink(url: String): String {
        val split = url.split("/").toMutableList()
        split.removeAt(split.lastIndex)
        return split.joinToString("/")
    }

    private fun isNotCompleteUrl(url: String): Boolean {
        return !url.startsWith("https://") && !url.startsWith("http://")
    }

    /** Resolves a playlist entry against the playlist url, as done for variants in [HlsPlaylistParser] */
    private fun resolveUrl(playlistUrl: String, url: String): String {
        return if (isNotCompleteUrl(url)) {
            HlsPlaylistParser.UrlUtil.resolveToUrl(playlistUrl, url).toString()
        } else {
            url
        }
    }

    @Throws
    suspend fun m3u8Generation(
        m3u8: M3u8Helper.M3u8Stream,
        returnThis: Boolean = true
    ): List<M3u8Helper.M3u8Stream> {
        val list = mutableListOf<M3u8Helper.M3u8Stream>()
        val response = app.get(m3u8.streamUrl, headers = m3u8.headers).text
        val parsed = HlsPlaylistParser.parse(m3u8.streamUrl, response)

        var anyFound = false
        if (parsed != null) {
            for (video in parsed.variants) {
                // The m3u8 should not be split it that causes a loss of audio, however this can not be done reliably
                // Therefore that should be figured out on the extension level, so only "trick play" is checked for
                if (video.isTrickPlay()) {
                    //println("Denied m3u8Generation, isTrickPlay = ${video.isTrickPlay()} containsAudio = ${video.containsAudio()}, codec = ${video.format.codecs}, url = ${video.url}")
                    continue
                }

                anyFound = true
                val quality = video.format.height
                list.add(
                    M3u8Helper.M3u8Stream(
                        streamUrl = video.url.toString(),
                        quality = if (quality > 0) quality else null,
                        headers = m3u8.headers
                    )
                )
            }
        }

        // If it is not a "Master Playlist", or if it does not contain any playable "Media Playlist" or if it should return itself
        if (parsed == null || !anyFound || returnThis) {
            // Only include it if is a "Media Playlist" (any TS files are found), or if it is a "Master Playlist" (parsing is non null)
            if (parsed != null || TS_EXTENSION_REGEX.containsMatchIn(response)) {
                list += m3u8
            } else {
                Log.i(TAG, "M3u8 Playlist is not a \"Master Playlist\" nor a \"Media Playlist\". Removing this link as it is invalid and will not open in player: ${m3u8.streamUrl}")
            }
        }

        return list
    }

    data class TsLink(
        val url: String,
        val time: Double?,
    )

    data class LazyHlsDownloadData(
        private val encryptionData: ByteArray,
        private val encryptionIv: ByteArray,
        val isEncrypted: Boolean,
        val allTsLinks: List<TsLink>,
        val relativeUrl: String,
        val headers: Map<String, String>,
    ) {

        val size get() = allTsLinks.size

        private class TerminalHttpException(val code: Int) : Exception("Terminal HTTP error $code")

        suspend fun resolveLinkWhileSafe(
            index: Int,
            tries: Int = 3,
            failDelay: Long = 3000,
            condition: (() -> Boolean)
        ): ByteArray? {
            for (i in 0 until tries) {
                if (!condition()) return null

                try {
                    val out = resolveLink(index)
                    return if (condition()) out else null
                } catch (e: IllegalArgumentException) {
                    return null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TerminalHttpException) {
                    return null
                } catch (t: Throwable) {
                    delay(failDelay)
                }
            }
            return null
        }

        suspend fun resolveLinkSafe(
            index: Int,
            tries: Int = 3,
            failDelay: Long = 3000
        ): ByteArray? {
            for (i in 0 until tries) {
                try {
                    return resolveLink(index)
                } catch (e: IllegalArgumentException) {
                    return null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TerminalHttpException) {
                    return null
                } catch (t: Throwable) {
                    delay(failDelay)
                }
            }
            return null
        }

        @Throws
        suspend fun resolveLink(index: Int): ByteArray {
            if (index < 0 || index >= size) throw IllegalArgumentException("index must be in the bounds of the ts")
            val ts = allTsLinks[index]

            val tsResponse = app.get(ts.url, headers = headers)
            val tsData = tsResponse.body.use { body ->
                if (tsResponse.code in listOf(401, 403, 404, 410)) {
                    throw TerminalHttpException(tsResponse.code)
                }
                body.bytes()
            }
            if (tsData.isEmpty()) throw ErrorLoadingException("no data")

            // Some sources respond with "error 404" or similar, this checks for small responses that
            // looks like ASCII
            if (tsData.size < 128 && tsData.all { it >= 0 }) throw ErrorLoadingException("ASCII found instead of data")

            return if (isEncrypted) {
                getDecrypted(encryptionData, tsData, encryptionIv, index)
            } else {
                tsData
            }
        }
    }

    private fun extractHostLower(url: String): String? {
        val afterScheme = url.substringAfter("://", "")
        if (afterScheme.isEmpty()) return null
        return afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('@')
            .substringBefore(':')
            .lowercase()
            .ifBlank { null }
    }

    private fun parseHlsIv(ivString: String): ByteArray {
        val clean = ivString.trim().removePrefix("0x").removePrefix("0X")
        return try {
            val padded = clean.padStart(32, '0')
            if (padded.length == 32) {
                ByteArray(16) { i ->
                    padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            } else {
                ivString.encodeToByteArray()
            }
        } catch (_: Throwable) {
            ivString.encodeToByteArray()
        }
    }

    @Throws
    suspend fun hslLazy(
        playlistStream: M3u8Helper.M3u8Stream,
        selectBest: Boolean = true,
        requireAudio: Boolean,
        depth: Int = 3,
    ): LazyHlsDownloadData {
        // Allow nesting, but not too much:
        // Master Playlist (different videos)
        // -> Media Playlist (different qualities of the same video)
        // -> Media Segments (ts files of a single video)
        if (depth < 0) {
            throw IllegalArgumentException()
        }

        val playlistResponse =
            app.get(
                playlistStream.streamUrl,
                headers = playlistStream.headers,
                ).text

        val parsed = HlsPlaylistParser.parse(playlistStream.streamUrl, playlistResponse)
        if (parsed != null) {
            // find first with no audio group if audio is required, as otherwise muxing is required
            // as m3u8 files can include separate tracks for dubs/subs
            val variants = if (requireAudio) {
                parsed.variants.filter { it.isPlayableStandalone(parsed) }
            } else {
                parsed.variants.filter { !it.isTrickPlay() }
            }

            if (variants.isEmpty()) {
                throw IllegalStateException(
                    if (requireAudio) "M3u8 contains no video with audio"
                    else "M3u8 contains no video"
                )
            }

            // M3u8 can also include different camera angles (parsed.videos) for the same quality
            // but here the default is used
            val bestVideo = if (selectBest) {
                variants.maxBy { variant ->
                    val w = variant.format.width
                    val h = variant.format.height
                    val bitrate = when {
                        variant.format.averageBitrate > 0 -> variant.format.averageBitrate.toLong()
                        variant.format.bitrate > 0 -> variant.format.bitrate.toLong()
                        else -> 0L
                    }
                    if (w > 0 && h > 0) {
                        (w.toLong() * h.toLong()) * 1000L + bitrate
                    } else {
                        // When resolution is omitted (optional per RFC 8216), score proportionally
                        // from bitrate so high-bitrate streams aren't ranked below low-res 360p streams
                        bitrate * 500L
                    }
                }
            } else {
                variants.minBy { variant ->
                    val w = variant.format.width
                    val h = variant.format.height
                    val bitrate = when {
                        variant.format.averageBitrate > 0 -> variant.format.averageBitrate.toLong()
                        variant.format.bitrate > 0 -> variant.format.bitrate.toLong()
                        else -> 0L
                    }
                    if (w > 0 && h > 0) {
                        (w.toLong() * h.toLong()) * 1000L + bitrate
                    } else {
                        bitrate * 500L
                    }
                }
            }

            val quality = bestVideo.format.height
            return hslLazy(
                playlistStream = M3u8Helper.M3u8Stream(
                    bestVideo.url.toString(),
                    if (quality > 0) quality else null,
                    playlistStream.headers
                ),
                selectBest = selectBest,
                requireAudio = requireAudio,
                depth = depth - 1
            )
        }

        // This is already a "Media Segments" file

        // Encryption, this is because crunchy uses it
        var encryptionIv = byteArrayOf()
        var encryptionData = byteArrayOf()

        val keyLine = playlistResponse.lineSequence().firstOrNull { it.startsWith("#EXT-X-KEY:") }
        val encryptionState: Boolean

        if (keyLine != null && !keyLine.contains("METHOD=NONE")) {
            val method = KEY_METHOD_REGEX.find(keyLine)?.groupValues?.getOrNull(1)
            val uri = KEY_URI_REGEX.find(keyLine)?.groupValues?.getOrNull(1)
            val rawIv = KEY_IV_REGEX.find(keyLine)?.groupValues?.getOrNull(1)

            if (!method.isNullOrBlank() && !uri.isNullOrBlank()) {
                val encryptionUrl = resolveUrl(playlistStream.streamUrl, uri)
                encryptionIv = if (!rawIv.isNullOrBlank()) parseHlsIv(rawIv) else byteArrayOf()
                val streamHost = extractHostLower(playlistStream.streamUrl)
                val keyHost = extractHostLower(encryptionUrl)
                val keyHeaders = if (streamHost != null && keyHost != null && streamHost == keyHost) {
                    playlistStream.headers
                } else {
                    playlistStream.headers.filterKeys { k ->
                        !k.equals("authorization", ignoreCase = true) && !k.equals("cookie", ignoreCase = true)
                    }
                }
                val encryptionKeyResponse = app.get(encryptionUrl, headers = keyHeaders)
                val keyBytes = encryptionKeyResponse.body.use { body ->
                    if (encryptionKeyResponse.code in 200..299) body.bytes() else byteArrayOf()
                }
                if (keyBytes.size == 16) {
                    encryptionState = true
                    encryptionData = keyBytes
                } else {
                    Log.w(
                        TAG,
                        "Invalid HLS key response (code=${encryptionKeyResponse.code}, bytes=${keyBytes.size}) for $encryptionUrl"
                    )
                    encryptionState = false
                    encryptionData = byteArrayOf()
                }
            } else {
                encryptionState = false
            }
        } else {
            encryptionState = false
        }

        val relativeUrl = getParentLink(playlistStream.streamUrl)
        val allTsList = mutableListOf<TsLink>()
        val playlistLines = playlistResponse.lines()
        var lineIdx = 0
        while (lineIdx < playlistLines.size) {
            val line = playlistLines[lineIdx].trim()
            if (line.startsWith("#EXTINF:")) {
                val timeStr = line.substringAfter("#EXTINF:").substringBefore(",").trim()
                val time = timeStr.toDoubleOrNull()
                var nextLineIndex = lineIdx + 1
                while (nextLineIndex < playlistLines.size) {
                    val nextLine = playlistLines[nextLineIndex].trim()
                    if (nextLine.isNotEmpty() && !nextLine.startsWith("#")) {
                        val url = resolveUrl(playlistStream.streamUrl, nextLine)
                        allTsList.add(TsLink(url = url, time = time))
                        lineIdx = nextLineIndex
                        break
                    }
                    nextLineIndex++
                }
            }
            lineIdx++
        }

        if (allTsList.isEmpty()) throw IllegalStateException("M3u8 must contains TS files")

        return LazyHlsDownloadData(
            encryptionData = encryptionData,
            encryptionIv = encryptionIv,
            isEncrypted = encryptionState,
            allTsLinks = allTsList,
            relativeUrl = relativeUrl,
            headers = playlistStream.headers
        )
    }
}
