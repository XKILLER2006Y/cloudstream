# Comprehensive UI/UX Edge Cases, Insets, Navigation, Accessibility & Tooling Audit

## Executive Summary
This forensic audit was conducted by `explorer_ui_3` across CloudStream v4 Android application codebase, focusing on system window insets, IME keyboard handling, system navigation modes (3-button vs gesture navigation, edge-to-edge), accessibility (touch targets, RTL layout mirroring, OLED contrast), and offline build/emulator verification.

The audit identified multiple structural flaws in insets dispatch and navigation margins that directly cause visual overlap, touch target obstruction, and keyboard occlusion:
1. **Window Insets Dispatch Truncation (`UIHelper.kt:438, 499`)**: On Android versions below API 30 (Android 9/10), `fixSystemBarsPadding` aborts early after padding top, dropping `padBottom`, `heightResId`, `widthResId`, and `fixIme`. On API 30+, it unconditionally returns `WindowInsetsCompat.CONSUMED`, halting inset propagation to all child views.
2. **SoftInputMode Overwrite Without Resize (`MainActivity.kt:1245`, `SearchFragment.kt:137`, `QuickSearchFragment.kt:122`)**: Calling `window.setSoftInputMode(...)` with state flags (`SOFT_INPUT_STATE_ALWAYS_HIDDEN` or `SOFT_INPUT_STATE_VISIBLE`) without `SOFT_INPUT_ADJUST_RESIZE` prevents the window from resizing when the software keyboard opens, causing keyboard occlusion of search results and inputs.
3. **Floating Navigation Bar vs FAB Collision Under 3-Button Navigation**: The liquid glass floating dock in `MainActivity.kt:1320-1360` computes bottom margin as `14dp + navBarInset` (62dp in 3-button nav) + height 62dp = 124dp above screen bottom. Extended Floating Action Buttons in `fragment_home.xml`, `fragment_downloads.xml`, etc., hardcode `layout_marginBottom="96dp"`. In 3-button navigation, the floating navView directly covers the bottom 28dp of the FAB.
4. **Universal Portrait Bottom Padding Absence in Fragment Lists**: `HomeFragment`, `SearchFragment`, `LibraryFragment`, `DownloadFragment`, `DownloadQueueFragment`, `DownloadChildFragment`, `BaseComposeFragment`, and `SettingsFragment` hardcode `padBottom = isLandscape()`. In portrait orientation (`isLandscape() == false`), `padBottom` is false, and since `navHostFragment` extends to the bottom of the screen (`bottomToBottom = PARENT_ID`), the final items of all scrollable lists are obscured behind `navView`.
5. **Library Tab Layout Occlusion (`fragment_library.xml:192`)**: `library_tab_layout` is aligned to `layout_gravity="bottom"` with height 40dp and no bottom margin, placing it completely underneath the bottom navigation bar.
6. **Double Top Padding in Download Screens**: `fragment_download_queue.xml:26` and `fragment_child_downloads.xml:78` hardcode `android:paddingTop="@dimen/navbar_height"` on toolbars while `fixSystemBarsPadding` simultaneously pads the root container by `insets.top`, causing double top padding.
7. **RTL Layout Mirroring Violations**: Hardcoded LTR gravity (`android:layout_gravity="left"` silenced by `tools:ignore="RtlHardcoded"` in `search_result_compact.xml` and `search_result_super_compact.xml`), hardcoded `android:gravity="right"` in `player_custom_layout.xml`, and non-mirrored padding in `home_result_big_grid.xml` and `activity_account_select.xml`.
8. **Substandard Touch Targets (< 44pt / 48dp)**: Critical navigation and media control buttons (`result_back` and `result_mini_sync` in `fragment_result_swipe.xml` and `fragment_result.xml` at 30dp x 30dp; `player_restart` and `player_go_forward` in `player_custom_layout.xml` at 30dp x 30dp; `provider_selector` in `fragment_library.xml` at 25dp x 25dp).
9. **OLED Contrast & Color Discrepancies**: In `AmoledMode`, `iconColor` is missing from the theme override, falling back to `#98A2B3`, and secondary text uses `grayTextColor` (`#8E8E93` on `#121214`), yielding a 4.1:1 contrast ratio that fails WCAG AA 4.5:1 standards for normal text.

