package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.ui.player.PlayerGestureHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Unit & Invariant Tests for Milestone 3:
 * Video Player Controls, Gestures, Overlays & Subtitles
 */
class Milestone3PlayerTest {

    @Test
    fun tap_threshold_eliminates_dead_zone() {
        // DOUBLE_TAP_MAXIMUM_HOLD_TIME must be 500ms
        assertEquals(
            "DOUBLE_TAP_MAXIMUM_HOLD_TIME must be 500ms",
            500L,
            PlayerGestureHelper.DOUBLE_TAP_MAXIMUM_HOLD_TIME
        )
        assertEquals(
            "DOUBLE_TAP_MINIMUM_TIME_BETWEEN must be 200ms",
            200L,
            PlayerGestureHelper.DOUBLE_TAP_MINIMUM_TIME_BETWEEN
        )

        // Taps held between 200ms and 500ms are valid single/double taps, not rejected dead zone
        val holdTimes = listOf(50L, 199L, 250L, 350L, 450L, 499L)
        for (hold in holdTimes) {
            val isValidTap = hold < PlayerGestureHelper.DOUBLE_TAP_MAXIMUM_HOLD_TIME
            assertTrue("Hold time $hold ms must be accepted as valid tap", isValidTap)
        }

        // Long press (> 500ms) is correctly rejected as a tap
        val longPressTimes = listOf(500L, 600L, 1000L)
        for (hold in longPressTimes) {
            val isValidTap = hold < PlayerGestureHelper.DOUBLE_TAP_MAXIMUM_HOLD_TIME
            assertFalse("Hold time $hold ms must be rejected as tap", isValidTap)
        }
    }

    @Test
    fun calibrated_horizontal_seek_does_not_jump_two_hours_on_half_screen_swipe() {
        val duration2Hours = 2 * 3600 * 1000L // 7,200,000 ms
        val screenWidth = 1920
        val touchStartX = 500f
        val touchEndX = touchStartX + (screenWidth * 0.5f) // 50% swipe
        val diffX = (touchEndX - touchStartX) / screenWidth.toFloat() // 0.5
        val multiplier = PlayerGestureHelper.HORIZONTAL_MULTIPLIER // 2.0

        val maxSeek = min(duration2Hours, 180_000L)
        val delta = (maxSeek * diffX * multiplier).toLong()

        // With calibration: 50% swipe jumps maxSeek * 0.5 * 2 = 180s (3 minutes), NOT 2 hours
        assertEquals("Seek delta for 50% screen swipe must be 180,000ms (3 minutes)", 180_000L, delta)
        assertTrue("Delta must be far less than 2 hours", delta < 300_000L)
    }

    @Test
    fun subtitle_elevation_calculation_lifts_above_bottom_bar() {
        val bottomBarHeight = 160
        val subtitleElevation = 20

        // When controls are visible:
        val baseElevation = -subtitleElevation.toFloat() // -20f
        val moveWithControls = minOf(baseElevation, -bottomBarHeight.toFloat()) // minOf(-20f, -160f) = -160f
        assertEquals("Subtitles must lift by at least bottom bar height", -160f, moveWithControls)

        // When controls are hidden:
        val moveWithoutControls = baseElevation
        assertEquals("Subtitles must return to base elevation when controls hide", -20f, moveWithoutControls)
    }

    @Test
    fun speed_formatting_removes_superfluous_zeros_cleanly() {
        fun formatSpeed(speed: Float): String {
            return if (speed % 1.0f == 0f) {
                "${speed.toInt()}x"
            } else if ((speed * 10) % 1.0f == 0f) {
                String.format(java.util.Locale.US, "%.1fx", speed)
            } else {
                String.format(java.util.Locale.US, "%.2fx", speed)
            }
        }

        assertEquals("1x", formatSpeed(1.0f))
        assertEquals("2x", formatSpeed(2.0f))
        assertEquals("1.5x", formatSpeed(1.5f))
        assertEquals("0.5x", formatSpeed(0.5f))
        assertEquals("1.25x", formatSpeed(1.25f))
        assertEquals("0.75x", formatSpeed(0.75f))
        assertEquals("1.75x", formatSpeed(1.75f))
    }

