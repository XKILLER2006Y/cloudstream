# data_critical.py - 6 newly discovered Critical severity issues

CRITICAL_CHECKLIST = [
    "- [ ] **[ISSUE-MEM-01]** Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback (`BiometricAuthenticator.kt:28, 30, 37-40`, `AccountSelectActivity.kt:39, 84-92`)",
    "- [ ] **[ISSUE-SEC-18]** Mutable Process-Wide HTTP Client Overwrite Vulnerability (`MainActivity.kt:30, 37`)",
    "- [ ] **[ISSUE-SEC-19]** Remote Unauthenticated Cipher Key Ingestion from Third-Party GitHub Repository (`WcoHelper.kt:38-42`)",
    "- [ ] **[ISSUE-NET-01]** OkHttp Response Stream Leak via `WebResourceResponse` Wrapping (`WebViewResolver.android.kt:235-244, 316-328`)",
    "- [ ] **[ISSUE-PRP-01]** JVM Multiplatform Desktop Crash via Unimplemented Stub (`WebViewResolver.jvm.kt:67-72`)",
    "- [ ] **[ISSUE-CON-01]** Mutex Lock Cancellation Leak in `MultiActiveQuery` (`Viewmodel.kt:176-184`)"
]

CRITICAL_SPECS = """
---

#### - [ ] [ISSUE-MEM-01] Permanent Activity Context Leak via Static BiometricAuthenticator Prompt and Callback
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt:28, 30, 37-40`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/account/AccountSelectActivity.kt:39, 84-92`
- **Domain / Category**: UI Components, TV Navigation & Leaks (Memory Leak)
- **Severity & Priority**: **Critical**
- **Description**: `BiometricAuthenticator` is declared as a singleton Kotlin `object`. It holds static mutable properties `var biometricPrompt: BiometricPrompt?` and `var authCallback: BiometricCallback?`. `BiometricPrompt` retains a strong reference to the `FragmentActivity` passed during initialization (`AccountSelectActivity`), its window manager, decor view, and view hierarchy. Furthermore, `AccountSelectActivity` registers itself via `authCallback = this`. Neither reference is ever nulled out when authentication completes, on authentication failure, or in `AccountSelectActivity.onDestroy()`. As a result, the entire `AccountSelectActivity` instance is permanently anchored to JVM static roots, causing extensive native bitmap, view hierarchy, and Activity context leaks.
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
  ```
- **Reproduction / Trigger**: Launch `AccountSelectActivity`, authenticate with biometric prompt or dismiss the activity, and inspect the heap using Android Studio Memory Profiler. `AccountSelectActivity` remains strongly reachable via the static GC root `BiometricAuthenticator.biometricPrompt -> mContext`.
- **Impact Analysis**: Memory leak of the entire Account Selection activity and its associated window token. Over prolonged usage or multiple account switches, retained activity instances contribute significantly to Android low-memory conditions and out-of-memory (OOM) aborts.
- **Recommended Fix**:
  Do not maintain long-lived static references to `BiometricPrompt` or callback listeners on the singleton object. Pass the prompt lifecycle-bound to the activity, or explicitly clear both properties in `onDestroy()` and upon authentication callbacks:
  ```kotlin
  fun clear() {
      biometricPrompt = null
      promptInfo = null
      authCallback = null
  }
  ```
  Invoke `BiometricAuthenticator.clear()` in `AccountSelectActivity.onDestroy()` and in all `AuthenticationCallback` completion paths.
- **Verification Command / Method**:
  Run heap inspection via `adb shell am dumpheap com.lagradost.cloudstream3 /data/local/tmp/dump.hprof` after exiting `AccountSelectActivity`; verify zero retained references under `BiometricAuthenticator`.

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
      val typeRegex = Regex(\"\"\"(.*);(?:.*charset=(.*)(?:|;)|)\"\"\")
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
      val typeRegex = Regex(\"\"\"(.*);(?:.*charset=(.*)(?:|;)|)\"\"\")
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
"""
