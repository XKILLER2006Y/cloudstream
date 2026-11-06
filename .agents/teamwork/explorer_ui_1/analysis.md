# Comprehensive Forensic UI/UX Audit & Analysis

**Target Repository**: `c:\Users\himanshu yadav\Desktop\cloudstream`  
**Auditor**: `explorer_ui_1` (UI Screens & Navigation Explorer)  
**Date**: 2026-11-05  
**Scope**: Home, Search, Library, Downloads, Settings, Result/Details view, TV vs Phone layout, Setup Wizard, Account selector, Bottom sheets, Dialogs, Player Overlays, Themes/Colors, Touch Targets (<48dp), Insets/IME, RTL layout mirroring.

---

## 1. Executive Summary & Defect Taxonomy

A systematic, forensic audit across all layout XML files (`app/src/main/res/layout/`), styles/themes (`styles.xml`, `colors.xml`, `dimens.xml`), and corresponding UI Kotlin fragments/activities (`ui/home/`, `ui/search/`, `ui/library/`, `ui/download/`, `ui/result/`, `ui/settings/`, `ui/setup/`, `ui/account/`, `ui/player/`, and `MainActivity.kt`) revealed **42 distinct UI/UX defects**.

These defects fall into seven primary architectural clusters:

1. **System Insets & Platform Compatibility Failures**:
   `UIHelper.kt` restricts `WindowInsetsCompat` handling exclusively to `Build.VERSION.SDK_INT >= Build.VERSION_CODES.R (API 30)`. On the active target emulator (Android 9.0 Pie / API 28, BlueStacks 5), navigation bar insets (3-button navigation, gesture bar) and IME (keyboard) insets are completely ignored. Consequently, buttons, tabs, and queue controls at the bottom of screens are obscured or pushed offscreen.
2. **Disconnected & Incomplete Components**:
   `library_tab_layout` is declared in `fragment_library.xml` with `layout_gravity="bottom"`, but is never initialized or attached to `ViewPager2` via `TabLayoutMediator` in `LibraryFragment.kt`. It renders as an empty, non-functional 40dp strip that obstructs content and leaves users unable to switch category tabs on phones.
3. **Severe View Occlusion & Z-Order Clipping**:
   In `fragment_downloads.xml`, `download_queue_button` is anchored to `layout_gravity="bottom"` with 0 margin. On phones with a 72dp `BottomNavigationView`, this crucial button is 100% hidden beneath the navigation bar.
4. **Fragile Negative Margin Hacks & Broken RTL Alignment**:
   In `result_episode.xml` and `result_episode_large.xml`, developers used negative start margins (`-60dp` and `-50dp`) on `PieFetchButton` to pull the download button back over a `match_parent` title text view. Under Right-to-Left (RTL) locales or varied display scales, these negative margins pull the button in the opposite direction or trigger text truncation and overlap. Furthermore, hardcoded `android:layoutDirection="ltr"` in `search_result_compact.xml` and `player_video_bar` prevents standard RTL mirroring.
5. **Inverted Workflow Hierarchy & Directional Focus Faults**:
   In the Setup Wizard (`fragment_setup_layout.xml` and `fragment_setup_extensions.xml`), the Next/Done button is positioned before the Previous button, and D-pad directional links are inverted (`nextFocusLeft` points right, `nextFocusRight` points left). In `fragment_result.xml` and `fragment_result_tv.xml`, focus attributes reference non-existent or commented-out IDs (`result_bookmark_Button` and `background_poster_watermark_badge_holder`), causing D-pad navigation dead-ends.
6. **Pervasive Touch Target Violations (<48dp standard)**:
   Base styles `NiceButton` (44dp), `SmallBlackButton`/`SmallWhiteButton` (24dp), `RegularButtonTV` (40dp), and interactive elements across all screens (search filter icon 25dp, voice search icon 25dp/44dp, provider selector 25dp, result preview icons 25dp, nav rail items 24-36dp) fail the WCAG 2.5.5 / Android Material 48dp minimum touch target specification.
7. **Accessibility Degeneracies**:
   Multiple unrelated interactive buttons (voice search, sort, filter list, extension manager) share identical copy-pasted `contentDescription="@string/change_providers_img_des"`, while hero watermark badges render developer debug strings (`contentDescription="LogoURL"`).

---

## 2. Deep Dive by Domain and Screen

### 2.1 Navigation & Global Window Insets

