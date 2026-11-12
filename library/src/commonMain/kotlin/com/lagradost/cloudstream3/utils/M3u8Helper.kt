package com.lagradost.cloudstream3.utils

import com.lagradost.api.Log
import com.lagradost.cloudstream3.ErrorLoadingException
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mvvm.logError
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
        return m3u8Generation(
            M3u8Helper.M3u8Stream(
                streamUrl = streamUrl,
                quality = quality,
                headers = headers,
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

    private val ENCRYPTION_DETECTION_REGEX = Regex("#EXT-X-KEY:METHOD=([^,]+),")
    private val ENCRYPTION_URL_IV_REGEX =
        Regex("#EXT-X-KEY:METHOD=([^,]+),URI=\"([^\"]+)\"(?:,IV=(.*))?")
    private val QUALITY_REGEX =
        Regex("""#EXT-X-STREAM-INF:(?:(?:.*?(?:RESOLUTION=\d+x(\d+)).*?\s+(.*))|(?:.*?\s+(.*)))""")
    private val TS_EXTENSION_REGEX =
        Regex("""#EXTINF:(([0-9]*[.])?[0-9]+|)[^\r\n]*\r?\n([^\r\n#]+)""") // flexible CRLF-tolerant segment parsing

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
        val response = try {
            val res = app.get(m3u8.streamUrl, headers = m3u8.headers)
            if (!res.isSuccessful) {
                // If probe returned non-2xx (e.g. 403 Forbidden from CDN hotlink protection),
                // but returnThis is true, do not silently drop the link — ExoPlayer can attempt it
                if (returnThis && res.code != 404 && res.code != 410) {
                    return listOf(m3u8)
                }
            }
            res.text
        } catch (e: Exception) {
            logError(e)
            if (e is CancellationException) throw e
            if (returnThis) {
                return listOf(m3u8)
            }
            return emptyList()
        }

        val parsed = try {
            HlsPlaylistParser.parse(m3u8.streamUrl, response)
        } catch (e: Exception) {
            logError(e)
            if (e is CancellationException) throw e
            null
        }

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
            // Only include it if is a "Media Playlist" (any TS/media files are found), or if it is a "Master Playlist" (parsing is non null)
            val isHls = parsed != null ||
                response.contains("#EXTINF") ||
                response.contains("#EXT-X-TARGETDURATION") ||
                response.contains("#EXTM3U") ||
                TS_EXTENSION_REGEX.containsMatchIn(response)
            if (isHls) {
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
            val tsData = tsResponse.body.use { it.bytes() }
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
                // Sort by pixels, while this normally is a bad idea if one is -1,
                // in the m3u8 parsing must contains both or neither, so NO_VALUE => 1
                // Tie break on averageBitrate
                variants.maxBy { (it.format.width * it.format.height).toLong() * 1000L + it.format.averageBitrate.toLong() }
            } else {
                variants.minBy { (it.format.width * it.format.height).toLong() * 1000L + it.format.averageBitrate.toLong() }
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

        val methodMatch = Regex("""#EXT-X-KEY:[^\r\n]*?METHOD=([^,\r\n]+)""").find(playlistResponse)
        val uriMatch = Regex("""#EXT-X-KEY:[^\r\n]*?URI="([^"]+)"""").find(playlistResponse)
        val ivMatch = Regex("""#EXT-X-KEY:[^\r\n]*?IV=([^,\r\n]+)""").find(playlistResponse)
        val isEncrypted = uriMatch != null && methodMatch?.groupValues?.get(1)?.equals("NONE", ignoreCase = true) != true

        if (isEncrypted) {
            val keyUri = uriMatch?.groupValues?.get(1) ?: ""
            val encryptionUrl = resolveUrl(playlistStream.streamUrl, keyUri)
            val rawIv = ivMatch?.groupValues?.get(1)
            encryptionIv = if (!rawIv.isNullOrBlank()) parseHlsIv(rawIv) else byteArrayOf()
            val encryptionKeyResponse =
                app.get(encryptionUrl, headers = playlistStream.headers)
            encryptionData = encryptionKeyResponse.body.use { it.bytes() }
        }

        val relativeUrl = getParentLink(playlistStream.streamUrl)
        val allTsList = TS_EXTENSION_REGEX.findAll(playlistResponse + "\n").map { ts ->
            val time = ts.groupValues[1]
            val url = resolveUrl(playlistStream.streamUrl, ts.groupValues[3].trim())
            TsLink(url = url, time = time.toDoubleOrNull())
        }.toList()

        if (allTsList.isEmpty()) throw IllegalStateException("M3u8 must contains TS files")

        return LazyHlsDownloadData(
            encryptionData = encryptionData,
            encryptionIv = encryptionIv,
            isEncrypted = isEncrypted,
            allTsLinks = allTsList,
            relativeUrl = relativeUrl,
            headers = playlistStream.headers
        )
    }
}
