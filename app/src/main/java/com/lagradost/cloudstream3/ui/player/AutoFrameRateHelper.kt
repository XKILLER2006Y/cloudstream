package com.lagradost.cloudstream3.ui.player

import android.app.Activity
import android.os.Build
import android.util.Log
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.ui.settings.Globals
import kotlin.math.abs

object AutoFrameRateHelper {
    private const val TAG = "AutoFrameRateHelper"
    const val MATCH_FRAME_RATE_KEY = "player_match_frame_rate"

    private var originalPreferredModeId: Int? = null
    private var originalPreferredRefreshRate: Float? = null

    /**
     * Matches the display refresh rate to the video's frame rate.
     * Especially critical on Android TV (Sony Bravia, Nvidia Shield, Google TV)
     * to eliminate 3:2 pulldown judder during 23.976fps/24fps movie playback.
     */
    fun matchFrameRate(activity: Activity?, frameRate: Float) {
        if (activity == null || frameRate < 15.0f || frameRate > 144.0f) return

        // Enabled by default on TV layout, check user preference
        val isAfrEnabled = getKey<Boolean>(MATCH_FRAME_RATE_KEY) ?: Globals.isLayout(Globals.TV)
        if (!isAfrEnabled) return

        val window = activity.window ?: return

        // Android 6.0+ (API 23+) Display.Mode selection
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    activity.display ?: window.context.display
                } else {
                    @Suppress("DEPRECATION")
                    window.windowManager.defaultDisplay
                } ?: return

                val currentMode = display.mode
                if (originalPreferredModeId == null) {
                    originalPreferredModeId = window.attributes.preferredDisplayModeId
                    originalPreferredRefreshRate = window.attributes.preferredRefreshRate
                }

                val modes = display.supportedModes ?: return
                val currentWidth = currentMode.physicalWidth
                val currentHeight = currentMode.physicalHeight

                // Match modes that share the current resolution
                val sameResModes = modes.filter {
                    it.physicalWidth == currentWidth && it.physicalHeight == currentHeight
                }.ifEmpty { modes.toList() }

                // Find the mode whose refresh rate is closest to frameRate or an exact integer multiple
                val bestMode = sameResModes.minByOrNull { mode ->
                    val rate = mode.refreshRate
                    // Direct match (e.g. 23.976Hz -> 23.976fps or 24.000Hz -> 24fps)
                    val directDiff = abs(rate - frameRate)
                    if (directDiff < 0.05f) return@minByOrNull directDiff

                    // Multiple match (e.g. 24fps on 48Hz / 120Hz)
                    val remainder = rate % frameRate
                    val multipleDiff = minOf(remainder, frameRate - remainder)
                    multipleDiff + (if (directDiff < 1.0f) 0.1f else 1.0f)
                }

                if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                    Log.i(TAG, "Switching display mode from ${currentMode.refreshRate}Hz to ${bestMode.refreshRate}Hz for ${frameRate}fps video")
                    val params = window.attributes
                    params.preferredDisplayModeId = bestMode.modeId
                    params.preferredRefreshRate = bestMode.refreshRate
                    window.attributes = params
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Display mode matching failed: ${t.message}")
            }
        }
    }

    /**
     * Resets the display mode back to system default upon exiting player.
     */
    fun resetFrameRate(activity: Activity?) {
        if (activity == null) return
        val window = activity.window ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val params = window.attributes
                var changed = false

                val origModeId = originalPreferredModeId ?: 0
                if (params.preferredDisplayModeId != origModeId) {
                    params.preferredDisplayModeId = origModeId
                    changed = true
                }

                val origRate = originalPreferredRefreshRate ?: 0.0f
                if (params.preferredRefreshRate != origRate) {
                    params.preferredRefreshRate = origRate
                    changed = true
                }

                if (changed) {
                    window.attributes = params
                }

                originalPreferredModeId = null
                originalPreferredRefreshRate = null
            } catch (_: Throwable) {}
        }
    }
}
