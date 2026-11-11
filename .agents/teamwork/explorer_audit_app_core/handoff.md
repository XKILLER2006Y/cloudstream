# Handoff Report: Core Services, Storage, Concurrency, and Media Playback Audit

**Agent**: `explorer_audit_app_core`  
**Milestone**: Explorer Audit Core Application Layers  
**Date**: November 11, 2026  
**Type**: Hard Handoff (Investigation Complete)  

---

## 1. Observation

Direct line-by-line inspection of the CloudStream 3 codebase (`app/`) revealed twelve (12) distinct architectural, concurrency, lifecycle, and logical defects. None of these duplicate any existing issue in `ISSUES.md`.

Key verbatim observations:
1. `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:581`
   ```kotlin
   val cues = player.getSubtitleCues().toMutableList()
   ```
   and `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:286, 302, 396-398`:
   ```kotlin
   private val currentSubtitleCues: ArrayList<SubtitleCue> = arrayListOf()
   ...
   currentSubtitleCues.add(SubtitleCue(cue, currentFrom, currentTo))
   ...
   override fun getSubtitleCues(): List<SubtitleCue> = currentSubtitleCues
   ```
2. `app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt:842-857` & `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:687-691, 863`:
   - `onAudioFocusEvent` has zero listeners or observers across the entire repository.
   - `abandonAudioFocusRequest` or `abandonAudioFocus` is never called anywhere in the codebase.
3. `app/src/main/java/com/lagradost/cloudstream3/ui/player/AbstractPlayerFragment.kt:118-135` & `app/src/main/java/com/lagradost/cloudstream3/ui/BaseFragment.kt:178-180`:
   ```kotlin
   override fun onDestroy() {
       playerHostView?.release()
       playerHostView = null
       super.onDestroy()
   }
   ```
   Player is only released in `onDestroy()`. In Fragment backstack navigation, `onDestroyView()` is called, not `onDestroy()`.
4. `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGeneratorViewModel.kt:299-305`:
   ```kotlin
   fun loadLinksPrev() {
       val current = generator ?: return
       if (current.hasPrev(episodeIndex)) {
           episodeIndex += 1 // increments instead of decrementing
           loadLinks(episodeIndex)
       }
   }
   ```
5. `app/src/main/java/com/lagradost/cloudstream3/utils/DataStoreHelper.kt:69-91`:
   `UserPreferenceDelegate` caches values in `private var cache: T? = null` without clearing when `DataStoreHelper.currentAccount` changes.
6. `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadQueueManager.kt:53-58, 152-160`:
   `init()` launches unmanaged `ioSafe { _queue.collect { ... } }` on each activity recreation; `popQueue` reads then removes non-atomically.
7. `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthRepo.kt:101-105` & `AccountManager.kt:51, 77-98`:
   `authData()` locks on `cachedAccountIds` but accesses `cachedAccounts`, which is written under `synchronized(cachedAccounts)`.
8. `app/src/main/java/com/lagradost/cloudstream3/ui/download/button/BaseFetchButton.kt:159-171` & `GeneratorPlayer.kt:896, 914, 917`:
   Direct UI view mutations occur inside background thread callbacks / `ioSafe`.
9. `app/src/main/java/com/lagradost/cloudstream3/syncproviders/SyncRepo.kt:12-30`:
   `runCatching` wraps suspend API calls and swallows `CancellationException`.
10. `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:233-235`:
    `PrintWriter(fileStream).print(backupFile.toJson())` suppresses all `IOException`s without checking `checkError()`.
11. `app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt:23-47`:
    `companion object` holds `delayedInstaller: DelayedInstaller?`, which is an inner class holding an implicit reference to outer `ApkInstaller` and `service: PackageInstallerService`.
12. `app/src/main/java/com/lagradost/cloudstream3/utils/ConsistentLiveData.kt:15-35`:
    `postValue` and `setValue` race on unsynchronized, non-volatile `internalValue`.

---

## 2. Logic Chain

