# Android & Kotlin Code Audit Report: UI Components, Activities, Fragments, ViewModels & Navigation

**Target Directory**: `app/src/main/java/com/lagradost/cloudstream3/ui/` (excluding `ui/player/`), Activities (`MainActivity.kt`, `CommonActivity.kt`, `AccountSelectActivity.kt`, `AccountSelectActivity2.kt`), ViewModels, and Layout XMLs  
**Author**: 29exop (UI & Navigation Explorer Auditor)  
**Date**: November 2026  
**Status**: Completed  

---

## 1. Executive Summary

This audit conducted an exhaustive, line-by-line inspection of CloudStream's Android UI layer, covering Activities, Fragments, Adapters, ViewModels, Custom Widgets, and Layout XML files. The investigation identified **18 critical, high, and medium severity defects** distinct from the 51 existing issues cataloged in `ISSUES.md`.

### Breakdown by Category and Severity

| Category | Critical | High | Medium | Low | Total |
|---|:---:|:---:|:---:|:---:|:---:|
| **TV D-Pad & Navigation Traps** | 0 | 3 | 3 | 0 | **6** |
| **Memory Leaks & Context Retention** | 1 | 3 | 2 | 0 | **6** |
| **Concurrency & Main Thread Blocking** | 0 | 1 | 1 | 0 | **2** |
| **Unhandled Exceptions & Lifecycle Crashes** | 0 | 1 | 1 | 0 | **2** |
| **Architecture & UI Performance** | 0 | 0 | 1 | 1 | **2** |
| **Total** | **1** | **8** | **8** | **1** | **18** |

---

## 2. Comprehensive Issue Catalog

---

### Category A: TV D-Pad & Navigation Traps

#### [ISSUE-UI-NAV-01] Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt:107`
- **Layout Target**: `app/src/main/res/layout/fragment_home_head_tv.xml`
- **Severity**: High
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```kotlin
// HomeParentItemAdapter.kt:106-109
val upId = if (isLayout(TV)) {
    if (position == 0) R.id.tvtypes_chips else null
} else null
```
- **Trigger & Impact**:
  When running on Android TV (`isLayout(TV)`), the top row (position 0) of the Home RecyclerView sets its `nextFocusUp` ID to `R.id.tvtypes_chips`. However, in `fragment_home_head_tv.xml`, `tvtypes_chips` does not exist (the category chips on TV are nested inside `home_type_holder` / `home_bookmarked_holder`). When the TV user presses `DPAD_UP` from row 0, `CommonActivity.getNextFocus()` looks up `R.id.tvtypes_chips`, resolves to null, and focus search fails. Focus is trapped at the first content row, preventing navigation up to the hero banner, continue watching, or bookmarks.
- **Recommended Fix**:
  Update `upId` in `HomeParentItemAdapter.kt` to target `R.id.home_preview_info_btt` or dynamically resolve to the lowest visible view in `fragment_home_head_tv` (e.g. `home_watch_child_recyclerview` if populated, or `home_preview_info_btt`).

---

#### [ISSUE-UI-NAV-02] Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty
- **File**: `app/src/main/res/layout/fragment_home_head_tv.xml:48`
- **Related Logic**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt:700-720`
- **Severity**: High
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```xml
<!-- fragment_home_head_tv.xml:47-51 -->
<com.google.android.material.button.MaterialButton
    android:id="@+id/home_preview_info_btt"
    ...
    android:nextFocusDown="@id/home_watch_child_recyclerview" />
```
- **Trigger & Impact**:
  `home_preview_info_btt` hardcodes `android:nextFocusDown="@id/home_watch_child_recyclerview"`. When the user is a new install or has cleared watch history, `home_watch_holder` has `isVisible = false`. In `CommonActivity.continueGetNextFocus()`, if the target is not shown, it chains to `home_type_holder`, which is also gone when bookmarks are empty. The focus chain breaks, preventing the user from navigating from the preview banner down into the content rows.
- **Recommended Fix**:
  Dynamically set `nextFocusDownId` in `HomeFragment.kt` based on whether `home_watch_holder.isVisible` is true; if false, point directly to `home_master_recycler` or row 0.

---

#### [ISSUE-UI-NAV-03] Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty
- **File**: `app/src/main/res/layout/fragment_downloads.xml:303-325`
- **Related Logic**: `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:294-297`
- **Severity**: High
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```xml
<!-- fragment_downloads.xml:303-325 -->
<androidx.recyclerview.widget.RecyclerView
    android:id="@+id/download_list"
    android:tag="@string/tv_no_focus_tag"
    android:nextFocusDown="@id/download_queue_button" />

