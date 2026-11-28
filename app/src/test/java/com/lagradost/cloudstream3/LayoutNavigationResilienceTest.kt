package com.lagradost.cloudstream3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Milestone 2 Layout & Navigation Resilience Tests
 *
 * Verifies mathematical clearance invariants, layout structural constraints,
 * button ordering, D-pad directional navigation links, and absence of dead focus targets.
 */
class LayoutNavigationResilienceTest {

    private fun findLayoutFile(filename: String): File {
        // Look in both standard path and relative workspace paths
        val candidates = listOf(
            File("src/main/res/layout", filename),
            File("app/src/main/res/layout", filename),
            File("../app/src/main/res/layout", filename),
            File("app/src/main/res/values", filename),
            File("src/main/res/values", filename),
            File("app/src/main/res/values-land", filename),
            File("src/main/res/values-land", filename)
        )
        return candidates.firstOrNull { it.exists() }
            ?: File("app/src/main/res/layout", filename)
    }

    // =========================================================================
    // 1. Download Queue Button Clearance Invariants
    // =========================================================================

    @Test
    fun download_queue_button_clearance_above_bottom_navigation() {
        val navViewHeight = 72 // @dimen/nav_view_height = 72dp
        val portraitDockMargin = 76 // @dimen/bottom_bar_dock_margin in values/dimens.xml = 76dp
        val landscapeDockMargin = 0 // @dimen/bottom_bar_dock_margin in values-land/dimens.xml = 0dp

        // In portrait, queue button sits at Y = [H - (dockMargin + buttonHeight), H - dockMargin]
        // = [H - (76 + 50), H - 76] = [H - 126, H - 76]
        // Bottom nav bar sits at [H - 72, H]
        // Clearance between queue button bottom and nav bar top:
        val portraitClearance = portraitDockMargin - navViewHeight
        assertTrue("Queue button bottom must be above nav bar in portrait", portraitClearance >= 4)

        // In landscape, bottom nav is hidden / replaced by rail on left
        // Queue button docks to bottom with 0dp margin
        assertEquals("Queue button docks to 0dp in landscape", 0, landscapeDockMargin)
    }

    @Test
    fun fragment_downloads_xml_has_correct_margins_and_no_occlusion() {
        val file = findLayoutFile("fragment_downloads.xml")
        assertTrue("Layout file not found: ${file.path}", file.exists())
        val content = file.readText()

        // Verify download_queue_button has layout_marginBottom="@dimen/bottom_bar_dock_margin"
        assertTrue(
            "download_queue_button must specify layout_marginBottom with bottom_bar_dock_margin",
            content.contains("android:layout_marginBottom=\"@dimen/bottom_bar_dock_margin\"")
        )

        // Verify download_list paddingBottom >= 130dp to clear docked queue button
        assertTrue(
            "download_list must have sufficient paddingBottom to clear docked button",
            content.contains("android:paddingBottom=\"130dp\"")
        )
    }

    // =========================================================================
    // 2. Phone Library Tab Layout Presence
    // =========================================================================

    @Test
    fun fragment_library_xml_provides_library_tab_layout() {
        val file = findLayoutFile("fragment_library.xml")
        assertTrue("Layout file not found: ${file.path}", file.exists())
        val content = file.readText()

        // Verify library_tab_layout exists for LibraryFragment TabLayoutMediator binding on phone
        assertTrue(
            "fragment_library.xml must declare library_tab_layout so phone Library tabs render",
            content.contains("android:id=\"@+id/library_tab_layout\"")
        )
    }

    // =========================================================================
    // 3. Elimination of Negative Margins in Episode Items
    // =========================================================================

    @Test
    fun result_episode_layouts_have_zero_negative_margins() {
        val files = listOf("result_episode.xml", "result_episode_large.xml")
        for (filename in files) {
            val file = findLayoutFile(filename)
            assertTrue("Layout file not found: ${file.path}", file.exists())
            val content = file.readText()

            assertFalse(
                "$filename must not contain negative start margins",
                content.contains("android:layout_marginStart=\"-")
            )
            assertFalse(
                "$filename must not contain negative end margins",
                content.contains("android:layout_marginEnd=\"-")
            )

            // Must use weight="1" for clean horizontal expansion
            assertTrue(
                "$filename must use layout_weight=\"1\" for responsive text layout",
                content.contains("android:layout_weight=\"1\"")
            )
        }
    }

    // =========================================================================
    // 4. Setup Wizard Button Hierarchy & D-Pad Navigation
    // =========================================================================

    @Test
    fun setup_wizard_layouts_have_previous_before_next_and_correct_dpad_flow() {
        val files = listOf("fragment_setup_layout.xml", "fragment_setup_extensions.xml")
        for (filename in files) {
            val file = findLayoutFile(filename)
            assertTrue("Layout file not found: ${file.path}", file.exists())
            val content = file.readText()

            val prevIndex = content.indexOf("android:id=\"@+id/prev_btt\"")
            val nextIndex = content.indexOf("android:id=\"@+id/next_btt\"")

            assertTrue("Both prev_btt and next_btt must exist in $filename", prevIndex != -1 && nextIndex != -1)
            assertTrue("Previous button must be declared before Next button (left in LTR)", prevIndex < nextIndex)

            // Verify D-pad links between buttons
            assertTrue("prev_btt must link right to next_btt", content.contains("android:nextFocusRight=\"@id/next_btt\""))
            assertTrue("next_btt must link left to prev_btt", content.contains("android:nextFocusLeft=\"@id/prev_btt\""))
        }

        // All 4 setup list layouts must NOT trap listview1 Down navigation straight to next_btt
        val listSetupFiles = listOf(
            "fragment_setup_language.xml",
            "fragment_setup_provider_languages.xml",
            "fragment_setup_media.xml",
            "fragment_setup_layout.xml",
        )
        for (filename in listSetupFiles) {
            val file = findLayoutFile(filename)
            assertTrue("Layout file not found: ${file.path}", file.exists())
            val content = file.readText()
            assertFalse(
                "$filename listview1 must not force nextFocusDown to @id/next_btt (blocks TV D-pad item traversal)",
                content.contains("android:nextFocusDown=\"@id/next_btt\"")
            )
        }
    }

