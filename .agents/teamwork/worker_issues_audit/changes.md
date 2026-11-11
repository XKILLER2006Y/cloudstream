# Summary of Changes: Master Codebase Issue Tracker Update

**File Modified**: `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`  
**Total Lines**: Expanded from 1,483 lines to 3,812 lines (+2,329 lines)  
**Total Tracked Issues**: Expanded from 51 to 117 verified issues (+66 newly discovered and verified defects)  
**Date**: November 11, 2026  
**Agent**: `worker_issues_audit`

---

## 1. Executive Overview & Summary Updates (Section 1)

1. **Total Count Update**:
   - Total verified issues updated from 51 to **117 verified issues** (51 baseline + 66 new defects).
   - Auditing subagents expanded to credit all exploratory audit agents: `explorer_1`, `explorer_2`, `explorer_3`, `explorer_audit_app_ui`, `explorer_audit_app_core`, `explorer_audit_lib_shared`.

2. **Summary Matrix by Domain and Severity**:
   - Comprehensive matrix updated with all 7 technical domains and 117 issues:

| Domain / Category | Critical | High | Medium | Low | Total |
|---|:---:|:---:|:---:|:---:|:---:|
| **Build Systems, CI/CD & Tooling** (BLD-01..13) | 2 | 3 | 4 | 4 | **13** |
| **UI Components, TV Navigation & Leaks** (NAV-01..06, MEM-01..06, UI-01..06) | 1 | 8 | 8 | 1 | **18** |
| **Media Playback, ExoPlayer & Audio Focus** (PLY-01..06) | 0 | 5 | 1 | 0 | **6** |
| **Core Services, Persistence & Concurrency** (COR-01..30) | 2 | 13 | 13 | 2 | **30** |
| **Multiplatform, Runtime & Parsing** (PRP-01..15) | 1 | 8 | 6 | 0 | **15** |
| **Shared Concurrency & State Management** (CON-01..08) | 1 | 3 | 4 | 0 | **8** |
| **Security, Network & Transport Robustness** (SEC-01..22, NET-01..05) | 6 | 9 | 9 | 3 | **27** |
| **Total** | **13** | **49** | **45** | **10** | **117** |

3. **Key Systemic Themes**:
   - Added themes reflecting newly audited failure classes:
     - Android TV D-Pad Focus Traps & Focus Black Holes (NAV-01..06)
     - MediaCodec/ExoPlayer hardware decoder leaks and audio focus abandonment (PLY-01..06)
     - Unpinned third-party cipher key downloads and process-wide mutable HTTP clients (SEC-18..22)
     - Multiplatform Desktop runtime stubs, regular expression catastrophic backtracking (ReDoS), and scraper force-unwrap NPEs (PRP-01..15)
     - Silent backup failures via `PrintWriter` suppressing `IOException`s (COR-28)

---

## 2. Master Prioritized Checklist Updates (Section 2)

All 66 newly discovered defects appended with standardized issue IDs (`- [ ]`) to their corresponding severity checklists:

### 🔴 Critical Priority Checklist (6 new items, 13 total)
- `[ISSUE-MEM-01]` Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback (`BiometricAuthenticator.kt:28, 30, 37-40`, `AccountSelectActivity.kt:39, 84-92`)
- `[ISSUE-SEC-18]` Mutable Process-Wide HTTP Client Overwrite Vulnerability (`MainActivity.kt:30, 37`)
- `[ISSUE-SEC-19]` Remote Unauthenticated Cipher Key Ingestion from Third-Party GitHub Repository (`WcoHelper.kt:38-42`)
- `[ISSUE-NET-01]` OkHttp Response Stream Leak via `WebResourceResponse` Wrapping (`WebViewResolver.android.kt:235-244, 316-328`)
- `[ISSUE-PRP-01]` JVM Multiplatform Desktop Crash via Unimplemented Stub (`WebViewResolver.jvm.kt:67-72`)
- `[ISSUE-CON-01]` Mutex Lock Cancellation Leak in `MultiActiveQuery` (`Viewmodel.kt:176-184`)

