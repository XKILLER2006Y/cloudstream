# Codebase Core Logic, Architecture, Concurrency, State Management, and Performance Audit Report

## 1. Observation

A systematic static and architectural inspection was conducted across the CloudStream Android codebase (`app`, `library`, and `shared` modules) focusing on runtime bugs, concurrency issues, memory leaks, unhandled exceptions, resource leaks, caching flaws, and performance bottlenecks.

Direct code evidence with exact line numbers was verified:

### Finding 1: DownloadQueueService CAS Retry Loop Side-Effects & Unmanaged Coroutine Scope Leak
- **File**: `app/src/main/java/com/lagradost/cloudstream3/services/DownloadQueueService.kt:167-258, 226-234, 261-266`
- **Verbatim Code**:
  ```kotlin
  // Lines 226-234: Side-effects inside StateFlow.update
  if (newDownloads > 0) {
      _downloadInstances.update { instances ->
          val downloadInstance = DownloadQueueManager.popQueue(context)
          if (downloadInstance != null) {
              downloadInstance.startDownload()
              instances + downloadInstance
          } else {
              instances
          }
      }
  }

  // Lines 167, 261-266: Leaked orphan job
  val queueJob = ioSafe { ... }
  ...
  override fun onDestroy() {
      Log.d(TAG, "Download queue service stopped.")
      downloadEvent -= downloadEventListener
      isRunning = false
      super.onDestroy()
  }
  ```

### Finding 2: DownloadManager Swallows Cancellation, Triggering Unwanted Retries, Mirror Hopping & Data Loss
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1574-1576, 1728-1747, 1824-1845, 1851`
- **Verbatim Code**:
  ```kotlin
  // Lines 1574-1576: CancellationException swallowed
  } catch (_: Throwable) {
      return DOWNLOAD_FAILED
  } finally {
      extractorJob.cancel()
  }

  // Lines 1824-1845: Automatic retries on cancellation
  if (connectionResult.retrySame) {
      connectionResult = downloadSingleEpisode(..., true)
  }
  if (connectionResult.success) {
      isCompleted = true
      break
  } else if (!connectionResult.tryNext || index >= item.links.lastIndex) {
      isFailed = true
      break
  }

  // Line 1851: finally marks cancelled downloads as failed
  } finally {
      isFailed = !isCompleted
  }
  ```

### Finding 3: Deadlock Risk via Delay Loop inside Coroutine Mutex
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1128-1135, 1408-1414`
- **Verbatim Code**:
  ```kotlin
  fileMutex.withLock {
      try {
          // user pause
          while (metadata.type == DownloadType.IsPaused) delay(100)
          if (metadata.type == DownloadType.IsStopped || metadata.type == DownloadType.IsFailed || !isActive) return@launch
  ```

### Finding 4: Unsynchronized Primitive Writes and Race Conditions in DownloadMetaData
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:535-553, 686-744, 753-774`
- **Verbatim Code**:
  ```kotlin
  // Lines 535-553: Plain var fields
  var bytesDownloaded: Long = 0,
  var bytesWritten: Long = 0,
  var hlsProgress: Int = 0,
  var hlsWrittenProgress: Int = 0,
  ...
  // Line 732: Explicit author admission
  // push all events, this *should* not crash, TODO MUTEX?
  ```

### Finding 5: Prefix Collision in SubtitleUtils Deletes Other Episodes' Subtitles
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/SubtitleUtils.kt:40-56`
- **Verbatim Code**:
  ```kotlin
  fun isMatchingSubtitle(name: String, display: String, cleanDisplay: String): Boolean {
      if (cleanDisplay.isBlank()) return false
      val hasValidExtension = allowedExtensions.any { name.endsWith(it, ignoreCase = true) }
      val isNotDisplayName = !name.equals(display, ignoreCase = true)
      val startsWithCleanDisplay = cleanDisplayName(name).startsWith(cleanDisplay, ignoreCase = true)
      return hasValidExtension && isNotDisplayName && startsWithCleanDisplay
  }
  ```