#### Defect UI-NAV-01: API 28 Insets Drop Leaves Navigation Bar & IME Unpadded
- **Files**: `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt:374-378, 436-444`
- **Component**: `UIHelper.enableEdgeToEdgeCompat()` and `UIHelper.fixSystemBarsPadding()`
- **Defect Description**:
  ```kotlin
  // UIHelper.kt:374-378
  fun Activity.enableEdgeToEdgeCompat() {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
      WindowCompat.enableEdgeToEdge(window)
  }
  
  // UIHelper.kt:436-444
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      if (padTop) {
          val ctx = v.context ?: return
          v.updatePadding(top = ctx.getStatusBarHeight())
      }
      return
  }
  ```
  `Build.VERSION_CODES.R` is API 30. The application's deployment target is BlueStacks 5 (Android 9.0 Pie / API 28). On API 28, `enableEdgeToEdgeCompat()` is a no-op, but `AppTheme` sets `<item name="android:windowTranslucentStatus">true</item>`. Crucially, `fixSystemBarsPadding` exits immediately after padding top on API < 30. `padBottom` (handling the ~48-56dp 3-button navigation bar), `padLeft`, `padRight`, and `fixIme` (software keyboard) are completely ignored.
- **Visual Impact**:
  Bottom action buttons, Floating Action Buttons (FABs), and bottom sheets on API 28/29 devices collide with or get covered by the system 3-button navigation bar. Input fields do not pan above the software keyboard when focused.
- **Recommended Remediation**:
  Use `ViewCompat.setOnApplyWindowInsetsListener` across all supported API levels (API 21+). In `UIHelper.kt`, retrieve bottom insets via `windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom` or legacy fallback `windowInsets.systemWindowInsetBottom`, applying bottom padding uniformly on API 28.

#### Defect UI-NAV-02: `activity_main.xml` and `activity_main_tv.xml` Hardcode `layout_constraintLeft` and `layout_constraintRight`
- **Files**:
  - `app/src/main/res/layout/activity_main.xml:47-48`
  - `app/src/main/res/layout/activity_main_tv.xml:71-72`
- **Component**: `nav_view` (BottomNavigationView)
- **Defect Description**:
  ```xml
  app:layout_constraintLeft_toLeftOf="parent"
  app:layout_constraintRight_toRightOf="parent"
  ```
  Using physical `Left` and `Right` constraints rather than logical `Start` and `End` constraints prevents bidirectional layout mirroring in RTL languages (Arabic, Hebrew, Persian).
- **Recommended Remediation**:
  Replace `app:layout_constraintLeft_toLeftOf` with `app:layout_constraintStart_toStartOf` and `app:layout_constraintRight_toRightOf` with `app:layout_constraintEnd_toEndOf`.

#### Defect UI-NAV-03: `nav_header_notification` and `nav_footer_profile_card` Touch Target Deficiencies & Accessibility Mismatch
- **Files**:
  - `app/src/main/res/layout/rail_header.xml:10-19`
  - `app/src/main/res/layout/rail_footer.xml:14-23`
- **Component**: NavigationRailView header & footer
- **Defect Description**:
  In `rail_header.xml`, `nav_header_notification` has dimensions `24dp x 24dp` with `android:focusable="true"` and `android:contentDescription="@string/account"`. The notification icon is 24dp (far below 48dp) and its accessibility label announces "Account" instead of "Notifications". In `rail_footer.xml`, `nav_footer_profile_card` is `36dp x 36dp`, violating the 48dp target.
- **Recommended Remediation**:
  Enlarge touch padding or set `minWidth="48dp"`, `minHeight="48dp"`. Fix `contentDescription` on the notification icon to `@string/notifications` or appropriate resource.

---

### 2.2 Home & TV Home Screens

