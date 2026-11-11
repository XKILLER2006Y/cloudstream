# data_high_part1.py - High priority issues 1 to 15 (NAV-01..03, MEM-02..03, MEM-06, UI-01, UI-04, PLY-01..04, PLY-06, COR-25, SEC-20)

HIGH_CHECKLIST_PART1 = [
    "- [ ] **[ISSUE-NAV-01]** Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID (`HomeParentItemAdapter.kt:107`, `fragment_home_head_tv.xml`)",
    "- [ ] **[ISSUE-NAV-02]** Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty (`fragment_home_head_tv.xml:48`, `HomeFragment.kt:700-720`)",
    "- [ ] **[ISSUE-NAV-03]** Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty (`fragment_downloads.xml:303-325`, `CommonActivity.kt:294-297`)",
    "- [ ] **[ISSUE-MEM-02]** SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event (`SubtitlesFragment.kt:425, 450`, `ChromecastSubtitlesFragment.kt:165, 179`)",
    "- [ ] **[ISSUE-MEM-03]** ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException (`ResultViewModel2.kt:1037-1141`, `DownloadViewModel.kt:553-585`)",
    "- [ ] **[ISSUE-MEM-06]** Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone (`ResultFragmentPhone.kt:195, 361, 461`)",
    "- [ ] **[ISSUE-UI-01]** Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings (`SettingsPlayer.kt:337, 347`, `SettingsPlayerScreen.kt:59, 394`)",
    "- [ ] **[ISSUE-UI-04]** Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable` (`Lifecycle.kt:65`, `HomeParentItemAdapterPreview.kt:809-838`)",
    "- [ ] **[ISSUE-PLY-01]** Subtitle Sync Dialog `ConcurrentModificationException` Crash (`FullScreenPlayer.kt:581`, `CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398`)",
    "- [ ] **[ISSUE-PLY-02]** Complete Lack of Audio Focus Loss Handling & Audio Focus Leak (`AppContextUtils.kt:842-857`, `PlayerView.kt:687-691, 863`)",
    "- [ ] **[ISSUE-PLY-03]** `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer (`AbstractPlayerFragment.kt:118-135`, `BaseFragment.kt:178-180`)",
    "- [ ] **[ISSUE-PLY-04]** `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index (`PlayerGeneratorViewModel.kt:299-305`)",
    "- [ ] **[ISSUE-PLY-06]** Account Data Pollution via Stale `UserPreferenceDelegate` Caching (`DataStoreHelper.kt:69-91, 105-172`)",
    "- [ ] **[ISSUE-COR-25]** `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race (`DownloadQueueManager.kt:53-58, 152-160`)",
    "- [ ] **[ISSUE-SEC-20]** Unscoped `mavenLocal()` Artifact Poisoning Exposure (`settings.gradle.kts:15-18`)"
]

