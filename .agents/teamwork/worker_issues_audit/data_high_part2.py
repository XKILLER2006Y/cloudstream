# data_high_part2.py - High priority issues 16 to 31 (SEC-21, NET-02..04, PRP-02..04, PRP-06..07, PRP-09, PRP-11, PRP-13, CON-02..04, BLD-11)

HIGH_CHECKLIST_PART2 = [
    "- [ ] **[ISSUE-SEC-21]** BuildConfig Secret Fallbacks Transmit Literal `\"null\"` String in Cleartext Headers (`library/build.gradle.kts:116, 121`, `app/build.gradle.kts:125, 129`, `MyDramaList.kt:64`, `TraktProvider.kt:53`)",
    "- [ ] **[ISSUE-NET-02]** OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking` (`WebViewResolver.android.kt:73-78, 152-156`)",
    "- [ ] **[ISSUE-NET-03]** AES Key Stream Resource Leak on Download Failure (`M3u8Helper.kt:351-353`)",
    "- [ ] **[ISSUE-NET-04]** Overly Broad Substring Regex Matches JavaScript Assets as Video Streams (`StreamWishExtractor.kt:190-195`)",
    "- [ ] **[ISSUE-PRP-02]** Regular Expression Denial of Service (ReDoS) via Nested Alternation (`Streamhub.kt:23`, `Maxstream.kt:14, 16`, `Supervideo.kt:22`, `Userload.kt:64, 74`, `UnshortenUrl.kt:120`, `Mp4Upload.kt:14`)",
    "- [ ] **[ISSUE-PRP-03]** Unhandled Turkish Audio Match Crash in ContentX Extractor (`ContentXExtractor.kt:51-54`)",
    "- [ ] **[ISSUE-PRP-04]** Multiple Unchecked Indexing & Force-Unwrap Crashes in Userload Extractor (`Userload.kt:78-86`)",
    "- [ ] **[ISSUE-PRP-06]** Substring Mismatch & IndexOutOfBounds in VstreamhubHelper (`VstreamhubHelper.kt:27-31, 44-50`)",
    "- [ ] **[ISSUE-PRP-07]** Unbounded Loop Counter & Unsupported Radix in JsHunter (`JsHunter.kt:67-74`)",
    "- [ ] **[ISSUE-PRP-09]** Malformed Ciphertext Slice Crash in CryptoJSHelper (`CryptoJSHelper.kt:62-66`)",
    "- [ ] **[ISSUE-PRP-11]** Unchecked Collection `first` Throws NoSuchElementException in CrossTmdbProvider (`CrossTmdbProvider.kt:85-98`)",
    "- [ ] **[ISSUE-PRP-13]** Broken URL Extraction Logic in SyncRedirector (`SyncRedirector.kt:44-50`)",
    "- [ ] **[ISSUE-CON-02]** Background Download Detachment During Plugin Update Cancellation (`ExtensionsViewModel2.kt:512-520, 907-913`)",
    "- [ ] **[ISSUE-CON-03]** Thread-Unsafe Singleton Cache in `MainAPI` (`MainAPI.kt:245, 273-277`)",
    "- [ ] **[ISSUE-CON-04]** Unsynchronized Iteration on `AtomicList` / `AtomicMutableList` (`AtomicList.kt:30, 55`, `ExtractorApi.kt:1348`)",
    "- [ ] **[ISSUE-BLD-11]** Configuration Cache Invalidation via Wall-Clock Timestamps (`app/build.gradle.kts:120, 179`)"
]

