# Comprehensive Code Review & Adversarial Audit Report: TV Navigation, Memory Leaks, Media Player, and Security/Network Findings

**Reviewer**: 29exop (Android UI, TV Navigation, and Security Code Reviewer & Critic)  
**State Directory**: `.agents/teamwork/reviewer_issues_2/`  
**Target Document**: `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`  
**Upstream Inputs**:
- `ORIGINAL_REQUEST.md`
- `explorer_audit_app_ui/report.md`
- `explorer_audit_app_core/report.md`
- `explorer_audit_lib_shared/report.md`  
**Date**: November 11, 2026  
**Verdict**: **REQUEST_CHANGES**

---

## 1. Executive Summary & Verdict

A rigorous, line-by-line verification and adversarial stress-test of twenty-eight (28) core issues cataloged in `ISSUES.md` was conducted across four major domains:
1. **TV D-Pad Focus Traps** (`ISSUE-NAV-01` through `ISSUE-NAV-06`)
2. **UI Lifecycle & Static Memory Leaks** (`ISSUE-MEM-01` through `ISSUE-MEM-06`)
3. **Media Playback, ExoPlayer & Audio Focus** (`ISSUE-PLY-01` through `ISSUE-PLY-06`)
4. **Security & Network Vulnerabilities** (`ISSUE-SEC-18`..`22`, `ISSUE-NET-01`..`05`)

While the vast majority of the core defects represent genuine, reproducible architectural and runtime flaws, the audit uncovered **evidence of fabricated/rewritten verbatim code snippets, inverted repository precedence assertions, out-of-bounds line citations, and missed leak call sites**. Under strict review rules, these inaccuracies constitute integrity violations and factual distortions that must be remediated in `ISSUES.md` prior to sign-off.

### Verdict Rationale
**VERDICT: REQUEST_CHANGES**
- **CRITICAL [INTEGRITY VIOLATION]**: `ISSUE-NAV-03` quotes a fabricated 8-line code block for `CommonActivity.kt:294-297` that does not exist anywhere in the codebase. The real logic sits at lines 472-475 with different method signatures and variables.
- **CRITICAL [INTEGRITY VIOLATION / FACTUAL DISTORTION]**: `ISSUE-SEC-20` falsely claims that `mavenLocal()` precedes `mavenCentral()` in `settings.gradle.kts`, fabricating a reversed repository declaration block in the report. In actual source code, `mavenCentral()` precedes `mavenLocal()`.
- **MAJOR [OUT-OF-BOUNDS CITATION]**: `ISSUE-PLY-05` cites `BaseFetchButton.kt:324-330`, but `BaseFetchButton.kt` contains only 221 total lines.
- **MAJOR [INCOMPLETE COVERAGE]**: `ISSUE-MEM-01` documents `AccountSelectActivity.kt`, but completely misses the identical static memory leak vector in `SettingsAccount.kt:455-463` where `authCallback = this` leaks the settings fragment permanently.

---

## 2. Findings Matrix

| Finding ID | Severity | Tag | File Location | Summary |
|---|---|---|---|---|
| **FINDING-01** | **Critical** | `INTEGRITY VIOLATION` | `ISSUES.md:1338, 1356-1364`<br>`CommonActivity.kt:294-297` | Fabricated code snippet and incorrect line numbers for `CommonActivity.kt` in `ISSUE-NAV-03`. |
| **FINDING-02** | **Critical** | `INTEGRITY VIOLATION` | `ISSUES.md:1785, 1793-1796`<br>`settings.gradle.kts:14-16` | Falsified repository ordering in `ISSUE-SEC-20` claiming `mavenLocal()` precedes `mavenCentral()`. |
| **FINDING-03** | **Major** | `INACCURATE CITATION` | `ISSUES.md:2900`<br>`BaseFetchButton.kt` | Citation of lines 324-330 in a 221-line file in `ISSUE-PLY-05`. |
| **FINDING-04** | **Major** | `COVERAGE GAP` | `app/src/main/java/.../SettingsAccount.kt:455-463` | Missed static leak in `SettingsAccount.kt` binding `authCallback = this` to singleton `BiometricAuthenticator`. |
| **FINDING-05** | **Minor** | `SPECIFICATION CORRECTION` | Dispatch Prompt / `ISSUES.md` | Non-existent layout names `fragment_setup.xml` and `fragment_settings_player.xml` referenced instead of `res/xml/settings_player.xml` and `fragment_setup_*.xml`. |