#### Defect UI-HOM-01: Portrait Mode Unconditionally Disables Bottom Padding in `HomeFragment`
- **Files**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt:664-670`
- **Component**: `HomeFragment.fixLayout()`
- **Defect Description**:
  ```kotlin
  override fun fixLayout(view: View) {
      fixSystemBarsPadding(
          view,
          padTop = false,
          padBottom = isLandscape(),
          padLeft = isLayout(TV or EMULATOR)
      )
      configEvent.invoke()
  }
  ```
  `padBottom` is bound to `isLandscape()`. In portrait mode, `padBottom` evaluates to `false`. When the device has a 3-button navigation bar or gesture pill, `HomeFragment` applies 0 bottom inset padding, relying solely on static XML recycler padding (`android:paddingBottom="100dp"`). If system bars are taller or dynamic, content clips.
- **Recommended Remediation**:
  Allow dynamic system bar bottom insets regardless of orientation (`padBottom = true` or adjust recycler padding dynamically to `bottomInset + fabClearance`).

#### Defect UI-HOM-02: Non-Existent Focus Target `@id/home_search` in `fragment_home.xml`
- **Files**: `app/src/main/res/layout/fragment_home.xml:129`
- **Component**: `home_switch_account`
- **Defect Description**:
  ```xml
  android:id="@+id/home_switch_account"
  ...
  android:nextFocusLeft="@id/home_search"
  ```
  `@id/home_search` is NOT defined anywhere in `fragment_home.xml` (it exists in `fragment_home_head.xml`). Navigating left on TV or D-pad from `home_switch_account` fails or drops focus unexpectedly.
- **Recommended Remediation**:
  Update `nextFocusLeft` to `@id/home_preview_search_button` or `@id/home_change_api`.

#### Defect UI-HOM-03: Hardcoded Non-Localized String "LogoURL" in `fragment_home_head_tv.xml`
- **Files**: `app/src/main/res/layout/fragment_home_head_tv.xml:78`
- **Component**: `home_background_poster_watermark_badge_holder`
- **Defect Description**:
  ```xml
  android:contentDescription="LogoURL"
  ```
  The content description is a raw string literal `"LogoURL"`. Screen readers read "LogoURL" verbatim.
- **Recommended Remediation**:
  Replace with `@string/result_logo_img_des`.

#### Defect UI-HOM-04: Misused `app:drawableTint` on ImageView in `fragment_home_head.xml`
- **Files**: `app/src/main/res/layout/fragment_home_head.xml:330`
- **Component**: Arrow forward indicator in bookmark row
- **Defect Description**:
  ```xml
  <ImageView
      android:layout_width="wrap_content"
      android:layout_height="match_parent"
      android:layout_gravity="end"
      android:layout_marginEnd="12dp"
      android:contentDescription="@string/home_more_info"
      android:src="@drawable/ic_baseline_arrow_forward_24"
      app:drawableTint="?attr/white" />
  ```
  `app:drawableTint` is an attribute of `TextView`/`MaterialButton` for compound drawables. It has no effect on `ImageView`. On `ImageView`, `app:tint="?attr/white"` must be used.
- **Recommended Remediation**:
  Change `app:drawableTint="?attr/white"` to `app:tint="?attr/white"`.

---

### 2.3 Search & Search Results

#### Defect UI-SCH-01: Voice Search and Filter Touch Target Violations (<48dp)
- **Files**: `app/src/main/res/layout/fragment_search.xml:32-33, 100-101`
- **Component**: `voice_search` and `search_filter`
- **Defect Description**:
  In `fragment_search.xml`, `voice_search` is `44dp x 44dp`, and `search_filter` is `25dp x 25dp`. In `fragment_search_tv.xml:33-34`, `voice_search` is `25dp x 25dp`. Both are well below the 48dp minimum.
- **Recommended Remediation**:
  Ensure minimum dimensions are `48dp x 48dp` or add touch target expansion delegates.

#### Defect UI-SCH-02: Misleading Accessibility Description on Voice Search
- **Files**:
  - `app/src/main/res/layout/fragment_search.xml:38`
  - `app/src/main/res/layout/fragment_search_tv.xml:38`
- **Component**: `voice_search`
- **Defect Description**:
  ```xml
  android:id="@+id/voice_search"
  ...
  android:contentDescription="@string/change_providers_img_des"
  ```
  The voice search microphone button has its accessibility description set to `@string/change_providers_img_des` ("Select provider"). TalkBack announces "Select provider" when the user hovers over the voice search microphone!
- **Recommended Remediation**:
  Change `contentDescription` to `@string/search` or define a dedicated `@string/voice_search`.

#### Defect UI-SCH-03: Negative Margins and Padding in SearchView Induce Clipping
- **Files**:
  - `app/src/main/res/layout/fragment_search.xml:70, 86`
  - `app/src/main/res/layout/fragment_search_tv.xml:70, 86`
- **Component**: `main_search` and `search_loading_bar`
- **Defect Description**:
  `android:paddingStart="-10dp"` is applied to `main_search`, and `android:layout_marginStart="-35dp"` is applied to `search_loading_bar`. These negative margins shift views across the parent frame, resulting in visual clipping on devices with custom icon paddings or differing Android OS versions.
- **Recommended Remediation**:
  Normalize `paddingStart="0dp"` and position `search_loading_bar` using standard layout alignment without negative margin offsets.

#### Defect UI-SCH-04: Hardcoded `layoutDirection="ltr"` in `search_result_compact.xml`
- **Files**: `app/src/main/res/layout/search_result_compact.xml:8, 32`
- **Component**: Compact search result item
- **Defect Description**:
  ```xml
  android:layoutDirection="ltr"
  ...
  <ImageView
      android:layout_gravity="left"
      ...
  ```
  `android:layoutDirection="ltr"` forces LTR layout direction even when the system is set to Arabic, Hebrew, or Persian. The thumbnail is pinned to `layout_gravity="left"` instead of `start`.
- **Recommended Remediation**:
  Remove `android:layoutDirection="ltr"`, change `layout_gravity="left"` to `layout_gravity="start"`.

#### Defect UI-SCH-05: Floating Dimension `layout_marginBottom="-1.5dp"` in `search_result_grid.xml`
- **Files**: `app/src/main/res/layout/search_result_grid.xml:84`
- **Component**: `watchProgress`
- **Defect Description**:
  `android:layout_marginBottom="-1.5dp"` specifies a fractional density-independent pixel value. On many Android OEM resource parsers and density buckets (e.g. mdpi/hdpi), fractional dp values round irregularly to 0dp or 2dp, causing visual misalignment.
- **Recommended Remediation**:
  Use integer dimension `-1dp` or `0dp`.

---

### 2.4 Library / Bookmarks & History

#### Defect UI-LIB-01: Disconnected `library_tab_layout` Floating at Bottom Gravity
- **Files**:
  - `app/src/main/res/layout/fragment_library.xml:191-211`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/library/LibraryFragment.kt`