<LinearLayout
    android:id="@+id/download_queue_button"
    android:focusable="true"
    android:nextFocusUp="@id/download_list" />
```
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
- **Trigger & Impact**:
  When `download_list` is empty, `target.isNotEmpty()` evaluates to `false`. `CommonActivity.getNextFocus()` returns `null`. Navigating down from `download_stream_button_tv` or up from `download_queue_button` fails. Once the user navigates into `download_queue_button`, pressing `DPAD_UP` returns null because `download_list` has 0 children, completely trapping focus at the bottom of the screen.
- **Recommended Fix**:
  When `cards.value.isEmpty()`, set `download_queue_button.nextFocusUpId = R.id.download_stream_button_tv` and `download_stream_button_tv.nextFocusDownId = R.id.download_queue_button`.

---

#### [ISSUE-UI-NAV-04] Android TV D-Pad Focus Trap in Search Fragment on Empty Search History
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt:194, 513`
- **Severity**: Medium
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```kotlin
// SearchFragment.kt:194
binding.searchFilterType.nextFocusDownId = R.id.search_history_recycler
```
- **Trigger & Impact**:
  When the search query is blank and the search history has zero entries (e.g., cleared by user), `search_history_recycler` contains 0 items and has `descendantFocusability = FOCUS_AFTER_DESCENDANTS`. When focus is on `searchFilterType` and the user presses `DPAD_DOWN`, `CommonActivity.getNextFocus()` checks `target.isNotEmpty()`, which returns `false` and yields `null`. Focus cannot proceed down to the search exit target or content list.
- **Recommended Fix**:
  Check `historyAdapter.itemCount > 0` before setting `nextFocusDownId = R.id.search_history_recycler`. If empty, point to `R.id.search_autofit_results` or disable downward focus search to empty view.

---

#### [ISSUE-UI-NAV-05] LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/LinearListLayout.kt:191-194`
- **Severity**: Medium
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```kotlin
// LinearListLayout.kt:190-195
val target = getViewFromPos(lookFor) ?: run {
    scrollToPosition(lookFor)
    return null
}
```
- **Trigger & Impact**:
  In `LinearListLayout.onInterceptFocusSearch()`, when navigating past currently attached views in the episode list, `getViewFromPos(lookFor)` returns `null`. The layout manager triggers `scrollToPosition(lookFor)` asynchronously and immediately returns `null`. Returning `null` causes the parent RecyclerView/Activity to fall back to default focus search *before* the child view is scrolled into view and laid out. Focus jumps completely out of the episode list into the top player buttons or recommendation cards.
- **Recommended Fix**:
  Postpone focus search or smooth scroll with an attached `OnScrollListener` or focus listener, keeping focus pinned until the new item view is attached and focused.

---

#### [ISSUE-UI-NAV-06] LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views
- **File**: `app/src/main/java/com/lagradost/cloudstream3/widget/LinearRecycleViewLayoutManager.kt:14-24`
- **Severity**: Medium
- **Category**: TV Focus / Navigation
- **Verbatim Code**:
```kotlin
// LinearRecycleViewLayoutManager.kt:13-24
override fun onInterceptFocusSearch(focused: View, direction: Int): View? {
    return try {
        val position = getPosition(focused)
        val count = itemCount
        (if (position == count - 1 && direction == View.FOCUS_DOWN) {
            focused.rootView.findViewById(nextFocusDown)
        } else if (position == 0 && direction == View.FOCUS_UP) {
            focused.rootView.findViewById(nextFocusUp)
        } else {
            super.onInterceptFocusSearch(focused, direction)
        }) ?: super.onInterceptFocusSearch(focused, direction)
...
```
- **Trigger & Impact**:
  `RecyclerView.LayoutManager.getPosition(View)` expects an immediate child view of the RecyclerView. When the focused view is a nested child inside the item view (e.g., a button, image view, or checkbox inside the item row), `getPosition(focused)` returns `RecyclerView.NO_POSITION` (`-1`). Consequently, `position == count - 1` and `position == 0` evaluate to `false`, and the custom edge redirection to `nextFocusDown` or `nextFocusUp` never triggers.