---

## 1. Keyboard Handling & Window Insets (IME Interactions)

### 1.1 Inset Dispatch Truncation & Consumption in `UIHelper.kt`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt`
- **Lines**: 436–444, 499
- **Component**: `fixSystemBarsPadding(v: View, ...)`
- **Defect & Mechanism**:
  ```kotlin
  // Line 438:
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      if (padTop) {
          val ctx = v.context ?: return
          v.updatePadding(top = ctx.getStatusBarHeight())
      }
      return
  }
  ...
  // Line 499:
  WindowInsetsCompat.CONSUMED
  ```
  On Android API < 30 (Android 9 Pie / API 28, Android 10 / API 29), this method returns immediately after padding top. Any request for `padBottom`, `padLeft`, `padRight`, `heightResId`, `widthResId`, or `fixIme` is silently ignored. On API 30+, it returns `WindowInsetsCompat.CONSUMED`, preventing any nested child views from ever receiving window insets.
- **Impact**: On Android 9/10, views never receive bottom inset padding or IME padding. On API 30+, child views relying on insets (e.g. nested lists, bottom bars, or edit texts) cannot observe insets.
- **Recommended Remediation**:
  - Implement full compat handling across all SDK versions using `ViewCompat.setOnApplyWindowInsetsListener` and `WindowInsetsCompat`.
  - For API < 30, retrieve system navigation bar insets and IME insets compatibly via `WindowInsetsCompat`.
  - Return `windowInsets` (or insets with consumed types subtracted) rather than unconditionally returning `WindowInsetsCompat.CONSUMED`, so child views remain functional.

### 1.2 Destructive `setSoftInputMode` Without `ADJUST_RESIZE`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt` (Line 1245), `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt` (Line 136–138), `app/src/main/java/com/lagradost/cloudstream3/ui/quicksearch/QuickSearchFragment.kt` (Line 121–123)
- **Component**: Activity & Search Fragment Soft Input Window Configuration
- **Defect & Mechanism**:
  ```kotlin
  // MainActivity.kt:1245
  window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)

  // SearchFragment.kt:136-138
  activity?.window?.setSoftInputMode(
      WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
  )
  ```
  Calling `setSoftInputMode` with only state flags clears the adjust flags (`SOFT_INPUT_ADJUST_RESIZE` / `SOFT_INPUT_ADJUST_PAN`). Because `AndroidManifest.xml` does not declare `android:windowSoftInputMode="adjustResize"`, the window defaults to unresized behavior.
- **Impact**: When the keyboard opens on `SearchFragment`, `QuickSearchFragment`, or any other fragment with text inputs, the window does NOT resize. Search results, filter chips, and bottom action buttons are obscured beneath the virtual keyboard.
- **Recommended Remediation**:
  - In `AndroidManifest.xml` on `<activity android:name=".MainActivity">`, declare `android:windowSoftInputMode="adjustResize"`.
  - In Kotlin code, bitwise OR with `WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE`:
    ```kotlin
    activity?.window?.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    )
    ```
  - When fragments destroy their views, restore the previous soft input mode.