---

## 3. Detailed Audit & Verification by Domain

### Domain 1: TV D-Pad Focus Traps (`ISSUE-NAV-01` – `ISSUE-NAV-06`)

#### [ISSUE-NAV-01] Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt:107`
- **Target Layout**: `app/src/main/res/layout/fragment_home_head_tv.xml`
- **Direct Source Verification**:
  In `HomeParentItemAdapter.kt:106-110`:
  ```kotlin
  val upId = if (isLayout(TV)) {
      if (position == 0) R.id.tvtypes_chips else null
  } else { ... }
  ```
  Layout analysis across the entire project confirmed that `R.id.tvtypes_chips` exists in `fragment_extensions.xml`, `fragment_plugins.xml`, `fragment_search.xml`, `fragment_search_tv.xml`, and `tvtypes_chips_scroll.xml`, but **does NOT exist in `fragment_home_head_tv.xml`**.
  In `CommonActivity.kt:460-465`:
  ```kotlin
  var next = when (root) {
      is Activity -> root.findViewById(nextId)
      is View -> root.rootView.findViewById<View?>(nextId)
      else -> null
  } ?: return null
  ```
  `findViewById(R.id.tvtypes_chips)` returns `null`. Focus cannot navigate upward from row 0 of the home page.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NAV-02] Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty
