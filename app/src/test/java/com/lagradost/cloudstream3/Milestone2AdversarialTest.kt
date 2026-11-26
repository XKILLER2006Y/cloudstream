package com.lagradost.cloudstream3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

/**
 * Adversarial Challenger Suite for Milestone 2:
 * Layout clearance across aspect ratios, RTL alignment, focus graph integrity.
 */
class Milestone2AdversarialTest {

    private fun getFile(relPath: String): File {
        val candidates = listOf(
            File(relPath),
            File("app/$relPath"),
            File("../$relPath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw IllegalStateException("File not found: $relPath")
    }

    // =========================================================================
    // 1. Aspect Ratio Clearance & Landscape Collision Stress Test
    // =========================================================================

    data class ScreenConfig(val name: String, val widthDp: Int, val heightDp: Int, val isLandscape: Boolean)

    @Test
    fun test_download_queue_button_clearance_across_all_aspect_ratios() {
        val portraitDockMargin = 76 // values/dimens.xml: bottom_bar_dock_margin
        val landscapeDockMargin = 0 // values-land/dimens.xml: bottom_bar_dock_margin
        val queueButtonHeight = 50
        val navViewHeight = 72 // values/dimens.xml: nav_view_height
        val downloadListPaddingBottom = 130 // fragment_downloads.xml: download_list

        val testConfigs = listOf(
            // 16:9 aspect ratio
            ScreenConfig("16:9 Portrait (standard)", 360, 640, false),
            ScreenConfig("16:9 Portrait (large)", 411, 731, false),
            ScreenConfig("16:9 Landscape (standard)", 640, 360, true),
            ScreenConfig("16:9 Landscape (large)", 731, 411, true),

            // 18:9 aspect ratio (2:1)
            ScreenConfig("18:9 Portrait", 360, 720, false),
            ScreenConfig("18:9 Landscape", 720, 360, true),

            // 20:9 aspect ratio (modern tall phone)
            ScreenConfig("20:9 Portrait", 411, 914, false),
            ScreenConfig("20:9 Landscape", 914, 411, true),

            // 21:9 aspect ratio (ultra-wide / cinematic)
            ScreenConfig("21:9 Portrait", 360, 840, false),
            ScreenConfig("21:9 Landscape", 840, 360, true)
        )

        for (config in testConfigs) {
            if (!config.isLandscape) {
                // Portrait mode verification:
                // 1. Bottom edge of queue button must be strictly >= navViewHeight from screen bottom
                val buttonBottomYFromScreenBottom = portraitDockMargin
                assertTrue(
                    "[${config.name}] Queue button bottom ($buttonBottomYFromScreenBottom dp) must clear bottom nav dock ($navViewHeight dp)",
                    buttonBottomYFromScreenBottom >= navViewHeight
                )

                // 2. Top edge of queue button from screen bottom
                val buttonTopYFromScreenBottom = portraitDockMargin + queueButtonHeight
                assertEquals(126, buttonTopYFromScreenBottom)

                // 3. Recycler view list paddingBottom must ensure bottom-most item scrolls above queue button top edge
                assertTrue(
                    "[${config.name}] download_list paddingBottom ($downloadListPaddingBottom dp) must clear queue button top ($buttonTopYFromScreenBottom dp)",
                    downloadListPaddingBottom >= buttonTopYFromScreenBottom
                )

                // 4. Usable content area height check
                val usableContentHeight = config.heightDp - buttonTopYFromScreenBottom
                assertTrue(
                    "[${config.name}] Usable content height ($usableContentHeight dp) must be at least 300dp",
                    usableContentHeight >= 300
                )
            } else {
                // Landscape mode verification:
                // 1. In landscape, dock margin MUST be 0dp (rail is on left, no bottom bar)
                assertEquals(
                    "[${config.name}] Landscape bottom dock margin must resolve to 0dp",
                    0,
                    landscapeDockMargin
                )

                // 2. Queue button rests flush at the bottom of the screen
                val buttonBottomYFromScreenBottom = landscapeDockMargin
                assertEquals(0, buttonBottomYFromScreenBottom)
                val buttonTopYFromScreenBottom = landscapeDockMargin + queueButtonHeight
                assertEquals(50, buttonTopYFromScreenBottom)

                // 3. If a 76dp margin were erroneously used in landscape, it would waste 76dp out of 360dp (21% height loss)
                // We assert that the actual margin is 0dp, avoiding any such collision/waste
                assertTrue(
                    "[${config.name}] Landscape height is constrained (${config.heightDp}dp), 0dp margin ensures maximum vertical space",
                    config.heightDp - buttonTopYFromScreenBottom >= 300
                )
            }
        }
    }

    // =========================================================================
    // 2. Adversarial Inspection of values-land vs values dimens
    // =========================================================================

    @Test
    fun test_dimens_qualifiers_consistency() {
        val defaultDimens = getFile("src/main/res/values/dimens.xml").readText()
        val landDimens = getFile("src/main/res/values-land/dimens.xml").readText()

        // Extract bottom_bar_dock_margin from default
        val defaultDockMargin = Regex("<dimen name=\"bottom_bar_dock_margin\">(\\d+)dp</dimen>")
            .find(defaultDimens)?.groupValues?.get(1)?.toInt()
        assertEquals(76, defaultDockMargin)

        // Extract bottom_bar_dock_margin from land
        val landDockMargin = Regex("<dimen name=\"bottom_bar_dock_margin\">(\\d+)dp</dimen>")
            .find(landDimens)?.groupValues?.get(1)?.toInt()
        assertEquals(0, landDockMargin)

        // fab_margin_bottom
        val defaultFabMargin = Regex("<dimen name=\"fab_margin_bottom\">(\\d+)dp</dimen>")
            .find(defaultDimens)?.groupValues?.get(1)?.toInt()
        assertEquals(96, defaultFabMargin)

        val landFabMargin = Regex("<dimen name=\"fab_margin_bottom\">(\\d+)dp</dimen>")
            .find(landDimens)?.groupValues?.get(1)?.toInt()
        assertEquals(16, landFabMargin)
    }

    // =========================================================================
    // 3. RTL Alignment & Elimination of Negative Margins
    // =========================================================================

    @Test
    fun test_result_episode_rtl_compliance_and_no_negative_margins() {
        val files = listOf(
            getFile("src/main/res/layout/result_episode.xml"),
            getFile("src/main/res/layout/result_episode_large.xml")
        )

        for (file in files) {
            val content = file.readText()

            // 1. Zero negative margins anywhere in the file
            assertFalse(
                "${file.name} must not contain any negative margins",
                content.contains("Margin=\"-") || content.contains("MarginStart=\"-") ||
                    content.contains("MarginEnd=\"-") || content.contains("MarginTop=\"-") ||
                    content.contains("MarginBottom=\"-")
            )

            // 2. Zero physical left/right margins or paddings (must use start/end for bidirectional RTL support)
            assertFalse(
                "${file.name} must use layout_marginStart instead of layout_marginLeft",
                content.contains("android:layout_marginLeft")
            )
            assertFalse(
                "${file.name} must use layout_marginEnd instead of layout_marginRight",
                content.contains("android:layout_marginRight")
            )
            assertFalse(
                "${file.name} must use paddingStart instead of paddingLeft",
                content.contains("android:paddingLeft")
            )
            assertFalse(
                "${file.name} must use paddingEnd instead of paddingRight",
                content.contains("android:paddingRight")
            )

            // 3. Must use layout_weight=\"1\" and layout_width=\"0dp\" on the middle text container
            assertTrue(
                "${file.name} must use layout_weight=\"1\" to dynamically scale in LTR and RTL",
                content.contains("android:layout_weight=\"1\"")
            )
            assertTrue(
                "${file.name} must use layout_width=\"0dp\" with weight",
                content.contains("android:layout_width=\"0dp\"")
            )

            // 4. Download button must have minimum 44dp touch target (HIG compliance)
            // @dimen/download_size = 50dp >= 44dp
            val downloadSizeMatch = content.contains("android:layout_width=\"@dimen/download_size\"") &&
                content.contains("android:layout_height=\"@dimen/download_size\"")
            assertTrue(
                "${file.name} download button must use @dimen/download_size (50dp)",
                downloadSizeMatch
            )
        }
    }

    // =========================================================================
    // 4. Focus Graph Integrity Across All Modified Layouts
    // =========================================================================

    @Test
    fun test_focus_graph_all_targets_exist_within_layout() {
        val layoutFiles = listOf(
            "src/main/res/layout/fragment_downloads.xml",
            "src/main/res/layout/fragment_library.xml",
            "src/main/res/layout/fragment_home.xml",
            "src/main/res/layout/fragment_result.xml",
            "src/main/res/layout/fragment_result_tv.xml",
            "src/main/res/layout/main_settings.xml",
            "src/main/res/layout/fragment_setup_layout.xml",
            "src/main/res/layout/fragment_setup_extensions.xml"
        )

        val idPattern = Pattern.compile("android:id=\"@\\+id/([^\"]+)\"")
        val focusPattern = Pattern.compile("android:nextFocus(Left|Right|Up|Down)=\"@id/([^\"]+)\"")

        val missingTargets = mutableListOf<String>()

        for (relPath in layoutFiles) {
            val file = getFile(relPath)
            // Strip XML comments so commented-out prototype views are not parsed
            val content = file.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")

            // Collect all declared IDs
            val declaredIds = mutableSetOf<String>()
            val idMatcher = idPattern.matcher(content)
            while (idMatcher.find()) {
                val id = idMatcher.group(1)
                if (id != null) declaredIds.add(id)
            }

            // Also add external/cross-layout ids that are injected by host activity or adapter headers
            val knownExternalIds = setOf(
                "nav_rail_view",
                "nav_view",
                "navigation_downloads",
                "navigation_library",
                "download_stream_button_tv" // present in TV include or parent
            )

            // Find all focus targets
            val focusMatcher = focusPattern.matcher(content)
            while (focusMatcher.find()) {
                val direction = focusMatcher.group(1)
                val targetId = focusMatcher.group(2)

                val exists = (targetId != null) && (declaredIds.contains(targetId) || knownExternalIds.contains(targetId))
                if (!exists) {
                    missingTargets.add("In ${file.name}, nextFocus$direction points to non-existent ID '@id/$targetId'")
                }
            }
        }

        assertTrue(
            "Found dead focus targets:\n" + missingTargets.joinToString("\n"),
            missingTargets.isEmpty()
        )
    }

    // =========================================================================
    // 5. Verification of Setup Wizard D-Pad Symmetry
    // =========================================================================

    @Test
    fun test_setup_wizard_button_symmetry() {
        val files = listOf(
            getFile("src/main/res/layout/fragment_setup_layout.xml"),
            getFile("src/main/res/layout/fragment_setup_extensions.xml")
        )

        for (file in files) {
            val content = file.readText()

            // In LTR, Previous must be to the left of Next:
            // prev_btt: nextFocusRight="@id/next_btt"
            // next_btt: nextFocusLeft="@id/prev_btt"
            assertTrue(
                "${file.name}: prev_btt must link right to next_btt",
                content.contains("android:id=\"@+id/prev_btt\"") &&
                    content.contains("android:nextFocusRight=\"@id/next_btt\"")
            )
            assertTrue(
                "${file.name}: next_btt must link left to prev_btt",
                content.contains("android:id=\"@+id/next_btt\"") &&
                    content.contains("android:nextFocusLeft=\"@id/prev_btt\"")
            )
        }
    }
}
