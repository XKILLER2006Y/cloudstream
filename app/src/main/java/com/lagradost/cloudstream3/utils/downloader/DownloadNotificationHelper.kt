package com.lagradost.cloudstream3.utils.downloader

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Build.VERSION.SDK_INT
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.PendingIntentCompat
import androidx.core.net.toUri
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.services.VideoDownloadService
import com.lagradost.cloudstream3.utils.AppContextUtils.createNotificationChannel
import com.lagradost.cloudstream3.utils.UIHelper.colorFromAttribute
import com.lagradost.cloudstream3.utils.downloader.DownloadObjects.DownloadEpisodeMetadata
import com.lagradost.cloudstream3.utils.downloader.DownloadUtils.getEstimatedTimeLeft
import com.lagradost.cloudstream3.utils.downloader.DownloadUtils.getImageBitmapFromUrl
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.DownloadActionType
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.DownloadType
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.imgDone
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.imgDownloading
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.imgError
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.imgPaused
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.imgStopped
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.pressToPauseIcon
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.pressToResumeIcon
import com.lagradost.cloudstream3.utils.downloader.VideoDownloadManager.pressToStopIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Notification channel management, progress formatting, and posting helpers
 * extracted from [VideoDownloadManager].
 */
internal object DownloadNotificationHelper {
    private const val DOWNLOAD_NOTIFICATION_TAG = "FROM_DOWNLOADER"
    private const val MB_FORMAT = "%.1f MB"

    private var hasCreatedNotChannel = false

    private fun Context.ensureNotificationChannel() {
        hasCreatedNotChannel = true
        this.createNotificationChannel(
            DOWNLOAD_CHANNEL_ID,
            DOWNLOAD_CHANNEL_NAME,
            DOWNLOAD_CHANNEL_DESCRIPT
        )
    }

    fun cancelAll(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.activeNotifications.forEach { notification ->
            if (notification.tag == DOWNLOAD_NOTIFICATION_TAG) {
                manager.cancel(DOWNLOAD_NOTIFICATION_TAG, notification.id)
            }
        }
    }

    fun cancelById(context: Context, id: Int) {
        NotificationManagerCompat.from(context).cancel(DOWNLOAD_NOTIFICATION_TAG, id)
    }

    fun displayNotification(context: Context, id: Int, notification: Notification) {
        safe {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return@safe

            NotificationManagerCompat.from(context)
                .notify(DOWNLOAD_NOTIFICATION_TAG, id, notification)
        }
    }

    fun formatTerminalStatus(
        downloadFormat: String,
        statusLabel: String,
        rowTwo: String,
    ): String = downloadFormat.format(statusLabel, rowTwo)

    fun formatProgressLine(
        progress: Long,
        total: Long,
        hlsProgress: Long?,
        hlsTotal: Long?,
        isDownloading: Boolean,
        bytesPerSecond: Long,
        remainingTime: String,
    ): String {
        val progressPercentage: Long
        val progressLabel: String
        val totalLabel: String
        val suffix: String

        if (hlsProgress != null && hlsTotal != null) {
            progressPercentage = if (hlsTotal > 0L) (hlsProgress * 100L / hlsTotal) else 0L
            progressLabel = hlsProgress.toString()
            totalLabel = hlsTotal.toString()
            suffix = " - $MB_FORMAT".format(progress / 1_000_000f)
        } else {
            progressPercentage = if (total > 0L) (progress * 100L / total) else 0L
            progressLabel = MB_FORMAT.format(progress / 1_000_000f)
            totalLabel = MB_FORMAT.format(total / 1_000_000f)
            suffix = ""
        }

        val speedSuffix = if (isDownloading) {
            " ($MB_FORMAT/s)".format(bytesPerSecond.toFloat() / 1_000_000f)
        } else {
            ""
        }

        return "$progressPercentage % ($progressLabel/$totalLabel)$suffix$speedSuffix $remainingTime"
    }