- **File**: `app/src/main/res/layout/fragment_home_head_tv.xml:48`
- **Related Logic**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt:700-720`, `CommonActivity.kt:468-482`
- **Direct Source Verification**:
  In `fragment_home_head_tv.xml:47-49`:
  ```xml
  <androidx.cardview.widget.CardView
      android:id="@+id/home_preview_info_btt"
      android:nextFocusDown="@id/home_watch_child_recyclerview" ... />
  ```
  When watch history is empty, `home_watch_holder` has `visibility="gone"`. In `CommonActivity.continueGetNextFocus()`, `shown = next.hasContent()` evaluates to `false`, causing recursive search via `next.nextFocusDownId`. The chain traverses to `home_type_holder` (`home_bookmarked_holder`), which is ALSO `gone` when bookmarks are empty. The focus chain breaks, trapping focus on `home_preview_info_btt`.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NAV-03] Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty
- **File**: `app/src/main/res/layout/fragment_downloads.xml:303-325`
- **Code Logic**: `CommonActivity.kt:472-475` (misquoted in ISSUES.md as `CommonActivity.kt:294-297`)
- **Direct Source Verification**:
  In `fragment_downloads.xml:303-325`:
  ```xml
  <androidx.recyclerview.widget.RecyclerView
      android:id="@+id/download_list"
      android:descendantFocusability="afterDescendants"
      android:nextFocusDown="@id/download_queue_button"
      android:tag="@string/tv_no_focus_tag" />

  <LinearLayout
      android:id="@+id/download_queue_button"
      android:focusable="true"
      android:nextFocusUp="@id/download_list" />
  ```
  In `CommonActivity.kt:472-475`:
  ```kotlin
  val hasChildrenThatWantsFocus = (next as? ViewGroup)?.let { parent ->
      parent.descendantFocusability == ViewGroup.FOCUS_AFTER_DESCENDANTS && parent.isNotEmpty()
  } ?: false
  if (!next.isFocusable && shown && !hasChildrenThatWantsFocus) return null
  ```
  When `download_list` is empty, `parent.isNotEmpty()` is `false`. Because `download_list` itself is not focusable, `!next.isFocusable && shown && !hasChildrenThatWantsFocus` evaluates to `true`, and `continueGetNextFocus` returns `null`. Pressing `DPAD_UP` from `download_queue_button` returns `null`, permanently trapping focus.
- **Defect Validity**: The defect is **REAL and CRITICAL**.
- **Discrepancy / Integrity Finding**:
  In `ISSUES.md:1338`, the file citation states: `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:294-297`.
  In `CommonActivity.kt:294-297`, the actual code is:
  ```kotlin
  requestPermissionLauncher.launchSafe(
      Manifest.permission.POST_NOTIFICATIONS
  )
  ```
  And in `ISSUES.md:1356-1364`, the snippet presented is:
  ```kotlin
  // CommonActivity.kt:294-297
  if (target.tag == tvNoFocusTag) {
      if (target is ViewGroup && target.isNotEmpty()) {
          target.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
          val child = target.getChildAt(0)
          return getNextFocus(direction, child) ?: child
      }
      return null
  }
  ```
  This code does **not exist** anywhere in `CommonActivity.kt`. The real logic is at lines 472-475.
- **Verification Status**: **DEFECT REAL / CITATION FABRICATED (REQUEST_CHANGES)**

---

#### [ISSUE-NAV-04] Android TV D-Pad Focus Trap in Search Fragment on Empty Search History
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt:183-207, 513`
- **Direct Source Verification**:
  In `SearchFragment.kt:192-205`:
  ```kotlin
  val targetDownId = when {
      hasSuggestions -> R.id.search_suggestions_recycler
      isQueryBlank -> R.id.search_history_recycler
      isAdvanced -> R.id.search_master_recycler
      else -> R.id.search_autofit_results
  }
  ...
  for ((button, _) in pairList) {
      button?.nextFocusDownId = targetDownId
  }
  ```
  When search query is blank and history is empty, `targetDownId` points to `search_history_recycler`. At line 513, `searchHistoryRecycler.isVisible = showHistory` is `true`, but the recycler has 0 items. Under `CommonActivity.kt:473`, `parent.isNotEmpty()` is `false`, returning `null` and trapping focus on filter chips.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NAV-05] LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/LinearListLayout.kt:190-195`
- **Direct Source Verification**:
  ```kotlin
  } else {
      getViewFromPos(lookFor) ?: run {
          scrollToPosition(lookFor)
          null
      }
  }
  ```
  In `LinearListLayout.onInterceptFocusSearch()`, when navigating to an unattached/off-screen view (`lookFor`), `getViewFromPos` returns `null`. The layout manager triggers asynchronous `scrollToPosition(lookFor)` and immediately returns `null`. This causes Android's focus engine to search outside the RecyclerView, jumping focus to top action buttons or banner views before the item scrolls into view.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NAV-06] LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views
- **File**: `app/src/main/java/com/lagradost/cloudstream3/widget/LinearRecycleViewLayoutManager.kt:13-24`
- **Direct Source Verification**:
  ```kotlin
  override fun onInterceptFocusSearch(focused: View, direction: Int): View? {
      return try {
          val position = getPosition(focused)
          val count = itemCount
  ```
  Per Android SDK contract, `RecyclerView.LayoutManager.getPosition(View)` requires `focused` to be an immediate child of the RecyclerView. When the focused view is a nested child inside an item holder (e.g. checkbox, button, text view), `getPosition(focused)` returns `RecyclerView.NO_POSITION` (`-1`). Consequently, boundary checks `position == count - 1` and `position == 0` evaluate to `false`, completely breaking custom `nextFocusDown` and `nextFocusUp` edge traversal.
- **Verification Status**: **PASS (VERIFIED)**

---

### Domain 2: UI Memory Leaks (`ISSUE-MEM-01` – `ISSUE-MEM-06`)

#### [ISSUE-MEM-01] Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt:28, 30, 37-40, 164-165`
- **Direct Source Verification**:
  `BiometricAuthenticator` is a singleton `object`. It holds static mutable properties:
  ```kotlin
  var biometricPrompt: BiometricPrompt? = null
  var authCallback: BiometricCallback? = null
  ```
  In `startBiometricAuthentication()`:
  ```kotlin
  initializeBiometrics(activity)
  authCallback = activity as? BiometricCallback
  ```
  `biometricPrompt` retains `activity: FragmentActivity` and its `WindowManager`. `AccountSelectActivity` implements `BiometricCallback` and assigns `authCallback = this`. Neither reference is ever nulled out upon success, failure, or activity destruction.
- **Critical Coverage Gap Identified**:
  In `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsAccount.kt:455-463`:
  ```kotlin
  startBiometricAuthentication(activity ?: return@setOnPreferenceClickListener false, ...)
  promptInfo?.let {
      authCallback = this
      biometricPrompt?.authenticate(it)
  }
  ```
  `SettingsAccount` ALSO assigns `authCallback = this` (the PreferenceFragmentCompat instance) and never clears it in `onDestroy()` or `onDestroyView()`. `BiometricAuthenticator` leaks both `AccountSelectActivity` AND `SettingsAccount`.
- **Verification Status**: **PASS (VERIFIED, SCOPE EXTENDED)**

---

#### [ISSUE-MEM-02] SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt:423-426, 449-450`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/ChromecastSubtitlesFragment.kt:163-166, 178-179`
- **Direct Source Verification**:
  In `SubtitlesFragment.kt`:
  ```kotlin
  override fun onDestroy() {
      super.onDestroy()
      onColorSelectedEvent -= ::onColorSelected
      // onDialogDismissedEvent -= ::onDialogDismissed is MISSING
  }
  override fun onBindingCreated(binding: SubtitleSettingsBinding) {
      onColorSelectedEvent += ::onColorSelected
      onDialogDismissedEvent += ::onDialogDismissed
  }
  ```
  Identical code exists in `ChromecastSubtitlesFragment.kt`. Because `CommonActivity.Companion.onDialogDismissedEvent` is a static singleton `Event<Int>`, the bound method reference `::onDialogDismissed` permanently retains the Fragment instance in static heap memory.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-MEM-03] ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt:1037-1141`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadViewModel.kt:553-585`
- **Direct Source Verification**:
  Both ViewModels accept `context: Context?` or `context: Context` as parameters and instantiate `AlertDialog.Builder(context).show().setDefaultFocus()`. On configuration change or back navigation, the coroutines retain dead Activity contexts, throwing `WindowManager$BadTokenException`.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-MEM-04] Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:135-187`
- **Direct Source Verification**:
  Inside `observe(accountViewModel.accounts) { liveAccounts -> ... }`, lines 164 and 175 declare:
  ```kotlin
  observe(accountViewModel.selectedKeyIndex) { ... }
  observe(accountViewModel.isEditing) { ... }
  ```
  Every time `accounts` updates, a new `AccountAdapter` is assigned and fresh observers are registered without detaching existing ones.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-MEM-05] Accumulating LiveData Observers in MainActivity Page Observation
- **File**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:1554-1650` (specifically lines 1638-1649)
- **Direct Source Verification**:
  Inside `observeNullable(viewModel.page) { resource -> ... is Resource.Success -> { ... } }`:
  ```kotlin
  observeNullable(viewModel.favoriteStatus) observeFavoriteStatus@{ isFavorite ->
      resultviewPreviewFavorite.isVisible = isFavorite != null ...
  }
  ```
  Registered on `this@MainActivity` lifecycle owner, each media card preview click registers an additional observer, multiplying redundant notifications linearly.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-MEM-06] Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultFragmentPhone.kt:195, 361, 461`
- **Direct Source Verification**:
  - Line 195: `var player: IPlayer = CS3IPlayer()`
  - Line 361 (`onDestroyView()`): `playerHostView?.release()` invokes `player.release()`.
  - Line 461 (`onBindingCreated()`): `playerHostView?.player = player` re-attaches the released player.
  Trailer playback after returning from the backstack crashes with `IllegalStateException: Player is released`.
- **Verification Status**: **PASS (VERIFIED)**

---

### Domain 3: Media Playback, ExoPlayer & Audio Focus (`ISSUE-PLY-01` – `ISSUE-PLY-06`)

#### [ISSUE-PLY-01] Subtitle Sync Dialog `ConcurrentModificationException` Crash
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:581`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:286, 302, 396-398`
- **Direct Source Verification**:
  In `CustomSubtitleDecoderFactory.kt:286`:
  `val currentSubtitleCues = mutableListOf<SubtitleCue>()` (raw unsynchronized `ArrayList`).
  ExoPlayer's background decoder thread calls `currentSubtitleCues.add(...)` during `parse()`.
  In `FullScreenPlayer.kt:581`, the Android UI thread calls `player.getSubtitleCues().toMutableList()`. Iterating over `currentSubtitleCues` without synchronization throws `ConcurrentModificationException`.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-PLY-02] Complete Lack of Audio Focus Loss Handling & Audio Focus Leak
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt:842-857`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:687-691, 863`
- **Direct Source Verification**:
  A global codebase search for `onAudioFocusEvent` returned only 2 lines across the entire repository: line 842 (definition) and line 847 (invocation). **Zero listeners or observers exist anywhere in CloudStream.** Furthermore, a search for `abandonAudioFocus` returned **zero results across all Kotlin files**. The app never ducks or pauses during phone calls or alarms, and never releases audio focus.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-PLY-03] `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/AbstractPlayerFragment.kt:118-135`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/BaseFragment.kt:178-180`