HIGH_SPECS_PART1 = """
---

#### - [ ] [ISSUE-NAV-01] Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt:107`
  - `app/src/main/res/layout/fragment_home_head_tv.xml`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **High**
- **Description**: When running on Android TV (`isLayout(TV)`), the top row (position 0) of the Home RecyclerView sets its `nextFocusUp` ID to `R.id.tvtypes_chips`. However, in `fragment_home_head_tv.xml`, `tvtypes_chips` does not exist (the category chips on TV are nested inside `home_type_holder` and `home_bookmarked_holder`). When the TV user presses `DPAD_UP` from row 0, `CommonActivity.getNextFocus()` looks up `R.id.tvtypes_chips`, resolves to null, and focus search fails. Focus is trapped at the first content row, completely preventing the user from navigating up to the hero banner, continue watching row, or bookmarks.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt:106-109
  val upId = if (isLayout(TV)) {
      if (position == 0) R.id.tvtypes_chips else null
  } else null
  ```
- **Reproduction / Trigger**: Launch CloudStream on Android TV or in TV layout mode. Navigate down to the first row of media posters. Press `DPAD_UP`. Focus fails to move upward and remains pinned on the first row.
- **Impact Analysis**: Major navigation failure on Android TV. Users cannot access Continue Watching, Resume Playback, or top navigation buttons via standard remote control D-Pad input.
- **Recommended Fix**:
  Update `upId` in `HomeParentItemAdapter.kt` to target `R.id.home_preview_info_btt` or dynamically resolve to the lowest visible view in `fragment_home_head_tv` (e.g. `home_watch_child_recyclerview` if populated, or `home_preview_info_btt`).
- **Verification Command / Method**:
  Verify `HomeParentItemAdapter.kt:107` does not reference the non-existent `R.id.tvtypes_chips`.

---

#### - [ ] [ISSUE-NAV-02] Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty
- **File Path & Line Number(s)**:
  - `app/src/main/res/layout/fragment_home_head_tv.xml:48`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt:700-720`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **High**
- **Description**: In `fragment_home_head_tv.xml`, `home_preview_info_btt` hardcodes `android:nextFocusDown="@id/home_watch_child_recyclerview"`. When the user performs a new install or has cleared their watch history, `home_watch_holder` has `isVisible = false`. In `CommonActivity.continueGetNextFocus()`, if the target view is not visible, it attempts to fall back to `home_type_holder`, which is also gone when bookmarks are empty. The focus chain breaks, preventing the user from navigating from the preview banner down into the content rows.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```xml
  <!-- app/src/main/res/layout/fragment_home_head_tv.xml:47-51 -->
  <com.google.android.material.button.MaterialButton
      android:id="@+id/home_preview_info_btt"
      ...
      android:nextFocusDown="@id/home_watch_child_recyclerview" />
  ```
- **Reproduction / Trigger**: Clear watch history and launch CloudStream in TV mode. Focus the hero preview banner button and press `DPAD_DOWN`. Focus gets trapped on the preview button and cannot descend to content rows.
- **Impact Analysis**: Home screen browsing is deadlocked for new users or users with empty watch histories on Android TV devices.
- **Recommended Fix**:
  Dynamically set `nextFocusDownId` in `HomeFragment.kt` based on whether `home_watch_holder.isVisible` is true; if false, point directly to `home_master_recycler` or row 0.
- **Verification Command / Method**:
  Inspect `fragment_home_head_tv.xml` and `HomeFragment.kt` to ensure downward focus resolves to a visible element when watch history is empty.

---

#### - [ ] [ISSUE-NAV-03] Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty
- **File Path & Line Number(s)**:
  - `app/src/main/res/layout/fragment_downloads.xml:303-325`
  - `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:294-297`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **High**
- **Description**: In `fragment_downloads.xml`, `download_list` is tagged with `@string/tv_no_focus_tag` and placed between the top buttons and `download_queue_button`. When `download_list` is empty, `target.isNotEmpty()` in `CommonActivity.kt` evaluates to `false`. `CommonActivity.getNextFocus()` returns `null`. Navigating down from `download_stream_button_tv` or up from `download_queue_button` fails. Once the user navigates into `download_queue_button`, pressing `DPAD_UP` returns null because `download_list` has 0 children, completely trapping focus at the bottom of the screen.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Open Downloads screen with zero downloaded files on Android TV. Navigate to the Queue button at the bottom. Attempt to press `DPAD_UP`. Focus remains stuck on the Queue button.
- **Impact Analysis**: Complete TV D-Pad lockup on the Downloads screen when no downloaded content is present.
- **Recommended Fix**:
  When `cards.value.isEmpty()`, set `download_queue_button.nextFocusUpId = R.id.download_stream_button_tv` and `download_stream_button_tv.nextFocusDownId = R.id.download_queue_button`.
- **Verification Command / Method**:
  Verify D-Pad navigation between `download_stream_button_tv` and `download_queue_button` when `download_list` has zero items.

---

#### - [ ] [ISSUE-MEM-02] SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt:425, 450`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/ChromecastSubtitlesFragment.kt:165, 179`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak)
- **Severity & Priority**: **High**
- **Description**: `CommonActivity.onDialogDismissedEvent` is a static Companion property (`Event<(Int) -> Unit>`). In both `SubtitlesFragment` and `ChromecastSubtitlesFragment`, `onDialogDismissedEvent += ::onDialogDismissed` registers a bound method reference to the Fragment instance. Neither fragment unregisters this listener in `onDestroy()`. Every time the user opens subtitle settings, a new Fragment instance is permanently retained in static memory by `CommonActivity`, leaking Fragment views, bindings, and host contexts.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Open and dismiss Subtitle Settings 5 times during playback. Inspect memory heap: 5 separate instances of `SubtitlesFragment` remain reachable via `CommonActivity.Companion.onDialogDismissedEvent`.
- **Impact Analysis**: Linear accumulation of leaked Fragment instances and Activity references over a single viewing session.
- **Recommended Fix**:
  Add `onDialogDismissedEvent -= ::onDialogDismissed` to `onDestroy()` in both `SubtitlesFragment` and `ChromecastSubtitlesFragment`.
- **Verification Command / Method**:
  Inspect `SubtitlesFragment.kt` and `ChromecastSubtitlesFragment.kt` `onDestroy()` to verify `onDialogDismissedEvent` unregistration.

---

#### - [ ] [ISSUE-MEM-03] ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt:1037-1141`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadViewModel.kt:553-585`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak / Architecture)
- **Severity & Priority**: **High**
- **Description**: Passing an Activity `Context` into ViewModel methods (`checkAndWarnDuplicates`, `showDeleteConfirmationDialog`) violates the Android MVVM lifecycle contract. If the user rotates the device or navigates away while the dialog is visible or during an asynchronous check, the ViewModel holds the destroyed Activity context, and any subsequent window operation causes `android.view.WindowManager$BadTokenException: Unable to add window -- token android.os.BinderProxy is not valid; is your activity running?`.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Trigger duplicate download warning dialog or delete confirmation dialog, then rotate the screen immediately before dismissing. Observe `BadTokenException` crash in Logcat.
- **Impact Analysis**: Application crash on screen rotation or rapid navigation, combined with Activity context retention inside ViewModels.
- **Recommended Fix**:
  Expose dialog events from ViewModels via `SingleLiveEvent` or `SharedFlow<DialogState>`, and have the Fragment/Activity observe and display the `AlertDialog`.
- **Verification Command / Method**:
  Verify ViewModels do not accept `Context` parameters or invoke `AlertDialog.Builder(context).show()`.

---

#### - [ ] [ISSUE-MEM-06] Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultFragmentPhone.kt:195, 361, 461`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Lifecycle / Crash)
- **Severity & Priority**: **High**
- **Description**: In `ResultFragmentPhone.kt`, `player` is initialized as a property `var player: IPlayer = CS3IPlayer()`. In `onDestroyView()`, `playerHostView?.release()` is called, which invokes `player.release()`. When the user navigates to another fragment (such as Player or Settings) and returns via the backstack, `onDestroyView()` has already executed, but the Fragment instance remained alive. In `onBindingCreated`, line 461 re-assigns `playerHostView.player = player` using the previously released, dead player instance. When the user attempts to play a trailer, ExoPlayer throws `IllegalStateException: Player is released`.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Open a movie details page, navigate to another screen, press back to return to the details page, and click to play trailer. The app crashes with `IllegalStateException: Player is released`.
- **Impact Analysis**: Crash on trailer playback following backstack navigation in `ResultFragmentPhone`.
- **Recommended Fix**:
  Re-instantiate `player = CS3IPlayer()` in `onBindingCreated()` or set `playerHostView.player = null` and reinitialize the player instance cleanly on view creation.
- **Verification Command / Method**:
  Verify `ResultFragmentPhone.kt` reallocates `CS3IPlayer()` when view hierarchy is recreated.

---

#### - [ ] [ISSUE-UI-01] Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsPlayer.kt:337, 347`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsPlayerScreen.kt:59, 394`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Concurrency / Main Thread Blocking)
- **Severity & Priority**: **High**
- **Description**: In `SettingsPlayer.kt`, `getFolderSize(cacheDir)` traverses the entire application cache hierarchy recursively on the Main/UI thread during preference binding. Furthermore, clicking the "Clear Video Cache" button executes `cacheDir.deleteRecursively()` synchronously on the UI thread. In an active application with hundreds of megabytes or gigabytes of cached media chunks and HLS segments, this blocks the main thread for 2-10 seconds, causing UI freezes and triggering the system ANR (Application Not Responding) dialog.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Stream several episodes to populate video cache. Open Settings -> Player. Click "Clear Video Cache". Android system logs `StrictModeDiskReadViolation` and `StrictModeDiskWriteViolation`, freezing the UI thread for multiple seconds.
- **Impact Analysis**: Severe UI jank, thread starvation, and ANR crashes on devices with large cache directories or slow flash storage.
- **Recommended Fix**:
  Execute `getFolderSize(cacheDir)` and `cacheDir.deleteRecursively()` inside `withContext(Dispatchers.IO)` and post summary updates to the UI thread upon completion.
- **Verification Command / Method**:
  Run StrictMode thread policy check when opening Settings -> Player and clicking Clear Cache.

---

#### - [ ] [ISSUE-UI-04] Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable`
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/mvvm/Lifecycle.kt:65`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapterPreview.kt:809-838`
- **Domain / Category**: UI Components, TV Navigation & Leaks (UI / Concurrency Logic)
- **Severity & Priority**: **High**
- **Description**: In `Lifecycle.kt`, `View.observeNullable` resolves `owner = this.findViewTreeLifecycleOwner()` (which resolves to the host Fragment or Activity) and then invokes `liveData?.removeObservers(owner)`. Calling `removeObservers(owner)` clears **all** existing observers registered on that LiveData instance for that lifecycle owner. In `HomeParentItemAdapterPreview.kt`, each card item calls `observeNullable` for `viewModel.preview` and `viewModel.resumeWatching`. Every time a new child card binds, it strips the observers of all previously bound cards, completely breaking reactive UI updates across the entire home screen.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // Lifecycle.kt:65-68
  fun <T> View.observeNullable(liveData: LiveData<T>?, action: (T) -> Unit) {
      val owner = this.findViewTreeLifecycleOwner() ?: return
      liveData?.removeObservers(owner)
      liveData?.observe(owner) { action(it) }
  }
  ```
- **Reproduction / Trigger**: Scroll through the Home screen horizontally and vertically. As new cards bind, observe that watch progress and resume status on previously visible cards stop updating when playback status changes.
- **Impact Analysis**: Global breakdown of reactive state observation across RecyclerView card items.
- **Recommended Fix**:
  Do not invoke `removeObservers(owner)` globally on the shared LiveData. Bind each view to a view-attached lifecycle owner or retain specific observer references for clean removal.
- **Verification Command / Method**:
  Verify `Lifecycle.kt:65` does not invoke `removeObservers(owner)` across shared ViewModel LiveData.

---

#### - [ ] [ISSUE-PLY-01] Subtitle Sync Dialog `ConcurrentModificationException` Crash
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:581`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (Player / Concurrency)
- **Severity & Priority**: **High**
- **Description**: ExoPlayer decodes subtitle tracks on a background decoder thread in `CustomDecoder.parse()`. As frames decode, cues are appended to `currentSubtitleCues` (a raw, unsynchronized `ArrayList<SubtitleCue>`). When the user taps the "Subtitle Sync" button in `FullScreenPlayer.kt`, line 581 executes `player.getSubtitleCues().toMutableList()` on the Android Main (UI) thread. Iterating over `currentSubtitleCues` to create the mutable list copy while the background decoder thread concurrently calls `currentSubtitleCues.add(...)` immediately throws `java.util.ConcurrentModificationException`, crashing video playback and closing the app.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // FullScreenPlayer.kt:581
  val cues = player.getSubtitleCues().toMutableList()
  val adapter = SubtitleSyncAdapter(cues) { cue ->
      player.seekTo(cue.startTime)
  }

  // CustomSubtitleDecoderFactory.kt:286, 302, 396-398
  private val currentSubtitleCues: ArrayList<SubtitleCue> = arrayListOf()
  currentSubtitleCues.add(SubtitleCue(cue, currentFrom, currentTo))
  override fun getSubtitleCues(): List<SubtitleCue> {
      return currentSubtitleCues
  }
  ```
- **Reproduction / Trigger**: Play any video stream with active external or embedded subtitles. Rapidly open the Subtitle Sync dialog during playback. The player crashes with `ConcurrentModificationException`.
- **Impact Analysis**: Immediate crash during media playback whenever users adjust subtitle synchronization.
- **Recommended Fix**:
  Use a thread-safe collection such as `CopyOnWriteArrayList<SubtitleCue>` or synchronize both `add()` and `getSubtitleCues()` on a common lock:
  ```kotlin
  private val currentSubtitleCues = java.util.concurrent.CopyOnWriteArrayList<SubtitleCue>()
  ```
- **Verification Command / Method**:
  Verify `currentSubtitleCues` in `CustomSubtitleDecoderFactory.kt` is thread-safe.

---

#### - [ ] [ISSUE-PLY-02] Complete Lack of Audio Focus Loss Handling & Audio Focus Leak
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt:842-857`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:687-691, 863`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (Player / Playback)
- **Severity & Priority**: **High**
- **Description**: In `AppContextUtils.kt`, `requestAudioFocus` creates an `AudioFocusRequest` and dispatches state changes to `onAudioFocusEvent`. However, a repository-wide search confirms that **zero observers or listeners subscribe to `onAudioFocusEvent` anywhere in the app**. When an incoming phone call, alarm, VoIP notification, or GPS direction occurs, CloudStream never ducks or pauses audio, blasting video audio over the call. Furthermore, `abandonAudioFocus` is never called anywhere in the app, meaning CloudStream permanently holds system audio focus until process death.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // AppContextUtils.kt:842-857
  var onAudioFocusEvent = Event<Boolean>()

  fun Context?.requestAudioFocus(): Boolean {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          ...
          .setOnAudioFocusChangeListener { focusChange ->
              onAudioFocusEvent.invoke(focusChange == AudioManager.AUDIOFOCUS_GAIN)
          }
          return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
      }
      return false
  }
  ```
- **Reproduction / Trigger**: Start playing a video. Simulate an incoming phone call via emulator control or trigger Google Assistant. Video audio continues playing at full volume over the phone call.
- **Impact Analysis**: Severe audio playback defect violating Android media playback requirements. Disrespects user privacy and system audio focus rules.
- **Recommended Fix**:
  Configure ExoPlayer's built-in audio focus handling in `CS3IPlayer`:
  ```kotlin
  exoPlayer.setAudioAttributes(
      AudioAttributes.Builder()
          .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
          .setUsage(C.USAGE_MEDIA)
          .build(),
      /* handleAudioFocus = */ true
  )
  ```
  ExoPlayer automatically pauses on focus loss, ducks volume for transient alerts, and releases focus upon playback stop.
- **Verification Command / Method**:
  Verify `CS3IPlayer` configures `setAudioAttributes(..., true)` or that `onAudioFocusEvent` pauses playback on focus loss.

---

#### - [ ] [ISSUE-PLY-03] `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/AbstractPlayerFragment.kt:118-135`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/BaseFragment.kt:178-180`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (Player / Lifecycle & Leak)
- **Severity & Priority**: **High**
- **Description**: In Android's Navigation component architecture, navigating away from a Fragment (such as navigating to details or settings) invokes `onDestroyView()`, keeping the fragment instance alive on the backstack without executing `onDestroy()`. In `AbstractPlayerFragment.kt`, `playerHostView?.release()` is located exclusively in `onDestroy()`. Consequently, when navigating away from the player, ExoPlayer continues decoding video in the background, consuming CPU and battery, and holding hardware `MediaCodec` instances. Returning to the player recreates the view and allocates a second ExoPlayer instance, causing hardware decoder exhaustion crashes (`MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`).
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // AbstractPlayerFragment.kt:118-135
  override fun onDestroy() {
      playerHostView?.release()
      playerHostView = null
      super.onDestroy()
  }
  ```
- **Reproduction / Trigger**: Start video playback. Navigate into another Fragment via NavController. Inspect Logcat: ExoPlayer audio and video threads remain active. On hardware-limited devices (e.g. Android TV), returning triggers `MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`.
- **Impact Analysis**: Hardware decoder leaks, background battery drain, and fatal playback crashes on Android TV and mobile devices.
- **Recommended Fix**:
  Release or pause and detach player resources in `onDestroyView()`:
  ```kotlin
  override fun onDestroyView() {
      playerHostView?.let { player ->
          player.handlePlayerEvent(PlayerEvent.Pause)
          player.release()
      }
      playerHostView = null
      super.onDestroyView()
  }
  ```
- **Verification Command / Method**:
  Verify `playerHostView?.release()` is called in `onDestroyView()`.

---

#### - [ ] [ISSUE-PLY-04] `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGeneratorViewModel.kt:299-305`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (Player / Navigation Logic)
- **Severity & Priority**: **High**
- **Description**: In `PlayerGeneratorViewModel.kt`, the function `loadLinksPrev()` contains a copy-paste error from `loadLinksNext()`. While it properly checks `if (current.hasPrev(episodeIndex))`, it executes `episodeIndex += 1` instead of `episodeIndex -= 1`. When the user is watching an episode (e.g. Episode 3) and clicks the "Previous Episode" button, `episodeIndex` is incremented to 4, loading the *next* episode instead. Repeated clicks continue advancing forward until `episodeIndex` exceeds the total episode count, whereupon `generator.getAll()[episodeIndex]` throws `IndexOutOfBoundsException`, crashing playback.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // PlayerGeneratorViewModel.kt:299-305
  fun loadLinksPrev() {
      val current = generator ?: return
      if (current.hasPrev(episodeIndex)) {
          episodeIndex += 1 // <--- DEFECT: INCREMENTS INSTEAD OF DECREMENTS!
          loadLinks(episodeIndex)
      }
  }
  ```
- **Reproduction / Trigger**: Watch Episode 3 of a TV show. Tap the "Previous Episode" button. Observe that Episode 4 loads instead of Episode 2. Continue clicking until the end of the season is reached, causing an `IndexOutOfBoundsException` crash.
- **Impact Analysis**: Completely inverted playback navigation logic and fatal bounds crash.
- **Recommended Fix**:
  Change line 302 from `episodeIndex += 1` to `episodeIndex -= 1`:
  ```kotlin
  fun loadLinksPrev() {
      val current = generator ?: return
      if (current.hasPrev(episodeIndex)) {
          episodeIndex -= 1
          loadLinks(episodeIndex)
      }
  }
  ```
- **Verification Command / Method**:
  Verify `PlayerGeneratorViewModel.kt:302` decrements `episodeIndex -= 1`.

---

#### - [ ] [ISSUE-PLY-06] Account Data Pollution via Stale `UserPreferenceDelegate` Caching
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/DataStoreHelper.kt:69-91, 105-172`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (Concurrency / Storage)
- **Severity & Priority**: **High**
- **Description**: `DataStoreHelper` is a static JVM singleton object hosting player and user preferences such as `playBackSpeed`, `resizeMode`, `homeBookmarkedList`, and `librarySortingMode`. Each property delegates to `UserPreferenceDelegate`, which caches retrieved values in a private field `private var cache: T? = null`. When the user switches accounts in CloudStream, `DataStoreHelper.currentAccount` is updated, but **`cache` is never cleared or invalidated**. Subsequent reads see `cache != null` and return Account 0's cached preferences to Account 1. Furthermore, mutating any setting in Account 1 writes Account 0's cached state into Account 1's storage, contaminating user profiles.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DataStoreHelper.kt:69-91
  class UserPreferenceDelegate<T>(
      private val key: String,
      private val default: T,
      private val clazz: Class<T>
  ) {
      private var cache: T? = null

      operator fun getValue(thisRef: Any?, property: KProperty<*>): T {
          return cache ?: run {
              val account = DataStoreHelper.currentAccount
              val value = DataStore.getSharedPrefs()
                  .safeGet(DataStoreHelper.getAccountKey(account, key), default, clazz)
              cache = value
              value
          }
      }
  ```
- **Reproduction / Trigger**: Set custom playback speed (e.g. 1.5x) on Account 0. Switch to Account 1. Read `playBackSpeed`; observe that 1.5x is returned from `cache` instead of Account 1's configured preference.
- **Impact Analysis**: Severe cross-account preference and history pollution in multi-user installations.
- **Recommended Fix**:
  Track `cachedAccount` along with `cache`, invalidating the cache whenever `currentAccount` changes:
  ```kotlin
  private var cachedAccount: String? = null
  private var cache: T? = null

  operator fun getValue(thisRef: Any?, property: KProperty<*>): T {
      val currentAccount = DataStoreHelper.currentAccount
      if (cachedAccount != currentAccount || cache == null) {
          val value = DataStore.getSharedPrefs()
              .safeGet(DataStoreHelper.getAccountKey(currentAccount, key), default, clazz)
          cache = value
          cachedAccount = currentAccount
          return value
      }
      return cache ?: default
  }
  ```
- **Verification Command / Method**:
  Verify `UserPreferenceDelegate` invalidates `cache` when `DataStoreHelper.currentAccount` differs.

---

#### - [ ] [ISSUE-COR-25] `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadQueueManager.kt:53-58, 152-160`
- **Domain / Category**: Core Services, Persistence & Concurrency (Concurrency / Storage)
- **Severity & Priority**: **High**
- **Description**: In `DownloadQueueManager.kt`:
  1. `init(context)` is called during `MainActivity.onCreate()`. Because `ioSafe` launches an unmanaged coroutine on the global scope, every screen rotation or Activity recreation launches an additional, perpetual Flow collector on `_queue`. Over time, dozens of parallel collectors compete to serialize and save `QUEUE_KEY` to disk on every single queue change.
  2. `popQueue` reads `_queue.value.firstOrNull()` and subsequently calls `remove(context, first.id)`. When background workers or services call `popQueue` concurrently, both threads read the same `first` element before either has removed it, causing both to return the identical download item and initiate duplicate parallel downloads for the same file.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadQueueManager.kt:53-58, 152-160
  fun init(context: Context) {
      _queue.value = getKey(QUEUE_KEY) ?: emptyList()
      ioSafe {
          _queue.collect { queue ->
              setKey(QUEUE_KEY, queue)
          }
      }
  }

  fun popQueue(context: Context): DownloadQueueItem? {
      val queue = _queue.value
      val first = queue.firstOrNull() ?: return null
      remove(context, first.id)
      return first
  }
  ```
- **Reproduction / Trigger**: Queue multiple downloads. Rotate screen 5 times. Observe multiple concurrent collector jobs writing to disk. Concurrently trigger `popQueue` from download services to observe duplicate download tasks.
- **Impact Analysis**: Coroutine leaks, disk I/O thrashing, duplicate download initiation, and corrupted download files.
- **Recommended Fix**:
  Store and cancel prior collector Job in `init()`, and synchronize `popQueue` atomically:
  ```kotlin
  private var queueJob: Job? = null
  private val queueLock = Any()

  fun init(context: Context) {
      _queue.value = getKey(QUEUE_KEY) ?: emptyList()
      queueJob?.cancel()
      queueJob = ioSafe { _queue.collect { setKey(QUEUE_KEY, it) } }
  }

  fun popQueue(context: Context): DownloadQueueItem? = synchronized(queueLock) {
      val queue = _queue.value
      val first = queue.firstOrNull() ?: return null
      remove(context, first.id)
      return first
  }
  ```
- **Verification Command / Method**:
  Verify `DownloadQueueManager.init` cancels prior jobs and `popQueue` is synchronized.

---

#### - [ ] [ISSUE-SEC-20] Unscoped `mavenLocal()` Artifact Poisoning Exposure
- **File Path & Line Number(s)**: `settings.gradle.kts:15-18`
- **Domain / Category**: Security, Network & Transport Robustness (Security / Gradle)
- **Severity & Priority**: **High**
- **Description**: In `settings.gradle.kts`, `mavenLocal()` is placed before `mavenCentral()` and `jitpack.io` in the global repository resolution order without repository content filtering. Any compromised developer workstation or CI container with a poisoned dependency in `~/.m2/repository` will silently inject malicious substitute artifacts into production builds without warning.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // settings.gradle.kts:15-18
  dependencyResolutionManagement {
      repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
      repositories {
          google()
          mavenLocal()
          mavenCentral()
          maven { url = uri("https://jitpack.io") }
      }
  }
  ```
- **Reproduction / Trigger**: Place a mock artifact with higher version in `~/.m2/repository`. Execute `./gradlew assembleRelease`. Gradle resolves the local mock dependency over official Maven Central releases.
- **Impact Analysis**: Critical supply-chain build vulnerability permitting silent dependency substitution in release artifacts.
- **Recommended Fix**:
  Remove `mavenLocal()` or isolate it behind an explicit opt-in property flag:
  ```kotlin
  if (providers.gradleProperty("enableMavenLocal").orNull == "true") {
      mavenLocal()
  }
  ```
- **Verification Command / Method**:
  Verify `settings.gradle.kts` does not unconditionally include `mavenLocal()`.
"""