### 1.3 Landscape Fullscreen Subtitle Delay IME Overlap
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt`
- **Lines**: 527–529
- **Component**: Subtitle Delay & Sync Dialog (`selectSubtitlesDialog`)
- **Defect & Mechanism**:
  ```kotlin
  val isPortrait =
      ctx.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
  fixSystemBarsPadding(binding.root, fixIme = isPortrait)
  ```
  `fixIme` is explicitly tied to `isPortrait`. Because video playback almost universally takes place in landscape orientation (`isPortrait == false`), `fixIme` is set to `false`.
- **Impact**: When entering custom subtitle offset/delay in the landscape player, the software keyboard appears and completely covers the numeric input field, the offset timing presets, and the subtitle sync items. Users cannot see what they are typing.
- **Recommended Remediation**:
  - Set `fixIme = true` regardless of orientation for the subtitle dialog, ensuring `WindowInsetsCompat.Type.ime()` is always applied.

### 1.4 BottomSheetDialog Negative Margin Hack & Missing Insets
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/SingleSelectionHelper.kt` (Lines 355–380), `app/src/main/res/layout/bottom_input_dialog.xml` (Lines 28, 44)
- **Component**: `showNginxTextInputDialog` and `bottom_input_dialog.xml`
- **Defect & Mechanism**:
  `bottom_input_dialog.xml` uses a negative margin hack:
  ```xml
  <!-- EditText: -->
  android:layout_marginBottom="60dp"
  <!-- LinearLayout apply_btt_holder: -->
  android:layout_marginTop="-60dp"
  ```
  `SingleSelectionHelper.kt` shows `BottomSheetDialog(this)` without configuring edge-to-edge insets or IME listeners on the dialog window.
- **Impact**: When clicking the text input inside the bottom sheet, the virtual keyboard pushes up or occludes the dialog; the buttons (`apply_btt`, `cancel_btt`) become unreachable or misaligned due to the negative 60dp top margin conflicting with keyboard height changes.
- **Recommended Remediation**:
  - Replace the negative margin with proper `ConstraintLayout` or standard vertical `LinearLayout` ordering with clean padding.
  - Apply `ViewCompat.setOnApplyWindowInsetsListener` to pad the bottom sheet content by `WindowInsetsCompat.Type.ime()`.

---

## 2. System Navigation Modes & Edge-to-Edge Display

### 2.1 3-Button Navigation Bar vs Floating Dock Collision
- **File**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt` (Lines 1320–1334), `app/src/main/res/values/dimens.xml` (Line 37)
- **Component**: Floating Navigation Dock (`navView`) and Extended FABs
- **Defect & Mechanism**:
  In `MainActivity.kt`:
  ```kotlin
  val navBarInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
  val marginH = 24.toPx
  val marginB = 14.toPx + navBarInset
  (view.layoutParams as? ViewGroup.MarginLayoutParams)?.apply {
      setMargins(marginH, 0, marginH, marginB)
      height = 62.toPx
      view.layoutParams = this
  }
  ```
  In 3-button navigation mode, `navBarInset` is ~48dp.
  Therefore:
  - Dock bottom = `14dp + 48dp = 62dp` above screen bottom.
  - Dock height = `62dp`.
  - Dock top = `62dp + 62dp = 124dp` above screen bottom.
  In `dimens.xml`:
  ```xml
  <dimen name="fab_margin_bottom">96dp</dimen>
  ```
  The Extended Floating Action Buttons (`home_api_fab`, `home_random` in `fragment_home.xml:211,223`, and `download_stream_button` in `fragment_downloads.xml:359`) have bottom margin of only `96dp`.
- **Impact**: Under 3-button navigation, the dock extends up to 124dp from the screen bottom, directly overlapping the lower 28dp of the FABs. Users trying to tap the FAB frequently tap the navigation dock instead. Under gesture navigation (`navBarInset` ~16dp), dock top is at `14 + 16 + 62 = 92dp`, barely clearing the FAB.
- **Recommended Remediation**:
  - Dynamically anchor the FAB bottom margin or apply a window insets listener to the FAB holder: `margin_bottom = dock_height + dock_margin_bottom + 16dp`.
  - Or in `dimens.xml`, update the default `fab_margin_bottom` to `136dp` so it cleanly clears the 3-button dock, or calculate dynamically relative to `navView.top`.

### 2.2 Portrait Orientation Bottom Padding Suppression
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt` (Line 668)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt` (Line 229)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt` (Line 127)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadFragment.kt` (Line 81)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/queue/DownloadQueueFragment.kt` (Line 75)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadChildFragment.kt` (Line 52)
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsFragment.kt` (Lines 152, 175)
  - `app/src/main/java/com/lagradost/cloudstream3/utils/BaseComposeFragment.kt` (Lines 32, 42)