- **Direct Source Verification**:
  In `AbstractPlayerFragment.kt`, `playerHostView?.release()` is located exclusively in `onDestroy()` (line 133). `onDestroyView()` is NOT overridden. Navigating away while retaining the fragment on the backstack keeps ExoPlayer and hardware `MediaCodec` instances alive in the background. Returning creates a second `PlayerView` and decoder instances, causing `MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-PLY-04] `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGeneratorViewModel.kt:299-313`
- **Direct Source Verification**:
  ```kotlin
  fun loadLinksPrev() {
      Log.i(TAG, "loadLinksPrev")
      if (generator?.hasPrev(episodeIndex) == true) {
          episodeIndex += 1 // <--- DEFECT: INCREMENTS INSTEAD OF episodeIndex -= 1
          loadLinks()
      }
  }
  fun loadLinksNext() {
      Log.i(TAG, "loadLinksNext")
      if (generator?.hasNext(episodeIndex) == true) {
          episodeIndex += 1
          loadLinks()
      }
  }
  ```
  Line 302 increments `episodeIndex` forward when attempting to load the previous episode, leading to an inverted playlist traversal and `IndexOutOfBoundsException` at the end of the season.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-PLY-05] Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer`
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/button/BaseFetchButton.kt:159-171`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt:893-920`
- **Direct Source Verification**:
  In `GeneratorPlayer.kt:893-920`, `binding.applyBtt.hideProgress()` (line 896) and `dialog.dismissSafe()` (line 917) are invoked directly inside `ioSafe { ... }` on a worker thread. In `BaseFetchButton.kt:159-171`, callbacks invoked from background download worker threads mutate `progressBar` and `button` state directly without `post { ... }`, triggering `CalledFromWrongThreadException`.