- **Recommended Fix**:
  Use `findContainingItemView(focused)?.let { getPosition(it) }` instead of `getPosition(focused)`.

---

### Category B: Memory Leaks & Context Retention

#### [ISSUE-UI-MEM-01] Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt:28, 30, 37-40`
- **Related Usage**: `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:39, 84-92`
- **Severity**: Critical
- **Category**: Memory Leak
- **Verbatim Code**:
```kotlin
// BiometricAuthenticator.kt:22-40
object BiometricAuthenticator {
    var biometricPrompt: BiometricPrompt? = null
    var promptInfo: BiometricPrompt.PromptInfo? = null
    var authCallback: BiometricCallback? = null // listen to authentication success

    private fun initializeBiometrics(activity: FragmentActivity) {
        val executor = ContextCompat.getMainExecutor(activity)
        biometricManager = BiometricManager.from(activity)
        biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() { ... activity.finish() }
        )
    }
```
- **Trigger & Impact**:
  `BiometricAuthenticator` is a singleton `object`. It holds static mutable properties `biometricPrompt` and `authCallback`. `BiometricPrompt` retains a strong reference to `activity` (`AccountSelectActivity`), its window, and its view hierarchy. `AccountSelectActivity` also assigns `authCallback = this`. Neither property is ever nulled out in `onDestroy()` or upon authentication completion. This permanently leaks the entire `AccountSelectActivity` instance across the process lifecycle.
- **Recommended Fix**:
  Clear `biometricPrompt = null` and `authCallback = null` in `onAuthenticationSuccess()`, `onAuthenticationError()`, and in `AccountSelectActivity.onDestroy()`. Better yet, do not store `BiometricPrompt` as a singleton property.

---

#### [ISSUE-UI-MEM-02] SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt:425, 450`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/ChromecastSubtitlesFragment.kt:165, 179`
- **Severity**: High
- **Category**: Memory Leak
- **Verbatim Code**:
```kotlin
// SubtitlesFragment.kt:423-426, 449-450
override fun onDestroy() {
    super.onDestroy()
    onColorSelectedEvent -= ::onColorSelected
    // MISSING: onDialogDismissedEvent -= ::onDialogDismissed
}
...
override fun onBindingCreated(binding: SubtitleSettingsBinding) {
    ...
    onColorSelectedEvent += ::onColorSelected
    onDialogDismissedEvent += ::onDialogDismissed
```
```kotlin
// ChromecastSubtitlesFragment.kt:163-166, 178-179
override fun onDestroy() {
    super.onDestroy()
    onColorSelectedEvent -= ::onColorSelected
    // MISSING: onDialogDismissedEvent -= ::onDialogDismissed
}
...
override fun onBindingCreated(binding: ChromecastSubtitleSettingsBinding) {
    onColorSelectedEvent += ::onColorSelected
    onDialogDismissedEvent += ::onDialogDismissed
```
- **Trigger & Impact**:
  `CommonActivity.onDialogDismissedEvent` is a static Companion property (`Event<(Int) -> Unit>`). In both `SubtitlesFragment` and `ChromecastSubtitlesFragment`, `onDialogDismissedEvent += ::onDialogDismissed` registers a bound method reference to the Fragment instance. Neither fragment removes the observer in `onDestroy()`. Every time the user opens subtitle settings, a new Fragment instance is permanently retained in static memory by `CommonActivity`.
- **Recommended Fix**:
  Add `onDialogDismissedEvent -= ::onDialogDismissed` to `onDestroy()` in both fragments. Ensure symmetric registration in `onDestroyView()` / `onBindingCreated()`.

---