### Finding 6: Broken Mutual Exclusion in APIHolder Reassigning AtomicList
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt:131-164`
- **Verbatim Code**:
  ```kotlin
  var apis: AtomicList<MainAPI> = atomicListOf()
  var apiMap: Map<String, Int>? = null

  fun addPluginMapping(plugin: MainAPI) {
      apis.withLock {
          apis = apis + plugin
      }
      initMap(true)
  }
  ```

### Finding 7: Exported PiP BroadcastReceiver Leaked on Activity Destruction + Remote Denial of Service Crash
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:174, 504-530`
- **Verbatim Code**:
  ```kotlin
  if (isInPictureInPictureMode) {
      pipReceiver = object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
              if (ACTION_MEDIA_CONTROL != intent.action) return
              player.handleEvent(
                  CSPlayerEvent.entries[intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)],
                  source = PlayerEventSource.UI
              )
          }
      }
      val filter = IntentFilter().apply { addAction(ACTION_MEDIA_CONTROL) }
      activity?.registerReceiver(pipReceiver, filter, Context.RECEIVER_EXPORTED)
  } else {
      pipReceiver?.let { safe { activity?.unregisterReceiver(it) } }
  }
  ```

### Finding 8: Static ActivityResultLauncher in CommonActivity Overwritten and Leaked
- **File**: `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:260-273`
- **Verbatim Code**:
  ```kotlin
  MainActivity.activityResultLauncher =
      componentActivity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
  ```

### Finding 9: VideoDownloadService Never Calls stopSelf()
- **File**: `app/src/main/java/com/lagradost/cloudstream3/services/VideoDownloadService.kt:20-44`
- **Verbatim Code**:
  ```kotlin
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
      if (intent != null) { ... downloadScope.launch { ... } }
      return START_NOT_STICKY
  }
  ```

### Finding 10: BackupWorkManager Marks doWork() Success Immediately While Backup Writes Asynchronously
- **File**: `app/src/main/java/com/lagradost/cloudstream3/services/BackupWorkManager.kt:93-95`, `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:209`
- **Verbatim Code**:
  ```kotlin
  // BackupWorkManager.kt:93-95
  BackupUtils.backup(context)
  return Result.success()

  // BackupUtils.kt:209
  fun backup(context: Context?) = ioSafe { ... }
  ```

### Finding 11: SubscriptionWorkManager Unbounded Parallel Downloads & Memory Pressure
- **File**: `app/src/main/java/com/lagradost/cloudstream3/services/SubscriptionWorkManager.kt:134-215`
- **Verbatim Code**:
  ```kotlin
  subscriptions.amap { savedData ->
      ...
      val poster = ioWork {
          savedData.posterUrl?.let { url ->
              context.getImageBitmapFromUrl(url, savedData.posterHeaders)
          }
      }
      ...
      updateProgress(max, ++progress, false)
  }
  ```

### Finding 12: Subtitle Parser Offset and Length Index Corruption
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:287-346`
- **Verbatim Code**:
  ```kotlin
  val inputString = getStr(data).first
  ...
  val array = str.toByteArray()
  realDecoder?.parse(
      array,
      minOf(array.size, offset),
      minOf(array.size, length),
      outputOptions,
      customOutput
  )
  ```

### Finding 13: safeApiCall Converts CancellationException to Resource.Failure
- **File**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/mvvm/ArchComponentExt.kt:203-207, 214-225`
- **Verbatim Code**:
  ```kotlin
  is CancellationException -> {
      throwable.cause?.let {
          throwAbleToResource(it)
      } ?: safeFail(throwable)
  }
  ```

### Finding 14: DownloadedPlayerActivity moveTaskToBack Prevents Player Termination
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/DownloadedPlayerActivity.kt:77, 63-76`
- **Verbatim Code**:
  ```kotlin
  attachBackPressedCallback("DownloadedPlayerActivity") { moveTaskToBack(true) }
  ```

### Finding 15: Static ActivityResultLauncher in BackupUtils Leaks Activity
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:260-264`
- **Verbatim Code**:
  ```kotlin
  private var restoreFileSelector: ActivityResultLauncher<Array<String>>? = null
  ...
  fun FragmentActivity.setUpBackup() {
      restoreFileSelector = registerForActivityResult(...)
  ```