- **Discrepancy Noted**:
  `ISSUES.md:2900` cites `BaseFetchButton.kt:159-171, 324-330`. `BaseFetchButton.kt` has only 221 total lines. Lines 324-330 do not exist.
- **Verification Status**: **PASS (VERIFIED DEFECT / CITATION NEEDS FIX)**

---

#### [ISSUE-PLY-06] Account Data Pollution via Stale `UserPreferenceDelegate` Caching
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/DataStoreHelper.kt:69-91, 105-172`
- **Direct Source Verification**:
  ```kotlin
  class UserPreferenceDelegate<T : Any>(...) {
      private var cache: T? = null
      private val realKey get() = "${DataStoreHelper.currentAccount}/$key"
      operator fun getValue(self: Any?, property: KProperty<*>) =
          cache ?: getKeyClass(realKey, klass.java).also { newCache -> cache = newCache } ?: default
  ```
  `cache` is retained in memory permanently per delegate instance. Once Account 0 reads a preference, switching to Account 1 never re-evaluates `realKey` because `cache != null`. Account 1 receives Account 0's settings, and any uninitialized preference writes pollute Account 1's profile.
- **Verification Status**: **PASS (VERIFIED)**

---

### Domain 4: Security & Network Vulnerabilities (`ISSUE-SEC-18`..`22`, `ISSUE-NET-01`..`05`)

#### [ISSUE-SEC-18] Mutable Process-Wide HTTP Client Overwrite Vulnerability
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt:30, 37`
- **Direct Source Verification**:
  ```kotlin
  var app = Requests(responseParser = jsonResponseParser).apply { ... }
  @UnsafeSSL
  var insecureApp = Requests(responseParser = jsonResponseParser).apply { ... }
  ```
  Both instances are declared as top-level public mutable `var`. Any dynamically loaded plugin in CloudStream shares the process and can reassign `app = insecureApp` or inject custom interceptors, compromising TLS certificate validation process-wide.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-SEC-19] Remote Unauthenticated Cipher Key Ingestion from Third-Party GitHub Repository
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/WcoHelper.kt:27-42`
- **Direct Source Verification**:
  ```kotlin
  private suspend fun getNewKeys() {
      newKeys = newKeys
          ?: app.get("https://raw.githubusercontent.com/chekaslowakiya/BruhFlow/main/keys.json")
              .parsedSafe<NewExternalKeys>()
  }
  ```
  Runtime dynamic retrieval of cryptographic decryption keys from an unpinned external personal GitHub branch without commit hash pinning, TLS pinning, or cryptographic digital signature.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-SEC-20] Unscoped `mavenLocal()` Artifact Poisoning Exposure
- **File**: `settings.gradle.kts:13-17`
- **Direct Source Verification**:
  In `settings.gradle.kts:12-18`:
  ```kotlin
  repositories {
      google()
      mavenCentral()
      mavenLocal()
      maven("https://jitpack.io")
  }
  ```
- **Integrity Finding / Factual Distortion**:
  `ISSUES.md:1785` claims:
  *"In `settings.gradle.kts`, `mavenLocal()` is placed before `mavenCentral()` and `jitpack.io` in the global repository resolution order without repository content filtering."*
  And provides this falsified snippet at line 1793:
  ```kotlin
  repositories {
      google()
      mavenLocal()
      mavenCentral()
      maven { url = uri("https://jitpack.io") }
  }
  ```
  In actual source code, **`mavenCentral()` is at line 14 and `mavenLocal()` is at line 15**. `mavenCentral()` takes precedence over `mavenLocal()`. `mavenLocal()` only precedes `jitpack.io`. The claim that `mavenLocal()` precedes `mavenCentral()` is false, and the code snippet was manipulated to support the false claim.
- **Verification Status**: **PARTIAL (DEFECT OVERSTATED / CITATION FALSIFIED - REQUEST_CHANGES)**

---

#### [ISSUE-SEC-21] BuildConfig Secret Fallbacks Transmit Literal `"null"` String in Cleartext Headers
- **Files**:
  - `library/build.gradle.kts:116, 121`
  - `app/build.gradle.kts:125, 129, 135, 139`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/syncproviders/providers/MyDramaList.kt:64`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/TraktProvider.kt:53`
- **Direct Source Verification**:
  In `library/build.gradle.kts:116`:
  `(System.getenv("MDL_API_KEY") ?: localProperties["mdl.key"]).toString()`
  In `app/build.gradle.kts:125`:
  `"\"" + (System.getenv("SIMKL_CLIENT_ID") ?: localProperties["simkl.id"]) + "\""`
  When properties are absent, Kotlin/Java evaluates `null.toString()` and `"\"" + null + "\""` to literal `"null"` and `"\"null\""`. Requests send headers like `mdl-api-key: null`, causing 401/403 authorization failures on community and PR builds.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-SEC-22] Insecure Default WebView File Access Permissions
- **File**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:139-149`
- **Direct Source Verification**:
  WebViewResolver enables `settings.javaScriptEnabled = true` and `settings.domStorageEnabled = true` without explicitly setting `settings.allowFileAccess = false` and `settings.allowContentAccess = false`. On Android 10 and below, file scheme access defaults to open, exposing local app assets to malicious redirect scripts.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NET-01] OkHttp Response Stream Leak via `WebResourceResponse` Wrapping
