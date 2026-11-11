# Comprehensive Code Audit Report: Core Services, Concurrency, Storage, and Media Playback

**Target Project**: CloudStream 3 (`app/`)  
**Auditor**: Teamwork Explorer (`explorer_audit_app_core`)  
**Scope**: `services/`, `sync/` & `syncproviders/`, `utils/`, `ui/player/`, `ui/subtitles/`, `mvvm/`  
**Date**: November 11, 2026  
**Status**: Completed  

---

## 1. Executive Summary

A comprehensive, line-by-line audit of the core Android Kotlin codebase was performed across background services, persistence & synchronization repositories, concurrency primitives, download pipelines, MVVM extensions, subtitle parsing, and ExoPlayer video playback infrastructure.

All findings were cross-referenced with `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md` to ensure zero duplicate reporting against existing items (ISSUE-BLD-01..10, ISSUE-COR-01..24, ISSUE-SEC-01..17).

Twelve (12) distinct, high-impact defects were discovered and verified with concrete failure paths:
- **6 High Severity Defects**: Thread safety crashes during playback, unhandled audio focus loss and audio focus leaks, fragment lifecycle hardware resource leaks (MediaCodec/ExoPlayer), episode navigation logic corruption, multi-user preference cache pollution, and download queue race conditions with redundant collector leaks.
- **6 Medium Severity Defects**: Unsynchronized cross-lock reads in authentication, background thread UI manipulation crashes, coroutine cancellation swallowing in sync operations, silent backup data loss via PrintWriter, static memory leaks of Android Services, and race conditions in `ConsistentLiveData`.

---

## 2. Findings Matrix

| Issue ID | Category | Severity | File Path & Lines | Description Summary |
|---|---|---|---|---|
| **ISSUE-APP-01** | Player / Concurrency | **High** | `ui/player/FullScreenPlayer.kt:581`<br>`ui/player/CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398` | Subtitle sync dialog throws `ConcurrentModificationException` when copying cues while ExoPlayer background decoder thread appends cues. |
| **ISSUE-APP-02** | Player / Playback | **High** | `utils/AppContextUtils.kt:842-857`<br>`ui/player/PlayerView.kt:687-691, 863` | Audio focus event has zero observers across entire app; audio focus never released on exit; API < 26 ignored. |
| **ISSUE-APP-03** | Player / Lifecycle & Leak | **High** | `ui/player/AbstractPlayerFragment.kt:118-135`<br>`ui/BaseFragment.kt:178-180` | `playerHostView?.release()` only invoked in `onDestroy()`, not `onDestroyView()`. Fragment backstack navigation leaks ExoPlayer, MediaCodec, and audio sessions. |
| **ISSUE-APP-04** | Player / Logic | **High** | `ui/player/PlayerGeneratorViewModel.kt:299-305` | `loadLinksPrev()` increments `episodeIndex += 1` instead of decrementing `episodeIndex -= 1`, leading to wrong playback order and `IndexOutOfBoundsException`. |
| **ISSUE-APP-05** | Concurrency / Storage | **High** | `utils/DataStoreHelper.kt:69-91, 105-172` | `UserPreferenceDelegate` caches values in memory without invalidation on account change, cross-contaminating settings between user profiles. |
| **ISSUE-APP-06** | Concurrency / Storage | **High** | `utils/downloader/DownloadQueueManager.kt:53-58, 152-160` | Redundant perpetual Flow collectors spawned on every activity recreation; `popQueue` non-atomic read-then-remove race causes duplicate downloads. |
| **ISSUE-APP-07** | Concurrency / Core | **Medium** | `syncproviders/AuthRepo.kt:101-105`<br>`syncproviders/AccountManager.kt:51, 77-98` | `authData()` locks on `cachedAccountIds` but reads `cachedAccounts`, which is mutated under a separate lock `cachedAccounts`, risking `ConcurrentModificationException` and dirty reads. |
| **ISSUE-APP-08** | UI / Threading | **Medium** | `ui/download/button/BaseFetchButton.kt:159-171, 324-330`<br>`ui/player/GeneratorPlayer.kt:896, 914, 917` | Background threads mutate UI views directly (`progressBar.progress`, `dialog.dismissSafe()`, `applyBtt.hideProgress()`), causing `CalledFromWrongThreadException`. |
| **ISSUE-APP-09** | Coroutines / Cancellation | **Medium** | `syncproviders/SyncRepo.kt:12-30` | `runCatching` wraps suspend sync network calls, capturing and swallowing `CancellationException`, which breaks structured coroutine cancellation in ViewModels. |
| **ISSUE-APP-10** | Data Loss / Reliability | **Medium** | `utils/BackupUtils.kt:233-235` | `BackupUtils.backup` writes JSON via `PrintWriter`, which never throws `IOException` on failure. Write errors silently succeed and report success despite 0 bytes written. |
| **ISSUE-APP-11** | Memory Leak | **Medium** | `utils/PackageInstaller.kt:23-47` | `delayedInstaller` static companion property holds an instance of `DelayedInstaller` (an inner class), retaining outer `ApkInstaller` and leaking `PackageInstallerService`. |
| **ISSUE-APP-12** | Concurrency / LiveData | **Medium** | `utils/ConsistentLiveData.kt:15-35` | Concurrent calls to `postValue` and `setValue` race on `internalValue`, causing `getValue()` and LiveData observer emissions to diverge. |