#### [ISSUE-UI-MEM-03] ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt:1037-1141`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadViewModel.kt:553-585`
- **Severity**: High
- **Category**: Memory Leak / Architecture
- **Verbatim Code**:
```kotlin
// ResultViewModel2.kt:1037-1141
fun checkAndWarnDuplicates(context: Context, ...) {
    val builder = AlertDialog.Builder(context)
    ...
    builder.show().setDefaultFocus()
}

// DownloadViewModel.kt:553-585
private fun showDeleteConfirmationDialog(
    context: Context,
    message: String,
    ids: Set<Int>,
    parentIds: Set<Int>
) {
    val builder = AlertDialog.Builder(context)
    builder.setTitle(title)
        ...
        .show().setDefaultFocus()
}
```
- **Trigger & Impact**:
  Passing an Activity `Context` into ViewModel methods (`checkAndWarnDuplicates`, `showDeleteConfirmationDialog`) violates the separation of concerns. If the user rotates the device or navigates away while the dialog is visible or during an asynchronous check, the ViewModel's coroutine holds the destroyed Activity context, and any subsequent window operation causes `android.view.WindowManager$BadTokenException: Unable to add window -- token android.os.BinderProxy is not valid; is your activity running?`.
- **Recommended Fix**:
  Expose dialog events from ViewModels via `SingleLiveEvent` or `SharedFlow<DialogState>`, and have the Fragment/Activity observe and display the `AlertDialog`.

---

#### [ISSUE-UI-MEM-04] Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:135-187`
- **Severity**: Medium
- **Category**: Memory Leak / UI Logic
- **Verbatim Code**:
```kotlin
// AccountSelectActivity.kt:135-187
observe(accountViewModel.accounts) { liveAccounts ->
    val adapter = AccountAdapter(...)
    recyclerView.adapter = adapter
    ...
    observe(accountViewModel.selectedKeyIndex) { selectedKeyIndex -> ... }
    observe(accountViewModel.isEditing) { isEditing -> ... }
    binding.editAccountButton.setOnClickListener { ... }
}
```
- **Trigger & Impact**:
  LiveData observers are declared inside the observer for `accountViewModel.accounts`. Every time `accountViewModel.accounts` emits a new list, a new `AccountAdapter` is created, and *new duplicate observers* are attached to `selectedKeyIndex` and `isEditing`. These nested observers accumulate across the Activity's lifecycle, resulting in multiple concurrent dispatches to `adapter.notifyDataSetChanged()`.
- **Recommended Fix**:
  Move observers for `selectedKeyIndex` and `isEditing` outside the `accounts` observer, directly into `onCreate()`. Initialize `AccountAdapter` once and use `submitList()`.

---

#### [ISSUE-UI-MEM-05] Accumulating LiveData Observers in MainActivity Page Observation
- **File**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:1637-1640`
- **Severity**: Medium
- **Category**: Memory Leak
- **Verbatim Code**:
```kotlin
// MainActivity.kt:1637-1640
observeNullable(viewModel.page) { ...
    observeNullable(viewModel.favoriteStatus) { ... }
}
```
- **Trigger & Impact**:
  In `MainActivity.kt`, inside the `page` observer, every page transition attaches an additional observer to `viewModel.favoriteStatus` on the `MainActivity` lifecycle owner. As the user navigates between pages, dozens of duplicate observers accumulate, firing redundantly on every favorite status change.
- **Recommended Fix**:
  Move `observeNullable(viewModel.favoriteStatus)` to `onCreate()` or unregister the previous observer prior to attaching a new one.

---

#### [ISSUE-UI-MEM-06] Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultFragmentPhone.kt:195, 361, 461`
- **Severity**: High
- **Category**: Lifecycle / Crash
- **Verbatim Code**:
```kotlin
// ResultFragmentPhone.kt:195
var player: IPlayer = CS3IPlayer()
...
// ResultFragmentPhone.kt:361
override fun onDestroyView() {
    playerHostView?.release() // invokes player.release()
    super.onDestroyView()
}
...
// ResultFragmentPhone.kt:461
override fun onBindingCreated(binding: FragmentResultPhoneBinding) {
    playerHostView.player = player // dead, released player!
}
```
- **Trigger & Impact**:
  `ResultFragmentPhone` initializes `var player: IPlayer = CS3IPlayer()` as a field. In `onDestroyView()`, `playerHostView?.release()` releases the player. However, `player` is not re-instantiated when the fragment view is recreated upon returning from the backstack. When `onBindingCreated` assigns `playerHostView.player = player`, subsequent trailer playback triggers `IllegalStateException: Player is released`.
