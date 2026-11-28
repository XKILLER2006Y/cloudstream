package com.lagradost.cloudstream3.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.lagradost.cloudstream3.CommonActivity

/**
 * Tracks ExoPlayer decoder initialization, dropped frames, bandwidth estimates, and format changes
 * on behalf of [CS3IPlayer].
 */
@OptIn(UnstableApi::class)
internal class PlayerAnalyticsTracker(
    private val onTracksChanged: () -> Unit,
) : AnalyticsListener {
    private var lastVideoDecoderName: String? = null
    private var lastAudioDecoderName: String? = null
    private var totalDroppedVideoFrames: Int = 0
    private var lastBandwidthEstimate: Long? = null

    fun reset() {
        lastVideoDecoderName = null
        lastAudioDecoderName = null
        totalDroppedVideoFrames = 0
        lastBandwidthEstimate = null
    }

    fun getPlayerStats(exoPlayer: ExoPlayer?): PlayerStatsInfo? {
        val exo = exoPlayer ?: return null
        val vFormat = exo.videoFormat
        val aFormat = exo.audioFormat
        return buildStats(
            videoWidth = vFormat?.width ?: 0,
            videoHeight = vFormat?.height ?: 0,
            videoBitrate = vFormat?.bitrate ?: 0,
            videoCodecs = vFormat?.codecs,
            videoMimeType = vFormat?.sampleMimeType,
            audioCodecs = aFormat?.codecs,
            audioMimeType = aFormat?.sampleMimeType,
            videoFps = vFormat?.frameRate,
            currentPositionMs = exo.currentPosition,
            bufferedPositionMs = exo.bufferedPosition,
            playbackSpeed = exo.playbackParameters.speed,
            lastVideoDecoderName = lastVideoDecoderName,
            lastAudioDecoderName = lastAudioDecoderName,
            droppedFrames = totalDroppedVideoFrames,
            lastBandwidthEstimate = lastBandwidthEstimate,
        )
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        lastVideoDecoderName = decoderName
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        lastAudioDecoderName = decoderName
    }

    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long,
    ) {
        totalDroppedVideoFrames += droppedFrames
    }

    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        totalDurationMs: Int,
        totalBytesTransferred: Long,
        bitrateEstimate: Long,
    ) {
        lastBandwidthEstimate = bitrateEstimate
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        if (format.frameRate > 10.0f) {
            AutoFrameRateHelper.matchFrameRate(CommonActivity.activity, format.frameRate)
        }
        onTracksChanged()
    }

    override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        onTracksChanged()
    }

    override fun onVideoDisabled(
        eventTime: AnalyticsListener.EventTime,
        decoderCounters: DecoderCounters,
    ) {
        onTracksChanged()
    }

    override fun onAudioDisabled(
        eventTime: AnalyticsListener.EventTime,
        decoderCounters: DecoderCounters,
    ) {
        onTracksChanged()
    }

    companion object {
        fun buildStats(
            videoWidth: Int,
            videoHeight: Int,
            videoBitrate: Int,
            videoCodecs: String?,
            videoMimeType: String?,
            audioCodecs: String?,
            audioMimeType: String?,
            videoFps: Float?,
            currentPositionMs: Long,
            bufferedPositionMs: Long,
            playbackSpeed: Float,
            lastVideoDecoderName: String?,
            lastAudioDecoderName: String?,
            droppedFrames: Int,
            lastBandwidthEstimate: Long?,
        ): PlayerStatsInfo {
            val headway = (bufferedPositionMs - currentPositionMs).coerceAtLeast(0L)
            val resolution = if (videoWidth > 0 && videoHeight > 0) {
                "${videoWidth}x${videoHeight}"
            } else {
                null
            }
            val bitrateStr = when {
                videoBitrate > 0 -> "${videoBitrate / 1000} kbps"
                lastBandwidthEstimate != null && lastBandwidthEstimate > 0L ->
                    "est. ${lastBandwidthEstimate / 1000} kbps"
                else -> null
            }

            return PlayerStatsInfo(
                videoDecoder = lastVideoDecoderName ?: videoCodecs ?: videoMimeType,
                audioDecoder = lastAudioDecoderName ?: audioCodecs ?: audioMimeType,
                resolution = resolution,
                bitrate = bitrateStr,
                fps = videoFps?.takeIf { it > 0f },
                droppedFrames = droppedFrames,
                bufferHeadwayMs = headway,
                playbackSpeed = playbackSpeed,
                liveBandwidthEstimate = lastBandwidthEstimate,
            )
        }
    }
}