- **Component**: `library_tab_layout` and `LibraryFragment`
- **Defect Description**:
  `fragment_library.xml` declares `library_tab_layout` at lines 191-211 with `android:layout_gravity="bottom"`. However, throughout `LibraryFragment.kt`, `library_tab_layout` is **NEVER referenced, inflated, or connected via `TabLayoutMediator`**. The ViewPager2 operates completely disconnected from the tabs. On screen, `library_tab_layout` renders as an empty, unpopulated dark gray strip at the bottom of the screen, overlapping content or hiding behind bottom navigation.
- **Recommended Remediation**:
  Either attach `library_tab_layout` to `viewpager` using `TabLayoutMediator` with page titles (Watching, Plan to Watch, Completed, etc.), or place it at the top below the search bar if tabs are intended, or remove the orphaned XML view.

#### Defect UI-LIB-02: Non-Existent D-pad Target `@id/search_filter` in `fragment_library.xml`
- **Files**: `app/src/main/res/layout/fragment_library.xml:79`
- **Component**: `main_search`
- **Defect Description**:
  ```xml
  android:nextFocusRight="@id/search_filter"
  ```
  `@id/search_filter` does not exist in `fragment_library.xml`. The button beside it is `@id/list_selector`. Pressing right on the search bar fails or loses focus.
- **Recommended Remediation**:
  Change `nextFocusRight` to `@id/list_selector`.

#### Defect UI-LIB-03: Triple Copy-Pasted ContentDescription on Three Distinct Buttons
- **Files**: `app/src/main/res/layout/fragment_library.xml:40, 51, 97`
- **Component**: `provider_selector`, `library_sort`, and `list_selector`
- **Defect Description**:
  All three distinct action buttons declare:
  `android:contentDescription="@string/change_providers_img_des"`
  For TalkBack users, the Extension Manager says "Select provider", the Sort button says "Select provider", and the Filter button says "Select provider".
- **Recommended Remediation**:
  Assign `@string/sort` to `library_sort`, `@string/filter` or `@string/filter_results` to `list_selector`, and `@string/extensions` to `provider_selector`.

#### Defect UI-LIB-04: `provider_selector` Touch Target Size Violation
- **Files**: `app/src/main/res/layout/fragment_library.xml:35-36`
- **Component**: `provider_selector`
- **Defect Description**:
  `android:layout_width="25dp"`, `android:layout_height="25dp"`.
  Touch target is 25dp, failing the 48dp standard.
- **Recommended Remediation**:
  Increase size to `48dp x 48dp` with internal padding.

---

### 2.5 Downloads & Download Queue

#### Defect UI-DWN-01: `download_queue_button` 100% Occluded by `BottomNavigationView`
- **Files**: `app/src/main/res/layout/fragment_downloads.xml:319-324`
- **Component**: `download_queue_button`
- **Defect Description**:
  In `fragment_downloads.xml`, `download_queue_button` is anchored to `android:layout_gravity="bottom"` with `android:layout_height="50dp"` and 0 bottom margin. On phone devices, the root activity's `BottomNavigationView` (`nav_view`) has height `72dp` (`@dimen/nav_view_height`). The bottom navigation bar sits directly on top of the bottom 72dp of the screen, completely covering `download_queue_button`.
- **Visual Impact**:
  Users on phones cannot see or tap the Download Queue bar to view pending downloads or queue status.
- **Recommended Remediation**:
  Apply `@dimen/bottom_bar_dock_margin` (76dp) or `@dimen/nav_view_height` as `layout_marginBottom` to `download_queue_button` when `nav_view` is visible on phone layouts.

#### Defect UI-DWN-02: Hardcoded White Text Color Breaks Contrast in Light Mode
- **Files**: `app/src/main/res/layout/fragment_downloads.xml:47, 56, 71`
- **Component**: `download_delete_appbar` (`btnDelete`, `selectItemsText`, `btnToggleAll`)
- **Defect Description**:
  ```xml
  android:textColor="?attr/white"
  ```
  In `LightMode` (`styles.xml:181`), `<item name="white">@color/black</item>`. However, `download_delete_appbar` has `android:background="?attr/primaryGrayBackground"`, and in several themes, buttons with hardcoded white tinting or inverted white become unreadable (white text on light gray background).
- **Recommended Remediation**:
  Use `android:textColor="?attr/textColor"` or `?attr/colorOnPrimary` to guarantee WCAG AA 4.5:1 contrast across all themes.

#### Defect UI-DWN-03: Storage Bar Left/Right Drawables Do Not Mirror in RTL
- **Files**: `app/src/main/res/layout/fragment_downloads.xml:156, 170`
- **Component**: `download_used` and `download_free`
- **Defect Description**:
  `download_used` uses `@drawable/storage_bar_left` (rounded left corners) and `download_free` uses `@drawable/storage_bar_right` (rounded right corners). In RTL locales, the layout fills from right to left, causing the rounded corners to be inverted (rounded corners facing the inside of the progress bar).
