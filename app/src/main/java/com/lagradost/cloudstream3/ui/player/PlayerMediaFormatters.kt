package com.lagradost.cloudstream3.ui.player

/**
 * Pure formatting helpers for codec labels, audio channels, and diagnostic HUD text
 * displayed by [GeneratorPlayer].
 */
internal object PlayerMediaFormatters {
    fun videoCodecName(mime: String?): String? {
        val m = mime?.lowercase() ?: return null
        return when {
            m.contains("avc") || m.contains("h264") -> "AVC"
            m.contains("hevc") || m.contains("h265") -> "HEVC"
            m.contains("av1") || m.contains("av01") -> "AV1"
            m.contains("vp9") -> "VP9"
            m.contains("vp8") -> "VP8"
            "/" in m -> m.substringAfter("/").uppercase()
            else -> m.uppercase()
        }
    }

    fun audioCodecName(mime: String?): String {
        val m = mime?.lowercase()?.trim().orEmpty()
        if (m.isBlank()) return ""
        return when {
            m.contains("eac3-joc") -> "Dolby Atmos"
            m.contains("truehd") -> "TrueHD"
            m.contains("eac3") -> "E-AC3"
            m.contains("ac-3") || m.contains("ac3") -> "AC3"
            m.contains("aac") || m.contains("mp4a") -> "AAC"
            m.contains("opus") -> "Opus"
            m.contains("vorbis") -> "Vorbis"
            m.contains("mp3") -> "MP3"
            m.contains("flac") -> "FLAC"
            m.contains("dts") -> "DTS"
            m.contains("pcm") -> "PCM"
            m.contains("alac") -> "ALAC"
            m.contains("amr") -> "AMR"
            m.contains("/") -> m.substringAfter("/").uppercase().takeIf { it.isNotBlank() } ?: ""
            else -> ""
        }
    }

    fun audioChannelLabel(channelCount: Int?): String = when {
        // May be below 1 or null when unknown
        channelCount == null || channelCount <= 0 -> ""
        channelCount == 1 -> "Mono"
        channelCount == 2 -> "Stereo"
        channelCount == 6 -> "5.1"
        channelCount == 8 -> "7.1"
        else -> "${channelCount}ch"
    }

    fun resolveAudioLanguage(languageName: String?, label: String?): String? =
        languageName?.takeIf { it.isNotBlank() } ?: label?.takeIf { it.isNotBlank() }

    fun formatMediaInfo(
        videoCodec: String?,
        audioCodec: String,
        languageName: String?,
        label: String?,
        channelCount: Int?,
        statsInfo: PlayerStatsInfo?,
        showDiagnostics: Boolean,
    ): String {
        val channels = audioChannelLabel(channelCount)
        val language = resolveAudioLanguage(languageName, label)
        val stats = listOfNotNull(
            videoCodec?.takeIf { it.isNotBlank() },
            language,
            channels.takeIf { it.isNotBlank() },
            audioCodec.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

        if (!showDiagnostics || statsInfo == null) return stats

        val dec = statsInfo.videoDecoder?.substringAfterLast(".") ?: videoCodec ?: "Default"
        val fpsStr = statsInfo.fps?.let { " @ ${it.toInt()}fps" } ?: ""
        val resStr = statsInfo.resolution?.let { " • $it$fpsStr" } ?: ""
        val bitStr = statsInfo.bitrate?.let { " • $it" } ?: ""
        val bufStr = " • Buf: ${"%.1f".format(statsInfo.bufferHeadwayMs / 1000f)}s"
        val dropStr = if (statsInfo.droppedFrames > 0) " • Drops: ${statsInfo.droppedFrames}" else ""
        val speedStr = if (statsInfo.playbackSpeed != 1.0f) " • ${statsInfo.playbackSpeed}x" else ""
        val header = if (stats.isNotBlank()) "$stats\n" else ""
        return "${header}[NERD STATS] Dec: $dec$resStr$bitStr$bufStr$dropStr$speedStr"
    }
}
