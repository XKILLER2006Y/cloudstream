package com.lagradost.cloudstream3.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager

/** Handle notification actions such as pause/resume downloads */
class VideoDownloadService : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent != null) {
            val id = intent.getIntExtra("id", -1)
            val type = intent.getStringExtra("type")
            if (id != -1 && type != null) {
                val state = when (type) {
                    "resume" -> VideoDownloadManager.DownloadActionType.Resume
                    "pause" -> VideoDownloadManager.DownloadActionType.Pause
                    "stop" -> VideoDownloadManager.DownloadActionType.Stop
                    else -> return
                }

                val pendingResult = goAsync()
                ioSafe {
                    try {
                        VideoDownloadManager.downloadEvent.invoke(Pair(id, state))
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
