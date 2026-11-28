package com.lagradost.cloudstream3.utils.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadHelpersTest {

    @Test
    fun formatProgressLine_handlesStandardAndHlsSafelyWithoutZeroDivision() {
        val standard = DownloadNotificationHelper.formatProgressLine(
            progress = 5_000_000L,
            total = 20_000_000L,
            hlsProgress = null,
            hlsTotal = null,
            isDownloading = true,
            bytesPerSecond = 2_500_000L,
            remainingTime = "6s",
        )
        assertTrue("Expected 25 % in '$standard'", standard.startsWith("25 %"))
        assertTrue("Expected 2.5 MB/s in '$standard'", standard.contains("2.5 MB/s"))
        assertTrue("Expected remaining time in '$standard'", standard.endsWith("6s"))

        val hls = DownloadNotificationHelper.formatProgressLine(
            progress = 12_000_000L,
            total = 48_000_000L,
            hlsProgress = 25L,
            hlsTotal = 100L,
            isDownloading = false,
            bytesPerSecond = 0L,
            remainingTime = "",
        )
        assertTrue("Expected 25 % (25/100) in '$hls'", hls.startsWith("25 % (25/100)"))
        assertTrue("Expected MB suffix in '$hls'", hls.contains("12.0 MB"))

        // Regression: zero total or zero hlsTotal must return 0 % without ArithmeticException
        val zeroStandard = DownloadNotificationHelper.formatProgressLine(
            progress = 1000L,
            total = 0L,
            hlsProgress = null,
            hlsTotal = null,
            isDownloading = false,
            bytesPerSecond = 0L,
            remainingTime = "",
        )
        assertTrue("Expected 0 % for zero total in '$zeroStandard'", zeroStandard.startsWith("0 %"))

        val zeroHls = DownloadNotificationHelper.formatProgressLine(
            progress = 0L,
            total = 1L,
            hlsProgress = 0L,
            hlsTotal = 0L,
            isDownloading = false,
            bytesPerSecond = 0L,
            remainingTime = "",
        )
        assertTrue("Expected 0 % for zero hlsTotal in '$zeroHls'", zeroHls.startsWith("0 %"))
    }

    @Test
    fun downloadMetaData_approxTotalBytesAvoidsDivisionByZeroAndScalesHls() {
        // Regression: hlsProgress == 0 with non-null hlsTotal must not produce Long.MAX_VALUE
        val zeroProgress = VideoDownloadManager.DownloadMetaData(
            id = null,
            linkHash = 1,
            bytesDownloaded = 0L,
            totalBytes = null,
            createNotificationCallback = {},
            isHLS = true,
            hlsProgress = 0,
            hlsTotal = 100,
        )
        assertEquals(0L, zeroProgress.approxTotalBytes)

        val quarterDone = VideoDownloadManager.DownloadMetaData(
            id = null,
            linkHash = 1,
            bytesDownloaded = 10_000L,
            totalBytes = null,
            createNotificationCallback = {},
            isHLS = true,
            hlsProgress = 25,
            hlsTotal = 100,
        )
        assertEquals(40_000L, quarterDone.approxTotalBytes)

        val explicitTotal = VideoDownloadManager.DownloadMetaData(
            id = null,
            linkHash = 1,
            bytesDownloaded = 10_000L,
            totalBytes = 123_456L,
            createNotificationCallback = {},
            isHLS = true,
            hlsProgress = 25,
            hlsTotal = 100,
        )
        assertEquals(123_456L, explicitTotal.approxTotalBytes)
    }
}