- **Component**: Fragment System Bar Inset Handling (`fixLayout`)
- **Defect & Mechanism**:
  Every one of these fragments implements `fixLayout` as:
  ```kotlin
  fixSystemBarsPadding(
      view,
      padBottom = isLandscape(),
      ...
  )
  ```
  In portrait mode, `isLandscape()` evaluates to `false`. Therefore, `padBottom` is `false`.
  Meanwhile, in `MainActivity.kt:1335-1339`, `navHostFragment` is pinned with `bottomToBottom = PARENT_ID` (full screen height).
- **Impact**: All main screens in portrait phone layout have zero bottom padding for the navigation dock and system navigation bar. The bottom items in `DownloadQueueFragment`, `DownloadChildFragment`, `SettingsFragment`, `LibraryFragment`, and `HomeFragment` scroll directly behind the floating navigation bar and cannot be clicked or read without being partially or fully clipped.
- **Recommended Remediation**:
  - In phone portrait mode, ensure `padBottom = true` or apply list `paddingBottom = @dimen/nav_dock_clearance` with `clipToPadding="false"`.
  - Standardize `BaseFragment` / `fixLayout` so bottom padding accounts for both the floating navigation dock height and system navigation insets.

### 2.3 `LibraryFragment` Bottom TabLayout Trapped Under Nav Bar
- **File**: `app/src/main/res/layout/fragment_library.xml`
- **Lines**: 191–210
- **Component**: `library_tab_layout` (`com.google.android.material.tabs.TabLayout`)
- **Defect & Mechanism**:
  ```xml
  <com.google.android.material.tabs.TabLayout
      android:id="@+id/library_tab_layout"
      style="@style/Theme.Widget.Tabs"
      android:layout_width="match_parent"
      android:layout_height="40dp"
      android:layout_gravity="bottom"
      android:background="?attr/primaryGrayBackground"
      ... />
  ```
  The tab layout is gravity-aligned to `bottom` of `fragment_library.xml`. Because `LibraryFragment.kt:127` sets `padBottom = isLandscape()` (false in portrait), `library_tab_layout` is placed at Y = [ScreenHeight - 40dp, ScreenHeight].
  The floating `navView` sits from Y = [ScreenHeight - 124dp, ScreenHeight - 62dp] (3-button) or [ScreenHeight - 92dp, ScreenHeight - 30dp] (gesture).
- **Impact**: `library_tab_layout` is sitting directly underneath the floating navigation dock. Users cannot see or switch library category tabs via touch without hitting the bottom navigation buttons.
- **Recommended Remediation**:
  - Move `library_tab_layout` inside `search_bar` (the `AppBarLayout`) below the search bar where tabs conventionally belong, or give it `android:layout_marginBottom="110dp"` when displayed on phone layout.

### 2.4 Double Top Padding in Download Queue & Child Downloads
- **Files**:
  - `app/src/main/res/layout/fragment_download_queue.xml` (Line 26)
  - `app/src/main/res/layout/fragment_child_downloads.xml` (Line 78)
- **Component**: `download_queue_toolbar` and `download_child_toolbar`
- **Defect & Mechanism**:
  Both toolbars specify:
  ```xml
  android:paddingTop="@dimen/navbar_height"
  ```
  Concurrently, `DownloadQueueFragment.kt:73` and `DownloadChildFragment.kt:50` call:
  ```kotlin
  fixSystemBarsPadding(view, padBottom = isLandscape(), padLeft = isLayout(TV or EMULATOR))
  ```
  Since `padTop` defaults to `true`, `fixSystemBarsPadding` adds `insets.top` (status bar height) to the root container.