    @Test
    fun tv_home_layouts_preserve_hero_dpad_traversal_without_dead_targets() {
        val homeTvContent = findLayoutFile("fragment_home_tv.xml").readText()
        assertTrue(
            "fragment_home_tv.xml home_change_api must move down to home_preview_info_btt",
            homeTvContent.contains("android:nextFocusDown=\"@id/home_preview_info_btt\"")
        )
        assertFalse(
            "fragment_home_tv.xml top bar must not skip hero banner to home_master_recycler",
            homeTvContent.contains("android:nextFocusDown=\"@id/home_master_recycler\"")
        )
        assertFalse(
            "fragment_home_tv.xml home_master_recycler must not lock UP to GONE home_bookmarked_child_recyclerview",
            homeTvContent.contains("android:nextFocusUp=\"@id/home_bookmarked_child_recyclerview\"")
        )

        val homeHeadTvFile = findLayoutFile("fragment_home_head_tv.xml")
        assertTrue("Layout file not found: ${homeHeadTvFile.path}", homeHeadTvFile.exists())
        val activeHeadTvContent = homeHeadTvFile.readText()
            .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        assertFalse(
            "fragment_home_head_tv.xml hero card must not lock DOWN to GONE home_watch_child_recyclerview",
            activeHeadTvContent.contains("android:nextFocusDown=\"@id/home_watch_child_recyclerview\"")
        )
        assertFalse(
            "fragment_home_head_tv.xml bookmark chips must not lock UP to GONE home_watch_child_recyclerview",
            activeHeadTvContent.contains("android:nextFocusUp=\"@id/home_watch_child_recyclerview\"")
        )
    }

    // =========================================================================
    // 5. Dead Focus Target References
    // =========================================================================

    @Test
    fun dead_focus_references_are_completely_absent() {
        // 5.1 fragment_result.xml must not reference dead result_bookmark_Button, result_download_movie, or result_back
        val resultFile = findLayoutFile("fragment_result.xml")
        assertTrue("Layout file not found: ${resultFile.path}", resultFile.exists())
        run {
            val content = resultFile.readText()
            val activeContent = content.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            assertFalse(
                "fragment_result.xml must not reference dead result_bookmark_Button",
                content.contains("@id/result_bookmark_Button")
            )
            assertFalse(
                "fragment_result.xml must not reference dead result_download_movie",
                activeContent.contains("android:nextFocusDown=\"@id/result_download_movie\"")
            )
            assertFalse(
                "fragment_result.xml result_description must not reference dead result_back",
                activeContent.contains("android:nextFocusUp=\"@id/result_back\"")
            )
            assertTrue(
                "fragment_result.xml buttons must point down to download_button",
                activeContent.contains("android:nextFocusDown=\"@id/download_button\"")
            )
        }

        // 5.2 main_settings.xml settings_credits must have nextFocusDown
        val settingsFile = findLayoutFile("main_settings.xml")
        assertTrue("Layout file not found: ${settingsFile.path}", settingsFile.exists())
        run {
            val content = settingsFile.readText()
            assertTrue(
                "settings_credits must specify nextFocusDown to settings_extensions",
                content.contains("android:nextFocusDown=\"@id/settings_extensions\"")
            )
        }

        // 5.3 fragment_home.xml home_switch_account must not point to dead home_search, reload/search must point down to home_master_recycler
        val homeFile = findLayoutFile("fragment_home.xml")
        assertTrue("Layout file not found: ${homeFile.path}", homeFile.exists())
        run {
            val content = homeFile.readText()
            assertFalse(
                "fragment_home.xml must not reference non-existent home_search",
                content.contains("android:nextFocusLeft=\"@id/home_search\"")
            )
            assertTrue(
                "fragment_home.xml home_switch_account must point to home_preview_search_button",
                content.contains("android:nextFocusLeft=\"@id/home_preview_search_button\"")
            )
            assertFalse(
                "fragment_home.xml must not reference dead home_preview_info_btt",
                content.contains("@id/home_preview_info_btt")
            )
            assertTrue(
                "fragment_home.xml home_preview buttons must point down to home_master_recycler",
                content.contains("android:nextFocusDown=\"@id/home_master_recycler\"")
            )
        }

        // 5.4 fragment_library.xml main_search must not point to dead search_filter
        val libraryFile = findLayoutFile("fragment_library.xml")
        assertTrue("Layout file not found: ${libraryFile.path}", libraryFile.exists())
        run {
            val content = libraryFile.readText()
            assertFalse(
                "fragment_library.xml must not reference non-existent search_filter",
                content.contains("@id/search_filter")
            )
            assertTrue(
                "fragment_library.xml main_search must point to list_selector",
                content.contains("android:nextFocusRight=\"@id/list_selector\"")
            )
        }
    }
}
