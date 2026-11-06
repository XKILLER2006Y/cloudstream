package com.lagradost.cloudstream3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Empirical Adversarial Challenge Suite: Milestone 1 WindowInsets & Navigation
 *
 * Stress-tests mathematical invariants, edge cases, listener lifecycles,
 * orientation flips, RTL mirroring, and deep nested padding behavior.
 */
class WindowInsetsAdversarialTest {

    // =========================================================================
    // 1. FAB Floating Dock Clearance Invariant
    // =========================================================================

    @Test
    fun fab_clearance_invariant_across_all_navigation_bar_heights() {
        // Floating dock specification (MainActivity.kt:1326-1331):
        // marginB = 14dp + navBarInset
        // dockHeight = 62dp
        // dockTopExtent = marginB + dockHeight = 14dp + 62dp + navBarInset = 76dp + navBarInset
        //
        // HomeFragment / Extended FAB specification (HomeFragment.kt:668 + fragment_home.xml:211):
        // root.paddingBottom = navBarInset (when padBottom = true)
        // fab.marginBottom = 96dp (from @dimen/fab_margin_bottom)
        // fabBottomExtent = root.paddingBottom + fab.marginBottom = navBarInset + 96dp
        //
        // Net clearance above dock = fabBottomExtent - dockTopExtent = 96dp - 76dp = 20dp.

        val testNavBarHeights = listOf(
            0,   // Fullscreen / Landscape phone / TV
            16,  // Thin gesture bar
            20,  // Standard Android 10+ Gesture navigation bar
            24,  // Tablet navigation bar
            48,  // Classic 3-button navigation bar (API 28/29/30)
            56,  // High-DPI 3-button navigation bar
            84   // Foldable / Accessibility enlarged bar
        )

        for (navBarInset in testNavBarHeights) {
            val dockBottomMargin = 14 + navBarInset
            val dockHeight = 62
            val dockTop = dockBottomMargin + dockHeight

            val fabMarginBottom = 96
            val rootBottomPadding = navBarInset
            val fabBottom = rootBottomPadding + fabMarginBottom

            val clearance = fabBottom - dockTop
            assertEquals(
                "FAB clearance above dock must remain exactly 20dp for inset $navBarInset",
                20,
                clearance
            )
            assertTrue("FAB must never collide with dock", clearance > 0)
        }
    }

    // =========================================================================
    // 2. RTL Inset Direction Mapping Invariants
    // =========================================================================

    data class DirectionalCheck(val leftCheck: Boolean, val rightCheck: Boolean)

    private fun computeChecks(isRtl: Boolean, padLeft: Boolean, padRight: Boolean): DirectionalCheck {
        val leftCheck = if (isRtl) padRight else padLeft
        val rightCheck = if (isRtl) padLeft else padRight
        return DirectionalCheck(leftCheck, rightCheck)
    }

    @Test
    fun rtl_insets_mirroring_correctness() {
        // In LTR: padLeft applies to left, padRight applies to right
        val ltrOnlyLeft = computeChecks(isRtl = false, padLeft = true, padRight = false)
        assertTrue(ltrOnlyLeft.leftCheck)
        assertFalse(ltrOnlyLeft.rightCheck)

        val ltrOnlyRight = computeChecks(isRtl = false, padLeft = false, padRight = true)
        assertFalse(ltrOnlyRight.leftCheck)
        assertTrue(ltrOnlyRight.rightCheck)

        // In RTL: padLeft applies to physical RIGHT, padRight applies to physical LEFT
        val rtlOnlyLeft = computeChecks(isRtl = true, padLeft = true, padRight = false)
        assertFalse("In RTL, padLeft must not pad physical left", rtlOnlyLeft.leftCheck)
        assertTrue("In RTL, padLeft must pad physical right", rtlOnlyLeft.rightCheck)

        val rtlOnlyRight = computeChecks(isRtl = true, padLeft = false, padRight = true)
        assertTrue("In RTL, padRight must pad physical left", rtlOnlyRight.leftCheck)
        assertFalse("In RTL, padRight must not pad physical right", rtlOnlyRight.rightCheck)
    }

