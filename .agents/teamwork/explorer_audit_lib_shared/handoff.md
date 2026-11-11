# Handoff Report: Security & Code Audit of `library/`, `shared/`, and Root Gradle

**Auditor Archetype**: Explorer (Security & Multiplatform Code Auditor)  
**Deliverable Report**: `.agents/teamwork/explorer_audit_lib_shared/report.md`  
**Handoff Type**: Hard (Task Complete)  
**Timestamp**: 2026-11-11T18:32:00Z  

---

## 1. Observation

A full line-by-line inspection of 256 files across `library/`, `shared/`, and root Gradle configuration was conducted.

Directly observed key findings and locations:
1. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt:30, 37`:
   `var app = Requests(...)` and `@UnsafeSSL var insecureApp = Requests(...)` are public mutable variables.
2. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/WcoHelper.kt:40`:
   `app.get("https://raw.githubusercontent.com/chekaslowakiya/BruhFlow/main/keys.json").parsedSafe<NewExternalKeys>()` fetches unpinned cipher keys over raw HTTP GET.
3. `settings.gradle.kts:15`:
   `mavenLocal()` is placed prior to `mavenCentral()` in repository resolution without scope constraints.
4. `library/build.gradle.kts:116, 121` & `app/build.gradle.kts:125-130`:
   `(System.getenv(...) ?: localProperties[...]).toString()` evaluates to literal `"null"`, passed to `MyDramaList.kt:64` and `TraktProvider.kt:53`.
5. `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:235-244, 324-326`:
   `app.get(...).okhttpResponse.toWebResourceResponse()` returns `WebResourceResponse(contentType, charset, this.body?.byteStream())` without closing `this` response.
6. `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:75, 155`:
   `runBlocking` inside `intercept()` blocks OkHttp worker threads up to 60 seconds.
7. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/M3u8Helper.kt:351-353`:
   `body.close()` is not called if `body.bytes()` throws an exception.
8. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:191`:
   `interceptUrl = Regex("""txt|m3u8""")` matches all paths containing `"txt"`.
9. `library/src/jvmMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.jvm.kt:71`:
   `resolveUsingWebView` throws `TODO("Not yet implemented")`.
10. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Streamhub.kt:23`, `Maxstream.kt:14, 16`, `Supervideo.kt:22`, `Userload.kt:64, 74`, `UnshortenUrl.kt:120`:
    Use non-atomic nested wildcard regexes `((.|\n)*?)` prone to ReDoS.
11. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:51`:
    `Regex(""",\"([^']+)\",\"Türkçe""").find(iSource)!!` crashes with NPE on media without Turkish dubbing.
12. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/VstreamhubHelper.kt:27-29`:
    Tests `contains("file:")` but executes `indexOf("file: ")`, throwing `StringIndexOutOfBoundsException(-1)`.
13. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsHunter.kt:67, 72`:
    Unbounded while loop increments past `h.length`; `j.digitToChar()` crashes with `IllegalArgumentException` when `j >= 10`.
14. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/JsUnpacker.kt:16`:
    `packedJS!!.replace(" ", "")` throws NPE on null input in `detect()`.
15. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/CrossTmdbProvider.kt:85`:
    Uses `.first { ... }` instead of `.firstOrNull { ... }`, throwing `NoSuchElementException`.
16. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/SyncRedirector.kt:46`:
    Uses `syncRegex.find(url)?.value` passing full match string instead of capture group 1.
17. `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/Viewmodel.kt:180`:
    `mutex.withLock { queries.remove(label) }` inside `finally` throws `CancellationException` on cancel, leaking jobs.
18. `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/viewmodels/ExtensionsViewModel2.kt:512-520, 908`:
    `CancelPluginsUpdate` closes dialog without cancelling `downloadDispatcher.launch` jobs.
19. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt:245, 274-276`:
    `trackerCache: HashMap<String, AniSearch>` accessed concurrently without synchronization.
20. `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/AtomicList.kt:30` & `ExtractorApi.kt:1348`:
    `for (api in extractorApis)` iterates unsynchronized on `AtomicMutableList`, throwing `ConcurrentModificationException`.
21. `shared/src/commonMain/kotlin/com/lagradost/cloudstream4/state/ImmutableState.kt:414`:
    Passes stale `item = item` instead of `item = newItem` to `addItemAt` on Hidden->Shown transition.
22. `app/build.gradle.kts:120, 179`:
    `System.currentTimeMillis()` in `BUILD_DATE` and `versionCode` invalidates Gradle configuration cache on every run.