---

## 3. Detailed Defect Analysis

### ISSUE-APP-01: Subtitle Sync Dialog `ConcurrentModificationException` Crash

- **Category**: Player / Concurrency
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:581`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398`

#### Verbatim Code Snippet
In `FullScreenPlayer.kt`:
```kotlin
// Line 581
val cues = player.getSubtitleCues().toMutableList()
val adapter = SubtitleSyncAdapter(cues) { cue ->
    player.seekTo(cue.startTime)
}
```

In `CustomSubtitleDecoderFactory.kt`:
```kotlin
// Line 286
private val currentSubtitleCues: ArrayList<SubtitleCue> = arrayListOf()

// Line 302
currentSubtitleCues.add(SubtitleCue(cue, currentFrom, currentTo))

// Lines 396-398
override fun getSubtitleCues(): List<SubtitleCue> {
    return currentSubtitleCues
}
```

#### Failure Trigger & Impact
ExoPlayer processes subtitle decoding on a dedicated background thread inside `CustomDecoder.parse()`. As frames are decoded, `currentSubtitleCues.add(...)` mutates `currentSubtitleCues` (a raw `java.util.ArrayList`). When the user clicks the "Subtitle Sync" option in `FullScreenPlayer`, line 581 executes `player.getSubtitleCues().toMutableList()` on the Android Main (UI) thread.

Iterating over `currentSubtitleCues` to create the mutable copy while the ExoPlayer decoder thread is concurrently adding decoded cues causes an immediate `java.util.ConcurrentModificationException`, crashing the player and the app.

#### Recommended Fix
Synchronize access to `currentSubtitleCues` or use a thread-safe data structure such as `CopyOnWriteArrayList<SubtitleCue>` or return a synchronized defensive copy:
```kotlin
private val currentSubtitleCues = java.util.concurrent.CopyOnWriteArrayList<SubtitleCue>()
```
Alternatively, synchronize both `add()` and `getSubtitleCues()` on a dedicated lock object:
```kotlin
private val cueLock = Any()

// In decoder:
synchronized(cueLock) {
    currentSubtitleCues.add(SubtitleCue(cue, currentFrom, currentTo))
}

// In getSubtitleCues():
override fun getSubtitleCues(): List<SubtitleCue> {
    return synchronized(cueLock) {
        ArrayList(currentSubtitleCues)
    }
}
```

---

### ISSUE-APP-02: Complete Lack of Audio Focus Loss Handling & Audio Focus Leak

- **Category**: Player / Playback
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt:842-857`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:687-691, 863`

#### Verbatim Code Snippet
In `AppContextUtils.kt`:
```kotlin
// Lines 842-857
var onAudioFocusEvent = Event<Boolean>()

fun Context?.requestAudioFocus(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val audioManager = this?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val playbackAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(playbackAttributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener { focusChange ->
                onAudioFocusEvent.invoke(focusChange == AudioManager.AUDIOFOCUS_GAIN)
            }
            .build()
        return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
    return false
}
```