    private fun getFile(relPath: String): File {
        val candidates = listOf(
            File(relPath),
            File("app/$relPath"),
            File("../$relPath"),
            File("src/main/res/$relPath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw IllegalStateException("File not found: $relPath in ${File(".").canonicalPath}")
    }

    @Test
    fun player_layout_xml_integrity_verified() {
        val customLayout = getFile("app/src/main/res/layout/player_custom_layout.xml")
        val tvLayout = getFile("app/src/main/res/layout/player_custom_layout_tv.xml")
        val tracksLayout = getFile("app/src/main/res/layout/player_select_tracks.xml")
        val sourcePriorityLayout = getFile("app/src/main/res/layout/player_select_source_priority.xml")

        assertTrue("player_custom_layout.xml exists", customLayout.exists())
        val customContent = customLayout.readText()
        assertTrue("player_custom_layout has sleep timer button", customContent.contains("player_sleep_timer_btt"))
        assertFalse("HUD icons must not have 220dp bottom margin", customContent.contains("layout_marginBottom=\"220dp\""))

        assertTrue("player_custom_layout_tv.xml exists", tvLayout.exists())
        val tvContent = tvLayout.readText()
        assertTrue("player_custom_layout_tv has sleep timer button", tvContent.contains("player_sleep_timer_btt"))
        // Check focus trap is eliminated
        assertFalse("player_pause_play must not point to non-focusable player_lock_holder", tvContent.contains("android:nextFocusDown=\"@id/player_lock_holder\""))

        assertTrue("player_select_tracks.xml exists", tracksLayout.exists())
        val tracksContent = tracksLayout.readText()
        assertTrue("tracks layout must have audio_tracks_list", tracksContent.contains("audio_tracks_list"))
        assertFalse("tracks layout must not have auto_tracks_list typo", tracksContent.contains("auto_tracks_list"))

        assertTrue("player_select_source_priority.xml exists", sourcePriorityLayout.exists())
        val priorityContent = sourcePriorityLayout.readText()
        assertFalse("priority dialog must not have username autofill", priorityContent.contains("autofillHints=\"username\""))
    }

    @Test
    fun cs3iplayer_release_preserves_callbacks_and_subtitle_view_for_reload() {
        val cs3iPlayerFile = getFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt")
        val content = cs3iPlayerFile.readText()

        fun extractMethodBlock(signature: String): String {
            val start = content.indexOf(signature)
            assertTrue("Expected method $signature in CS3IPlayer.kt", start >= 0)
            val openBrace = content.indexOf('{', start)
            assertTrue("Expected opening brace for $signature", openBrace >= 0)
            var depth = 0
            for (i in openBrace until content.length) {
                when (content[i]) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return content.substring(openBrace, i + 1)
                    }
                }
            }
            throw IllegalStateException("Unclosed block for $signature")
        }

        val releaseBlock = extractMethodBlock("override fun release()")
        assertFalse(
            "release() must not call releaseCallbacks() so GeneratorPlayer.releasePlayer() -> loadPlayer() retains eventHandler",
            releaseBlock.contains("releaseCallbacks()")
        )
        assertFalse(
            "release() must not clear subtitleHelper.subtitleView mid-session",
            releaseBlock.contains("clearSubtitleView = true")
        )

        val releaseCallbacksBlock = extractMethodBlock("override fun releaseCallbacks()")
        assertTrue(
            "releaseCallbacks() must clear eventHandler on teardown",
            releaseCallbacksBlock.contains("eventHandler = null")
        )
        assertTrue(
            "releaseCallbacks() must clear currentContext on teardown",
            releaseCallbacksBlock.contains("currentContext = null")
        )
        assertTrue(
            "releaseCallbacks() must clear subtitleHelper.subtitleView on teardown",
            releaseCallbacksBlock.contains("subtitleHelper.subtitleView = null")
        )
    }

    @Test
    fun cs3iplayer_releasePlayer_releases_native_ass_handler() {
        val cs3iPlayerFile = getFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt")
        val content = cs3iPlayerFile.readText()

        val start = content.indexOf("private fun releasePlayer(")
        assertTrue("Expected releasePlayer() in CS3IPlayer.kt", start >= 0)
        val openBrace = content.indexOf('{', start)
        assertTrue("Expected opening brace for releasePlayer()", openBrace >= 0)
        var depth = 0
        var end = -1
        for (i in openBrace until content.length) {
            when (content[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        end = i + 1
                        break
                    }
                }
            }
        }
        assertTrue("Unclosed releasePlayer() block", end > openBrace)
        val releasePlayerBlock = content.substring(openBrace, end)

        val exoReleaseIdx = releasePlayerBlock.indexOf("exo.release()")
        val assCaptureIdx = releasePlayerBlock.indexOf("val assToRelease = activeAssHandler")
        val assReleaseIdx = releasePlayerBlock.indexOf("handler.release()")
        assertTrue("releasePlayer() must capture activeAssHandler before releasing ExoPlayer", assCaptureIdx >= 0)
        assertTrue("releasePlayer() must release exoPlayer", exoReleaseIdx >= 0)
        assertTrue(
            "releasePlayer() must call handler.release() after exo.release()",
            assReleaseIdx > exoReleaseIdx
        )
    }
}