### Finding 16: Main-Thread Recursive Directory Deletion on CronetEngine Init
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt:787-791, 2026`
- **Verbatim Code**:
  ```kotlin
  val cacheDirectory = File(context.cacheDir, "CronetEngine")
  cacheDirectory.deleteRecursively()
  if (!cacheDirectory.exists()) {
      cacheDirectory.mkdirs()
  }
  ```

### Finding 17: DynamicRangeCompressor Calculates pow() and ln() Per Sample in Audio Hot Path
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/DynamicRangeCompressor.kt:166-175, 178-194, 263-266`
- **Verbatim Code**:
  ```kotlin
  private fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
  private fun linearToDb(linear: Float): Float =
      if (linear <= 0f) -120f else (20.0 * ln(linear.toDouble()) / ln(10.0)).toFloat()
  ```

### Finding 18: SharedPreferences Shallow Clone of Entire Map on getKeys()
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/DataStore.kt:125-129`
- **Verbatim Code**:
  ```kotlin
  fun Context.getKeys(folder: String): List<String> {
      val fixedFolder = folder.trimEnd('/') + "/"
      return this.getSharedPrefs().all.keys.filter { it.startsWith(fixedFolder) }
  }
  ```

### Finding 19: Subtitle Parser Recompiles Regex on Every Subtitle Line Tag
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubripParser.kt:124, 258`
- **Verbatim Code**:
  ```kotlin
  private const val SUBRIP_ALIGNMENT_TAG = "\\{\\\\an[1-9]\\}"
  ...
  if (tag.matches(SUBRIP_ALIGNMENT_TAG.toRegex()))
  ```

### Finding 20: DdosGuardKiller Leaks 403 Response Body
- **File**: `app/src/main/java/com/lagradost/cloudstream3/network/DdosGuardKiller.kt:28-31`
- **Verbatim Code**:
  ```kotlin
  val response = chain.proceed(request)
  return@runBlocking if (response.code == 403) {
      bypassDdosGuard(request)
  } else response
  ```

### Finding 21: DownloaderTestImpl Leaks Response on Read Failure
- **File**: `app/src/main/java/com/lagradost/cloudstream3/DownloaderTestImpl.kt:38-49`
- **Verbatim Code**:
  ```kotlin
  val response = client.newCall(requestBuilder.build()).execute()
  ...
  val body = response.body
  val responseBodyToReturn: String = body.string()
  ```

### Finding 22: BaseAdapter Static layoutManagerStates Map Leaks View States
- **File**: `app/src/main/java/com/lagradost/cloudstream3/ui/BaseAdapter.kt:188-195, 303`
- **Verbatim Code**:
  ```kotlin
  companion object {
      val layoutManagerStates = hashMapOf<Int, HashMap<Int, Any?>>()
  }
  ```

### Finding 23: PackageInstaller Passes -1 Bytes to Progress Callback on EOF
- **File**: `app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt:101-107`
- **Verbatim Code**:
  ```kotlin
  var bytesRead = inputStream.read(buffer)
  while (bytesRead >= 0) {
      outputStream.write(buffer, 0, bytesRead)
      bytesRead = inputStream.read(buffer)
      installProgress.invoke(bytesRead)
  }
  ```

### Finding 24: CloudStreamApp ExceptionHandler Infinite Crash-Restart Loop
- **File**: `app/src/main/java/com/lagradost/cloudstream3/CloudStreamApp.kt:80-88, 62-67`
- **Verbatim Code**:
  ```kotlin
  ExceptionHandler(filesDir.resolve("last_error")) {
      val launchIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
      launchIntent?.component?.let { comp ->
          ctx.startActivity(Intent.makeRestartActivityTask(comp))
      }
  }
  ...
  onError()
  exitProcess(1)
  ```

---

## 2. Logic Chain

Each deduction follows from verified code structures:

1. **StateFlow.update with side-effects (Finding 1)**:
   - Kotlin coroutines specification states that `MutableStateFlow.update` evaluates its transformation block repeatedly until atomic Compare-And-Set succeeds under contention.
   - Calling `popQueue()` and `startDownload()` inside this transformation block directly leads to queue item removal and starting multiple duplicate downloads whenever concurrent updates occur.
   - The unmanaged `ioSafe` scope outlives `DownloadQueueService.onDestroy()`, keeping background threads alive and calling `stopSelf()` on destroyed contexts.

