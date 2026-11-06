# Handoff Report: Milestone 2 (Primary App Screens, Navigation & Layout Flaws)

**Agent**: `worker_m2` (Screens & Layout Worker)  
**Recipient / Parent Agent**: `57c3b658-807b-49c6-b961-9f804a7fb037`  
**Milestone**: Milestone 2  
**Date**: 2026-11-05  

---

## 1. Observation

Direct forensic inspection of layouts, Kotlin source files, and Gradle build results revealed the following verbatim evidence:

1. **Download Queue Button Occlusion**:
   - File: `app/src/main/res/layout/fragment_downloads.xml:319-324`
     ```xml
     <LinearLayout
         android:id="@+id/download_queue_button"
         android:layout_width="match_parent"
         android:layout_height="50dp"
         android:layout_gravity="bottom"
         android:background="?attr/primaryGrayBackground"
     ```
   - In `app/src/main/res/values/dimens.xml:22`, `nav_view_height` is `72dp`.
   - With `layout_gravity="bottom"` and 0 margin, the 50dp queue button's coordinates `[H - 50dp, H]` were completely inside the bottom navigation bar's bounds `[H - 72dp, H]`.
   - Remediated by adding `android:layout_marginBottom="@dimen/bottom_bar_dock_margin"` (76dp clearance in portrait, 0dp in landscape/TV) and increasing `download_list` `paddingBottom` to `130dp`.

2. **Orphaned Library Tab Layout**:
   - File: `app/src/main/res/layout/fragment_library.xml:191-210`
     ```xml
     <com.google.android.material.tabs.TabLayout
         android:id="@+id/library_tab_layout"
         style="@style/Theme.Widget.Tabs"
         android:layout_width="match_parent"
         android:layout_height="40dp"
         android:layout_gravity="bottom"
     ```
   - Positioned at `layout_gravity="bottom"` with 0 margin, rendering as an empty floating 40dp bar behind bottom navigation on phones.
   - Remediated by removing the orphaned view from `fragment_library.xml` and refactoring `LibraryFragment.kt:432-461` to query `findViewById<TabLayout>(R.id.library_tab_layout)` with safe null checks so TV mode retains its dedicated category tabs in `fragment_library_tv.xml` while phone mode is clean and free of orphaned views.

3. **Episode Negative Margin Layout Hacks**:
   - Files: `app/src/main/res/layout/result_episode.xml:85, 106` and `result_episode_large.xml:88, 155`
     ```xml
     <!-- result_episode.xml -->
     <TextView android:id="@+id/episode_text" android:layout_width="match_parent" android:layout_marginEnd="50dp" ... />
     <com.lagradost.cloudstream3.ui.download.button.PieFetchButton android:id="@+id/download_button" android:layout_marginStart="-60dp" ... />
     ```
   - In a horizontal LinearLayout, `match_parent` forces following views out of bounds, requiring `-60dp` / `-50dp` negative start margins that invert in RTL locales.
   - Remediated by changing text/info containers to `android:layout_width="0dp"` with `android:layout_weight="1"` and `android:layout_marginEnd="8dp"`, and removing negative margins from `PieFetchButton`.

4. **Setup Wizard Button Inversion & D-Pad Flow**:
   - Files: `app/src/main/res/layout/fragment_setup_layout.xml:48-62` and `fragment_setup_extensions.xml:75-89`
     `next_btt` (Done/Next) was declared before `prev_btt` (Previous), placing Done on the left and Previous on the right.
   - Remediated by reordering so `prev_btt` precedes `next_btt`, adding bidirectional D-pad links (`prev_btt.nextFocusRight = next_btt`, `next_btt.nextFocusLeft = prev_btt`), and setting `nextFocusDown = prev_btt` on the lists.

5. **Dead Focus Target References**:
   - `app/src/main/res/layout/fragment_result.xml`: Lines 433, 495, 686, 714 referenced non-existent `@id/result_bookmark_Button` (commented out at line 452). Retargeted to `@id/result_cast_items` and `@id/result_description`.
   - `app/src/main/res/layout/fragment_result_tv.xml:185`: Removed dead `nextFocusUp` on `result_title`.
   - `app/src/main/res/layout/main_settings.xml:102`: Added `android:nextFocusDown="@id/settings_extensions"` to `settings_credits`.
   - `app/src/main/res/layout/fragment_home.xml:129`: Corrected `home_switch_account` `nextFocusLeft` to `@id/home_preview_search_button`.
   - `app/src/main/res/layout/fragment_library.xml:79`: Corrected `main_search` `nextFocusRight` to `@id/list_selector`.