1. **Subtitle Sync Dialog Crash**:
   - ExoPlayer's subtitle decoding pipeline runs asynchronously on a worker thread (`CustomDecoder.parse()`).
   - Line 302 directly appends elements to `currentSubtitleCues` (a raw `ArrayList`).
   - `FullScreenPlayer.kt:581` invokes `player.getSubtitleCues().toMutableList()` on the Android Main UI thread when the user opens the sync dialog.
   - Iterating an `ArrayList` during concurrent writes throws `ConcurrentModificationException` by standard JVM contract, crashing the application.
2. **Audio Focus Loss and Leaks**:
   - `AppContextUtils.kt` creates `onAudioFocusEvent`, but zero classes observe it.
   - Without observers, audio focus loss (phone calls, navigation) produces no action in `CS3IPlayer` or `PlayerView`.
   - No call to `abandonAudioFocus` exists in the codebase, meaning audio focus is permanently held by CloudStream even after playback stops.
3. **ExoPlayer & Hardware Decoder Leaks**:
   - Navigating between fragments (e.g. into settings or detail pages) triggers `onDestroyView()`, keeping the fragment instance alive on the backstack without executing `onDestroy()`.
   - `playerHostView?.release()` is located exclusively in `onDestroy()`.
   - As a consequence, hardware `MediaCodec` instances and audio sessions remain active and allocated in the background. Navigating back allocates another `ExoPlayer` instance, causing decoder exhaustion crashes on memory-constrained devices.
4. **Episode Navigation Inversion**:
   - `loadLinksPrev()` checks `hasPrev(episodeIndex)` (requiring `episodeIndex > 0`), but increments `episodeIndex += 1` instead of subtracting 1.
   - Triggering "Previous Episode" plays the next episode instead, eventually throwing `IndexOutOfBoundsException` when exceeding the playlist length.
5. **Cross-Account Preference Pollution**:
   - `DataStoreHelper` is a static singleton whose properties delegate to `UserPreferenceDelegate`.
   - `UserPreferenceDelegate` caches the read value in `cache`.
   - When switching accounts, `currentAccount` is updated, but `cache` is never reset.
   - Subsequent preference reads return the prior account's settings, causing data pollution across user profiles.

---

## 3. Caveats

1. **Subagent Execution Scope**: This investigation was strictly read-only. No application source code files have been modified.
2. **Third-Party Integrations**: Provider-specific sync implementations (e.g., MAL, AniList) were audited at the repository layer (`SyncRepo`, `AuthRepo`, `AccountManager`). Specific remote OAuth token expiry behaviors on provider servers were not tested with live network credentials.
3. **Hardware-Specific Behavior**: MediaCodec hardware decoder limits vary by OEM and chipset (typically 1-4 concurrent instances on Android TV / budget SoCs vs. 16+ on flagship mobile SoCs).

---

## 4. Conclusion

The audit completed successfully across all requested directories in `app/`. Twelve (12) high-value defects were identified, fully categorized, and documented with verbatim code snippets, failure mechanisms, and remediation strategies in:
`c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_app_core\report.md`

Resolving these issues will eliminate critical playback crashes (`ConcurrentModificationException` during subtitle sync, `IndexOutOfBoundsException` during episode navigation, `CalledFromWrongThreadException` during download notifications), prevent memory and hardware decoder resource leaks, guarantee proper audio focus compliance, and ensure multi-account preference isolation.

---

## 5. Verification Method

To verify these findings independently:
1. **Source Inspection**:
   - Inspect the file and line locations specified in `report.md` using `read_file`.
2. **Automated Unit Tests**:
   - Execute the project's test suite:
     ```powershell
     ./gradlew testDebugUnitTest
     ```
3. **Reproduction Test Scenarios**:
   - Verify `loadLinksPrev()` in `PlayerGeneratorViewModel.kt:302`: observe `episodeIndex += 1`.
   - Verify `CustomSubtitleDecoderFactory.kt:286`: observe `ArrayList<SubtitleCue>` accessed without lock or thread safety.
   - Verify `AppContextUtils.kt:842`: grep for `onAudioFocusEvent` across the entire project to confirm 0 listeners exist.
