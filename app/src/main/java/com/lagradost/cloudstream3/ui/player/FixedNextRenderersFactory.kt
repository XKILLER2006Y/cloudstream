package com.lagradost.cloudstream3.ui.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer

/**
 * Pure, Android-free policy resolving user decoder preference, layout (Phone vs TV),
 * and runtime fallback escalation tiers into explicit video/audio extension modes.
 */
object SmartDecoderPolicy {
    const val MODE_SMART_AUTO = -1
    const val MODE_BALANCED = 0
    const val MODE_HARDWARE_ONLY = 1
    const val MODE_COMPATIBILITY_SW = 2
    const val MODE_ENHANCED_AUDIO = 3
    const val MODE_LEGACY_HW_PLUS_AUDIO_ON = 4

    // Mirrors DefaultRenderersFactory.EXTENSION_RENDERER_MODE_* so pure JVM tests need no Android stubs.
    const val EXT_OFF = 0
    const val EXT_ON = 1
    const val EXT_PREFER = 2

    private const val ERROR_CODE_DECODER_INIT_FAILED = 4001
    private const val ERROR_CODE_DECODER_QUERY_FAILED = 4002
    private const val ERROR_CODE_DECODING_FAILED = 4003
    private const val ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES = 4004
    private const val ERROR_CODE_DECODING_FORMAT_UNSUPPORTED = 4005

    data class DecoderConfig(
        val videoMode: Int,
        val audioMode: Int,
    )

    fun normalizePrefValue(prefValue: Int): Int =
        if (prefValue == MODE_LEGACY_HW_PLUS_AUDIO_ON) MODE_ENHANCED_AUDIO else prefValue

    fun resolve(
        prefValue: Int,
        isTvLayout: Boolean,
        fallbackTier: Int = 0,
    ): DecoderConfig {
        val tier = fallbackTier.coerceAtLeast(0)
        return when (prefValue) {
            MODE_HARDWARE_ONLY -> DecoderConfig(videoMode = EXT_OFF, audioMode = EXT_OFF)
            MODE_COMPATIBILITY_SW -> DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER)
            MODE_BALANCED -> {
                if (tier == 0) DecoderConfig(videoMode = EXT_ON, audioMode = EXT_ON)
                else DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER)
            }
            MODE_ENHANCED_AUDIO, MODE_LEGACY_HW_PLUS_AUDIO_ON -> when (tier) {
                0 -> DecoderConfig(videoMode = EXT_OFF, audioMode = EXT_ON)
                1 -> DecoderConfig(videoMode = EXT_ON, audioMode = EXT_PREFER)
                else -> DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER)
            }
            else -> { // MODE_SMART_AUTO (-1) and any unrecognized legacy value
                if (isTvLayout) {
                    when (tier) {
                        0 -> DecoderConfig(videoMode = EXT_OFF, audioMode = EXT_ON)
                        1 -> DecoderConfig(videoMode = EXT_ON, audioMode = EXT_ON)
                        else -> DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER)
                    }
                } else {
                    if (tier == 0) DecoderConfig(videoMode = EXT_ON, audioMode = EXT_ON)
                    else DecoderConfig(videoMode = EXT_PREFER, audioMode = EXT_PREFER)
                }
            }
        }
    }

    fun nextFallbackTier(
        prefValue: Int,
        isTvLayout: Boolean,
        currentTier: Int,
    ): Int? {
        if (prefValue == MODE_HARDWARE_ONLY || prefValue == MODE_COMPATIBILITY_SW) {
            return null
        }
        val maxTier = when (prefValue) {
            MODE_ENHANCED_AUDIO, MODE_LEGACY_HW_PLUS_AUDIO_ON -> 2
            MODE_BALANCED -> 1
            else -> if (isTvLayout) 2 else 1
        }
        val safeCurrent = currentTier.coerceAtLeast(0)
        return if (safeCurrent < maxTier) safeCurrent + 1 else null
    }

    fun isDecoderError(errorCode: Int, cause: Throwable?): Boolean {
        if (errorCode in ERROR_CODE_DECODER_INIT_FAILED..ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) {
            return true
        }
        var current: Throwable? = cause
        var depth = 0
        while (current != null && depth < 8) {
            val name = current::class.java.name
            if (name.endsWith("DecoderInitializationException") ||
                name.endsWith("MediaCodecDecoderException")
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }
}

/**
 * Unified Media3 RenderersFactory independently controlling FFmpeg video and audio renderers,
 * preserving Media3 TextRenderer (avoiding NextLib ERROR_CODE_FAILED_RUNTIME_CHECK) and optional
 * DynamicRangeCompressor AudioSink.
 */
@UnstableApi
open class SmartRenderersFactory(
    context: Context,
    private val compressor: DynamicRangeCompressor? = null,
    private val videoDecoding: @ExtensionRendererMode Int,
    private val audioDecoding: @ExtensionRendererMode Int,
) : DefaultRenderersFactory(context) {

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>
    ) {
        super.buildVideoRenderers(
            context,
            videoDecoding,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out
        )

        if (videoDecoding == EXTENSION_RENDERER_MODE_OFF) return

        val targetIndex = if (videoDecoding == EXTENSION_RENDERER_MODE_PREFER) {
            maxOf(0, out.size - 1)
        } else {
            out.size
        }

        try {
            val renderer = FfmpegVideoRenderer(
                allowedVideoJoiningTimeMs,
                eventHandler,
                eventListener,
                MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY
            )
            out.add(targetIndex, renderer)
            Log.i(TAG, "Loaded FfmpegVideoRenderer (mode=$videoDecoding).")
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to load FfmpegVideoRenderer, continuing with hardware decoders.", t)
        }
    }

    /** Somehow the nextlib authors decided that we need a text renderer that causes
     * "ERROR_CODE_FAILED_RUNTIME_CHECK".
     *
     * Core issue: https://github.com/anilbeesetti/nextlib/pull/158
     * Comment: https://github.com/recloudstream/cloudstream/pull/2342#issuecomment-3917751718
     * */
    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>
    ) {
        out.add(TextRenderer(output, outputLooper))
    }

    /**
     * Only builds a custom [DefaultAudioSink] when a compressor is actually supplied.
     * When [compressor] is null (the setting is off, or unsupported on this device) we
     * fall through to the completely unmodified default sink from the parent factory,
     * so playback behaves exactly as it did before this feature existed.
     */
    @OptIn(UnstableApi::class)
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink? {
        val activeCompressor = compressor
            ?: return super.buildAudioSink(
                context,
                enableFloatOutput,
                enableAudioTrackPlaybackParams
            )

        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
            .setAudioCapabilities(AudioCapabilities.getCapabilities(context))
            .setAudioProcessors(arrayOf<AudioProcessor>(activeCompressor))
            .build()
    }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>
    ) {
        super.buildAudioRenderers(
            context,
            audioDecoding,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out
        )

        if (audioDecoding == EXTENSION_RENDERER_MODE_OFF) return

        val targetIndex = if (audioDecoding == EXTENSION_RENDERER_MODE_PREFER) {
            maxOf(0, out.size - 1)
        } else {
            out.size
        }

        try {
            val renderer = FfmpegAudioRenderer(eventHandler, eventListener, audioSink)
            out.add(targetIndex, renderer)
            Log.i(TAG, "Loaded FfmpegAudioRenderer (mode=$audioDecoding).")
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to load FfmpegAudioRenderer, continuing with hardware decoders.", t)
        }
    }

    companion object {
        const val TAG = "SmartRenderersFactory"
    }
}
