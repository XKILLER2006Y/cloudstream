package com.lagradost.cloudstream3.ui.player.live

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import com.lagradost.cloudstream3.mvvm.debugWarning
import java.lang.ref.WeakReference
import java.util.WeakHashMap

object LiveHelper {
    private val liveManagers = WeakHashMap<Player, Pair<LiveManager, Player.Listener>>()

    @OptIn(UnstableApi::class)
    fun registerPlayer(player: Player?) {
        if (player == null) {
            debugWarning { "LiveHelper registerPlayer called with null player!" }
            return
        }

        synchronized(liveManagers) {
            // Prevent duplicates
            if (liveManagers.containsKey(player)) {
                return
            }

            val weakPlayer = WeakReference(player)
            val liveManager = LiveManager(player)
            val listener = object : Player.Listener {
                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    val p = weakPlayer.get() ?: return
                    if (timeline.isEmpty || p.currentMediaItemIndex !in 0 until timeline.windowCount) {
                        super.onTimelineChanged(timeline, reason)
                        return
                    }
                    val window = Timeline.Window()
                    timeline.getWindow(p.currentMediaItemIndex, window)
                    if (window.isDynamic && window.durationMs != androidx.media3.common.C.TIME_UNSET && window.durationMs > 0L) {
                        liveManager.submitLivestreamChunk(LivestreamChunk(window.durationMs))
                    }
                    super.onTimelineChanged(timeline, reason)
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    super.onPositionDiscontinuity(oldPosition, newPosition, reason)
                    if (reason == Player.DISCONTINUITY_REASON_SEEK) return
                    val p = weakPlayer.get() ?: return
                    if (newPosition.positionMs == androidx.media3.common.C.TIME_UNSET) return
                    val timeAheadOfLive = liveManager.getTimeAheadOfLive(newPosition.positionMs)

                    // Seek back to the optimal live spot
                    if (timeAheadOfLive > 100) {
                        p.seekTo((newPosition.positionMs - timeAheadOfLive).coerceAtLeast(0L))
                    }
                }
            }

            player.addListener(listener)
            liveManagers[player] = liveManager to listener
        }
    }

    fun unregisterPlayer(player: Player?) {
        if (player == null) {
            debugWarning { "LiveHelper unregisterPlayer called with null player!" }
            return
        }

        synchronized(liveManagers) {
            liveManagers[player]?.let { (_, listener) ->
                player.removeListener(listener)
            }
            liveManagers.remove(player)
        }
    }

    fun getLiveManager(player: Player?): LiveManager? {
        if (player == null) return null
        return synchronized(liveManagers) {
            liveManagers[player]?.first
        }
    }
}