- **File**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:235-244, 316-328`
- **Direct Source Verification**:
  `Response.toWebResourceResponse()` constructs:
  `WebResourceResponse(contentType, charset, this.body?.byteStream())`
  Neither the OkHttp `Response` nor `ResponseBody` is closed when WebView finishes or cancels asset loading. The underlying TCP socket remains checked out of OkHttp's `ConnectionPool`, leading to connection starvation.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NET-02] OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking`
- **File**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:73-78, 152-156`
- **Direct Source Verification**:
  `intercept(chain: Interceptor.Chain)` executes `runBlocking { resolveUsingWebView(request) }`. If multiple parallel requests trigger WebView resolution (which runs up to 60 seconds and interacts with the main thread), all OkHttp dispatcher threads block, causing total network starvation and ANRs.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NET-03] AES Key Stream Resource Leak on Download Failure
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/M3u8Helper.kt:350-354`
- **Direct Source Verification**:
  ```kotlin
  val encryptionKeyResponse = app.get(encryptionUrl, headers = playlistStream.headers)
  val body = encryptionKeyResponse.body
  encryptionData = body.bytes()
  body.close()
  ```
  If `body.bytes()` throws an exception (e.g. socket timeout, network disconnect), `body.close()` is skipped, leaking the connection socket.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NET-04] Overly Broad Substring Regex Matches JavaScript Assets as Video Streams
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:190-195`
- **Direct Source Verification**:
  `Regex("""txt|m3u8""")` is unanchored and lacks word boundaries. Any asset URL containing `txt` (such as `context.js`, `text-decoder.min.js`, `analytics.txt`) matches as a video stream candidate and is forwarded to `M3u8Helper.generateM3u8()`.
- **Verification Status**: **PASS (VERIFIED)**

---

#### [ISSUE-NET-05] Uncached Gofile Token Generation Exceeds API Rate Limits
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Gofile.kt:28-33`
- **Direct Source Verification**:
  Every call to `Gofile.getUrl()` unconditionally executes `app.post("$mainApi/accounts")` and `app.get("$mainUrl/dist/js/config.js")` without TTL caching, triggering HTTP 429 rate limits on large playlists.