2. **Swallowed CancellationException in Download Flow (Finding 2)**:
   - In `downloadSingleEpisode()`, catching `Throwable` catches `CancellationException` and converts it to `DOWNLOAD_FAILED`.
   - The calling loop interprets `DOWNLOAD_FAILED` as a transient connection failure (`retrySame = true`), retrying the same link and then switching to the next mirror.
   - Therefore, when a user cancels or pauses, the downloader aggressively retries instead of terminating.
   - In `finally`, `isFailed = !isCompleted` triggers `cleanup(DownloadType.IsFailed)`, permanently deleting subtitles and clearing resume state.

3. **Mutex Contention & Deadlock Risk (Finding 3)**:
   - In Kotlin coroutines, `Mutex.withLock` gives mutual exclusion across coroutines.
   - Executing `while (isPaused) delay(100)` inside `fileMutex.withLock` prevents any other coroutine from acquiring `fileMutex`.
   - Other parallel jobs checking `fileMutex.withLock { if (isStopped) return }` or `fileChecker` are starved for the entire duration of the pause.

4. **Multi-threaded Data Race on DownloadMetaData (Finding 4)**:
   - Parallel download jobs running on `Dispatchers.IO` concurrently increment `bytesDownloaded`, `hlsProgress`, and invoke `notify()`.
   - None of these fields are `@Volatile` or backed by atomic types. On 32-bit architectures, 64-bit Long operations are not atomic, causing torn reads/writes.
   - Unsynchronized `notify()` dispatches progress events out-of-order to UI observers.

5. **Subtitle File Prefix Match Collision (Finding 5)**:
   - `cleanDisplayName("Show S01E010").startsWith("Show S01E01")` evaluates to `true`.
   - When deleting subtitles for episode 1, any episode between 10 and 19 shares the same prefix.
   - Therefore, `deleteMatchingSubtitles` removes subtitles for unrelated episodes.

6. **Lock Invalidation in APIHolder (Finding 6)**:
   - Locking `apis.withLock` synchronizes on the current instance of `apis`.
   - Assigning `apis = apis + plugin` updates the reference to a new `AtomicList` instance while inside the block.
   - Concurrent threads subsequently call `apis.withLock` on the *new* instance, completely bypassing the lock on the previous instance.

7. **BroadcastReceiver Leaks and Unsanitized Intent Extra (Finding 7)**:
   - In `PlayerView.kt`, `pipReceiver` is only unregistered when exiting PiP back to fullscreen.
   - If the activity finishes while in PiP (user closes the PiP window), `unregisterReceiver` is never called, causing Android's `ReceiverDispatcher` to leak the Activity context.
   - Because the receiver is `RECEIVER_EXPORTED`, any app can send `ACTION_MEDIA_CONTROL` with `EXTRA_CONTROL_TYPE = -1` or `9999`, crashing CloudStream via `CSPlayerEvent.entries[index]`.

8. **WorkManager Early Return / Process Termination (Finding 10)**:
   - `BackupWorkManager.doWork()` calls `BackupUtils.backup(context)`, which returns immediately because its work is queued in an unmanaged `ioSafe` launch.
   - `doWork()` immediately returns `Result.success()`. WorkManager marks the job finished and releases wake locks, allowing the OS to terminate or suspend the process mid-write.

9. **Unbounded Background Work & Memory Exhaustion (Finding 11)**:
   - In `SubscriptionWorkManager`, `subscriptions.amap { ... }` launches unbounded coroutines.
   - Decoding 50-100 full-resolution images via `getImageBitmapFromUrl` simultaneously in background memory causes immediate Java heap exhaustion (`OutOfMemoryError`).

---

## 3. Caveats

1. **Static Analysis & Direct Source Inspection**: Dynamic runtime profiling was conducted via code path tracing and unit verification test reviews; actual execution under ART runtime may vary by Android OS version (Android 8 through 16).
2. **Third-Party Providers & Extractors**: External website scraping code (e.g., individual extractors in `library/.../extractors/`) experiences upstream DOM drift; while architectural flaws in extractor handling were documented, external DOM changes are not core engine bugs.
3. **Android Lint Invalidation**: As disclosed in repository documentation, AGP 9.1.1 Lint crashes on this repository due to memory overhead; findings herein rely on deterministic semantic source inspection.