- **Recommended Fix**:
  Re-instantiate `player = CS3IPlayer()` in `onBindingCreated()` or set `playerHostView.player = null` and clean up `player` properly.

---

### Category C: Concurrency & Main Thread Blocking

#### [ISSUE-UI-THD-01] Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsPlayer.kt:337, 347`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsPlayerScreen.kt:59, 394`
- **Severity**: High
- **Category**: Concurrency / Main Thread Blocking
- **Verbatim Code**:
```kotlin
// SettingsPlayer.kt:335-350
fun updateSummary() {
    try {
        pref.summary = formatShortFileSize(pref.context, getFolderSize(cacheDir))
    } catch (e: Exception) {
        logError(e)
    }
}
updateSummary()

pref.setOnPreferenceClickListener {
    try {
        cacheDir.deleteRecursively()
        APIRepository.clearCache()
        RepoLinkGenerator.cache.clear()
        updateSummary()
    } ...
```
- **Trigger & Impact**:
  `getFolderSize(cacheDir)` traverses the entire application cache hierarchy recursively on the Main/UI thread during preference binding. Clicking the clear button executes `cacheDir.deleteRecursively()` synchronously on the UI thread. In an active app with hundreds of megabytes or gigabytes of cached media segments, this blocks the main thread for 2-10 seconds, causing UI jank and triggering the system ANR (Application Not Responding) dialog.
- **Recommended Fix**:
  Execute `getFolderSize(cacheDir)` and `cacheDir.deleteRecursively()` inside `withContext(Dispatchers.IO)` and update the UI preference summary upon completion.

---

#### [ISSUE-UI-THD-02] Global `ioSafe` Launches Non-Lifecycle CoroutineScopes in ViewModels, Surviving `onCleared`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/Coroutines.kt:27`
- **Related Usage**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt:700-750`
- **Severity**: Medium
- **Category**: Concurrency / Coroutine Scope Leak
- **Verbatim Code**:
```kotlin
// Coroutines.kt:27
fun ioSafe(work: suspend (() -> Unit)) =
    CoroutineScope(workerDispatcher + SupervisorJob()).launchSafe { work() }
```
- **Trigger & Impact**:
  `ioSafe` constructs an unmanaged `CoroutineScope` with a standalone `SupervisorJob()`. When ViewModels call `ioSafe { ... }` instead of `viewModelScope.launchSafe { ... }`, the launched coroutines are completely detached from the ViewModel lifecycle. If the user navigates away or closes the screen, requests launched via `ioSafe` continue executing indefinitely, wasting battery and network bandwidth and attempting to mutate defunct states.
- **Recommended Fix**:
  Deprecate `ioSafe` inside ViewModels. Use `viewModelScope.launch(Dispatchers.IO)` so cancellation cascades properly upon `onCleared()`.

---

### Category D: Unhandled Exceptions & Lifecycle Crashes

#### [ISSUE-UI-EXC-01] IndexOutOfBoundsException in DownloadFragment Stream Dialog Clipboard Access
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadFragment.kt:332-334`
- **Severity**: Medium
- **Category**: Unhandled Exception / NPE
- **Verbatim Code**:
```kotlin
// DownloadFragment.kt:332-334
(activity?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.getItemAt(
    0
)?.text?.toString()?.let { copy -> ... }
```
- **Trigger & Impact**:
  If the clipboard service returns a `primaryClip` that has zero items (`itemCount == 0`), calling `getItemAt(0)` throws an unhandled `java.lang.IndexOutOfBoundsException: Index: 0, Size: 0`, crashing the app when opening the stream dialog.
- **Recommended Fix**:
  Guard with `primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)`.

---