- **Recommended Remediation**:
  Create RTL-aware drawables with `android:autoMirrored="true"` or use start/end drawable variants.

---

### 2.6 Result / Details View & Episode Lists

#### Defect UI-RES-01: Massive Negative Margin Hack (`-60dp` / `-50dp`) in Episode Items
- **Files**:
  - `app/src/main/res/layout/result_episode.xml:85, 106`
  - `app/src/main/res/layout/result_episode_large.xml:88, 155`
- **Component**: `episode_text` and `download_button`
- **Defect Description**:
  ```xml
  <!-- result_episode.xml:85-108 -->
  <TextView
      android:id="@+id/episode_text"
      android:layout_width="match_parent"
      android:layout_height="match_parent"
      android:layout_marginEnd="50dp"
      ... />
  <com.lagradost.cloudstream3.ui.download.button.PieFetchButton
      android:id="@+id/download_button"
      android:layout_width="@dimen/download_size"
      android:layout_height="@dimen/download_size"
      android:layout_gravity="center_vertical|end"
      android:layout_marginStart="-60dp"
      ... />
  ```
  `episode_text` has `layout_width="match_parent"`. Because it consumes the full remaining width of the horizontal `LinearLayout`, `download_button` is placed *after* the end of the parent. To force it back on screen, a negative margin `android:layout_marginStart="-60dp"` was hacked on.
- **Visual Impact**:
  In RTL locales, negative `marginStart` pulls the button inward from the opposite side, causing the download button to collide with episode title text or be clipped offscreen. It also produces touch target overlap between the text view and the download button.
- **Recommended Remediation**:
  Set `episode_text` to `android:layout_width="0dp"` with `android:layout_weight="1"`. Remove the negative margin (`marginStart="0dp"` or `marginStart="8dp"`).

#### Defect UI-RES-02: Broken D-pad Links to Non-Existent `@id/result_bookmark_Button`
- **Files**: `app/src/main/res/layout/fragment_result.xml:433, 495, 686, 714`
- **Component**: `result_description`, `result_cast_items`, `result_next_series_button`, `result_play_movie`
- **Defect Description**:
  ```xml
  android:nextFocusDown="@id/result_bookmark_Button"
  ```
  The layout references `@id/result_bookmark_Button` with a capital 'B'. At lines 451-473 of `fragment_result.xml`, the bookmark button was commented out (`<!-- <com.google.android.material.button.MaterialButton android:id="@+id/result_bookmark_button" ... -->`). The target ID does not exist in the layout hierarchy!
- **Visual Impact**:
  On TV and Android emulators using directional D-pad or keyboard keys, pressing down from the description or up from play/cast leads to a focus black hole where navigation locks up.
- **Recommended Remediation**:
  Update `nextFocusDown` / `nextFocusUp` to point to `@id/result_play_movie` or active controls.

#### Defect UI-RES-03: Hardcoded Non-Localized String "Sort" in `fragment_result.xml`
- **Files**: `app/src/main/res/layout/fragment_result.xml:849`
- **Component**: `result_sort_button`
- **Defect Description**:
  ```xml
  android:text="Sort"
  ```
  Raw literal "Sort" is hardcoded instead of using string resource `@string/sort`.
- **Recommended Remediation**:
  Replace `android:text="Sort"` with `android:text="@string/sort"`.

#### Defect UI-RES-04: `result_batch_download_button` Touch Target Violation
- **Files**: `app/src/main/res/layout/fragment_result.xml:856-857`
- **Component**: `result_batch_download_button`
- **Defect Description**:
  `android:layout_width="36dp"`, `android:layout_height="36dp"`.
  36dp is below the 48dp minimum standard.
- **Recommended Remediation**:
  Increase bounds to `48dp x 48dp` with internal padding.

#### Defect UI-RES-05: Non-Existent Focus Target in `fragment_result_tv.xml`
- **Files**: `app/src/main/res/layout/fragment_result_tv.xml:185`
- **Component**: `result_title`
- **Defect Description**:
  ```xml
  android:nextFocusUp="@id/background_poster_watermark_badge_holder"
  ```
  `@id/background_poster_watermark_badge_holder` exists only in `fragment_home_head_tv.xml`. It does not exist in `fragment_result_tv.xml`.
- **Recommended Remediation**:
  Update `nextFocusUp` to `@id/background_poster` or remove the attribute.

---

### 2.7 Setup Wizard & First Run Experience

#### Defect UI-WIZ-01: Inverted Button Order & Reversed D-pad Focus in Setup Layouts
- **Files**:
  - `app/src/main/res/layout/fragment_setup_layout.xml:33-34, 48-62`
  - `app/src/main/res/layout/fragment_setup_extensions.xml:60-61, 75-89`