HIGH_SPECS_PART2 = """
---

#### - [ ] [ISSUE-SEC-21] BuildConfig Secret Fallbacks Transmit Literal `"null"` String in Cleartext Headers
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
  buildConfigField("String", "MYDRAMALIST_API_KEY", "\"${(System.getenv("MYDRAMALIST_API_KEY") ?: localProperties["mydramalist.key"]).toString()}\"")
  buildConfigField("String", "TRAKT_CLIENT_ID", "\"${(System.getenv("TRAKT_CLIENT_ID") ?: localProperties["trakt.id"]).toString()}\"")

  // MyDramaList.kt:64
  headers = mapOf("mdl-api-key" to BuildConfig.MYDRAMALIST_API_KEY)
  ```
- **Reproduction / Trigger**: Build CloudStream without setting `MYDRAMALIST_API_KEY` or `TRAKT_CLIENT_ID` in `local.properties`. Execute search on MyDramaList or Trakt. Requests fail with HTTP 401/403 due to transmitting the literal `"null"` string.
- **Impact Analysis**: API authentication rejections on community builds and PR testing; transmission of invalid header parameters.
- **Recommended Fix**:
  Provide an empty string fallback instead of `.toString()` on null:
  ```kotlin
  val mdlKey = (System.getenv("MYDRAMALIST_API_KEY") ?: localProperties["mydramalist.key"] ?: "").toString()
  buildConfigField("String", "MYDRAMALIST_API_KEY", "\"$mdlKey\"")
  ```
- **Verification Command / Method**:
  Verify `library/build.gradle.kts` does not evaluate `(null).toString()` into BuildConfig.

---

#### - [ ] [ISSUE-NET-02] OkHttp Dispatcher Thread Starvation & UI Deadlock via `runBlocking`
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

#### - [ ] [ISSUE-NET-03] AES Key Stream Resource Leak on Download Failure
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

#### - [ ] [ISSUE-NET-04] Overly Broad Substring Regex Matches JavaScript Assets as Video Streams
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:190-195`
- **Domain / Category**: Security, Network & Transport Robustness (Network / Parsing)
- **Severity & Priority**: **High**
- **Description**: The regex `\"\"\"txt|m3u8\"\"\"` used in `StreamWishExtractor.kt` is completely unanchored and lacks word boundary checks. Any URL containing the letters `"txt"` anywhere in its path or query string (such as `context.js`, `next.js`, `text-decoder.min.js`, `analytics.txt`) matches as the video stream URL. This causes `StreamWishExtractor` to return a JavaScript library URL as an M3U8 video stream, triggering player media source playback errors.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/StreamWishExtractor.kt:190-195
  val webViewM3u8Resolver = WebViewResolver(
      interceptUrl = Regex(\"\"\"txt|m3u8\"\"\"),
      additionalUrls = listOf(Regex(\"\"\"txt|m3u8\"\"\")),
      useOkhttp = false,
      timeout = 15_000L
  )
  ```
- **Reproduction / Trigger**: Extract video streams using `StreamWishExtractor` on pages loading `text-decoder.min.js`. The extractor selects the JS file as the video source.
- **Impact Analysis**: Player playback crashes due to non-media stream URLs returned by the extractor.
- **Recommended Fix**:
  Anchor the pattern to file extensions or specific query parameters:
  ```kotlin
  interceptUrl = Regex(\"\"\"\.(?:m3u8|txt)(?:\?.*)?$|/master\.m3u8\"\"\")
  ```
- **Verification Command / Method**:
  Inspect `StreamWishExtractor.kt:192` to ensure regex has file extension boundaries.

---

#### - [ ] [ISSUE-PRP-02] Regular Expression Denial of Service (ReDoS) via Nested Alternation
- **File Path & Line Number(s)**:
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Streamhub.kt:23`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Maxstream.kt:14, 16`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Supervideo.kt:22`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Userload.kt:64, 74`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/UnshortenUrl.kt:120`
  - `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Mp4Upload.kt:14`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / ReDoS)
- **Severity & Priority**: **High**
- **Description**: The construct `((.|\n)*?)` is a classic ReDoS pattern containing non-atomic nested alternation and wildcards. When an HTML response contains a malformed or non-closing `<script>` tag or unexpected whitespace, regex engines (both Java `java.util.regex` and JavaScript engines in KMP) execute $O(2^n)$ catastrophic backtracking steps. This pegs CPU usage at 100%, freezes background threads, and causes the UI to hang indefinitely.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // Streamhub.kt:23 & Supervideo.kt:22
  Regex("eval((.|\\n)*?)</script>")

  // Maxstream.kt:14, 16
  Regex("cript\">eval((.|\\n)*?)</script>")
  Regex(\"\"\"src:"((.|\n)*?)",type\"\"\")

  // Userload.kt:64, 74
  Regex(\"\"\""morocco="((.|\\n)*?)"&mycountry="\"\"\")
  ```
- **Reproduction / Trigger**: Pass an unclosed `<script>` tag or 50KB HTML response without the terminating token into `Regex.find()`. Thread execution hangs permanently at 100% CPU utilization.
- **Impact Analysis**: Complete application freeze and battery exhaustion due to catastrophic regex backtracking.
- **Recommended Fix**:
  Use the dotall flag `(?s)` with non-greedy single character match `.*?`:
  ```kotlin
  Regex(\"\"\"(?s)eval(.*?)<\/script>\"\"\")
  Regex(\"\"\"(?s)src:"(.*?)",type\"\"\")
  ```
- **Verification Command / Method**:
  Verify elimination of nested alternation `((.|\n)*?)` across the identified extractor files.

---

#### - [ ] [ISSUE-PRP-03] Unhandled Turkish Audio Match Crash in ContentX Extractor
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:51-54`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / NPE)
- **Severity & Priority**: **High**
- **Description**: In `ContentXExtractor.kt`, line 51 uses the non-null assertion operator `!!`: `Regex(\"\"\",\\\"([^']+)\\\",\\\"Türkçe\"\"\").find(iSource)!!.groups[1]?.value`. Any video stream on ContentX that does not provide Turkish audio dubbing causes `find()` to return `null`, immediately throwing `NullPointerException`. The null-check on line 52 (`if (iDublaj != null)`) is completely unreachable dead code because line 51 already crashed.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/ContentXExtractor.kt:51-54
  val iDublaj = Regex(\"\"\",\\\"([^']+)\\\",\\\"Türkçe\"\"\").find(iSource)!!.groups[1]?.value
  if (iDublaj != null) {
      val dublajSource  = app.get("${mainUrl}/source2.php?v=${iDublaj}", referer=extRef).text
      val dublajExtract = Regex(\"\"\"file\\\":\\\"([^\\\"]+)\"\"\").find(dublajSource)!!.groups[1]?.value ?: throw ErrorLoadingException("dublajExtract is null")
  ```
- **Reproduction / Trigger**: Extract any ContentX stream that does not contain a "Türkçe" audio track. The extractor crashes with `KotlinNullPointerException`.
- **Impact Analysis**: Immediate failure of ContentX stream extraction on all non-Turkish media items.
- **Recommended Fix**:
  Remove `!!` and chain null-safely:
  ```kotlin
  val iDublaj = Regex(\"\"\",\\\"([^']+)\\\",\\\"Türkçe\"\"\").find(iSource)?.groups?.get(1)?.value
  if (iDublaj != null) { ... }
  ```
- **Verification Command / Method**:
  Verify `ContentXExtractor.kt:51` uses safe call `?.groups` instead of `!!`.

---

#### - [ ] [ISSUE-PRP-04] Multiple Unchecked Indexing & Force-Unwrap Crashes in Userload Extractor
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

#### - [ ] [ISSUE-PRP-06] Substring Mismatch & IndexOutOfBounds in VstreamhubHelper
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/VstreamhubHelper.kt:27-31, 44-50`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Runtime)
- **Severity & Priority**: **High**
- **Description**: Line 27 tests `innerText.contains("file:")` (no space), but line 29 calls `innerText.indexOf("file: ")` (with space). If the JavaScript source contains `"file:"` without an immediate trailing space (or with a tab or newline), `indexOf()` returns `-1`. Passing `-1` to `substring(-1)` immediately throws `StringIndexOutOfBoundsException`. Additionally, `aa.indexOf("\",")` returns `-1` if the string uses single quotes, throwing a second bounds exception.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/VstreamhubHelper.kt:27-31
  if (innerText.contains("file:")) {
      val startString = "file: "
      val aa = innerText.substring(innerText.indexOf(startString))
      val linkUrl =
          aa.substring(startString.length + 1, aa.indexOf("\",")).trim()
  ```
- **Reproduction / Trigger**: Extract streams from a provider using Vstreamhub where the packed script formats `file:"http..."` without a trailing space. The app throws `StringIndexOutOfBoundsException`.
- **Impact Analysis**: Failure of Vstreamhub stream extraction on formatting variations.
- **Recommended Fix**:
  Use regex pattern matching or check `indexOf >= 0`:
  ```kotlin
  val fileMatch = Regex(\"\"\"file:\s*["']([^"']+)["']\"\"\").find(innerText)
  val linkUrl = fileMatch?.groupValues?.get(1) ?: return
  ```
- **Verification Command / Method**:
  Verify `VstreamhubHelper.kt` uses regex extraction instead of hardcoded substring index arithmetic.

---

#### - [ ] [ISSUE-PRP-07] Unbounded Loop Counter & Unsupported Radix in JsHunter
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

#### - [ ] [ISSUE-PRP-09] Malformed Ciphertext Slice Crash in CryptoJSHelper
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

#### - [ ] [ISSUE-PRP-11] Unchecked Collection `first` Throws NoSuchElementException in CrossTmdbProvider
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

#### - [ ] [ISSUE-PRP-13] Broken URL Extraction Logic in SyncRedirector
- **File Path & Line Number(s)**: `library/src/commonMain/kotlin/com/lagradost/cloudstream3/metaproviders/SyncRedirector.kt:44-50`
- **Domain / Category**: Multiplatform, Runtime & Parsing (Multiplatform / Parsing)
- **Severity & Priority**: **High**
- **Description**: `syncIds` defines regexes with capture groups for IDs, e.g. `Regex(\"\"\"myanimelist\.net/anime/(\d+)\"\"\")`. Line 46 uses `.value` (which returns the entire match, e.g. `myanimelist.net/anime/12345`) instead of `groupValues[1]` (which is `12345`). Passing `myanimelist.net/anime/12345` into `providerApi.getLoadUrl(syncName, it)` corrupts the lookup URL (e.g. `https://provider.com/watch/myanimelist.net/anime/12345`), causing 404 errors.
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

#### - [ ] [ISSUE-CON-03] Thread-Unsafe Singleton Cache in `MainAPI`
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

#### - [ ] [ISSUE-CON-04] Unsynchronized Iteration on `AtomicList` / `AtomicMutableList`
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
"""