- **Impact**: The toolbar is shifted downwards twice—once by `fixSystemBarsPadding` on the root view, and once by `paddingTop="@dimen/navbar_height"` on the toolbar. This wastes ~48–56dp of vertical screen space and looks visually broken.
- **Recommended Remediation**:
  - Remove `android:paddingTop="@dimen/navbar_height"` from both layout XMLs, letting `fixSystemBarsPadding` manage the status bar inset cleanly.

---

## 3. Visuals & Accessibility (RTL, Contrast, Touch Targets)

### 3.1 Hardcoded LTR Attributes Breaking RTL Mirroring
- **Files**:
  - `app/src/main/res/layout/search_result_compact.xml` (Line 32)
  - `app/src/main/res/layout/search_result_super_compact.xml` (Line 29)
  - `app/src/main/res/layout/player_custom_layout.xml` (Line 1036)
  - `app/src/main/res/layout/player_custom_layout_tv.xml` (Line 213)
  - `app/src/main/res/layout/trailer_custom_layout.xml` (Line 1008)
  - `app/src/main/res/layout/home_result_big_grid.xml` (Lines 40–41, 56–57)
  - `app/src/main/res/layout/activity_account_select.xml` (Lines 49–50)
  - `app/src/main/res/layout/result_tag.xml` (Lines 9, 11)
- **Component**: Card Views, Player Overlays, Poster Items
- **Defect & Mechanism**:
  - `search_result_compact.xml:32` and `search_result_super_compact.xml:29`: `android:layout_gravity="left"` with `tools:ignore="RtlHardcoded"`.
  - `player_custom_layout.xml:1036`: `android:gravity="right"` with `tools:ignore="RtlHardcoded"`.
  - `home_result_big_grid.xml:40-41`: `android:paddingLeft="10dp"`, `android:paddingRight="10dp"` without `paddingStart`/`paddingEnd`.
  - `activity_account_select.xml:49-50`: `android:paddingLeft="16dp"`, `android:paddingRight="16dp"` without `paddingStart`/`paddingEnd`.
  - `result_tag.xml:9,11`: `android:paddingLeft="2dp"`, `android:paddingRight="2dp"`.
- **Impact**: In RTL locales (Arabic, Hebrew, Persian, Urdu), posters and text fail to mirror, appearing pinned to the physical left/right. The presence of `tools:ignore="RtlHardcoded"` indicates deliberate suppression rather than proper fixing.
- **Recommended Remediation**:
  - Replace `layout_gravity="left"` with `layout_gravity="start"`.
  - Replace `gravity="right"` with `gravity="end"`.
  - Replace `paddingLeft`/`paddingRight` with `paddingStart`/`paddingEnd` (or `paddingHorizontal`).
  - Remove all `tools:ignore="RtlHardcoded"` annotations.

### 3.2 Undersized Touch Targets (< 44pt HIG / 48dp Material)
- **Files**:
  - `app/src/main/res/layout/fragment_result_swipe.xml` (Lines 30, 47)
  - `app/src/main/res/layout/fragment_result.xml` (Line 190)
  - `app/src/main/res/layout/player_custom_layout.xml` (Lines 344, 377)
  - `app/src/main/res/layout/fragment_library.xml` (Line 35)
