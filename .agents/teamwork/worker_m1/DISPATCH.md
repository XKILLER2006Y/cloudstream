# Task Assignment: worker_m1 (Milestone 1 Implementation)

## Objective
Implement all remediations for **Milestone 1: Core Insets, Edge-to-Edge & Navigation Foundation** directly on the active `master` branch:
1. **API 28+ Window Insets & Edge-to-Edge Compatibility** (`app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt`):
   - Update `enableEdgeToEdgeCompat()`: replace the `Build.VERSION.SDK_INT < Build.VERSION_CODES.R` early return with `WindowCompat.setDecorFitsSystemWindows(window, false)` and proper system bar styling so it works on API 28+.
   - Update `fixSystemBarsPadding()`: remove the early return at lines 438-444 (`if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R)`) which was dropping `padBottom`, `padLeft`, `padRight`, and `fixIme`. Use `ViewCompat.setOnApplyWindowInsetsListener` with `WindowInsetsCompat` to compute status bar, navigation bar, and IME insets consistently across all API levels (API 28 to API 34+).
   - Ensure `WindowInsetsCompat.CONSUMED` does not prevent child views from receiving insets when necessary.
2. **Keyboard Handling & WindowSoftInputMode** (`MainActivity.kt`, `SearchFragment.kt`, `QuickSearchFragment.kt`):
   - In `MainActivity.kt:1245`, ensure `SOFT_INPUT_ADJUST_RESIZE` is preserved (`window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)`).
   - In `SearchFragment.kt:136-138` and `QuickSearchFragment.kt:121-123`, preserve `SOFT_INPUT_ADJUST_RESIZE` (`SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE`).
3. **Dynamic FAB Navigation Bar Margins & Navigation Bar Overlap** (`MainActivity.kt`, `fragment_home.xml`, `dimens.xml`):
   - In `MainActivity.kt:1320-1339`, adjust the floating dock calculation and ensure bottom margins for Extended FABs (`home_api_fab`, `home_random`, `download_stream_button`) dynamically accommodate both gesture navigation and 3-button navigation (where `navBarInset` is ~48dp) so FABs are never occluded by the navigation dock.
4. **Portrait Fragment Scroll Bottom Padding** (`HomeFragment.kt`, `SearchFragment.kt`, `LibraryFragment.kt`, `DownloadFragment.kt`, `DownloadQueueFragment.kt`, `DownloadChildFragment.kt`, `SettingsFragment.kt`, `BaseComposeFragment.kt`):
   - Fix the `padBottom = isLandscape()` logic in `fixLayout()` calls so that in portrait orientation, scroll views / recyclerviews have appropriate bottom padding or `clipToPadding = false` with bottom content padding, ensuring the last items in lists are not occluded by the bottom navigation bar.
5. **Toolbar Double Top Padding** (`fragment_download_queue.xml`, `fragment_child_downloads.xml`):
   - In `app/src/main/res/layout/fragment_download_queue.xml:26`, remove redundant `android:paddingTop="@dimen/navbar_height"`.
   - In `app/src/main/res/layout/fragment_child_downloads.xml:78`, remove redundant `android:paddingTop="@dimen/navbar_height"`.

## Mandatory Integrity Warning
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

## Verification Requirements
You MUST run the following build and test commands in offline mode:
- Compile Kotlin: `.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline`
- Unit tests: `.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`
Both commands MUST succeed with 0 errors.

## Output Requirements
Write your detailed changes log to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m1\changes.md` and complete handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m1\handoff.md`.
Notify the orchestrator via send_message when complete.
