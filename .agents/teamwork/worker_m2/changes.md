# Milestone 2: Changes Log

**Worker**: `worker_m2` (Screens & Layout Worker)  
**Date**: 2026-11-05  
**Target Branch**: `master`  

---

## 1. Summary of Changes

Milestone 2 resolves 5 primary layout and navigation defects across CloudStream v4 screens:
1. **Download Queue Button Occlusion**: Fixed in `app/src/main/res/layout/fragment_downloads.xml` by applying `android:layout_marginBottom="@dimen/bottom_bar_dock_margin"` (76dp clearance above the 72dp bottom navigation bar in portrait mode, 0dp in landscape/TV) and increasing `download_list` `paddingBottom` to `130dp` to prevent view occlusion.
2. **Orphaned Library Tab Layout**: Cleaned up in `app/src/main/res/layout/fragment_library.xml` by removing the unlinked 40dp `library_tab_layout` at the bottom of the screen. In `app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt`, refactored tab binding to query `findViewById<TabLayout>(R.id.library_tab_layout)` safely, allowing TV mode to continue using its dedicated top tabs while phone mode is clean and free of orphaned views.
3. **Episode Item Negative Margin Hacks**: Refactored `app/src/main/res/layout/result_episode.xml` and `app/src/main/res/layout/result_episode_large.xml` by replacing `-60dp` and `-50dp` negative start margins on `PieFetchButton` with `android:layout_width="0dp"` and `android:layout_weight="1"` on the middle episode text/info container, ensuring clean LTR and RTL rendering without collision.
4. **Setup Wizard Button Hierarchy & D-Pad Flow**: In `app/src/main/res/layout/fragment_setup_layout.xml` and `app/src/main/res/layout/fragment_setup_extensions.xml`, reordered buttons so Previous (`prev_btt`) precedes Next/Done (`next_btt`), and aligned all D-pad directional pointers (`nextFocusLeft`, `nextFocusRight`, `nextFocusDown`, `nextFocusUp`).
5. **Dead Focus ID References**:
   - `app/src/main/res/layout/fragment_result.xml`: Retargeted dead references to `@id/result_bookmark_Button` (on `result_description`, `result_cast_items`, `result_next_series_button`, and `result_play_movie`) to `@id/result_cast_items` and `@id/result_description`.
   - `app/src/main/res/layout/fragment_result_tv.xml`: Removed dead `nextFocusUp` reference to `@id/background_poster_watermark_badge_holder` from `result_title`.
   - `app/src/main/res/layout/main_settings.xml`: Added `android:nextFocusDown="@id/settings_extensions"` to `settings_credits`.
   - `app/src/main/res/layout/fragment_home.xml`: Retargeted `home_switch_account` `nextFocusLeft` to `@id/home_preview_search_button`.
   - `app/src/main/res/layout/fragment_library.xml`: Retargeted `main_search` `nextFocusRight` to `@id/list_selector`.

---

## 2. File Modification Details

### `app/src/main/res/layout/fragment_downloads.xml`
- Line 306: Changed `android:paddingBottom="100dp"` to `android:paddingBottom="130dp"` on `download_list`.
- Line 323: Added `android:layout_marginBottom="@dimen/bottom_bar_dock_margin"` to `download_queue_button`.
- **Rationale**: In portrait mode, `@dimen/bottom_bar_dock_margin` provides 76dp bottom clearance, elevating the 50dp queue button above the 72dp bottom navigation bar. In landscape and TV, dock margin resolves to 0dp, allowing clean docking to the bottom of the screen.

### `app/src/main/res/layout/fragment_library.xml`
- Removed lines 191-210 (`library_tab_layout` 40dp strip at `layout_gravity="bottom"`).
- Line 79: Changed `android:nextFocusRight="@id/search_filter"` to `android:nextFocusRight="@id/list_selector"` on `main_search`.
- **Rationale**: `library_tab_layout` at the bottom of the screen was occluded by bottom navigation and rendered as an empty rectangle when no accounts/categories were active. Corrected focus link from non-existent `search_filter` to adjacent `list_selector`.

### `app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt`
- Lines 432-461: Refactored tab setup to look up `findViewById<TabLayout>(R.id.library_tab_layout)` with safe null checking instead of relying on `binding.libraryTabLayout`.
- **Rationale**: Allows compilation to succeed without requiring `library_tab_layout` in `fragment_library.xml`, while preserving TV tab navigation in `fragment_library_tv.xml`.