### 🟠 High Priority Checklist (31 new items, 49 total)
- `[ISSUE-NAV-01]` Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID (`HomeParentItemAdapter.kt:107`, `fragment_home_head_tv.xml`)
- `[ISSUE-NAV-02]` Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty (`fragment_home_head_tv.xml:48`, `HomeFragment.kt:700-720`)
- `[ISSUE-NAV-03]` Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty (`fragment_downloads.xml:303-325`, `CommonActivity.kt:294-297`)
- `[ISSUE-MEM-02]` SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event (`SubtitlesFragment.kt:425, 450`, `ChromecastSubtitlesFragment.kt:165, 179`)
- `[ISSUE-MEM-03]` ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException (`ResultViewModel2.kt:1037-1141`, `DownloadViewModel.kt:553-585`)
- `[ISSUE-MEM-06]` Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone (`ResultFragmentPhone.kt:195, 361, 461`)
- `[ISSUE-UI-01]` Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings (`SettingsPlayer.kt:337, 347`, `SettingsPlayerScreen.kt:59, 394`)
- `[ISSUE-UI-04]` Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable` (`Lifecycle.kt:65`, `HomeParentItemAdapterPreview.kt:809-838`)
- `[ISSUE-PLY-01]` Subtitle Sync Dialog `ConcurrentModificationException` Crash (`FullScreenPlayer.kt:581`, `CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398`)
- `[ISSUE-PLY-02]` Complete Lack of Audio Focus Loss Handling & Audio Focus Leak (`AppContextUtils.kt:842-857`, `PlayerView.kt:687-691, 863`)
- `[ISSUE-PLY-03]` `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer (`AbstractPlayerFragment.kt:118-135`, `BaseFragment.kt:178-180`)
- `[ISSUE-PLY-04]` `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index (`PlayerGeneratorViewModel.kt:299-305`)
- `[ISSUE-PLY-06]` Account Data Pollution via Stale `UserPreferenceDelegate` Caching (`DataStoreHelper.kt:69-91, 105-172`)
- `[ISSUE-COR-25]` `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race (`DownloadQueueManager.kt:53-58, 152-160`)
- `[ISSUE-SEC-20]` Unscoped `mavenLocal()` Artifact Poisoning Exposure (`settings.gradle.kts:15-18`)
- `[ISSUE-SEC-21]` BuildConfig Secret Fallbacks Transmit Literal `"null"` String in Cleartext Headers (`library/build.gradle.kts:116, 121`, `app/build.gradle.kts:125, 129`, `MyDramaList.kt:64`, `TraktProvider.kt:53`)
- `[ISSUE-NET-02]` OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking` (`WebViewResolver.android.kt:73-78, 152-156`)
- `[ISSUE-NET-03]` AES Key Stream Resource Leak on Download Failure (`M3u8Helper.kt:351-353`)
- `[ISSUE-NET-04]` Overly Broad Substring Regex Matches JavaScript Assets as Video Streams (`StreamWishExtractor.kt:190-195`)
- `[ISSUE-PRP-02]` Regular Expression Denial of Service (ReDoS) via Nested Alternation (`Streamhub.kt:23`, `Maxstream.kt:14, 16`, `Supervideo.kt:22`, `Userload.kt:64, 74`, `UnshortenUrl.kt:120`, `Mp4Upload.kt:14`)
- `[ISSUE-PRP-03]` Unhandled Turkish Audio Match Crash in ContentX Extractor (`ContentXExtractor.kt:51-54`)
- `[ISSUE-PRP-04]` Multiple Unchecked Indexing & Force-Unwrap Crashes in Userload Extractor (`Userload.kt:78-86`)
- `[ISSUE-PRP-06]` Substring Mismatch & IndexOutOfBounds in VstreamhubHelper (`VstreamhubHelper.kt:27-31, 44-50`)
- `[ISSUE-PRP-07]` Unbounded Loop Counter & Unsupported Radix in JsHunter (`JsHunter.kt:67-74`)
- `[ISSUE-PRP-09]` Malformed Ciphertext Slice Crash in CryptoJSHelper (`CryptoJSHelper.kt:62-66`)
- `[ISSUE-PRP-11]` Unchecked Collection `first` Throws NoSuchElementException in CrossTmdbProvider (`CrossTmdbProvider.kt:85-98`)
- `[ISSUE-PRP-13]` Broken URL Extraction Logic in SyncRedirector (`SyncRedirector.kt:44-50`)
- `[ISSUE-CON-02]` Background Download Detachment During Plugin Update Cancellation (`ExtensionsViewModel2.kt:512-520, 907-913`)
- `[ISSUE-CON-03]` Thread-Unsafe Singleton Cache in `MainAPI` (`MainAPI.kt:245, 273-277`)
- `[ISSUE-CON-04]` Unsynchronized Iteration on `AtomicList` / `AtomicMutableList` (`AtomicList.kt:30, 55`, `ExtractorApi.kt:1348`)
- `[ISSUE-BLD-11]` Configuration Cache Invalidation via Wall-Clock Timestamps (`app/build.gradle.kts:120, 179`)

### 🟡 Medium Priority Checklist (28 new items, 45 total)
- `[ISSUE-NAV-04]` Android TV D-Pad Focus Trap in Search Fragment on Empty Search History (`SearchFragment.kt:194, 513`)
- `[ISSUE-NAV-05]` LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV (`LinearListLayout.kt:191-194`)
- `[ISSUE-NAV-06]` LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views (`LinearRecycleViewLayoutManager.kt:14-24`)
- `[ISSUE-MEM-04]` Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates (`AccountSelectActivity.kt:135-187`)
- `[ISSUE-MEM-05]` Accumulating LiveData Observers in MainActivity Page Observation (`MainActivity.kt:1637-1640`)
- `[ISSUE-UI-02]` Global `ioSafe` Launches Non-Lifecycle CoroutineScopes in ViewModels, Surviving `onCleared` (`Coroutines.kt:27`, `ResultViewModel2.kt:700-750`)
- `[ISSUE-UI-03]` IndexOutOfBoundsException in DownloadFragment Stream Dialog Clipboard Access (`DownloadFragment.kt:332-334`)
- `[ISSUE-UI-05]` Direct Unmanaged ViewModel Instantiation Inside View Adapter (`HomeParentItemAdapterPreview.kt:461`)
- `[ISSUE-PLY-05]` Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer` (`BaseFetchButton.kt:159-171, 324-330`, `GeneratorPlayer.kt:896, 914, 917`)
- `[ISSUE-COR-26]` Broken Locking in `AuthRepo.authData()` Reading `cachedAccounts` Under Wrong Lock (`AuthRepo.kt:101-105`, `AccountManager.kt:51, 77-98`)
- `[ISSUE-COR-27]` `SyncRepo` Swallows `CancellationException` in `runCatching` (`SyncRepo.kt:12-30`)
- `[ISSUE-COR-28]` Silent Backup Failure Absorption via `PrintWriter` (`BackupUtils.kt:233-235`)
- `[ISSUE-COR-29]` `ApkInstaller` Leaks `PackageInstallerService` Via Static Inner Class Reference (`PackageInstaller.kt:23-47`)
- `[ISSUE-COR-30]` `ConsistentLiveData` Race Conditions Between `postValue` and `setValue` (`ConsistentLiveData.kt:15-35`)
- `[ISSUE-SEC-22]` Insecure Default WebView File Access Permissions (`WebViewResolver.android.kt:139-149`)
- `[ISSUE-NET-05]` Uncached Gofile Token Generation Exceeds API Rate Limits (`Gofile.kt:28-33`)
- `[ISSUE-PRP-05]` Regex Force-Unwrap NPE in GogoHelper (`GogoHelper.kt:85-88`)
- `[ISSUE-PRP-08]` Force-Unwrap NPE on Null Input in JsUnpacker (`JsUnpacker.kt:15-18`)
- `[ISSUE-PRP-10]` Unhandled Hex Decode Exception in AesHelper (`AesHelper.kt:108-113`)
- `[ISSUE-PRP-12]` Force-Unwrap Crashes on Incomplete Trakt Metadata (`TraktProvider.kt:128, 168`)
- `[ISSUE-PRP-14]` Ktor URL Query Decoder Crash on Unescaped Percent Signs (`StringUtils.kt:7-9`)
- `[ISSUE-PRP-15]` IndexOutOfBoundsException on Empty Android Clipboard (`ClipboardHelper.android.kt:7-8`)
- `[ISSUE-CON-05]` Orphan Unmanaged `CoroutineScope` Leaks (`Coroutines.kt:19, 27`)
- `[ISSUE-CON-06]` Excessive Recomposition Storm in Compose `LazyList` (`LazyList.kt:17-26`)
- `[ISSUE-CON-07]` Fatal Crash on Missing `OnBackPressedDispatcher` (`ComposeFragment.kt:45-48`)
- `[ISSUE-CON-08]` Broken Sorting Invariant on Hidden->Shown Item Update (`ImmutableState.kt:410-420`)
- `[ISSUE-BLD-12]` Unchecked File List Access in Prerelease Signing Configuration (`app/build.gradle.kts:92-94`)
- `[ISSUE-BLD-13]` In-Process Kotlin Compilation Strategy Causing Daemon Heap Pressure (`gradle.properties:11`)

### 🟢 Low Priority Checklist (1 new item, 10 total)
- `[ISSUE-UI-06]` Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation (`MainActivity.kt:884-890`)

---

## 3. Detailed Issue Specifications (Section 3)

All 66 new specifications were added into their corresponding severity subsections (Section 3.1: Critical, Section 3.2: High, Section 3.3: Medium, Section 3.4: Low).
Each specification strictly conforms to the master specification template:
- Subheading with ID and Title (`#### - [ ] [ISSUE-ID] Title`)
- File Path & Line Numbers
- Domain / Category
- Severity & Priority
- Technical Description
- Verbatim Evidence / Code Snippet / Error Log
- Reproduction / Failure Trigger
- Impact Analysis
- Recommended Fix (with exact code diff)
- Verification Command / Method