---

## 2. Logic Chain

1. **Occlusion Resolution**:
   - `nav_view` has height 72dp. Setting `android:layout_marginBottom="@dimen/bottom_bar_dock_margin"` (76dp) guarantees the bottom edge of `download_queue_button` is 4dp above the top edge of `nav_view`.
   - Setting `download_list` `paddingBottom="130dp"` ensures the lowest items in the recycler view can scroll above both the dock and the 50dp queue button (`76 + 50 = 126dp < 130dp`).
2. **Library Clean-up & Safe TV Tab Delegation**:
   - Removing `library_tab_layout` from `fragment_library.xml` removes the empty floating bar on phones.
   - Guarding tab initialization in `LibraryFragment.kt` via `findViewById<TabLayout>(R.id.library_tab_layout)` preserves full functionality on TV layouts (`fragment_library_tv.xml`) while preventing unresolved reference compilation errors on phone bindings.
3. **Linear Layout Weight Invariant**:
   - In a horizontal LinearLayout, `layout_width="0dp"` with `layout_weight="1"` allocates all remaining space between fixed elements (thumbnail on start, download button on end).
   - This eliminates the need for negative margins, prevents clipping, and mirrors correctly in RTL locales.
4. **Setup Wizard Usability**:
   - In standard UX, secondary/back actions reside on the start (left), and primary/progress actions reside on the end (right).
   - Swapping `prev_btt` and `next_btt` aligns visual hierarchy with user mental models and ensures D-pad Left/Right navigation matches physical button positions.
5. **Focus Safety**:
   - Every directional focus pointer now targets an existing, focusable view within the same layout, preventing focus traps on Android TV and keyboard navigation.

---

## 3. Caveats

1. **Runtime Account State**: When no sync accounts are logged in, the library view correctly displays `empty_list_textview` without attempting to bind empty tab pages.
2. **Orientation Flips**: In landscape, `@dimen/bottom_bar_dock_margin` evaluates to 0dp (per `values-land/dimens.xml`), docking `download_queue_button` cleanly to the bottom of the screen since the navigation rail is positioned on the left.

---

## 4. Conclusion

All Milestone 2 defects have been completely resolved directly on `master`:
- `download_queue_button` is fully visible and clickable above the bottom nav bar.
- Orphaned `library_tab_layout` is removed from phone layout while TV tab navigation remains functional.
- Negative margin hacks in episode items are eliminated in favor of clean layout weights.
- Setup Wizard button hierarchy and D-pad directional navigation are standardized.
- All dead focus ID references across Result, TV Result, Settings, Home, and Library screens are resolved.
- Kotlin compilation and unit test suites pass offline with 0 errors.

---

## 5. Verification Method

To independently verify:

1. **Compile Kotlin in offline mode**:
   ```powershell
   .\gradlew.bat :app:compilePrereleaseDebugKotlin --offline
   ```
   *Expected*: BUILD SUCCESSFUL with 0 compilation errors.

2. **Execute Unit Test Suites in offline mode**:
   ```powershell
   .\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline
   ```
   *Expected*: BUILD SUCCESSFUL with 0 test failures.

3. **Execute Milestone 2 Layout & Navigation Test Suite**:
   ```powershell
   .\gradlew.bat :app:testPrereleaseDebugUnitTest --tests "com.lagradost.cloudstream3.LayoutNavigationResilienceTest" --offline
   ```
   *Expected*: All 5 test cases pass.

4. **Inspect Source Diffs**:
   ```powershell
   git diff app/src/main/res/layout/fragment_downloads.xml
   git diff app/src/main/res/layout/fragment_library.xml
   git diff app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt
   git diff app/src/main/res/layout/result_episode.xml app/src/main/res/layout/result_episode_large.xml
   git diff app/src/main/res/layout/fragment_setup_layout.xml app/src/main/res/layout/fragment_setup_extensions.xml
   git diff app/src/main/res/layout/fragment_result.xml app/src/main/res/layout/fragment_result_tv.xml app/src/main/res/layout/main_settings.xml app/src/main/res/layout/fragment_home.xml
   ```