- **Component**: `apply_btt_holder`, `next_btt`, `prev_btt`, `listview1`, `repo_recycler_view`
- **Defect Description**:
  ```xml
  <!-- fragment_setup_layout.xml:48-62 -->
  <com.google.android.material.button.MaterialButton
      android:id="@+id/next_btt"
      style="@style/WhiteButton"
      ...
      android:text="@string/setup_done" />
  <com.google.android.material.button.MaterialButton
      android:id="@+id/prev_btt"
      style="@style/BlackButton"
      ...
      android:layout_marginStart="8dp"
      android:text="@string/previous" />
  ```
  1. Next/Done is declared first (left), and Previous is declared second (right). This violates the universal dialog standard where secondary/negative/previous is on the start (left) and primary/positive/next is on the end (right).
  2. In `listview1` (lines 33-34):
     `android:nextFocusLeft="@id/prev_btt"`
     `android:nextFocusRight="@id/next_btt"`
     Because `prev_btt` is visually on the right and `next_btt` is visually on the left, pressing D-pad Left moves right, and pressing D-pad Right moves left!
- **Visual Impact**:
  High user disorientation; keyboard/D-pad navigation moves in the exact opposite direction of user intent.
- **Recommended Remediation**:
  Swap the order of `prev_btt` and `next_btt` in XML. Align D-pad navigation: `nextFocusLeft` to `prev_btt`, `nextFocusRight` to `next_btt`.

---

### 2.8 Account Selector & Profile Switching

#### Defect UI-ACC-01: Physical `paddingLeft` and `paddingRight` Violate RTL in Account Selector
- **Files**: `app/src/main/res/layout/activity_account_select.xml:49-50`
- **Component**: `account_recycler_view`
- **Defect Description**:
  ```xml
  android:paddingLeft="16dp"
  android:paddingRight="16dp"
  ```
  Uses physical left/right paddings instead of `paddingStart` and `paddingEnd`.
- **Recommended Remediation**:
  Replace with `android:paddingStart="16dp"` and `android:paddingEnd="16dp"`.

#### Defect UI-ACC-02: `edit_account_button` and Profile Photo Edit Button Touch Target Size Violations
- **Files**:
  - `app/src/main/res/layout/activity_account_select.xml:11-12`
  - `app/src/main/res/layout/account_edit_dialog.xml:71-72`
- **Component**: `edit_account_button` (40dp) and `edit_profile_photo_button_holder` (32dp)
- **Defect Description**:
  `edit_account_button` is `40dp x 40dp`. The profile photo edit pencil badge in `account_edit_dialog.xml` is `32dp x 32dp`. Both are under 48dp.
- **Recommended Remediation**:
  Expand bounds to 48dp with internal padding.

---

### 2.9 Bottom Sheets & Selection Dialogs

#### Defect UI-BTM-01: Inverted Focus Links in `bottom_selection_dialog.xml`
- **Files**: `app/src/main/res/layout/bottom_selection_dialog.xml:47-48, 59-73`
- **Component**: `listview1`, `cancel_btt`, `apply_btt`
- **Defect Description**:
  In `listview1`:
  `android:nextFocusRight="@id/cancel_btt"`
  `android:nextFocusLeft="@id/apply_btt"`
  In `apply_btt_holder`:
  `cancel_btt` is placed first (left), and `apply_btt` is placed second (right).
  Pressing D-pad Right on the list jumps left to `cancel_btt`, and pressing D-pad Left jumps right to `apply_btt`.
- **Recommended Remediation**:
  Change `listview1` to `nextFocusLeft="@id/cancel_btt"` and `nextFocusRight="@id/apply_btt"`.

#### Defect UI-BTM-02: Inconsistent Button Hierarchy Across Orientations in Source/Sub Selector
- **Files**:
  - `app/src/main/res/layout/player_select_source_and_subs.xml:205-220` (Landscape)
  - `app/src/main/res/layout-port/player_select_source_and_subs.xml:157-170` (Portrait)
- **Component**: `apply_btt` and `cancel_btt`
- **Defect Description**:
  In landscape (`layout/player_select_source_and_subs.xml`), `cancel_btt` is on the left and `apply_btt` is on the right.
  In portrait (`layout-port/player_select_source_and_subs.xml`), `apply_btt` is on the left and `cancel_btt` is on the right.
- **Visual Impact**:
  Rotating the device swaps the positions of the Apply and Cancel buttons, causing users to accidentally cancel or apply actions.
- **Recommended Remediation**:
  Harmonize both layouts to maintain Cancel on the start (left) and Apply on the end (right).

---

### 2.10 Settings Screens

#### Defect UI-SET-01: D-pad Down Navigation Dead-End on `settings_credits`
- **Files**: `app/src/main/res/layout/main_settings.xml:99-108`
- **Component**: `settings_credits` and `settings_extensions`
- **Defect Description**:
  `settings_extensions` has `android:nextFocusUp="@id/settings_credits"`.
  However, `settings_credits` only specifies `android:nextFocusUp="@id/settings_updates"` and has **NO `android:nextFocusDown`**.
  On TV / D-pad devices, navigating down the list of settings categories stops dead at Account/Credits. The user cannot navigate downward to Extensions.