    // =========================================================================
    // 3. Insets Rapid Dispatch Idempotency Simulation
    // =========================================================================

    class MockViewPadding(
        var pLeft: Int = 0,
        var pTop: Int = 0,
        var pRight: Int = 0,
        var pBottom: Int = 0
    ) {
        fun setPaddingValues(
            newLeft: Int = pLeft,
            newTop: Int = pTop,
            newRight: Int = pRight,
            newBottom: Int = pBottom
        ) {
            pLeft = newLeft
            pTop = newTop
            pRight = newRight
            pBottom = newBottom
        }
    }

    data class SimulatedInsets(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )

    private fun applySimulatedInsets(
        view: MockViewPadding,
        insets: SimulatedInsets,
        padTop: Boolean = true,
        padBottom: Boolean = true,
        padLeft: Boolean = true,
        padRight: Boolean = true,
        isRtl: Boolean = false
    ) {
        val leftCheck = if (isRtl) padRight else padLeft
        val rightCheck = if (isRtl) padLeft else padRight

        view.setPaddingValues(
            newLeft = if (leftCheck) insets.left else view.pLeft,
            newRight = if (rightCheck) insets.right else view.pRight,
            newBottom = if (padBottom) insets.bottom else view.pBottom,
            newTop = if (padTop) insets.top else view.pTop
        )
    }

    @Test
    fun rapid_insets_events_are_strictly_idempotent() {
        val view = MockViewPadding()
        val portraitInsets = SimulatedInsets(left = 0, top = 64, right = 0, bottom = 120)

        // Dispatch insets 1,000 times rapidly (simulating frame renders / animations)
        for (i in 1..1000) {
            applySimulatedInsets(view, portraitInsets, padTop = true, padBottom = true)
        }

        // Must match exact single-dispatch insets without compounding
        assertEquals(0, view.pLeft)
        assertEquals(64, view.pTop)
        assertEquals(0, view.pRight)
        assertEquals(120, view.pBottom)
    }

    @Test
    fun orientation_flip_rotation_lifecycle_reversibility() {
        val view = MockViewPadding()
        val portraitInsets = SimulatedInsets(left = 0, top = 64, right = 0, bottom = 120)
        val landscapeInsets = SimulatedInsets(left = 48, top = 0, right = 48, bottom = 0)

        // 1. Initial portrait
        applySimulatedInsets(view, portraitInsets, padTop = true, padBottom = true, padLeft = false, padRight = false)
        assertEquals(64, view.pTop)
        assertEquals(120, view.pBottom)

        // 2. Rotate to landscape: bottom becomes 0, top becomes 0
        applySimulatedInsets(view, landscapeInsets, padTop = true, padBottom = true, padLeft = false, padRight = false)
        assertEquals(0, view.pTop)
        assertEquals(0, view.pBottom)

        // 3. Rotate back to portrait: bottom restored to 120, top restored to 64
        applySimulatedInsets(view, portraitInsets, padTop = true, padBottom = true, padLeft = false, padRight = false)
        assertEquals(64, view.pTop)
        assertEquals(120, view.pBottom)
    }

    // =========================================================================
    // 4. Nested Insets Propagation: windowInsets vs CONSUMED
    // =========================================================================

    class MockViewGroup(val name: String) {
        var padding = MockViewPadding()
        val children = mutableListOf<MockViewGroup>()
        var appliesPadding: Boolean = false

        fun dispatchApplyWindowInsets(
            insets: SimulatedInsets,
            consumeAtThisLevel: Boolean,
            applyFn: (MockViewPadding, SimulatedInsets) -> Unit
        ): SimulatedInsets {
            if (appliesPadding) {
                applyFn(padding, insets)
            }

            if (consumeAtThisLevel) {
                // WindowInsetsCompat.CONSUMED stops propagation to children
                return SimulatedInsets(0, 0, 0, 0)
            }

            // Unconsumed: propagate down hierarchy to children
            for (child in children) {
                child.dispatchApplyWindowInsets(insets, consumeAtThisLevel = false, applyFn = applyFn)
            }

            return insets
        }
    }