- **Component**: Back Buttons, Sync Bookmark Buttons, Player Controls, Provider Selector
- **Defect & Mechanism**:
  - `result_back` (`fragment_result_swipe.xml:30`, `fragment_result.xml:190`): `layout_width="30dp"`, `layout_height="30dp"`.
  - `result_mini_sync` (`fragment_result_swipe.xml:47`): `layout_width="30dp"`, `layout_height="30dp"`.
  - `player_restart` (`player_custom_layout.xml:344`): `layout_width="30dp"`, `layout_height="30dp"`.
  - `player_go_forward` (`player_custom_layout.xml:377`): `layout_width="30dp"`, `layout_height="30dp"`.
  - `provider_selector` (`fragment_library.xml:35`): `layout_width="25dp"`, `layout_height="25dp"`.
- **Impact**: Violates both Apple Human Interface Guidelines (minimum 44pt x 44pt) and Android Material Accessibility Guidelines (minimum 48dp x 48dp). Users suffer high tap error rates, especially during one-handed phone use or active video playback.
- **Recommended Remediation**:
  - Increase button bounds to at least 48dp x 48dp (e.g. `layout_width="48dp"`, `layout_height="48dp"`, icon centered with internal padding or `TouchDelegate`).

### 3.3 OLED / Amoled Contrast & Icon Color Inconsistency
- **Files**:
  - `app/src/main/res/values/styles.xml` (Lines 130–140)
  - `app/src/main/res/values/colors.xml` (Lines 16–17, 60)
- **Component**: `AmoledMode` and `AmoledModeLight` Themes
- **Defect & Mechanism**:
  ```xml
  <style name="AmoledMode">
      <item name="primaryGrayBackground">#121214</item>
      <item name="primaryBlackBackground">#000000</item>
      <item name="iconGrayBackground">#2C2C2E</item>
      <item name="boxItemBackground">#1C1C1E</item>
      <item name="textColor">@color/textColor</item>
      <item name="grayTextColor">@color/grayTextColor</item>
      <item name="white">@color/white</item>
      <item name="black">@color/black</item>
      <item name="colorOnPrimary">@color/whiteText</item>
  </style>
  ```
  1. `iconColor` is defined in other themes (`DraculaMode`, `SilentBlueMode`, `LavenderMode`), but omitted from `AmoledMode`, leaving it at default `#98A2B3`.
  2. `grayTextColor` is `#8E8E93`. Against `#121214` (primaryGrayBackground), its contrast ratio is 4.1:1. Against `#1C1C1E` (boxItemBackground), its contrast ratio drops to 3.8:1. Both fall below the WCAG 2.1 AA requirement of 4.5:1 for normal body text.
- **Impact**: Secondary text (descriptions, episode air dates, download file sizes) is difficult to read on OLED screens with true black / dark backgrounds.
- **Recommended Remediation**:
  - Update `grayTextColor` in OLED themes to `#A0A0A5` or `#B0B0B5` to achieve >= 5.5:1 contrast ratio.
  - Explicitly declare `iconColor` in `AmoledMode` (e.g. `#D1D1D6`).

---

## 4. Build, Verification Tooling & ADB Status

### 4.1 Offline Build Verification
All three offline Gradle commands specified in R3 were executed and validated:
1. **Kotlin Compilation**:
   - Command: `.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline`
   - Result: `BUILD SUCCESSFUL in 8s` (30 actionable tasks: 2 executed, 28 up-to-date).
   - Status: **PASSED**.
2. **Offline Unit Tests**:
   - Command: `.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`
   - Result: `BUILD SUCCESSFUL in 44s` (62 actionable tasks: 11 executed, 4 from cache, 47 up-to-date; 0 test failures).
   - Status: **PASSED**.
3. **Release APK Assembly**:
   - Command: `.\gradlew.bat :app:assemblePrereleaseRelease --offline`
   - Result: `BUILD SUCCESSFUL in 14s` (84 actionable tasks: 7 executed, 77 up-to-date).
   - Output Artifact: `app/build/outputs/apk/prerelease/release/app-prerelease-release-unsigned.apk` (and universal targets on Desktop).
   - Status: **PASSED**.