### `app/src/main/res/layout/result_episode.xml`
- Line 85: Changed `android:layout_width="match_parent"` to `android:layout_width="0dp"`.
- Line 87: Added `android:layout_weight="1"`.
- Line 90: Changed `android:layout_marginEnd="50dp"` to `android:layout_marginEnd="8dp"`.
- Line 106: Removed `android:layout_marginStart="-60dp"` from `download_button`.
- **Rationale**: Eliminates fragile negative margin hack. Linear layout weight cleanly shares horizontal space between title text and download button across LTR and RTL configurations.

### `app/src/main/res/layout/result_episode_large.xml`
- Line 88: Changed `android:layout_width="match_parent"` to `android:layout_width="0dp"`.
- Line 90: Added `android:layout_weight="1"`.
- Line 92: Changed `android:layout_marginEnd="50dp"` to `android:layout_marginEnd="8dp"`.
- Line 155: Removed `android:layout_marginStart="-50dp"` from `download_button`.
- **Rationale**: Eliminates negative margin hack on large episode cards, guaranteeing proper RTL layout mirroring.

### `app/src/main/res/layout/fragment_setup_layout.xml`
- Lines 48-62: Swapped order of `prev_btt` (Previous) and `next_btt` (Done) inside `apply_btt_holder`.
- Added bidirectional D-pad focus attributes: `prev_btt` has `nextFocusRight="@id/next_btt"`, `next_btt` has `nextFocusLeft="@id/prev_btt"`.
- Added `nextFocusDown="@id/prev_btt"` on `listview1`.
- **Rationale**: Adheres to universal dialog conventions (secondary/previous on start, primary/next on end) and aligns directional D-pad controls with physical screen layout.

### `app/src/main/res/layout/fragment_setup_extensions.xml`
- Lines 75-89: Swapped order of `prev_btt` (Previous) and `next_btt` (Next) inside `apply_btt_holder`.
- Added bidirectional D-pad focus attributes: `prev_btt` has `nextFocusRight="@id/next_btt"`, `next_btt` has `nextFocusLeft="@id/prev_btt"`.
- Added `nextFocusDown="@id/prev_btt"` on `repo_recycler_view`.
- **Rationale**: Harmonizes button hierarchy and D-pad directional navigation with Setup Wizard standards.

### `app/src/main/res/layout/fragment_result.xml`
- Line 433: Retargeted `nextFocusDown` on `result_description` from `@id/result_bookmark_Button` to `@id/result_cast_items`.
- Line 495: Retargeted `nextFocusUp` on `result_cast_items` from `@id/result_bookmark_Button` to `@id/result_description`.
- Line 686: Retargeted `nextFocusUp` on `result_next_series_button` from `@id/result_bookmark_Button` to `@id/result_cast_items`.
- Line 714: Retargeted `nextFocusUp` on `result_play_movie` from `@id/result_bookmark_Button` to `@id/result_cast_items`.
- **Rationale**: `@id/result_bookmark_Button` is a commented-out ID; referencing it created a focus black hole for TV and keyboard users.

### `app/src/main/res/layout/fragment_result_tv.xml`
- Line 185: Removed dead `android:nextFocusUp="@id/background_poster_watermark_badge_holder"` from `result_title`.
- **Rationale**: Watermark view is frequently hidden or non-focusable, causing upward D-pad navigation from title to drop focus.

### `app/src/main/res/layout/main_settings.xml`
- Line 102: Added `android:nextFocusDown="@id/settings_extensions"` to `settings_credits`.
- **Rationale**: Resolves D-pad downward navigation dead-end at Account/Credits item.

### `app/src/main/res/layout/fragment_home.xml`
- Line 129: Retargeted `nextFocusLeft` on `home_switch_account` from `@id/home_search` to `@id/home_preview_search_button`.
- **Rationale**: `@id/home_search` does not exist in `fragment_home.xml`.

### `app/src/test/java/com/lagradost/cloudstream3/LayoutNavigationResilienceTest.kt`
- Added comprehensive unit test suite validating clearance invariants, layout structural constraints, button hierarchy, and absence of dead focus targets.