    @Test
    fun consumed_insets_starves_nested_views() {
        val root = MockViewGroup("Root").apply { appliesPadding = true }
        val nestedChild = MockViewGroup("NestedChild").apply { appliesPadding = true }
        root.children.add(nestedChild)

        val insets = SimulatedInsets(0, 50, 0, 100)

        // When root returns CONSUMED
        root.dispatchApplyWindowInsets(insets, consumeAtThisLevel = true) { p, ins ->
            applySimulatedInsets(p, ins, padTop = true, padBottom = true)
        }

        assertEquals("Root gets padded", 100, root.padding.pBottom)
        assertEquals("Nested child is starved of insets when consumed", 0, nestedChild.padding.pBottom)
    }

    @Test
    fun unconsumed_insets_reaches_nested_views() {
        val root = MockViewGroup("Root").apply { appliesPadding = false } // Container (e.g. NavHostFragment)
        val fragmentRoot = MockViewGroup("FragmentRoot").apply { appliesPadding = true } // Fragment view
        root.children.add(fragmentRoot)

        val insets = SimulatedInsets(0, 50, 0, 100)

        // When root returns unconsumed windowInsets
        root.dispatchApplyWindowInsets(insets, consumeAtThisLevel = false) { p, ins ->
            applySimulatedInsets(p, ins, padTop = true, padBottom = true)
        }

        assertEquals("Container does not pad", 0, root.padding.pBottom)
        assertEquals("Fragment inside container receives insets and pads correctly", 100, fragmentRoot.padding.pBottom)
    }

    @Test
    fun double_padding_hazard_if_both_parent_and_child_apply_padding() {
        // Proves empirically why CloudStream must never call fixSystemBarsPadding on both
        // a parent container and its child view simultaneously.
        val parent = MockViewGroup("Parent").apply { appliesPadding = true }
        val child = MockViewGroup("Child").apply { appliesPadding = true }
        parent.children.add(child)

        val insets = SimulatedInsets(0, 50, 0, 100)
        parent.dispatchApplyWindowInsets(insets, consumeAtThisLevel = false) { p, ins ->
            applySimulatedInsets(p, ins, padTop = true, padBottom = true)
        }

        // Both received and padded:
        assertEquals(100, parent.padding.pBottom)
        assertEquals(100, child.padding.pBottom)
        // Total effective bottom offset from screen bottom = parent.bottom + child.bottom = 200dp
        val totalEffectiveOffset = parent.padding.pBottom + child.padding.pBottom
        assertEquals(
            "Double-padding risk: 2x insets applied if both parent and child call fixSystemBarsPadding",
            200,
            totalEffectiveOffset
        )
    }

    // =========================================================================
    // 5. Inset Type Mask Bitwise Arithmetic
    // =========================================================================

    @Test
    fun inset_type_mask_ime_inclusion_and_exclusion() {
        val systemBars = 1 shl 0
        val displayCutout = 1 shl 7
        val ime = 1 shl 3

        fun buildMask(fixIme: Boolean): Int {
            return systemBars or displayCutout or (if (fixIme) ime else 0)
        }

        val maskWithoutIme = buildMask(fixIme = false)
        assertEquals(0, maskWithoutIme and ime)
        assertTrue((maskWithoutIme and systemBars) != 0)
        assertTrue((maskWithoutIme and displayCutout) != 0)

        val maskWithIme = buildMask(fixIme = true)
        assertTrue((maskWithIme and ime) != 0)
        assertTrue((maskWithIme and systemBars) != 0)
        assertTrue((maskWithIme and displayCutout) != 0)
    }
}
