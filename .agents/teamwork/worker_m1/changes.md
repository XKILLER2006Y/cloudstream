# Milestone 1 Implementation Changes Log

**Agent**: worker_m1 (Core Insets & Navigation Worker)  
**Date**: 2026-11-05  
**Target Branch**: `master`

---

## 1. Summary of Changes

Milestone 1 addresses system insets, window soft input mode, dynamic navigation margins, and portrait scroll clipping across the core UI foundation.

| Component / Area | File(s) | Change Summary |
|---|---|---|
| Edge-to-Edge & System Insets | `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt` | Extended edge-to-edge and system bars insets handling to API 28+ using `WindowCompat.setDecorFitsSystemWindows(window, false)` and transparent system bars. Removed API < 30 guard in `fixSystemBarsPadding` that dropped bottom, side, and IME padding. Replaced `WindowInsetsCompat.CONSUMED` with `windowInsets` and added attach-state `requestApplyInsets`. |
| WindowSoftInputMode & IME | `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt`<br>`app/src/main/AndroidManifest.xml`<br>`app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt`<br>`app/src/main/java/com/lagradost/cloudstream3/ui/quicksearch/QuickSearchFragment.kt` | Ensured `SOFT_INPUT_ADJUST_RESIZE` is preserved across all window soft input mode programmatic updates and declared in `AndroidManifest.xml` on `.MainActivity`. Restored hidden state on fragment destroy. |
| Portrait Fragment Scroll Bottom Padding | `HomeFragment.kt`<br>`SearchFragment.kt`<br>`LibraryFragment.kt`<br>`DownloadFragment.kt`<br>`DownloadQueueFragment.kt`<br>`DownloadChildFragment.kt`<br>`SettingsFragment.kt`<br>`BaseComposeFragment.kt` | Fixed `padBottom = isLandscape()` to `padBottom = true` across all core fragments, ensuring the fragment root layout accommodates system navigation bar insets in portrait orientation, eliminating list clipping behind bottom navigation. |
| Dynamic Extended FAB Clearance | `MainActivity.kt`<br>`HomeFragment.kt`<br>`DownloadFragment.kt` | With root `padBottom = true` and `fab_margin_bottom` (96dp), Extended FABs (`home_api_fab`, `home_random`, `download_stream_button`) dynamically accommodate gesture nav (~20dp inset -> 116dp margin) and 3-button nav (~48dp inset -> 144dp margin), floating cleanly 20dp above the 124dp floating dock. |
| Toolbar Double Top Padding Removal | `fragment_download_queue.xml`<br>`fragment_child_downloads.xml` | Removed redundant `android:paddingTop="@dimen/navbar_height"` on `download_queue_toolbar` and `download_child_toolbar` since `fixSystemBarsPadding` already applies status bar insets to the fragment root. |

---

## 2. Detailed File Diffs and Explanations

### 2.1 `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt`
- **`enableEdgeToEdgeCompat()`**:
  - Replaced `if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return` with `if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return`.
  - Implemented `WindowCompat.setDecorFitsSystemWindows(window, false)`.
  - Configured transparent status bar and navigation bar with `isStatusBarContrastEnforced = false` and `isNavigationBarContrastEnforced = false` on Android Q+.
- **`setNavigationBarColorCompat()`**:
  - Updated API guard from `Build.VERSION_CODES.R` to `Build.VERSION_CODES.P` so that edge-to-edge transparent navigation bar is preserved on API 28+.
- **`fixSystemBarsPadding()`**:
  - Removed lines 438-444 which aborted execution on API < 30 after setting status bar top padding, dropping `padBottom`, `padLeft`, `padRight`, `fixIme`, and layout dimension overrides.
  - Replaced terminal return `WindowInsetsCompat.CONSUMED` with `windowInsets` so children in the hierarchy receive window insets dispatch.
  - Added `ViewCompat.requestApplyInsets(v)` with `OnAttachStateChangeListener` so attached and lazily attached views immediately trigger insets measurement.

### 2.2 `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt` & `AndroidManifest.xml`
- In `MainActivity.kt:1245`:
  - Updated `window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)` to `window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)`.
- In `AndroidManifest.xml`:
  - Added `android:windowSoftInputMode="adjustResize"` to `.MainActivity`.

### 2.3 `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt`
- In `onCreateView`:
  - Updated `activity?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)` to include `or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE`.
- In `onDestroyView`:
  - Added cleanup: `activity?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)`.

### 2.4 `app/src/main/java/com/lagradost/cloudstream3/ui/quicksearch/QuickSearchFragment.kt`
- In `onCreateView`:
  - Updated `activity?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)` to include `or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE`.
- In `onDestroyView`:
  - Added cleanup restoring `SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE`.

### 2.5 Portrait Scroll Bottom Padding Across Fragments
- `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt:668`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt:232`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt:127`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadFragment.kt:81`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/download/queue/DownloadQueueFragment.kt:75`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadChildFragment.kt:52`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsFragment.kt:152, 175`: `padBottom = true`.
- `app/src/main/java/com/lagradost/cloudstream3/utils/BaseComposeFragment.kt:32, 42, 62, 82`: `padBottom = true`.

### 2.6 Toolbar Double Padding Removal
- `app/src/main/res/layout/fragment_download_queue.xml`: Removed `android:paddingTop="@dimen/navbar_height"` from line 26.
- `app/src/main/res/layout/fragment_child_downloads.xml`: Removed `android:paddingTop="@dimen/navbar_height"` from line 78.