In `PlayerView.kt`:
```kotlin
// Lines 687-691
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    if (!context.requestAudioFocus()) {
        // focus denied
    }
}
```

#### Failure Trigger & Impact
1. **Zero Observers for Audio Focus**: While `requestAudioFocus` dispatches `onAudioFocusEvent.invoke(focusChange == AudioManager.AUDIOFOCUS_GAIN)`, a repository-wide search confirms that **not a single class or listener registers or observes `onAudioFocusEvent`**. When an incoming phone call, VoIP notification, GPS navigation voice prompt, or external music app takes audio focus, `CS3IPlayer` never pauses or lowers volume (ducking). The app continues blasting audio over the phone call.
2. **Audio Focus Never Released**: `abandonAudioFocusRequest()` or `abandonAudioFocus()` is never invoked anywhere in `PlayerView.release()`, `CS3IPlayer.release()`, or `onDestroy()`. Audio focus is permanently held by CloudStream until OS process termination.
3. **Android < 8.0 (API < 26) Ignored**: `requestAudioFocus()` immediately returns `false` on API < 26, completely bypassing legacy `AudioManager.requestAudioFocus(...)`.

#### Recommended Fix
1. Store the active `AudioFocusRequest` (or listener) and implement `abandonAudioFocus`:
```kotlin
fun Context?.abandonAudioFocus(focusRequest: AudioFocusRequest?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
        val audioManager = this?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }
}
```
2. In `PlayerView.kt`, listen to `onAudioFocusEvent` or integrate ExoPlayer's built-in audio focus handling:
```kotlin
// In CS3IPlayer setup:
exoPlayer.setAudioAttributes(
    AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .setUsage(C.USAGE_MEDIA)
        .build(),
    /* handleAudioFocus = */ true
)
```
Using ExoPlayer's native `setAudioAttributes(..., true)` automates focus loss pause, transient ducking, and focus release upon `exoPlayer.release()`.

---

### ISSUE-APP-03: `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer

- **Category**: Player / Lifecycle & Resource Leak
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/AbstractPlayerFragment.kt:118-135`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/BaseFragment.kt:178-180`

#### Verbatim Code Snippet
In `AbstractPlayerFragment.kt`:
```kotlin
// Lines 118-135
override fun onDestroy() {
    playerHostView?.release()
    playerHostView = null
    super.onDestroy()
}
```

In `BaseFragment.kt`:
```kotlin
// Lines 178-180
override fun onDestroyView() {
    super.onDestroyView()
    _binding = null
}
```

#### Failure Trigger & Impact
In Android's Navigation Architecture, navigating away from a Fragment (e.g., opening settings, opening another screen via NavController, or placing the player fragment on the backstack) triggers `onDestroyView()`, but **does NOT call `onDestroy()`**.

Because `playerHostView?.release()` is placed exclusively in `onDestroy()`:
1. When navigating away, `_binding` is set to `null` in `onDestroyView()`, but `playerHostView` remains active and unreleased.
2. ExoPlayer continues decoding video in the background, consuming CPU, battery, and holding hardware `MediaCodec` instances and audio tracks.
3. When the user navigates back to the player, `onViewCreated` executes, instantiating a brand-new `PlayerView` and allocating a second `ExoPlayer` instance. On devices with limited hardware decoder instances (such as budget phones or Android TVs limited to 1-2 concurrent codecs), initializing the second player fails with `MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`.

#### Recommended Fix
Handle player pausing and detachment in `onDestroyView()` or `onStop()`, and ensure `release()` is properly called:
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

---

### ISSUE-APP-04: `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index