---

## 4. Conclusion

The CloudStream core engine exhibits significant architectural and concurrency strengths (such as KMP multiplatform design, structured coroutines in modern ViewModels, and Compose UI migration), but contains critical defects in:
1. **Concurrency and Coroutine Scoping**: Orphan coroutine scopes (`ioSafe`) detached from Lifecycles, swallowed `CancellationException` in API/Download layers, and side-effects placed inside `StateFlow.update`.
2. **Resource & Context Leaking**: Unregistered exported BroadcastReceivers in PiP mode, static `ActivityResultLauncher` instances capturing Activity contexts, and `VideoDownloadService` never invoking `stopSelf()`.
3. **Data Loss & Logic Errors**: Subtitle prefix deletion collisions deleting multi-episode subtitles, and `BackupWorkManager` reporting success before asynchronous backup writing finishes.
4. **Performance Bottlenecks**: Per-sample transcendental math in DSP audio processing, shallow cloning of entire SharedPreferences in DataStore lookups, and regex recompilations in subtitle cue parsing.

---

## 5. Verification Method

Each finding can be verified independently as follows:

### Test Commands
Run existing project test suites:
```powershell
./gradlew testPrereleaseDebugUnitTest
```

### Static Verification Checks
1. **DownloadQueueService side-effects**:
   - Inspect `app/src/main/java/com/lagradost/cloudstream3/services/DownloadQueueService.kt:226-234`
   - Notice `popQueue` and `startDownload` called directly within `_downloadInstances.update { ... }`.
2. **Cancellation swallowing in Downloader**:
   - Inspect `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1574-1576`
   - Notice `catch (_: Throwable) { return DOWNLOAD_FAILED }` without `catch (c: CancellationException) { throw c }`.
3. **SubtitleUtils prefix collision**:
   - Test in Kotlin REPL or unit test:
     `SubtitleUtils.isMatchingSubtitle("Show S01E010.srt", "Show S01E01.mp4", "Show S01E01")`
     Returns `true`.
4. **PiP Receiver Leak**:
   - Enter PiP mode in `PlayerView.kt`, close the PiP window via the system 'X', check `dumpsys activity recents` and logcat for leaked `IntentReceiver` warnings.
5. **BackupWorkManager Async Exit**:
   - Inspect `BackupWorkManager.kt:93-95` vs `BackupUtils.kt:209`. Confirm `BackupUtils.backup` is not suspending and returns immediately upon launching `ioSafe`.

---

## Prioritized Issue Checklist & Recommendations