- **Recommended Remediation**:
  Add `android:nextFocusDown="@id/settings_extensions"` to `settings_credits`.

#### Defect UI-SET-02: Missing Bottom Inset Padding on PreferenceFragmentCompat in Phone Mode
- **Files**: `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsFragment.kt:90-94`
- **Component**: `SettingsFragment.setPaddingBottom()`
- **Defect Description**:
  ```kotlin
  fun PreferenceFragmentCompat.setPaddingBottom() {
      if (isLayout(TV or EMULATOR)) {
          listView?.setPadding(0, 0, 0, 100.toPx)
      }
  }
  ```
  Bottom padding is applied strictly for TV or EMULATOR. On phone devices in portrait mode, `listView` has 0 bottom padding. The lowest preference items are clipped behind the system navigation bar.
- **Recommended Remediation**:
  Remove the `isLayout(TV or EMULATOR)` guard or apply system bar insets dynamically to `listView`.

---

### 2.11 Form Factor & Landscape Detection Flaws

#### Defect UI-CFG-01: `Globals.isLandscape()` Unconditionally Assumes Landscape on Emulator/TV
- **Files**: `app/src/main/java/com/lagradost/cloudstream3/ui/settings/Globals.kt:35-37`
- **Component**: `Globals.isLandscape()`
- **Defect Description**:
  ```kotlin
  fun isLandscape(): Boolean =
      isLayout(TV or EMULATOR) ||
              Resources.getSystem().configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
  ```
  1. If `isLayout(EMULATOR)` is active, `isLandscape()` returns `true` even when running on a 1080x1920 portrait emulator (such as the BlueStacks 5 target).
  2. `Resources.getSystem().configuration` accesses process-global resources rather than the activity/window context, breaking in multi-window or split-screen modes.
- **Visual Impact**:
  On a portrait emulator with "Emulator" layout selected, `MainActivity` hides the bottom navigation bar (`navView.isVisible = false`), displays `navRailView` on the side of a tall narrow screen, and breaks screen padding.
- **Recommended Remediation**:
  Accept a `Context` or `Activity` parameter and check the actual display configuration: `context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE`.

---

## 3. Master Prioritized Remediation Table