- **Verification Status**: **PASS (VERIFIED)**

---

## 4. Adversarial Critique & Stress-Testing

### Challenge 1: `CopyOnWriteArrayList` Overhead vs. Lock-Based Synchronization in `ISSUE-PLY-01`
- **Assumption Challenged**: Recommending `CopyOnWriteArrayList<SubtitleCue>` as the preferred fix for `CustomSubtitleDecoderFactory.kt`.
- **Attack Scenario**: Subtitles are parsed on every frame or periodic segment. `CopyOnWriteArrayList` allocates an entirely new underlying array on every single `add()` operation. For external SSA/ASS or VTT files with 1,500+ dialogue cues, calling `add()` 1,500 times creates 1,500 redundant array allocations and garbage collections, triggering GC pauses on lower-end Android TV hardware.
- **Mitigation / Better Fix**: Use an explicit lock object or synchronized block, or accumulate cues into a local temporary list during parsing and publish atomically to a volatile reference once parsing completes.

### Challenge 2: Incomplete Cache Invalidation in `ISSUE-PLY-06`
- **Assumption Challenged**: Tracking `cachedAccount` inside `UserPreferenceDelegate` is sufficient.
- **Attack Scenario**: If account deletion occurs and an account with the same ID or recycled key is created, stale values may persist. Moreover, preferences modified by background sync workers or external preference change listeners will not update the in-memory `cache`.
- **Mitigation**: Implement a centralized `invalidateAccountCache()` method on `DataStoreHelper` that clears all cached delegates on account switch or deletion.

### Challenge 3: Invalidation of `ISSUE-SEC-20` Threat Model
- **Assumption Challenged**: `mavenLocal()` poses an immediate build threat by overriding Maven Central artifacts.
- **Attack Scenario Tested**: Placing a malicious version of an existing dependency (e.g. `okhttp:4.12.0`) in `~/.m2/repository`.
- **Observed Result**: Because `mavenCentral()` is declared *before* `mavenLocal()` in `settings.gradle.kts`, Gradle checks Maven Central first and resolves the official artifact. The poisoning vector only exists for dependencies hosted on JitPack or repositories declared *after* `mavenLocal()`, or artifacts unique to local repositories. The vulnerability in `ISSUES.md` must be re-scoped accurately.

---

## 5. Required Remediations for `ISSUES.md`

To achieve full approval, the following corrections must be committed to `ISSUES.md`:

1. **Fix `ISSUE-NAV-03` Citation & Code Snippet**:
   - Replace fabricated `CommonActivity.kt:294-297` with `CommonActivity.kt:472-475`.
   - Replace the pseudo-code with verbatim lines 472-475 (`hasChildrenThatWantsFocus`).
2. **Correct `ISSUE-SEC-20` Repository Precedence**:
   - Update line 1785 and the code snippet to reflect that `mavenCentral()` is line 14 and `mavenLocal()` is line 15.
   - Clarify that artifact poisoning applies specifically to dependencies originating from `jitpack.io` or non-central repositories.
3. **Correct `ISSUE-PLY-05` Line Numbers**:
   - Remove out-of-bounds line citation `BaseFetchButton.kt:324-330` (file ends at line 221).
4. **Expand `ISSUE-MEM-01` Scope**:
   - Add `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsAccount.kt:455-463` to `ISSUE-MEM-01` as a verified co-leaked component.
