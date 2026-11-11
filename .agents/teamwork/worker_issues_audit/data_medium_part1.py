# data_medium_part1.py - Medium priority issues 1 to 14 (NAV-04..06, MEM-04..05, UI-02..03, UI-05, PLY-05, COR-26..30)

MEDIUM_CHECKLIST_PART1 = [
    "- [ ] **[ISSUE-NAV-04]** Android TV D-Pad Focus Trap in Search Fragment on Empty Search History (`SearchFragment.kt:194, 513`)",
    "- [ ] **[ISSUE-NAV-05]** LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV (`LinearListLayout.kt:191-194`)",
    "- [ ] **[ISSUE-NAV-06]** LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views (`LinearRecycleViewLayoutManager.kt:14-24`)",
    "- [ ] **[ISSUE-MEM-04]** Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates (`AccountSelectActivity.kt:135-187`)",
    "- [ ] **[ISSUE-MEM-05]** Accumulating LiveData Observers in MainActivity Page Observation (`MainActivity.kt:1637-1640`)",
    "- [ ] **[ISSUE-UI-02]** Global `ioSafe` Launches Non-Lifecycle CoroutineScopes in ViewModels, Surviving `onCleared` (`Coroutines.kt:27`, `ResultViewModel2.kt:700-750`)",
    "- [ ] **[ISSUE-UI-03]** IndexOutOfBoundsException in DownloadFragment Stream Dialog Clipboard Access (`DownloadFragment.kt:332-334`)",
    "- [ ] **[ISSUE-UI-05]** Direct Unmanaged ViewModel Instantiation Inside View Adapter (`HomeParentItemAdapterPreview.kt:461`)",
    "- [ ] **[ISSUE-PLY-05]** Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer` (`BaseFetchButton.kt:159-171, 324-330`, `GeneratorPlayer.kt:896, 914, 917`)",
    "- [ ] **[ISSUE-COR-26]** Broken Locking in `AuthRepo.authData()` Reading `cachedAccounts` Under Wrong Lock (`AuthRepo.kt:101-105`, `AccountManager.kt:51, 77-98`)",
    "- [ ] **[ISSUE-COR-27]** `SyncRepo` Swallows `CancellationException` in `runCatching` (`SyncRepo.kt:12-30`)",
    "- [ ] **[ISSUE-COR-28]** Silent Backup Failure Absorption via `PrintWriter` (`BackupUtils.kt:233-235`)",
    "- [ ] **[ISSUE-COR-29]** `ApkInstaller` Leaks `PackageInstallerService` Via Static Inner Class Reference (`PackageInstaller.kt:23-47`)",
    "- [ ] **[ISSUE-COR-30]** `ConsistentLiveData` Race Conditions Between `postValue` and `setValue` (`ConsistentLiveData.kt:15-35`)"
]