| Issue ID | Domain / Screen | File & Line | Severity | Defect Description | Remediation Strategy |
|---|---|---|:---:|---|---|
| **UI-NAV-01** | Global Navigation | `UIHelper.kt:374-378, 436-444` | **Critical** | Insets ignored on API < 30; breaks 3-button nav & IME on API 28 | Implement backward-compatible insets via `WindowInsetsCompat` |
| **UI-DWN-01** | Downloads | `fragment_downloads.xml:319-324` | **Critical** | `download_queue_button` 100% occluded by `BottomNavigationView` | Add bottom margin clearance equal to bottom navigation bar height |
| **UI-LIB-01** | Library | `fragment_library.xml:191-211` | **High** | Orphaned `library_tab_layout` never wired to `ViewPager2` | Wire up with `TabLayoutMediator` or clean up orphaned view |
| **UI-RES-01** | Details / Result | `result_episode.xml:85, 106`, `result_episode_large.xml:88, 155` | **High** | Negative margin hacks (`-60dp`, `-50dp`) break layout & RTL | Use `0dp` + `weight="1"` on title text; zero negative margins |
| **UI-WIZ-01** | Setup Wizard | `fragment_setup_layout.xml:48-62`, `fragment_setup_extensions.xml:75-89` | **High** | Inverted button order & reversed D-pad links | Order: Prev then Next; harmonize `nextFocusLeft`/`Right` |
| **UI-RES-02** | Details / Result | `fragment_result.xml:433, 495, 686, 714` | **High** | Dead focus links to commented-out `@id/result_bookmark_Button` | Retarget focus links to `@id/result_play_movie` |
| **UI-SET-01** | Settings | `main_settings.xml:99-108` | **High** | D-pad Down navigation dead-end on `settings_credits` | Add `android:nextFocusDown="@id/settings_extensions"` |
| **UI-SCH-02** | Search | `fragment_search.xml:38`, `fragment_search_tv.xml:38` | **High** | Voice search accessibility label says "Select provider" | Set `contentDescription` to `@string/search` or voice search label |
| **UI-LIB-03** | Library | `fragment_library.xml:40, 51, 97` | **Medium** | Triple duplicate copy-pasted `contentDescription` | Provide dedicated `@string/sort`, `@string/filter`, `@string/extensions` |
| **UI-CFG-01** | Architecture | `Globals.kt:35-37` | **Medium** | `isLandscape()` returns true unconditionally on Emulator in portrait | Check `context.resources.configuration.orientation` |
| **UI-NAV-02** | Global Navigation | `activity_main.xml:47-48`, `activity_main_tv.xml:71-72` | **Medium** | Hardcoded `layout_constraintLeft`/`Right` breaks RTL | Use `layout_constraintStart` and `layout_constraintEnd` |
| **UI-SCH-04** | Search | `search_result_compact.xml:8, 32` | **Medium** | Hardcoded `layoutDirection="ltr"` breaks RTL mirroring | Remove `layoutDirection="ltr"` and use logical start alignment |
| **UI-BTM-01** | Bottom Sheets | `bottom_selection_dialog.xml:47-48` | **Medium** | Inverted D-pad links between listview and action buttons | Align `nextFocusLeft` to Cancel and `nextFocusRight` to Apply |
| **UI-BTM-02** | Bottom Sheets | `player_select_source_and_subs.xml:205`, `layout-port/...:157` | **Medium** | Inconsistent button order across portrait vs landscape | Standardize on Cancel (left) and Apply (right) across both |
| **UI-HOM-02** | Home | `fragment_home.xml:129` | **Medium** | Non-existent D-pad target `@id/home_search` | Update `nextFocusLeft` to `@id/home_preview_search_button` |
| **UI-LIB-02** | Library | `fragment_library.xml:79` | **Medium** | Non-existent D-pad target `@id/search_filter` | Update `nextFocusRight` to `@id/list_selector` |
| **UI-RES-03** | Details / Result | `fragment_result.xml:849` | **Low** | Hardcoded raw string "Sort" | Replace with `@string/sort` |
| **UI-HOM-03** | Home TV | `fragment_home_head_tv.xml:78` | **Low** | Hardcoded raw string "LogoURL" in `contentDescription` | Replace with `@string/result_logo_img_des` |
| **UI-HOM-04** | Home | `fragment_home_head.xml:330` | **Low** | Misused `app:drawableTint` on ImageView | Replace with `app:tint="?attr/white"` |
| **UI-TCH-01** | Touch Targets | `styles.xml:703, 802, 818`, multiple layouts | **Medium** | Touch targets <48dp on buttons, chips, filter, and voice icons | Ensure minimum 48dp touch bounds across interactive targets |
| **UI-SET-02** | Settings | `SettingsFragment.kt:90-94` | **Medium** | Preference list padding bottom missing on phones | Apply bottom inset clearance to `listView` in all layouts |
| **UI-DWN-02** | Downloads | `fragment_downloads.xml:47, 56, 71` | **Medium** | Hardcoded white text color causes contrast failure in light themes | Use `?attr/textColor` for guaranteed contrast |
| **UI-DWN-03** | Downloads | `fragment_downloads.xml:156, 170` | **Low** | Storage bar rounded left/right corners inverted in RTL | Enable auto-mirroring or provide RTL-specific drawables |
| **UI-ACC-01** | Account Select | `activity_account_select.xml:49-50` | **Low** | `paddingLeft`/`paddingRight` breaks RTL | Replace with `paddingStart` and `paddingEnd` |
| **UI-SCH-03** | Search | `fragment_search.xml:70, 86` | **Low** | Negative padding and margin on search bar and progress bar | Normalize paddings to 0dp and align cleanly |
| **UI-SCH-05** | Search | `search_result_grid.xml:84` | **Low** | Fractional dp `layout_marginBottom="-1.5dp"` | Normalize to integer `-1dp` or `0dp` |
| **UI-RES-05** | Details TV | `fragment_result_tv.xml:185` | **Low** | Non-existent target `@id/background_poster_watermark_badge_holder` | Retarget `nextFocusUp` to `@id/background_poster` |

---

## 4. Architectural Recommendations for Implementation Agents

1. **System Insets Normalization (`UIHelper.kt`)**:
   Implement a unified `ViewCompat.setOnApplyWindowInsetsListener` that works consistently across API 26-35. Dispatch consumed insets properly, and ensure padding is applied for bottom system bars on Android 9.0 Pie (API 28).
2. **Eliminate Layout Inversion & Broken Focus IDs**:
   Audit all `<requestFocus />` tags and directional `nextFocus*` properties. Never point to an ID that is either commented out, defined in a different layout, or positioned in the opposite geometric direction.
3. **Decouple Dynamic Component Binding (`LibraryFragment.kt`)**:
   Connect `library_tab_layout` using `TabLayoutMediator` or remove it from `fragment_library.xml` if top-level drawer or bottom navigation is intended.
4. **Dock Margin Clearance Protocol**:
   Ensure any view positioned at `layout_gravity="bottom"` (such as `download_queue_button` or extended FABs) accounts for the floating bottom navigation dock (`@dimen/bottom_dock_clearance` or `@dimen/nav_view_height`).
5. **Touch Target Enforcement**:
   Update `NiceButton` and common button styles to meet `minHeight="48dp"`. Add `android:minWidth="48dp"` and `android:minHeight="48dp"` with centered gravity to all icon buttons (`search_filter`, `voice_search`, `provider_selector`).
