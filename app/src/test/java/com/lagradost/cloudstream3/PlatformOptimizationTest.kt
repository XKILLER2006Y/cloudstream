package com.lagradost.cloudstream3

import android.os.Build
import com.lagradost.cloudstream3.ui.player.LibAssHelper
import com.lagradost.cloudstream3.utils.DeviceMemoryProfile
import io.github.peerless2012.ass.media.type.AssRenderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlatformOptimizationTest {

    @Test
    fun deviceMemoryProfile_miTv4A_usesCriticalLowRamBudgets() {
        val budget = DeviceMemoryProfile.resolveBudget(
            totalMemMb = 1024L,
            availMemMb = 420L,
            isLowRamDevice = false,
            isTv = true,
            isMetered = false,
        )
        assertEquals(DeviceMemoryProfile.MemoryTier.CRITICAL_LOW_RAM, budget.tier)
        assertEquals(20 * 1024 * 1024, budget.playerBufferBytes)
        assertEquals(22_000, budget.playerMaxBufferMs)
        assertEquals(0.10, budget.coilMemoryPercent, 0.001)
        assertEquals(4, budget.searchConcurrency)
        assertEquals(8_000L, budget.searchProviderTimeoutMs)
    }

    @Test
    fun deviceMemoryProfile_shield2Gb_usesConstrainedBudgets() {
        val budget = DeviceMemoryProfile.resolveBudget(
            totalMemMb = 2048L,
            availMemMb = 700L,
            isLowRamDevice = false,
            isTv = true,
            isMetered = false,
        )
        assertEquals(DeviceMemoryProfile.MemoryTier.CONSTRAINED_RAM, budget.tier)
        assertEquals(36 * 1024 * 1024, budget.playerBufferBytes)
        assertEquals(35_000, budget.playerMaxBufferMs)
        assertEquals(0.15, budget.coilMemoryPercent, 0.001)
        assertEquals(6, budget.searchConcurrency)
    }

    @Test
    fun deviceMemoryProfile_s26Ultra_scalesHighAndRespectsMetered() {
        val wifiBudget = DeviceMemoryProfile.resolveBudget(
            totalMemMb = 12288L,
            availMemMb = 6400L,
            isLowRamDevice = false,
            isTv = false,
            isMetered = false,
        )
        assertEquals(DeviceMemoryProfile.MemoryTier.FLAGSHIP, wifiBudget.tier)
        assertEquals(192 * 1024 * 1024, wifiBudget.playerBufferBytes)
        assertEquals(150_000, wifiBudget.playerMaxBufferMs)
        assertEquals(0.30, wifiBudget.coilMemoryPercent, 0.001)
        assertEquals(16, wifiBudget.searchConcurrency)

        val meteredBudget = DeviceMemoryProfile.resolveBudget(
            totalMemMb = 12288L,
            availMemMb = 6400L,
            isLowRamDevice = false,
            isTv = false,
            isMetered = true,
        )
        assertEquals(48 * 1024 * 1024, meteredBudget.playerBufferBytes)
        assertEquals(45_000, meteredBudget.playerMaxBufferMs)
    }

    @Test
    fun libAssHelper_adaptsRenderTypeByMemoryAndApiLevel() {
        assertNull(
            LibAssHelper.resolveRenderType(
                enabled = false,
                memoryTier = DeviceMemoryProfile.MemoryTier.FLAGSHIP,
                sdkInt = 36,
            )
        )
        assertEquals(
            AssRenderType.CUES,
            LibAssHelper.resolveRenderType(
                enabled = true,
                memoryTier = DeviceMemoryProfile.MemoryTier.CRITICAL_LOW_RAM,
                sdkInt = Build.VERSION_CODES.P,
            )
        )
        assertEquals(
            AssRenderType.CUES,
            LibAssHelper.resolveRenderType(
                enabled = true,
                memoryTier = DeviceMemoryProfile.MemoryTier.STANDARD,
                sdkInt = Build.VERSION_CODES.O,
            )
        )
        assertEquals(
            AssRenderType.OVERLAY_OPEN_GL,
            LibAssHelper.resolveRenderType(
                enabled = true,
                memoryTier = DeviceMemoryProfile.MemoryTier.FLAGSHIP,
                sdkInt = 36,
            )
        )
    }

    @Test
    fun baselineProfile_existsAndContainsHotStartupAndPlaybackRules() {
        val candidates = listOf(
            File("app/src/main/baseline-prof.txt"),
            File("src/main/baseline-prof.txt"),
        )
        val file = candidates.firstOrNull { it.exists() }
        assertTrue("baseline-prof.txt must exist", file != null && file.exists())
        val content = file!!.readText()
        assertTrue(content.contains("CloudStreamApp"))
        assertTrue(content.contains("LiquidGlassNavBar"))
        assertTrue(content.contains("CS3IPlayer"))
    }

    @Test
    fun libAssHelper_scalesCacheAndGlyphBudgetByMemoryTier() {
        val lowRam = LibAssHelper.buildConfig(DeviceMemoryProfile.MemoryTier.CRITICAL_LOW_RAM)
        assertEquals(2000, lowRam.glyphSize)
        assertEquals(16, lowRam.cacheSize)
        assertEquals(1280 * 720, lowRam.maxRenderPixels)

        val constrained = LibAssHelper.buildConfig(DeviceMemoryProfile.MemoryTier.CONSTRAINED_RAM)
        assertEquals(4000, constrained.glyphSize)
        assertEquals(32, constrained.cacheSize)
        assertEquals(1920 * 1080, constrained.maxRenderPixels)

        val standard = LibAssHelper.buildConfig(DeviceMemoryProfile.MemoryTier.STANDARD)
        assertEquals(6000, standard.glyphSize)
        assertEquals(64, standard.cacheSize)
        assertEquals(1920 * 1080, standard.maxRenderPixels)

        val flagship = LibAssHelper.buildConfig(DeviceMemoryProfile.MemoryTier.FLAGSHIP)
        assertEquals(10000, flagship.glyphSize)
        assertEquals(128, flagship.cacheSize)
        assertEquals(0, flagship.maxRenderPixels)
    }

    @Test
    fun playerLayouts_useHardwareSurfaceViewForHdrAndDolbyVision() {
        val candidates = listOf(
            "app/src/main/res/layout/fragment_player.xml",
            "src/main/res/layout/fragment_player.xml",
            "app/src/main/res/layout/fragment_player_tv.xml",
            "src/main/res/layout/fragment_player_tv.xml",
        )
        val layouts = listOf(
            listOf(File(candidates[0]), File(candidates[1])).first { it.exists() },
            listOf(File(candidates[2]), File(candidates[3])).first { it.exists() },
        )
        for (layout in layouts) {
            val content = layout.readText()
            assertTrue(
                "${layout.name} must use surface_view for 4K HDR10/Dolby Vision",
                content.contains("""app:surface_type="surface_view"""")
            )
            assertTrue(
                "${layout.name} must not use texture_view",
                !content.contains("""app:surface_type="texture_view"""")
            )
        }
    }
}