    /**
     * @param hlsProgress will together with hlsTotal display another notification if used, to lessen the confusion about estimated size.
     */
    @SuppressLint("StringFormatInvalid")
    suspend fun createDownloadNotification(
        context: Context,
        source: String?,
        linkName: String?,
        ep: DownloadEpisodeMetadata,
        state: DownloadType,
        progress: Long,
        total: Long,
        notificationCallback: (Int, Notification) -> Unit,
        hlsProgress: Long? = null,
        hlsTotal: Long? = null,
        bytesPerSecond: Long,
    ): Notification? {
        try {
            if (total <= 0) return null

            val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setAutoCancel(true)
                .setColorized(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setColor(context.colorFromAttribute(R.attr.colorPrimary))
                .setContentTitle(ep.mainName)
                .setSmallIcon(
                    when (state) {
                        DownloadType.IsDone -> imgDone
                        DownloadType.IsDownloading -> imgDownloading
                        DownloadType.IsPaused -> imgPaused
                        DownloadType.IsFailed -> imgError
                        DownloadType.IsStopped -> imgStopped
                        DownloadType.IsPending -> imgDownloading
                    }
                )

            if (ep.sourceApiName != null) {
                builder.setSubText(ep.sourceApiName)
            }

            if (source != null) {
                val intent = Intent(context, MainActivity::class.java).apply {
                    data = source.toUri()
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val pendingIntent = PendingIntentCompat.getActivity(context, 0, intent, 0, false)
                builder.setContentIntent(pendingIntent)
            }

            if (state == DownloadType.IsDownloading || state == DownloadType.IsPaused) {
                builder.setProgress((total / 1000).toInt(), (progress / 1000).toInt(), false)
            } else if (state == DownloadType.IsPending) {
                builder.setProgress(0, 0, true)
            }

            val rowTwoExtra = if (ep.name != null) " - ${ep.name}\n" else ""
            val rowTwo = if (ep.season != null && ep.episode != null) {
                "${context.getString(R.string.season_short)}${ep.season}:${context.getString(R.string.episode_short)}${ep.episode}$rowTwoExtra"
            } else if (ep.episode != null) {
                "${context.getString(R.string.episode)} ${ep.episode}$rowTwoExtra"
            } else {
                ep.name ?: ""
            }
            val downloadFormat = context.getString(R.string.download_format)

            val terminalStatusText = when (state) {
                DownloadType.IsFailed -> formatTerminalStatus(
                    downloadFormat,
                    context.getString(R.string.download_failed),
                    rowTwo,
                )

                DownloadType.IsDone -> formatTerminalStatus(
                    downloadFormat,
                    context.getString(R.string.download_done),
                    rowTwo,
                )

                DownloadType.IsStopped -> formatTerminalStatus(
                    downloadFormat,
                    context.getString(R.string.download_canceled),
                    rowTwo,
                )

                else -> null
            }

            if (SDK_INT >= Build.VERSION_CODES.O) {
                if (ep.poster != null) {
                    val poster = withContext(Dispatchers.IO) {
                        context.getImageBitmapFromUrl(ep.poster)
                    }
                    if (poster != null) {
                        builder.setLargeIcon(poster)
                    }
                }

                val bigText = if (terminalStatusText != null) {
                    terminalStatusText
                } else {
                    val prefix = if (linkName == null) "" else "$linkName\n"
                    if (state == DownloadType.IsPending) {
                        "$prefix$rowTwo"
                    } else {
                        val remainingTime = if (state == DownloadType.IsDownloading) {
                            getEstimatedTimeLeft(context, bytesPerSecond, progress, total)
                        } else {
                            ""
                        }
                        val progressLine = formatProgressLine(
                            progress = progress,
                            total = total,
                            hlsProgress = hlsProgress,
                            hlsTotal = hlsTotal,
                            isDownloading = state == DownloadType.IsDownloading,
                            bytesPerSecond = bytesPerSecond,
                            remainingTime = remainingTime,
                        )
                        "$prefix$rowTwo\n$progressLine"
                    }
                }

                builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            } else {
                builder.setContentText(terminalStatusText ?: rowTwo)
            }

            if ((state == DownloadType.IsDownloading || state == DownloadType.IsPaused || state == DownloadType.IsPending) && SDK_INT >= Build.VERSION_CODES.O) {
                val actionTypes = when (state) {
                    DownloadType.IsDownloading -> listOf(DownloadActionType.Pause, DownloadActionType.Stop)
                    DownloadType.IsPaused -> listOf(DownloadActionType.Resume, DownloadActionType.Stop)
                    DownloadType.IsPending -> listOf(DownloadActionType.Stop)
                }

                for ((index, actionType) in actionTypes.withIndex()) {
                    val actionResultIntent = Intent(context, VideoDownloadService::class.java)
                    actionResultIntent.putExtra(
                        "type",
                        when (actionType) {
                            DownloadActionType.Resume -> "resume"
                            DownloadActionType.Pause -> "pause"
                            DownloadActionType.Stop -> "stop"
                        }
                    )
                    actionResultIntent.putExtra("id", ep.id)

                    val pending = PendingIntent.getBroadcast(
                        // BECAUSE episodes lying near will have the same id +1, index will give the same requested as the previous episode, *100000 fixes this
                        context,
                        4337 + index * 1000000 + ep.id,
                        actionResultIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    builder.addAction(
                        NotificationCompat.Action(
                            when (actionType) {
                                DownloadActionType.Resume -> pressToResumeIcon
                                DownloadActionType.Pause -> pressToPauseIcon
                                DownloadActionType.Stop -> pressToStopIcon
                            },
                            when (actionType) {
                                DownloadActionType.Resume -> context.getString(R.string.resume)
                                DownloadActionType.Pause -> context.getString(R.string.pause)
                                DownloadActionType.Stop -> context.getString(R.string.cancel)
                            },
                            pending
                        )
                    )
                }
            }

            if (!hasCreatedNotChannel) {
                context.ensureNotificationChannel()
            }

            val notification = builder.build()
            notificationCallback(ep.id, notification)
            with(NotificationManagerCompat.from(context)) {
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return null
                }
                notify(DOWNLOAD_NOTIFICATION_TAG, ep.id, notification)
            }
            return notification
        } catch (e: Exception) {
            logError(e)
            return null
        }
    }
}
