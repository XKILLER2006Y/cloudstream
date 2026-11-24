package com.lagradost.cloudstream3

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Unit & Invariant Tests for Milestone 4:
 * Accessibility, Touch Targets (>=48dp), RTL Mirroring & Contrast Integrity
 */
class Milestone4AccessibilityTest {

    private fun getResourceFile(relativeResPath: String): File {
        val root = File(System.getProperty("user.dir") ?: ".")
        val target = File(root, relativeResPath)
        return if (target.exists()) target else File(root, "app/$relativeResPath")
    }

    private fun extractStyleBlock(xml: String, styleName: String): String {
        val start = xml.indexOf("""<style name="$styleName"""")
        assertTrue("Style '$styleName' must exist in styles.xml", start >= 0)
        val end = xml.indexOf("</style>", start)
        assertTrue("Style '$styleName' must be closed", end > start)
        return xml.substring(start, end)
    }

    @Test
    fun test_button_touch_targets_meet_material_standard() {
        val stylesFile = getResourceFile("src/main/res/values/styles.xml")
        assertTrue("styles.xml must exist", stylesFile.exists())
        val text = stylesFile.readText()

        // NiceButton must have minHeight 48dp and minWidth 48dp
        val niceButton = extractStyleBlock(text, "NiceButton")
        assertTrue("NiceButton must specify layout_height 48dp", niceButton.contains("""<item name="android:layout_height">48dp</item>"""))
        assertTrue("NiceButton must specify minHeight 48dp", niceButton.contains("""<item name="android:minHeight">48dp</item>"""))
        assertTrue("NiceButton must specify minWidth 48dp", niceButton.contains("""<item name="android:minWidth">48dp</item>"""))

        // RegularButtonTV must specify layout_height 48dp and minHeight 48dp
        val regularButtonTv = extractStyleBlock(text, "RegularButtonTV")
        assertTrue("RegularButtonTV must specify layout_height 48dp", regularButtonTv.contains("""<item name="android:layout_height">48dp</item>"""))
        assertTrue("RegularButtonTV must specify minHeight 48dp", regularButtonTv.contains("""<item name="android:minHeight">48dp</item>"""))

        // RatingButton must specify compact minWidth 0dp (non-interactive badge)
        val ratingButton = extractStyleBlock(text, "RatingButton")
        assertTrue("RatingButton must specify minWidth 0dp", ratingButton.contains("""<item name="android:minWidth">0dp</item>"""))
    }

    @Test
    fun test_library_and_search_touch_targets_and_content_descriptions() {
        val libraryFile = getResourceFile("src/main/res/layout/fragment_library.xml")
        assertTrue("fragment_library.xml must exist", libraryFile.exists())
        val libText = libraryFile.readText()

        // provider_selector
        val providerSelectorTag = Regex(
            """<ImageView\b[^>]*android:id="@\+id/provider_selector"[^>]*/>""",
            RegexOption.DOT_MATCHES_ALL
        ).find(libText)?.value
        assertTrue("provider_selector ImageView must exist", providerSelectorTag != null)
        assertTrue(
            "provider_selector must be 48dp width",
            providerSelectorTag!!.contains("""android:layout_width="48dp"""")
        )
        assertTrue(
            "provider_selector must have extensions description",
            providerSelectorTag.contains("""android:contentDescription="@string/extensions"""")
        )

        // library_sort
        assertTrue("library_sort must have sort description", libText.contains("""android:contentDescription="@string/sort""""))

        // list_selector
        assertTrue("list_selector must have filter description", libText.contains("""android:contentDescription="@string/filter_bookmarks""""))

        // Search screens
        val searchFile = getResourceFile("src/main/res/layout/fragment_search.xml")
        val searchText = searchFile.readText()
        assertTrue("search voice search must have voice_search description", searchText.contains("""android:contentDescription="@string/voice_search""""))
        assertTrue("search filter must have filter_bookmarks description", searchText.contains("""android:contentDescription="@string/filter_bookmarks""""))
    }

    @Test
    fun test_rtl_layout_mirroring_compliance() {
        val mainXml = getResourceFile("src/main/res/layout/activity_main.xml").readText()
        assertFalse("activity_main.xml must not use physical constraintLeft on nav_view",
            mainXml.contains("""app:layout_constraintLeft_toLeftOf="parent""""))
        assertFalse("activity_main.xml must not use physical constraintRight on nav_view",
            mainXml.contains("""app:layout_constraintRight_toRightOf="parent""""))
        assertTrue("activity_main.xml must use start constraint on nav_view",
            mainXml.contains("""app:layout_constraintStart_toStartOf="parent""""))
        assertTrue("activity_main.xml must use end constraint on nav_view",
            mainXml.contains("""app:layout_constraintEnd_toEndOf="parent""""))

        val mainTvXml = getResourceFile("src/main/res/layout/activity_main_tv.xml").readText()
        assertFalse("activity_main_tv.xml must not use physical constraintLeft",
            mainTvXml.contains("""app:layout_constraintLeft_toLeftOf="parent""""))

        val compactSearchXml = getResourceFile("src/main/res/layout/search_result_compact.xml").readText()
        assertFalse("search_result_compact.xml must not hardcode ltr direction",
            compactSearchXml.contains("""android:layoutDirection="ltr""""))
        assertFalse("search_result_compact.xml must not use physical left gravity",
            compactSearchXml.contains("""android:layout_gravity="left""""))

        val accountSelectXml = getResourceFile("src/main/res/layout/activity_account_select.xml").readText()
        assertFalse("activity_account_select.xml must not use paddingLeft",
            accountSelectXml.contains("""android:paddingLeft="""))
        assertFalse("activity_account_select.xml must not use paddingRight",
            accountSelectXml.contains("""android:paddingRight="""))

        // RTL Storage bar drawables
        val rtlLeft = getResourceFile("src/main/res/drawable-ldrtl/storage_bar_left.xml")
        val rtlRight = getResourceFile("src/main/res/drawable-ldrtl/storage_bar_right.xml")
        assertTrue("storage_bar_left.xml must exist in drawable-ldrtl", rtlLeft.exists())
        assertTrue("storage_bar_right.xml must exist in drawable-ldrtl", rtlRight.exists())
    }

    @Test
    fun test_dialog_order_and_focus_symmetry() {
        val btmDialog = getResourceFile("src/main/res/layout/bottom_selection_dialog.xml").readText()
        assertTrue("bottom_selection_dialog listview must point left to cancel",
            btmDialog.contains("""android:nextFocusLeft="@id/cancel_btt""""))
        assertTrue("bottom_selection_dialog listview must point right to apply",
            btmDialog.contains("""android:nextFocusRight="@id/apply_btt""""))

        val portSubs = getResourceFile("src/main/res/layout-port/player_select_source_and_subs.xml").readText()
        val cancelIdxPort = portSubs.indexOf("""android:id="@+id/cancel_btt"""")
        val applyIdxPort = portSubs.indexOf("""android:id="@+id/apply_btt"""")
        assertTrue("Cancel must precede Apply in portrait player select dialog",
            cancelIdxPort in 1 until applyIdxPort)

        val landSubs = getResourceFile("src/main/res/layout/player_select_source_and_subs.xml").readText()
        val cancelIdxLand = landSubs.indexOf("""android:id="@+id/cancel_btt"""")
        val applyIdxLand = landSubs.indexOf("""android:id="@+id/apply_btt"""")
        assertTrue("Cancel must precede Apply in landscape player select dialog",
            cancelIdxLand in 1 until applyIdxLand)
    }

    @Test
    fun test_contrast_and_string_resource_hygiene() {
        val dwnXml = getResourceFile("src/main/res/layout/fragment_downloads.xml").readText()
        val btnDeleteTag = Regex(
            """<Button\b[^>]*android:id="@\+id/btnDelete"[^>]*/>""",
            RegexOption.DOT_MATCHES_ALL
        ).find(dwnXml)?.value
        assertTrue("Download delete Button must exist", btnDeleteTag != null)
        assertFalse(
            "Download delete appbar must not hardcode white textColor",
            btnDeleteTag!!.contains("""android:textColor="?attr/white"""")
        )
        assertTrue(
            "Download delete appbar must use themed textColor",
            btnDeleteTag.contains("""android:textColor="?attr/textColor"""")
        )

        val headTvXml = getResourceFile("src/main/res/layout/fragment_home_head_tv.xml").readText()
        assertFalse("Home TV watermark must not use developer debug string 'LogoURL'",
            headTvXml.contains("""android:contentDescription="LogoURL""""))
        assertTrue("Home TV watermark must use string resource",
            headTvXml.contains("""android:contentDescription="@string/result_logo_img_des""""))

        val resultXml = getResourceFile("src/main/res/layout/fragment_result.xml").readText()
        assertFalse("Result sort text must not use hardcoded raw string",
            resultXml.contains("""android:text="Sort""""))
        assertTrue("Result sort text must use @string/sort",
            resultXml.contains("""android:text="@string/sort""""))
    }
}