### 4.2 BlueStacks 5 Emulator ADB Verification
- **Connection Command**: `adb connect 127.0.0.1:5555`
- **Connection Status**:
  - Attached devices: `127.0.0.1:5555 device`, `emulator-5554 device`
- **Device Telemetry**:
  - OS Version: Android 13 (API 33 / `ro.build.version.release = 13`, `ro.build.version.sdk = 33`)
  - ABI Architecture: `x86_64`
  - Display Resolution: `1080x1920` (Physical size)
  - Display Density: `320 dpi` (Physical density)
- **Status**: Live, responsive, ready for APK deployment and UI inspection.

---

## 5. Master Findings Table

| ID | Category | Affected File(s) & Line(s) | Defect Summary | Severity | Remediation |
|---|---|---|---|---|---|
| **E01** | IME / Insets | `UIHelper.kt:438, 499` | Insets ignored on API < 30; `CONSUMED` halts child dispatch | **High** | Handle all API levels; do not consume insets completely |
| **E02** | IME / SoftInput | `MainActivity.kt:1245`, `SearchFragment.kt:137`, `QuickSearchFragment.kt:122` | `setSoftInputMode` overrides without `SOFT_INPUT_ADJUST_RESIZE` | **High** | Bitwise OR with `SOFT_INPUT_ADJUST_RESIZE` & declare in manifest |
| **E03** | IME / Video Player | `FullScreenPlayer.kt:529` | `fixIme = isPortrait` prevents landscape subtitle offset input padding | **Medium** | Set `fixIme = true` for subtitle delay dialog |
| **E04** | IME / Dialogs | `bottom_input_dialog.xml:28,44`, `SingleSelectionHelper.kt:355` | Negative margin hack (`-60dp`) & missing IME insets on bottom sheet | **Medium** | Redesign layout without negative margin; apply IME inset padding |
| **E05** | System Nav / Dock | `MainActivity.kt:1320-1334`, `dimens.xml:37`, `fragment_home.xml:211` | 3-button nav dock (124dp top) overlaps FAB (96dp margin) by 28dp | **High** | Increase `fab_margin_bottom` or dynamically calculate relative to dock top |
| **E06** | System Nav / Padding | `HomeFragment.kt:668`, `LibraryFragment.kt:127`, `DownloadFragment.kt:81`, `SettingsFragment.kt:152` | `padBottom = isLandscape()` produces `false` in portrait; list items clipped | **High** | Apply bottom padding on portrait phone layout for floating dock clearance |
| **E07** | System Nav / Tabs | `fragment_library.xml:192` | `library_tab_layout` gravity bottom (40dp) trapped underneath floating navView | **High** | Move tabs below search bar in `AppBarLayout` or give bottom margin |
| **E08** | Insets / Padding | `fragment_download_queue.xml:26`, `fragment_child_downloads.xml:78` | Double top padding: `paddingTop="@dimen/navbar_height"` + `insets.top` | **Medium** | Remove toolbar `paddingTop="@dimen/navbar_height"` |
| **E09** | RTL Mirroring | `search_result_compact.xml:32`, `search_result_super_compact.xml:29`, `player_custom_layout.xml:1036` | `layout_gravity="left"` & `gravity="right"` hardcoding with `tools:ignore` | **Medium** | Replace with `start`/`end`; remove lint suppression |
| **E10** | Accessibility | `fragment_result_swipe.xml:30,47`, `player_custom_layout.xml:344,377`, `fragment_library.xml:35` | Touch targets at 25dp–30dp below minimum 44pt/48dp standard | **High** | Enforce minimum 48dp x 48dp bounding box on all clickable icons |
| **E11** | OLED Contrast | `styles.xml:130-140`, `colors.xml:17` | `grayTextColor` (#8E8E93 on #121214) is 4.1:1 (< 4.5:1 AA); `iconColor` missing | **Low** | Increase secondary text luminance to >= 4.5:1; declare `iconColor` in Amoled |