- **Category**: Player / Navigation Logic
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGeneratorViewModel.kt:299-305`

#### Verbatim Code Snippet
```kotlin
// Lines 299-305
fun loadLinksPrev() {
    val current = generator ?: return
    if (current.hasPrev(episodeIndex)) {
        episodeIndex += 1 // <--- DEFECT: INCREMENTS INSTEAD OF DECREMENTS!
        loadLinks(episodeIndex)
    }
}
```

Compare with `loadLinksNext()`:
```kotlin
// Lines 292-297
fun loadLinksNext() {
    val current = generator ?: return
    if (current.hasNext(episodeIndex)) {
        episodeIndex += 1
        loadLinks(episodeIndex)
    }
}
```

#### Failure Trigger & Impact
When a user watches an episode (e.g., Episode 5) and clicks "Previous Episode" (`loadLinksPrev()`), `hasPrev(5)` checks `5 > 0` (true). Then the function executes:
`episodeIndex += 1`
which mutates `episodeIndex` to 6 instead of 4, loading Episode 6 (the *next* episode).

Repeated clicks on "Previous Episode" continuously advance forward until `episodeIndex` exceeds the total episode count, whereupon `generator.getAll()[episodeIndex]` throws `IndexOutOfBoundsException`, crashing playback.

#### Recommended Fix
Change line 302 from `+= 1` to `-= 1`:
```kotlin
fun loadLinksPrev() {
    val current = generator ?: return
    if (current.hasPrev(episodeIndex)) {
        episodeIndex -= 1
        loadLinks(episodeIndex)
    }
}
```

---

### ISSUE-APP-05: Account Data Pollution via Stale `UserPreferenceDelegate` Caching

- **Category**: Concurrency / Storage
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/DataStoreHelper.kt:69-91, 105-172`

#### Verbatim Code Snippet
```kotlin
// Lines 69-91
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

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        cache = value
        val account = DataStoreHelper.currentAccount
        DataStore.getSharedPrefs().safeSet(DataStoreHelper.getAccountKey(account, key), value)
    }
}
```

#### Failure Trigger & Impact
`DataStoreHelper` is a static JVM singleton object hosting properties like:
- `searchPreferenceProvidersStrings`
- `homeBookmarkedList`
- `playBackSpeed`
- `resizeMode`
- `librarySortingMode`

Each of these delegates to an instance of `UserPreferenceDelegate`. The delegate caches the retrieved value in `private var cache: T?`.

When the user switches profiles/accounts in CloudStream (e.g. from Account 0 to Account 1), `DataStoreHelper.currentAccount` changes. However, **`cache` is never cleared or invalidated**. Any subsequent call to `getValue()` sees `cache != null` and immediately returns the cached value belonging to Account 0! Furthermore, calling `setValue()` or saving preferences while in Account 1 will write Account 0's cached state into Account 1. This causes complete data contamination and preference desynchronization between user accounts.

#### Recommended Fix
Track the account ID associated with the cached value, or clear caches on account switch:
```kotlin
class UserPreferenceDelegate<T>(
    private val key: String,
    private val default: T,
    private val clazz: Class<T>
) {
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

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        val currentAccount = DataStoreHelper.currentAccount
        cache = value
        cachedAccount = currentAccount
        DataStore.getSharedPrefs().safeSet(DataStoreHelper.getAccountKey(currentAccount, key), value)
    }
}
```

---

### ISSUE-APP-06: `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race

- **Category**: Concurrency / Storage
- **Severity**: High
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadQueueManager.kt:53-58, 152-160`

#### Verbatim Code Snippet
```kotlin
// Lines 53-58
fun init(context: Context) {
    _queue.value = getKey(QUEUE_KEY) ?: emptyList()
    ioSafe {
        _queue.collect { queue ->
            setKey(QUEUE_KEY, queue)
        }
    }
}

// Lines 152-160
fun popQueue(context: Context): DownloadQueueItem? {
    val queue = _queue.value
    val first = queue.firstOrNull() ?: return null
    remove(context, first.id)
    return first
}
```

#### Failure Trigger & Impact
1. **Collector Leak on Activity Lifecycle**: `DownloadQueueManager.init(context)` is called in `MainActivity.onCreate()`. Because `ioSafe` launches an unmanaged coroutine on the global `ioScope`, every screen rotation, theme toggle, or process recreation invokes `init()` again. This starts an additional, perpetual collector on `_queue`. Over time, dozens of parallel coroutines compete to serialize and write `QUEUE_KEY` to disk via `setKey` on every single queue change.
2. **Non-Atomic `popQueue` Race**: `popQueue` reads `_queue.value.firstOrNull()` and subsequently calls `remove(context, first.id)`. If two background workers or services call `popQueue` concurrently (e.g. `DownloadQueueService` and `VideoDownloadService`), both threads observe the exact same `first` element before either has called `remove`. Both return the same item and initiate duplicate downloads for the same episode, corrupting download files and wasting bandwidth.

#### Recommended Fix
1. Store the queue synchronization Job and cancel prior collectors in `init`:
```kotlin
private var queueSaveJob: Job? = null