23. `gradle.properties:11`:
    `kotlin.compiler.execution.strategy=in-process` causes daemon heap pressure.

---

## 2. Logic Chain

1. **Security Exposure**:
   In a plugin-based architecture, global state must be strictly immutable. `var app` in `MainActivity.kt` allows dynamic untrusted extensions to swap out the network client or turn off TLS verification. Combined with unauthenticated remote key retrieval (`WcoHelper.kt`) and `mavenLocal()` precedence, external untrusted inputs can execute arbitrary behavior.
2. **Network Reliability & Starvation**:
   `WebViewResolver` streams responses directly into Chromium without wrapping the input stream with a closer. When requests abort or complete, OkHttp connections remain allocated. Coupled with `runBlocking` in the interceptor chain, worker threads exhaust available pools and trigger ANR freezes.
3. **Multiplatform & Extractor Fragility**:
   Extractors and utilities heavily rely on unsafe Kotlin idioms:
   - Force unwraps (`!!`) on nullable regex matches (`ContentXExtractor.kt`, `TraktProvider.kt`, `JsUnpacker.kt`).
   - Unchecked collection operations (`first`, `[0]`, `split`) on variable web scrapings.
   - Non-atomic nested regex loops causing ReDoS CPU exhaustion.
   - Calling `TODO()` in multiplatform JVM implementations (`WebViewResolver.jvm.kt`).
4. **Concurrency Leaks**:
   In `Viewmodel.kt:MultiActiveQuery`, assuming `NonCancellable` is unnecessary inside `finally` is a fatal flaw in Kotlin coroutines: mutex acquisition itself is cancellable, causing cleanup to be skipped on cancellation. In `MainAPI.kt`, unsynchronized hash maps under multi-threaded coroutine dispatch create memory corruption.
5. **Build Invalidation**:
   Evaluating `System.currentTimeMillis()` at Gradle configuration time negates the performance benefits of `org.gradle.configuration-cache=true`.

---

## 3. Caveats

1. **Scope Boundaries**:
   This audit focused exclusively on `library/`, `shared/`, and root Gradle configuration files as requested. The Android presentation/UI layer in `app/src/main/` was evaluated only at points of integration (e.g. root build configurations and direct consumers of `library`/`shared`).
2. **Dynamic Runtime Behavior of External Endpoints**:
   Extractors interact with live third-party streaming hosts whose HTML layout can change independently of CloudStream source code. The static audit addresses defensive programming and crash resilience against such changes.
3. **No Codebase Modification**:
   This was a strictly read-only investigation. No source files outside `.agents/teamwork/explorer_audit_lib_shared/` were modified.

---

## 4. Conclusion

The audit identified **36 high-impact vulnerabilities, defects, and inefficiencies** across the core library, shared multiplatform module, and Gradle build system. 

The most urgent remediation steps are:
1. Make `app` and `insecureApp` immutable `val` in `MainActivity.kt`.
2. Wrap `WebResourceResponse` byte streams to close OkHttp responses in `WebViewResolver.android.kt`.
3. Wrap `mutex.withLock` in `withContext(NonCancellable)` inside `MultiActiveQuery.finally`.
4. Replace ReDoS regex patterns `((.|\n)*?)` with `(?s)` non-greedy matching.
5. Replace unsafe force unwraps (`!!`) and collection `first` calls with null-safe handling.
6. Replace `System.currentTimeMillis()` in `app/build.gradle.kts` with Git commit timestamps or Gradle ValueSources to restore configuration cache efficacy.

All detailed findings, line numbers, code snippets, and remediation implementations are documented in `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_lib_shared\report.md`.

---

## 5. Verification Method

To independently verify the findings:
1. **Static Inspection**:
   Examine each exact line cited in `report.md` via `git grep` or `read_file`.
2. **ReDoS Verification**:
   Execute regex benchmark tests using `Regex("eval((.|\\n)*?)</script>")` against a 50KB HTML payload with unmatched `<script>` tags to observe CPU spike and execution timeout.
3. **Configuration Cache Invalidation**:
   Run `./gradlew :app:help --configuration-cache` twice sequentially. Observe that `Configuration cache entry reused` is never achieved due to `BUILD_DATE` and `versionCode` timestamps.
4. **JVM Desktop Run**:
   Invoke `resolveUsingWebView()` in a JVM unit test (`library/src/jvmTest/`) to trigger `NotImplementedError`.