#### [ISSUE-UI-EXC-02] Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable`
- **File**: `app/src/main/java/com/lagradost/cloudstream3/mvvm/Lifecycle.kt:65`
- **Related Usage**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapterPreview.kt:809-838`
- **Severity**: High
- **Category**: UI / Concurrency Logic
- **Verbatim Code**:
```kotlin
// Lifecycle.kt:65-68
fun <T> View.observeNullable(liveData: LiveData<T>?, action: (T) -> Unit) {
    val owner = this.findViewTreeLifecycleOwner() ?: return
    liveData?.removeObservers(owner)
    liveData?.observe(owner) { action(it) }
}
```
- **Trigger & Impact**:
  Because `owner` is `view.findViewTreeLifecycleOwner()` (the Activity or Fragment), `liveData?.removeObservers(owner)` clears **all** existing observers on that LiveData for that Activity/Fragment! In `HomeParentItemAdapterPreview.kt`, each card item calls `observeNullable` for `viewModel.preview` and `viewModel.resumeWatching`. Every time a new child card binds, it strips the observers of all previously bound cards, breaking reactive UI updates across the entire home screen.
- **Recommended Fix**:
  Do not call `removeObservers(owner)` globally on the shared LiveData. Bind each view to a lifecycle-aware or view-attached observer scope.

---

### Category E: Architecture & UI Performance

#### [ISSUE-UI-ARC-01] Direct Unmanaged ViewModel Instantiation Inside View Adapter
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapterPreview.kt:461`
- **Severity**: Medium
- **Category**: Architecture / ViewModel
- **Verbatim Code**:
```kotlin
// HomeParentItemAdapterPreview.kt:461
ResultViewModel2().updateWatchStatus(...)
```
- **Trigger & Impact**:
  In `HomeParentItemAdapterPreview.kt`, clicking on a watch status button directly instantiates `ResultViewModel2()` via its parameterless constructor instead of retrieving the scoped ViewModel via `ViewModelProvider`. This unmanaged instance is discarded immediately after launching coroutines, bypassing ViewModelStore caching and lifecycle tracking.
- **Recommended Fix**:
  Pass a callback lambda from the Fragment to the adapter, or pass the scoped ViewModel instance down from `HomeFragment`.

---

#### [ISSUE-UI-ARC-02] Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation
- **File**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:884-890`
- **Severity**: Low
- **Category**: UI Performance / Architecture
- **Verbatim Code**:
```kotlin
// MainActivity.kt:884-890
override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? {
    val resViewModel: ResultViewModel2 by viewModels()
    val syncViewModel: SyncViewModel by viewModels()
    return super.onCreateView(name, context, attrs)
}
```
- **Trigger & Impact**:
  `onCreateView` is called by Android's layout inflater for every single view tag in XML layouts. Declaring `by viewModels()` property delegates inside this function allocates delegate objects and evaluates lookups during the inflation hot path.
- **Recommended Fix**:
  Move `resViewModel` and `syncViewModel` to class-level properties of `MainActivity`.

---

## 3. Verification & Validation Protocol

Each issue can be independently verified via the following procedures:

1. **TV Navigation Traps (NAV-01, NAV-02, NAV-03, NAV-04)**:
   - Run the app on an Android TV emulator (`sys-img-x86_64-google_atv_api-33` or similar) or toggle TV layout mode in settings.
   - Navigate to Home with empty watch history/bookmarks and verify `DPAD_UP` from row 0 and `DPAD_DOWN` from hero banner.
   - Navigate to Downloads with zero downloaded items, focus `download_queue_button`, and attempt to press `DPAD_UP`.
2. **Memory Leaks (MEM-01, MEM-02)**:
   - Open `AccountSelectActivity` with biometric auth enabled, finish the activity, and dump the Java heap via `adb shell am dumpheap com.lagradost.cloudstream3 /data/local/tmp/dump.hprof`.
   - Analyze in Android Studio Memory Profiler / MAT: verify GC root path `BiometricAuthenticator.biometricPrompt -> activity`.
   - Open `SubtitlesFragment`, dismiss, repeat 5 times, dump heap, and inspect `CommonActivity.onDialogDismissedEvent.listeners`.
3. **Main Thread Blocking (THD-01)**:
   - Run `SettingsPlayer` with StrictMode enabled: `StrictMode.setThreadPolicy(ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().penaltyLog().build())`.
   - Enter Player Settings and click "Clear Video Cache". Observe `StrictModeDiskReadViolation` and `StrictModeDiskWriteViolation` in Logcat.