fun init(context: Context) {
    _queue.value = getKey(QUEUE_KEY) ?: emptyList()
    queueSaveJob?.cancel()
    queueSaveJob = ioSafe {
        _queue.collect { queue ->
            setKey(QUEUE_KEY, queue)
        }
    }
}
```
2. Make `popQueue` atomic using a Mutex or atomic update:
```kotlin
private val queueLock = Any()

fun popQueue(context: Context): DownloadQueueItem? {
    synchronized(queueLock) {
        val queue = _queue.value
        val first = queue.firstOrNull() ?: return null
        remove(context, first.id)
        return first
    }
}
```

---

### ISSUE-APP-07: Broken Locking in `AuthRepo.authData()` Reading `cachedAccounts` Under Wrong Lock

- **Category**: Concurrency / Core
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthRepo.kt:101-105`
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AccountManager.kt:51, 77-98`

#### Verbatim Code Snippet
In `AuthRepo.kt`:
```kotlin
// Lines 101-105
fun authData(idPrefix: String): AuthData? {
    synchronized(AccountManager.cachedAccountIds) {
        return AccountManager.cachedAccounts[idPrefix]?.firstOrNull()
    }
}
```

In `AccountManager.kt`:
```kotlin
// Lines 51, 77-98
val cachedAccounts: HashMap<String, Array<AuthData>> = hashMapOf()
val cachedAccountIds: HashMap<String, Array<String>> = hashMapOf()

fun updateAccounts(idPrefix: String) {
    synchronized(cachedAccounts) {
        ...
        cachedAccounts[idPrefix] = ...
    }
}
```

#### Failure Trigger & Impact
`AuthRepo.authData()` acquires a lock on `AccountManager.cachedAccountIds`. However, inside the synchronized block, it accesses `AccountManager.cachedAccounts[idPrefix]`.
In `AccountManager`, all write mutations to `cachedAccounts` synchronize on `cachedAccounts`, NOT `cachedAccountIds`.

Because the reader lock (`cachedAccountIds`) differs from the writer lock (`cachedAccounts`), there is zero synchronization between reading and writing `cachedAccounts`. If `updateAccounts` modifies, rehashes, or updates the `HashMap` while `authData` is executing, it results in dirty reads, returning stale/null credentials, or throwing `java.util.ConcurrentModificationException` during account synchronization.

#### Recommended Fix
Synchronize on `AccountManager.cachedAccounts` in `AuthRepo.authData()`:
```kotlin
fun authData(idPrefix: String): AuthData? {
    synchronized(AccountManager.cachedAccounts) {
        return AccountManager.cachedAccounts[idPrefix]?.firstOrNull()
    }
}
```

---

### ISSUE-APP-08: Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer`

- **Category**: UI / Threading
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/button/BaseFetchButton.kt:159-171, 324-330`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt:896, 914, 917`

#### Verbatim Code Snippet
In `BaseFetchButton.kt`:
```kotlin
// Lines 159-171
downloadStatusEvent += { (id, status) ->
    if (id == currentId) {
        setStatus(status)
    }
}
downloadDeleteEvent += { id ->
    if (id == currentId) {
        resetView()
    }
}
```

In `GeneratorPlayer.kt`:
```kotlin
// Lines 894-918
ioSafe {
    ...
    binding.applyBtt.hideProgress() // Line 896
    ...
    showToast(activity, R.string.error, Toast.LENGTH_SHORT) // Line 914
    dialog.dismissSafe(activity) // Line 917
}
```