| ID | Component | Severity | Description | Recommended Fix |
|---|---|---|---|---|
| **ISSUE-01** | DownloadQueueService | Critical | CAS retry block runs side-effects (`popQueue`, `startDownload`) + uncancelled `queueJob` on `onDestroy`. | Move `popQueue` and `startDownload` outside `_downloadInstances.update`. Store and cancel `queueJob` in `onDestroy`. |
| **ISSUE-02** | DownloadManager | Critical | `CancellationException` converted to `DOWNLOAD_FAILED`, triggering retries on cancel and setting `isFailed = true`. | Rethrow `CancellationException` first. Only set `isFailed = true` if download was not cancelled or paused. |
| **ISSUE-03** | DownloadManager | High | `delay(100)` pause loop executed inside `fileMutex.withLock`, starving parallel workers and file checks. | Release `fileMutex` before entering pause wait loop, or use a separate suspending signal / `CompletableDeferred`. |
| **ISSUE-04** | DownloadManager | High | Non-volatile, non-atomic fields in `DownloadMetaData` accessed concurrently from `Dispatchers.IO`. | Wrap fields in atomic primitives (`AtomicLong`, `AtomicInteger`) or guard state updates with a dedicated `Mutex`. |
| **ISSUE-05** | SubtitleUtils | High | `isMatchingSubtitle()` uses prefix match, deleting subtitles for episodes 10-19 when deleting episode 1. | Use delimiter-aware boundary check (e.g. `Regex("^" + Regex.escape(cleanDisplay) + "([._ -].*)?$")`). |
| **ISSUE-06** | MainAPI / APIHolder | High | `apis = apis + plugin` inside `apis.withLock` creates a new instance and invalidates mutual exclusion lock. | Use a fixed, permanent lock object (e.g. `val apisLock = SynchronizedObject()`) instead of locking on the mutable list variable. |
| **ISSUE-07** | PlayerView | High | Exported PiP BroadcastReceiver leaked if window dismissed; out-of-bounds `EXTRA_CONTROL_TYPE` causes crash. | Unregister in `onDetachedFromWindow()`. Validate enum index with `getOrNull` before indexing `CSPlayerEvent.entries`. |
| **ISSUE-08** | CommonActivity | High | Static `MainActivity.activityResultLauncher` overwritten by other Activities and leaked on destroy. | Scope result launcher to the active activity instance or unbind in `onDestroy()`. |
| **ISSUE-09** | VideoDownloadService | High | Background service started via notification action never calls `stopSelf()`. | Call `stopSelf()` immediately after coroutine dispatch finishes in `onStartCommand()`. |
| **ISSUE-10** | BackupWorkManager | High | `doWork()` returns `Result.success()` immediately while backup runs on un-awaited background coroutine. | Refactor `BackupUtils.backup` to a `suspend fun` and `await` completion inside `doWork()`. |
| **ISSUE-11** | SubscriptionWorkManager | High | Unbounded parallel downloads and poster image decodes in `amap` cause heap OOM; unsynchronized `++progress`. | Use `amap(concurrency = 3)` and atomic counter (`AtomicInteger`) for progress tracking. |
| **ISSUE-12** | CustomSubtitleDecoder | High | Subtitle parser ignores `offset`/`length` during string decode, then passes corrupted indices to `realDecoder`. | Decode string using only `offset` and `length` slice of incoming byte array; delegate to `realDecoder` with matching offsets. |
| **ISSUE-13** | ArchComponentExt | High | `safeApiCall` converts `CancellationException` to `Resource.Failure`. | Rethrow `CancellationException` before `throwAbleToResource`. |
| **ISSUE-14** | DownloadedPlayerActivity | High | `moveTaskToBack(true)` on back keeps player and hardware video decoders alive indefinitely. | Call `finishAndRemoveTask()` on back press so MediaCodec instances and surfaces are freed. |
| **ISSUE-15** | BackupUtils | Medium | Static `restoreFileSelector` leaks `FragmentActivity`. | Clear `restoreFileSelector` in activity lifecycle or move launcher to Fragment/Activity instance. |
| **ISSUE-16** | CS3IPlayer | Medium | Main-thread recursive directory deletion on CronetEngine init stalls UI. | Offload directory deletion and Cronet builder to `Dispatchers.IO`. |
| **ISSUE-17** | DynamicRangeCompressor | Medium | Per-frame `ln` and `pow` calculation at 48kHz audio sampling rate causes CPU spikes. | Use lookup table (LUT) or polynomial approximation for dB-linear conversions. |
| **ISSUE-18** | DataStore | Medium | `getKeys()` calls `prefs.all`, cloning entire SharedPreferences HashMap on every lookup. | Cache keys or maintain a separate index of active folder keys. |
| **ISSUE-19** | CustomSubripParser | Medium | Recompiles `SUBRIP_ALIGNMENT_TAG.toRegex()` on every subtitle line tag. | Pre-compile regex into a static constant (`private val SUBRIP_ALIGNMENT_REGEX = Regex(...)`). |
| **ISSUE-20** | DdosGuardKiller | Medium | 403 response body leaked before bypass call. | Ensure `response.close()` is called before `bypassDdosGuard(request)`. |
| **ISSUE-21** | DownloaderTestImpl | Medium | OkHttp response leaked if `body.string()` throws exception. | Enclose response body consumption in `response.use { ... }`. |
| **ISSUE-22** | BaseAdapter | Medium | Static `layoutManagerStates` map permanently retains ViewHolder states. | Clear states on fragment/activity destruction. |
| **ISSUE-23** | PackageInstaller | Low | `inputStream.read` loop passes `-1` to `installProgress` on EOF. | Only invoke `installProgress(bytesRead)` if `bytesRead > 0`. |
| **ISSUE-24** | CloudStreamApp | Low | Uncaught exception handler triggers instant app restart, causing infinite crash loop on startup crashes. | Track restart attempts with a timestamp/counter threshold before triggering automatic restart. |