MEDIUM_SPECS_PART1 = """
---

#### - [ ] [ISSUE-NAV-04] Android TV D-Pad Focus Trap in Search Fragment on Empty Search History
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchFragment.kt:194, 513`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **Medium**
- **Description**: In `SearchFragment.kt`, `binding.searchFilterType.nextFocusDownId` is set to `R.id.search_history_recycler`. When the user enters the search fragment with empty history or after clearing search history, `search_history_recycler` contains 0 items and has `descendantFocusability = FOCUS_AFTER_DESCENDANTS`. When the user is focused on `searchFilterType` and presses `DPAD_DOWN`, `CommonActivity.getNextFocus()` checks `target.isNotEmpty()`, which returns `false` and yields `null`. Focus cannot proceed down to the search exit target or content list, trapping focus.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // SearchFragment.kt:194
  binding.searchFilterType.nextFocusDownId = R.id.search_history_recycler
  ```
- **Reproduction / Trigger**: Open Search on Android TV with empty search history. Focus the filter chips and press `DPAD_DOWN`. Focus gets trapped.
- **Impact Analysis**: D-Pad navigation lockup on search screen when history is empty.
- **Recommended Fix**:
  Check `historyAdapter.itemCount > 0` before setting `nextFocusDownId = R.id.search_history_recycler`. If empty, point to `R.id.search_autofit_results`.
- **Verification Command / Method**:
  Verify downward focus moves to results or exit target when search history is empty.

---

#### - [ ] [ISSUE-NAV-05] LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/result/LinearListLayout.kt:191-194`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **Medium**
- **Description**: In `LinearListLayout.onInterceptFocusSearch()`, when navigating past currently attached views in the episode list, `getViewFromPos(lookFor)` returns `null`. The layout manager triggers `scrollToPosition(lookFor)` asynchronously and immediately returns `null`. Returning `null` causes the parent RecyclerView/Activity to fall back to default focus search *before* the child view is scrolled into view and laid out. Focus jumps completely out of the episode list into the top player buttons or recommendation cards.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // LinearListLayout.kt:190-195
  val target = getViewFromPos(lookFor) ?: run {
      scrollToPosition(lookFor)
      return null
  }
  ```
- **Reproduction / Trigger**: Scroll down through a 50-episode list on Android TV using D-Pad down. As the list scrolls to unattached off-screen views, focus jumps out of the list to top header elements.
- **Impact Analysis**: Disorienting focus loss during episode list navigation on Android TV.
- **Recommended Fix**:
  Postpone focus search or smooth scroll with an attached `OnScrollListener` or focus listener, keeping focus pinned until the new item view is attached and focused.
- **Verification Command / Method**:
  Verify `LinearListLayout.kt` does not drop focus out of RecyclerView when scrolling to off-screen items.

---

#### - [ ] [ISSUE-NAV-06] LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/widget/LinearRecycleViewLayoutManager.kt:14-24`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **Medium**
- **Description**: `RecyclerView.LayoutManager.getPosition(View)` expects an immediate child view of the RecyclerView. When the focused view is a nested child inside the item view (e.g., a button, image view, or checkbox inside the item row), `getPosition(focused)` returns `RecyclerView.NO_POSITION` (`-1`). Consequently, `position == count - 1` and `position == 0` evaluate to `false`, and the custom edge redirection to `nextFocusDown` or `nextFocusUp` never triggers.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
  ```
- **Reproduction / Trigger**: Focus an inner button within a list item at position 0 on Android TV. Press `DPAD_UP`. Edge focus interception fails because `getPosition(focused)` returns -1.
- **Impact Analysis**: Edge D-Pad navigation redirection fails when nested child views are focused.
- **Recommended Fix**:
  Use `findContainingItemView(focused)?.let { getPosition(it) }` instead of `getPosition(focused)`.
- **Verification Command / Method**:
  Verify `LinearRecycleViewLayoutManager.kt` uses `findContainingItemView(focused)`.

---

#### - [ ] [ISSUE-MEM-04] Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:135-187`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak / UI Logic)
- **Severity & Priority**: **Medium**
- **Description**: In `AccountSelectActivity.kt`, LiveData observers for `selectedKeyIndex` and `isEditing` are declared inside the observer for `accountViewModel.accounts`. Every time `accountViewModel.accounts` emits a new list, a new `AccountAdapter` is created, and new duplicate observers are attached to `selectedKeyIndex` and `isEditing`. These nested observers accumulate across the Activity's lifecycle, resulting in multiple concurrent dispatches to `adapter.notifyDataSetChanged()`.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
- **Reproduction / Trigger**: Add or switch accounts multiple times in `AccountSelectActivity`. Observe exponential growth in observer notifications and redundant adapter data binds.
- **Impact Analysis**: Memory churn, multiple duplicate observer invocations, and redundant UI redraws.
- **Recommended Fix**:
  Move observers for `selectedKeyIndex` and `isEditing` outside the `accounts` observer into `onCreate()`. Initialize `AccountAdapter` once and use `submitList()`.
- **Verification Command / Method**:
  Inspect `AccountSelectActivity.kt` to ensure observers are registered at top-level `onCreate()`.

---

#### - [ ] [ISSUE-MEM-05] Accumulating LiveData Observers in MainActivity Page Observation
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:1637-1640`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak)
- **Severity & Priority**: **Medium**
- **Description**: In `MainActivity.kt`, inside the `page` observer, every page transition attaches an additional observer to `viewModel.favoriteStatus` on the `MainActivity` lifecycle owner. As the user navigates between pages, dozens of duplicate observers accumulate, firing redundantly on every favorite status change.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // MainActivity.kt:1637-1640
  observeNullable(viewModel.page) { ...
      observeNullable(viewModel.favoriteStatus) { ... }
  }
  ```
- **Reproduction / Trigger**: Navigate across bottom navigation tabs 10 times. Update favorite status of any item. Observe the callback executing 10 times in parallel.
- **Impact Analysis**: Compounding observer registrations, redundant Main thread processing, and memory leaks.
- **Recommended Fix**:
  Move `observeNullable(viewModel.favoriteStatus)` to `onCreate()` or unregister the previous observer prior to attaching a new one.
- **Verification Command / Method**:
  Verify `observeNullable(viewModel.favoriteStatus)` is not nested inside another observer.

---

#### - [ ] [ISSUE-UI-02] Global `ioSafe` Launches Non-Lifecycle CoroutineScopes in ViewModels, Surviving `onCleared`
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/Coroutines.kt:27`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt:700-750`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Concurrency / Coroutine Scope Leak)
- **Severity & Priority**: **Medium**
- **Description**: `ioSafe` constructs an unmanaged `CoroutineScope` with a standalone `SupervisorJob()`. When ViewModels call `ioSafe { ... }` instead of `viewModelScope.launchSafe { ... }`, the launched coroutines are completely detached from the ViewModel lifecycle. If the user navigates away or closes the screen, requests launched via `ioSafe` continue executing indefinitely, wasting battery and network bandwidth and attempting to mutate defunct states.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // Coroutines.kt:27
  fun ioSafe(work: suspend (() -> Unit)) =
      CoroutineScope(workerDispatcher + SupervisorJob()).launchSafe { work() }
  ```
- **Reproduction / Trigger**: Open detail screen for a show with multiple providers. Immediately navigate back. Coroutines launched via `ioSafe` continue resolving and fetching data in the background.
- **Impact Analysis**: Leaked coroutine execution, background data consumption, and orphaned state modifications.
- **Recommended Fix**:
  Deprecate `ioSafe` inside ViewModels. Use `viewModelScope.launch(Dispatchers.IO)` so cancellation cascades properly upon `onCleared()`.
- **Verification Command / Method**:
  Verify ViewModels utilize `viewModelScope` rather than standalone `ioSafe` helper.

---

#### - [ ] [ISSUE-UI-03] IndexOutOfBoundsException in DownloadFragment Stream Dialog Clipboard Access
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/download/DownloadFragment.kt:332-334`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Unhandled Exception / NPE)
- **Severity & Priority**: **Medium**
- **Description**: In `DownloadFragment.kt`, when opening the Stream URL dialog, the clipboard manager is queried for the primary clip. If the clipboard service returns a `primaryClip` that has zero items (`itemCount == 0`), calling `getItemAt(0)` throws an unhandled `java.lang.IndexOutOfBoundsException: Index: 0, Size: 0`, crashing the app when opening the stream dialog.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadFragment.kt:332-334
  (activity?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.getItemAt(
      0
  )?.text?.toString()?.let { copy -> ... }
  ```
- **Reproduction / Trigger**: Clear device clipboard or have an empty clip. Click "Play from URL" in Downloads fragment. The app crashes with `IndexOutOfBoundsException`.
- **Impact Analysis**: Immediate crash when opening stream dialog with empty clipboard.
- **Recommended Fix**:
  Guard with `primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)`.
- **Verification Command / Method**:
  Inspect `DownloadFragment.kt:332` to confirm clipboard item count validation.

---

#### - [ ] [ISSUE-UI-05] Direct Unmanaged ViewModel Instantiation Inside View Adapter
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapterPreview.kt:461`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Architecture / ViewModel)
- **Severity & Priority**: **Medium**
- **Description**: In `HomeParentItemAdapterPreview.kt`, clicking on a watch status button directly instantiates `ResultViewModel2()` via its parameterless constructor instead of retrieving the scoped ViewModel via `ViewModelProvider`. This unmanaged instance is discarded immediately after launching coroutines, bypassing ViewModelStore caching, configuration change retention, and lifecycle tracking.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // HomeParentItemAdapterPreview.kt:461
  ResultViewModel2().updateWatchStatus(...)
  ```
- **Reproduction / Trigger**: Tap watch status bookmark button on home preview card. An unmanaged ViewModel is created and discarded.
- **Impact Analysis**: Architectural anti-pattern, wasted allocations, and detached coroutine execution.
- **Recommended Fix**:
  Pass a callback lambda from `HomeFragment` to the adapter, or pass the scoped ViewModel instance down from `HomeFragment`.
- **Verification Command / Method**:
  Verify `HomeParentItemAdapterPreview.kt` does not directly call `ResultViewModel2()`.

---

#### - [ ] [ISSUE-PLY-05] Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer`
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/button/BaseFetchButton.kt:159-171, 324-330`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt:896, 914, 917`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (UI / Threading)
- **Severity & Priority**: **Medium**
- **Description**: In `BaseFetchButton.kt`, `downloadDeleteEvent` and `downloadStatusEvent` are invoked directly from background download workers (such as `VideoDownloadManager` running on `Dispatchers.IO`). The callbacks invoke `resetView()` and `setStatus(status)`, which directly access and mutate Android views (`progressBar.progress = 0`, `button.setImageDrawable(...)`) on the background thread. Similarly, in `GeneratorPlayer.kt:896`, `binding.applyBtt.hideProgress()` and `dialog.dismissSafe(activity)` are invoked inside `ioSafe { ... }`. Touching views from outside the UI thread throws `CalledFromWrongThreadException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BaseFetchButton.kt:159-171
  downloadStatusEvent += { (id, status) ->
      if (id == currentId) {
          setStatus(status)
      }
  }

  // GeneratorPlayer.kt:894-918
  ioSafe {
      ...
      binding.applyBtt.hideProgress() // Line 896
      dialog.dismissSafe(activity) // Line 917
  }
  ```
- **Reproduction / Trigger**: Start download; trigger progress update from worker thread. The app throws `android.view.ViewRootImpl$CalledFromWrongThreadException: Only the original thread that created a view hierarchy can touch its views.`
- **Impact Analysis**: Intermittent UI crashes during download progress and player dialog updates.
- **Recommended Fix**:
  Post UI mutations to the main thread:
  ```kotlin
  downloadStatusEvent += { (id, status) ->
      if (id == currentId) {
          post { setStatus(status) }
      }
  }
  ```
  In `GeneratorPlayer.kt`:
  ```kotlin
  activity?.runOnUiThread {
      binding.applyBtt.hideProgress()
      dialog.dismissSafe(activity)
  }
  ```
- **Verification Command / Method**:
  Verify view modifications in `BaseFetchButton` and `GeneratorPlayer` are dispatched to Main thread.

---

#### - [ ] [ISSUE-COR-26] Broken Locking in `AuthRepo.authData()` Reading `cachedAccounts` Under Wrong Lock
- **File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthRepo.kt:101-105`
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AccountManager.kt:51, 77-98`
- **Domain / Category**: Core Services, Persistence & Concurrency (Concurrency / Core)
- **Severity & Priority**: **Medium**
- **Description**: `AuthRepo.authData()` acquires a synchronization lock on `AccountManager.cachedAccountIds`. However, inside the synchronized block, it reads `AccountManager.cachedAccounts[idPrefix]`. In `AccountManager`, all write mutations to `cachedAccounts` synchronize on `cachedAccounts`, NOT `cachedAccountIds`. Because the reader lock differs from the writer lock, there is zero mutual exclusion between reading and writing `cachedAccounts`. If `updateAccounts` modifies or rehashes the `HashMap` while `authData` is executing, it results in dirty reads or throws `ConcurrentModificationException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // AuthRepo.kt:101-105
  fun authData(idPrefix: String): AuthData? {
      synchronized(AccountManager.cachedAccountIds) {
          return AccountManager.cachedAccounts[idPrefix]?.firstOrNull()
      }
  }

  // AccountManager.kt:51, 77-98
  fun updateAccounts(idPrefix: String) {
      synchronized(cachedAccounts) {
          ...
          cachedAccounts[idPrefix] = ...
      }
  }
  ```
- **Reproduction / Trigger**: Concurrently invoke account synchronization while authenticating or fetching credentials. Dirty reads or `ConcurrentModificationException` occurs.
- **Impact Analysis**: Race conditions and concurrency exceptions during account authentication.
- **Recommended Fix**:
  Synchronize on `AccountManager.cachedAccounts` in `AuthRepo.authData()`:
  ```kotlin
  fun authData(idPrefix: String): AuthData? {
      synchronized(AccountManager.cachedAccounts) {
          return AccountManager.cachedAccounts[idPrefix]?.firstOrNull()
      }
  }
  ```
- **Verification Command / Method**:
  Verify `AuthRepo.kt:102` synchronizes on `AccountManager.cachedAccounts`.

---

#### - [ ] [ISSUE-COR-27] `SyncRepo` Swallows `CancellationException` in `runCatching`
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/syncproviders/SyncRepo.kt:12-30`
- **Domain / Category**: Core Services, Persistence & Concurrency (Coroutines / Cancellation)
- **Severity & Priority**: **Medium**
- **Description**: Kotlin's `runCatching { ... }` catches `Throwable`, which includes `java.util.concurrent.CancellationException`. When a ViewModel's coroutine scope is cancelled (e.g. user navigates away from the screen while a sync call is in flight), the underlying network job is cancelled via `CancellationException`. Because `runCatching` catches `CancellationException` and converts it into `Result.failure(cancellationException)`, the cancellation does not propagate up the coroutine job hierarchy. The caller ViewModel treats it as an API failure rather than a cancellation, leading to inappropriate error toasts, retry attempts, or memory retention.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // SyncRepo.kt:12-30
  suspend fun updateStatus(idPrefix: String, syncId: String, status: AbstractSyncProvider.SyncStatus): Result<Boolean> =
      runCatching {
          val repo = getRepo(idPrefix) ?: return@runCatching false
          repo.updateStatus(syncId, status)
      }
  ```
- **Reproduction / Trigger**: Trigger sync update and immediately exit screen. The ViewModel receives a failure result rather than cancellation and executes error handling logic.
- **Impact Analysis**: Violates structured concurrency; false error reporting on normal navigation.
- **Recommended Fix**:
  Rethrow `CancellationException` or use a cancellation-safe `runCatchingCancellable` wrapper:
  ```kotlin
  inline fun <T> runCatchingCancellable(block: () -> T): Result<T> {
      return try {
          Result.success(block())
      } catch (e: CancellationException) {
          throw e
      } catch (e: Throwable) {
          Result.failure(e)
      }
  }
  ```
- **Verification Command / Method**:
  Verify `SyncRepo.kt` does not swallow `CancellationException`.

---

#### - [ ] [ISSUE-COR-28] Silent Backup Failure Absorption via `PrintWriter`
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:233-235`
- **Domain / Category**: Core Services, Persistence & Concurrency (Data Loss / Reliability)
- **Severity & Priority**: **Medium**
- **Description**: By Java specification (`java.io.PrintWriter`), `PrintWriter` methods (including `print()`, `println()`, `write()`) **suppress all `IOException`s**. If writing fails (e.g. device storage full, write permission revoked, remote document provider disconnected, or truncated socket/pipe), `PrintWriter` does NOT throw an exception; it merely sets an internal boolean flag accessible via `checkError()`. Because `checkError()` is never called in `BackupUtils.kt`, when backup writes fail, `use { ... }` finishes without error, and `CommonActivity.showToast(activity, R.string.backup_success)` is displayed to the user, falsely assuring them that their backup succeeded.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BackupUtils.kt:231-235
  context.contentResolver.openOutputStream(uri)?.use { fileStream ->
      PrintWriter(fileStream).print(backupFile.toJson())
  }
  CommonActivity.showToast(activity, R.string.backup_success, Toast.LENGTH_SHORT)
  ```
- **Reproduction / Trigger**: Attempt backup to a full storage partition or read-only destination. The app displays "Backup Success" while creating an empty 0-byte file.
- **Impact Analysis**: Irreversible data loss and false assurance of data safety.
- **Recommended Fix**:
  Use `BufferedWriter` / `OutputStreamWriter` directly:
  ```kotlin
  context.contentResolver.openOutputStream(uri)?.use { fileStream ->
      fileStream.bufferedWriter().use { writer ->
          writer.write(backupFile.toJson())
          writer.flush()
      }
  } ?: throw IOException("Failed to open output stream for backup URI")
  ```
- **Verification Command / Method**:
  Verify `BackupUtils.kt:233` uses `bufferedWriter()` instead of `PrintWriter`.

---

#### - [ ] [ISSUE-COR-29] `ApkInstaller` Leaks `PackageInstallerService` Via Static Inner Class Reference
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt:23-47`
- **Domain / Category**: Core Services, Persistence & Concurrency (Memory Leak)
- **Severity & Priority**: **Medium**
- **Description**: `delayedInstaller` is a property stored on `companion object ApkInstaller`, which is a static JVM object. `DelayedInstaller` is declared as an `inner class` (not a `nested class`). In Kotlin/Java, an `inner class` holds an implicit, strong reference to its enclosing outer class instance (`ApkInstaller.this`). The outer `ApkInstaller` holds a strong reference to `val service: PackageInstallerService` (which is an active Android `Service` and `Context`). When an update installation is delayed/postponed, `delayedInstaller` is populated with a `DelayedInstaller` instance, permanently preventing `PackageInstallerService` from being garbage collected.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // PackageInstaller.kt:23, 47
  class ApkInstaller(val service: PackageInstallerService) {
      ...
      companion object {
          private var delayedInstaller: DelayedInstaller? = null
      }

      inner class DelayedInstaller(val uri: Uri) { ... }
  }
  ```
- **Reproduction / Trigger**: Trigger an app update that defers installation. Inspect heap for `PackageInstallerService`. It is retained by `ApkInstaller$Companion.delayedInstaller -> ApkInstaller.this -> service`.
- **Impact Analysis**: Memory leak of Android `Service` context and associated resources.
- **Recommended Fix**:
  Make `DelayedInstaller` a top-level or `nested class` (without the `inner` modifier):
  ```kotlin
  class DelayedInstaller(val uri: Uri) { ... }
  ```
- **Verification Command / Method**:
  Inspect `PackageInstaller.kt:47` to ensure `DelayedInstaller` is not an `inner` class.

---

#### - [ ] [ISSUE-COR-30] `ConsistentLiveData` Race Conditions Between `postValue` and `setValue`
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/ConsistentLiveData.kt:15-35`
- **Domain / Category**: Core Services, Persistence & Concurrency (Concurrency / LiveData)
- **Severity & Priority**: **Medium**
- **Description**: `ConsistentLiveData` attempts to provide immediate synchronous reads for `postValue` by tracking `internalValue`. However, `postValue` delegates to Android's `super.postValue(value)` (which schedules a Runnable on the Main thread handler) and then writes `internalValue = value`. Because `internalValue` is not `volatile` and access is not synchronized, if Thread A calls `postValue(V1)` and immediately after Thread B calls `postValue(V2)` or Thread C calls `setValue(V3)` on the Main thread, writes to `internalValue` can be reordered or overwritten in CPU cache. Observers receive values in one order while `getValue()` reads a conflicting state.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // ConsistentLiveData.kt:15-35
  class ConsistentLiveData<T>(private val defaultValue: T) : MutableLiveData<T>(defaultValue) {
      private var internalValue: T = defaultValue

      override fun postValue(value: T) {
          super.postValue(value)
          internalValue = value
      }

      override fun setValue(value: T) {
          internalValue = value
          super.setValue(value)
      }

      override fun getValue(): T {
          return internalValue
      }
  }
  ```
- **Reproduction / Trigger**: Rapidly invoke `postValue` from worker threads while reading `getValue()` on the main thread. State diverges between observer callbacks and `getValue()`.
- **Impact Analysis**: UI and background thread state desynchronization.
- **Recommended Fix**:
  Add `@Volatile` and synchronize updates, or migrate to Kotlin Coroutines `MutableStateFlow`:
  ```kotlin
  class ConsistentLiveData<T>(private val defaultValue: T) : MutableLiveData<T>(defaultValue) {
      @Volatile
      private var internalValue: T = defaultValue
      private val lock = Any()

      override fun postValue(value: T) {
          synchronized(lock) {
              internalValue = value
              super.postValue(value)
          }
      }

      override fun setValue(value: T) {
          synchronized(lock) {
              internalValue = value
              super.setValue(value)
          }
      }
  }
  ```
- **Verification Command / Method**:
  Verify `ConsistentLiveData.kt` marks `internalValue` as `@Volatile` and synchronizes access.
"""