#### Failure Trigger & Impact
1. In `BaseFetchButton.kt`, `downloadDeleteEvent` and `downloadStatusEvent` are invoked directly from background download workers (such as `VideoDownloadManager` running on `Dispatchers.IO`). The callbacks invoke `resetView()` and `setStatus(status)`, which directly access and mutate Android views (`progressBar.progress = 0`, `button.setImageDrawable(...)`) on the background thread.
2. In `GeneratorPlayer.kt:896`, `binding.applyBtt.hideProgress()` and `dialog.dismissSafe(activity)` are invoked inside `ioSafe { ... }` (`Dispatchers.IO`).

On Android, mutating any UI View from any thread other than the Main (UI) thread throws `android.view.ViewRootImpl$CalledFromWrongThreadException: Only the original thread that created a view hierarchy can touch its views.`

#### Recommended Fix
Ensure all UI updates are posted to the main thread:
In `BaseFetchButton.kt`:
```kotlin
downloadStatusEvent += { (id, status) ->
    if (id == currentId) {
        post { setStatus(status) }
    }
}
downloadDeleteEvent += { id ->
    if (id == currentId) {
        post { resetView() }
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

---

### ISSUE-APP-09: `SyncRepo` Swallows `CancellationException` in `runCatching`

- **Category**: Coroutines / Concurrency
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/SyncRepo.kt:12-30`

#### Verbatim Code Snippet
```kotlin
// Lines 12-30
suspend fun updateStatus(idPrefix: String, syncId: String, status: AbstractSyncProvider.SyncStatus): Result<Boolean> =
    runCatching {
        val repo = getRepo(idPrefix) ?: return@runCatching false
        repo.updateStatus(syncId, status)
    }

suspend fun status(idPrefix: String, syncId: String): Result<AbstractSyncProvider.SyncStatus?> =
    runCatching {
        val repo = getRepo(idPrefix) ?: return@runCatching null
        repo.getStatus(syncId)
    }
```

#### Failure Trigger & Impact
Kotlin standard library's `runCatching { ... }` catches `Throwable`, which includes `java.util.concurrent.CancellationException`.
When a ViewModel's coroutine scope is cancelled (e.g. user navigates away from the screen while a sync call is in flight), the underlying network job is cancelled via `CancellationException`.
Because `runCatching` catches `CancellationException` and converts it into `Result.failure(cancellationException)`, the cancellation does not propagate up the coroutine job hierarchy. The caller ViewModel treats it as an API failure rather than a cancellation, leading to inappropriate error handling, retry attempts, or memory retention of cancelled jobs.

#### Recommended Fix
Rethrow `CancellationException` or use a cancellation-safe `runCatchingSafe` extension:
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

---

### ISSUE-APP-10: Silent Backup Failure Absorption via `PrintWriter`

- **Category**: Data Loss / Reliability
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:233-235`

#### Verbatim Code Snippet
```kotlin
// Lines 231-235
context.contentResolver.openOutputStream(uri)?.use { fileStream ->
    PrintWriter(fileStream).print(backupFile.toJson())
}
CommonActivity.showToast(activity, R.string.backup_success, Toast.LENGTH_SHORT)
```

#### Failure Trigger & Impact
By Java specification (`java.io.PrintWriter`), `PrintWriter` methods (including `print()`, `println()`, `write()`) **suppress all `IOException`s**. If writing fails (e.g. device storage full, write permission revoked, remote document provider disconnected, or truncated socket/pipe), `PrintWriter` does NOT throw an exception; it merely sets an internal boolean flag accessible via `checkError()`.

Because `checkError()` is never called:
1. When backup writes fail, `use { ... }` finishes without error.
2. `CommonActivity.showToast(activity, R.string.backup_success)` is displayed to the user, falsely assuring them that their backup succeeded.
3. In `BackupWorkManager`, the worker completes with `ListenableWorker.Result.success()`.
The backup file on disk is left empty (0 bytes) or truncated, causing silent, irreversible data loss.

#### Recommended Fix
Use `BufferedWriter` / `OutputStreamWriter` directly or inspect `checkError()`:
```kotlin
context.contentResolver.openOutputStream(uri)?.use { fileStream ->
    fileStream.bufferedWriter().use { writer ->
        writer.write(backupFile.toJson())
        writer.flush()
    }
} ?: throw IOException("Failed to open output stream for backup URI")
```

---

### ISSUE-APP-11: `ApkInstaller` Leaks `PackageInstallerService` Via Static Inner Class Reference

- **Category**: Memory Leak
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt:23-47`

#### Verbatim Code Snippet
```kotlin
// Line 23
class ApkInstaller(val service: PackageInstallerService) {
    ...
    companion object {
        private var delayedInstaller: DelayedInstaller? = null
    }

    // Line 47
    inner class DelayedInstaller(val uri: Uri) {
        ...
    }
}
```

#### Failure Trigger & Impact
`delayedInstaller` is a property stored on `companion object ApkInstaller`, which is a static JVM object.
`DelayedInstaller` is declared as an `inner class` (not a `nested class`). In Kotlin/Java, an `inner class` holds an implicit, strong reference to its enclosing outer class instance (`ApkInstaller.this`).
The outer `ApkInstaller` holds a strong reference to `val service: PackageInstallerService` (which is an active Android `Service` and `Context`).

When an update installation is delayed/postponed, `delayedInstaller` is populated with a `DelayedInstaller` instance. This creates a reference chain:
`Companion Object (Static) -> DelayedInstaller -> ApkInstaller -> PackageInstallerService (Android Service Context)`
This permanently prevents the `PackageInstallerService` from being garbage collected, leaking the Android Service and its window/process resources.

#### Recommended Fix
Make `DelayedInstaller` a top-level or `nested class` (without the `inner` modifier), passing only necessary data (or an application context):
```kotlin
class DelayedInstaller(val uri: Uri) {
    ...
}
```

---

### ISSUE-APP-12: `ConsistentLiveData` Race Conditions Between `postValue` and `setValue`

- **Category**: Concurrency / LiveData
- **Severity**: Medium
- **Files**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/ConsistentLiveData.kt:15-35`

#### Verbatim Code Snippet
```kotlin
// Lines 15-35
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

#### Failure Trigger & Impact
`ConsistentLiveData` attempts to provide immediate synchronous reads for `postValue` by tracking `internalValue`. However:
1. `postValue` delegates to Android's `super.postValue(value)` (which schedules a Runnable on the Main thread handler) and then writes `internalValue = value`.
2. Because `internalValue` is not `volatile` and access is not synchronized, if Thread A calls `postValue(V1)` and immediately after Thread B calls `postValue(V2)` or Thread C calls `setValue(V3)` on the Main thread, writes to `internalValue` can be reordered or overwritten in CPU cache.
3. Observers on the Main thread will receive values dispatched in one order, while any thread calling `getValue()` reads `internalValue` in a completely conflicting state. This breaks consistency guarantees and causes data desynchronization across UI and background components.

#### Recommended Fix
Use `@Volatile` or synchronize state transitions, or adopt Kotlin Coroutines `StateFlow`:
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

    override fun getValue(): T {
        return internalValue
    }
}
```

---

## 4. Verification Methods

1. **Static Analysis & Inspection**:
   - Inspect files using `read_file` to confirm line numbers and verbatim syntax.
2. **Unit Test Compilation & Execution**:
   - Run Gradle test suite:
     ```powershell
     ./gradlew testDebugUnitTest
     ```
3. **Specific Defect Reproduction Scenarios**:
   - **ISSUE-APP-01**: Play a video with external subtitles; repeatedly open and close the Subtitle Sync dialog during playback.
   - **ISSUE-APP-02**: Start video playback; trigger an incoming phone call or launch Google Maps navigation; verify audio does not pause or duck, and verify `abandonAudioFocus` is never called when playback is stopped.
   - **ISSUE-APP-03**: Start playback; navigate into another Fragment; inspect profiler for active MediaCodec and ExoPlayer audio threads; return to player and check for duplicate player allocation.
   - **ISSUE-APP-04**: Watch Episode 3; click "Previous Episode"; observe episode index advancing to Episode 4 instead of Episode 2.
   - **ISSUE-APP-05**: Configure custom settings on Account 0; switch to Account 1; observe Account 0's settings returned via `UserPreferenceDelegate`.
   - **ISSUE-APP-06**: Rotate screen 5 times; inspect running Coroutines for `DownloadQueueManager._queue.collect`; observe duplicate jobs.
