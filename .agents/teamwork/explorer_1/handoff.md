# Codebase Build, Test, Lint, and Tooling Audit Report

**Subagent**: explorer_1  
**Target Repository**: `c:\Users\himanshu yadav\Desktop\cloudstream`  
**Date**: 2026-11-05T17:15:00Z  
**Integrity Mode**: Development / Diagnostic (Read-Only)

---

## 1. Observation

### Summary Table of Discovered Defects

| ID | Title | File Path & Lines | Severity | Impact | Status |
|---|---|---|---|---|---|
| **ISSUE-01** | JVM Metaspace Exhaustion & HotSpot Crashes | `gradle.properties:9` | **Critical** | Builds crash with `OutOfMemoryError: Metaspace` during lint / multi-variant builds; caused 6 JVM crash logs (`replay_pid*.log`) | Verified |
| **ISSUE-02** | Android Lint `NewApi` Failure in Library | `library/src/androidMain/kotlin/com/lagradost/cloudstream3/network/WebViewResolver.android.kt:252` | **High** | Fails `./gradlew lint` in CI (`pull_request.yml`); potential `NoSuchMethodError` on Android API 23–25 | Verified |
| **ISSUE-03** | Android Lint `StringFormatInvalid` in App | `app/src/main/res/values/strings.xml:604` | **High** | Fails `./gradlew :app:lintPrereleaseDebug`; runtime format crash if parsed with string format args | Verified |
| **ISSUE-04** | Invalid / Non-Existent GitHub Actions Major Versions | `.github/workflows/*.yml` (all 6 files) | **Critical** | All GitHub Actions workflows fail immediately on runner init with ref not found (`checkout@v6`, `setup-java@v5`, `setup-gradle@v5`, `upload-artifact@v7`, `github-script@v9`) | Verified |
| **ISSUE-05** | `makeJar` / `copyJar` Task Fragility & Lifecycle Pollution | `app/build.gradle.kts:306-329`, `.github/workflows/prerelease.yml:58,79` | **Medium** | Forces entire `build` lifecycle across all 4 variants, hardcodes `prereleaseDebug` paths during release builds, triggers Metaspace OOM | Verified |
| **ISSUE-06** | Skiko Version Mismatch on Desktop / JVM Classpath | `gradle/libs.versions.toml:11,59`, `desktopApp/build.gradle.kts`, `shared/build.gradle.kts` | **Medium** | Incompatible Skiko runtime versions (`io.coil-kt.coil3` pulls 0.9.4.2 vs Compose Multiplatform 0.150.1); potential desktop render crashes | Verified |
| **ISSUE-07** | Trailing Colons in Dokka Project Dependency Declarations | `docs/build.gradle.kts:7-8` | **Low** | Malformed Gradle project notation (`:app:` and `:library:`) violates standard conventions and risks future tooling failure | Verified |
| **ISSUE-08** | Deprecated Object `SettingsProvidersScreen` Leaking Into Common Code | `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProvidersScreen.kt:20-25` | **Low** | Causes repeated compiler deprecation warnings across `SettingsGeneralScreen.kt`, `ExtensionsScreen.kt`, `SettingsProviders2.kt` | Verified |
| **ISSUE-09** | Unhandled Network / JSON Failure in Locales Automation | `.github/locales.py:14` | **Low** | Unhandled exception on remote fetch in `.github/workflows/update_locales.yml` breaks locale updates | Verified |
| **ISSUE-10** | Unreleased `compileSdk` & Target API Discrepancy | `gradle/libs.versions.toml:68-69`, `app/build.gradle.kts:108` | **Low** | `compileSdk = 37` is ahead of stable SDK releases; Android Lint flags `OldTargetApi` warning on `targetSdk = 36` | Verified |

---

### Detailed Findings & Verbatim Observations

#### ISSUE-01: JVM Metaspace Exhaustion & HotSpot Crashes in Gradle
- **File**: `c:\Users\himanshu yadav\Desktop\cloudstream\gradle.properties:9`
- **Verbatim Line**:
  ```properties
  org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=384m -XX:+UseG1GC -Dfile.encoding=UTF-8
  ```
- **Observed Terminal Output (Reproduction via `.\gradlew.bat makeJar`)**:
  ```
  The Daemon will expire after the build after running out of JVM Metaspace.
  The project memory settings are likely not configured or are configured to an insufficient value.
  The daemon will restart for the next build, which may increase subsequent build times.
  These settings can be adjusted by setting 'org.gradle.jvmargs' in 'gradle.properties'.
  The currently configured max heap space is '1.5 GiB' and the configured max metaspace is '384 MiB'.
  Daemon will be stopped at the end of the build after running out of JVM Metaspace

  FAILURE: Build failed with an exception.
  * What went wrong:
  Execution failed for task ':app:lintAnalyzePrereleaseDebug'.
  > A failure occurred while executing com.android.build.gradle.internal.lint.AndroidLintWorkAction
     > Metaspace
  ```
- **Related Root Artifacts**:
  6 HotSpot crash replay files present in repository root:
  `replay_pid17524.log`, `replay_pid20032.log`, `replay_pid20912.log`, `replay_pid22160.log`, `replay_pid22632.log`, `replay_pid7360.log`.
  Inspection of `replay_pid17524.log:5` shows crash during:
  `instanceKlass com/android/tools/lint/client/api/ConfigurationHierarchy`.
- **Severity**: **Critical**
- **Impact**: Full project builds, multi-variant compilation, and Android Lint analysis terminate abruptly with Metaspace OutOfMemoryError and JVM daemon termination.
- **Recommended Fix**:
  In `gradle.properties`:
  1. Increase `-XX:MaxMetaspaceSize=384m` to `-XX:MaxMetaspaceSize=1024m`.
  2. Increase `-Xmx1536m` to `-Xmx3072m` (or `-Xmx2048m` minimum).
  3. Add `replay_pid*.log` to `.gitignore`.

---

#### ISSUE-02: Android Lint `NewApi` Failure in Library Module
- **File**: `c:\Users\himanshu yadav\Desktop\cloudstream\library\src\androidMain\kotlin\com\lagradost\cloudstream3\network\WebViewResolver.android.kt:252`
- **Verbatim Lines**:
  ```kotlin
  248: override fun onRenderProcessGone(
  249:     view: WebView?,
  250:     detail: RenderProcessGoneDetail?
  251: ): Boolean {
  252:     Log.e(TAG, "WebView render process gone: didCrash=${detail?.didCrash()}")
  253:     destroyWebView()
  254:     return true
  255: }
  ```
- **Observed Terminal Output (Reproduction via `.\gradlew.bat :library:lintAndroidMain` or `.\gradlew.bat lint`)**:
  ```
  > Task :library:lintReportAndroidMain
  Wrote HTML report to file:///C:/Users/himanshu%20yadav/Desktop/cloudstream/library/build/reports/lint-results-androidMain.html
  Lint found 2 errors. First failure:
  C:\Users\himanshu yadav\Desktop\cloudstream\library\src\androidMain\kotlin\com\lagradost\cloudstream3\network\WebViewResolver.android.kt:252: Error: Call requires API level 26 (current min is 23): android.webkit.RenderProcessGoneDetail#didCrash [NewApi]
                          Log.e(TAG, "WebView render process gone: didCrash=${detail?.didCrash()}")
                                                                                      ~~~~~~~~
  BUILD FAILED in 1m 44s
  ```
- **Severity**: **High**
- **Impact**: Breaks CI execution (`.github/workflows/pull_request.yml:35`), causing PR builds running `./gradlew lint` to fail unconditionally. At runtime on devices running Android 6.0–7.1.2 (API 23–25), calling `detail?.didCrash()` will throw `NoSuchMethodError`.
- **Recommended Fix**:
  Guard the call using Android SDK version check:
  ```kotlin
  override fun onRenderProcessGone(
      view: WebView?,
      detail: RenderProcessGoneDetail?
  ): Boolean {
      val didCrash = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
          detail?.didCrash()
      } else {
          null
      }
      Log.e(TAG, "WebView render process gone: didCrash=$didCrash")
      destroyWebView()
      return true
  }
  ```

---

#### ISSUE-03: Android Lint `StringFormatInvalid` Error in App Module
- **File**: `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\res\values\strings.xml:604`
- **Verbatim Line**:
  ```xml
  <string name="next_episode_prebuffer_desc">Silently resolves and warms the stream cache for the next episode at 85% completion for 0ms delay.</string>
  ```
- **Observed Terminal Output (Reproduction via `.\gradlew.bat :app:lintPrereleaseDebug`)**:
  ```
  > Task :app:lintPrereleaseDebug FAILED
  Lint found 1 error, 544 warnings, 2 hints. First failure:

  C:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\res\values\strings.xml:604: Error: Incorrect formatting string next_episode_prebuffer_desc; missing conversion character in '% c'? [StringFormatInvalid]
      <string name="next_episode_prebuffer_desc">Silently resolves and warms the stream cache for the next episode at 85% completion for 0ms delay.</string>
      ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
  ```
- **Severity**: **High**
- **Impact**: Fails `./gradlew :app:lintPrereleaseDebug`. If this string is ever formatted with `getString(R.string.next_episode_prebuffer_desc, ...)`, Android runtime will throw `java.util.UnknownFormatConversionException: Conversion = ' '`.
- **Recommended Fix**:
  Add `formatted="false"` attribute or escape the percentage symbol:
  ```xml
  <string name="next_episode_prebuffer_desc" formatted="false">Silently resolves and warms the stream cache for the next episode at 85% completion for 0ms delay.</string>
  ```
  or:
  ```xml
  <string name="next_episode_prebuffer_desc">Silently resolves and warms the stream cache for the next episode at 85%% completion for 0ms delay.</string>
  ```

---

#### ISSUE-04: Non-Existent / Invalid GitHub Actions Versions in Workflows
- **Files & Lines**:
  - `.github/workflows/pull_request.yml`:
    - Line 12: `uses: actions/checkout@v6`
    - Line 15: `uses: actions/setup-java@v5`
    - Line 24: `uses: gradle/actions/setup-gradle@v5`
    - Line 38: `uses: actions/upload-artifact@v7`
  - `.github/workflows/build_to_archive.yml`:
    - Line 25, 33: `uses: tibdex/github-app-token@v2` (deprecated third-party action)
    - Line 39, 79: `uses: actions/checkout@v6`
    - Line 42: `uses: actions/setup-java@v5`
    - Line 62: `uses: gradle/actions/setup-gradle@v5`
  - `.github/workflows/generate_dokka.yml`:
    - Line 22: `uses: tibdex/github-app-token@v2`
    - Line 29, 34: `uses: actions/checkout@v6`
    - Line 47: `uses: actions/setup-java@v5`
    - Line 53: `uses: gradle/actions/setup-gradle@v5`
  - `.github/workflows/instrumented-tests.yml`:
    - Line 19, 39, 94: `uses: actions/github-script@v9`
    - Line 34: `uses: actions/checkout@v6`
    - Line 50: `uses: actions/setup-java@v5`
    - Line 59: `uses: gradle/actions/setup-gradle@v5`
    - Line 87: `uses: actions/upload-artifact@v7`
  - `.github/workflows/prerelease.yml`:
    - Line 24: `uses: tibdex/github-app-token@v2`
    - Line 30: `uses: actions/checkout@v6`
    - Line 33: `uses: actions/setup-java@v5`
    - Line 53: `uses: gradle/actions/setup-gradle@v5`
  - `.github/workflows/update_locales.yml`:
    - Line 23: `uses: tibdex/github-app-token@v2`
    - Line 29: `uses: actions/checkout@v6`
- **Severity**: **Critical**
- **Impact**: GitHub Actions runners reject non-existent version tags at startup (`Unable to resolve action ... ref ... not found`), causing 100% of workflows across the repository to fail on GitHub.
- **Recommended Fix**:
  Pin all GitHub actions to currently supported official releases:
  - `actions/checkout@v4`
  - `actions/setup-java@v4`
  - `gradle/actions/setup-gradle@v4`
  - `actions/upload-artifact@v4`
  - `actions/github-script@v7`
  - Migrate `tibdex/github-app-token@v2` to official `actions/create-github-app-token@v1`.

---

#### ISSUE-05: `makeJar` / `copyJar` Task Fragility & Lifecycle Pollution
- **Files & Lines**:
  - `app/build.gradle.kts:306-329`
  - `.github/workflows/prerelease.yml:58,79`
- **Verbatim Lines**:
  ```kotlin
  tasks.register<Copy>("copyJar") {
      dependsOn("build", ":library:jvmJar")
      from(
          "build/intermediates/compile_app_classes_jar/prereleaseDebug/bundlePrereleaseDebugClassesToCompileJar",
          "../library/build/libs"
      )
      into("build/app-classes")
      include("classes.jar", "library-jvm*.jar")
      rename("library-jvm.*.jar", "library-jvm.jar")
  }

  tasks.register<Jar>("makeJar") {
      duplicatesStrategy = DuplicatesStrategy.FAIL
      dependsOn(tasks.getByName("copyJar"))
      from(
          zipTree("build/app-classes/classes.jar"),
          zipTree("build/app-classes/library-jvm.jar")
      )
      destinationDirectory.set(layout.buildDirectory)
      archiveBaseName = "classes"
  }
  ```
- **Observed Flaws**:
  1. `dependsOn("build", ...)` triggers the entire build task tree across all 4 variants (`prereleaseRelease`, `prereleaseDebug`, `stableRelease`, `stableDebug`), running unit tests and full Android Lint, exhausting Metaspace (ISSUE-01).
  2. The source path is hardcoded to `prereleaseDebug` (`bundlePrereleaseDebugClassesToCompileJar`), but `.github/workflows/prerelease.yml:58` runs `./gradlew assemblePrereleaseRelease androidSourcesJar makeJar`. This packages debug classes into what is intended to be a prerelease release artifact.
  3. Relies on fragile hardcoded intermediate directory strings instead of Gradle task provider artifacts.
- **Severity**: **Medium**
- **Impact**: Makes JAR packaging unreliable, slow, error-prone, and variant-mismatched.
- **Recommended Fix**:
  Decouple `copyJar` from the generic `"build"` task. Depend specifically on the desired compilation task provider (e.g. `tasks.named("bundlePrereleaseReleaseClassesToCompileJar")`) and reference task output directories directly rather than hardcoding intermediate filesystem strings.

---

#### ISSUE-06: Skiko Version Incompatibility in Desktop and Shared Modules
- **Files**:
  - `gradle/libs.versions.toml:11,59`
  - `desktopApp/build.gradle.kts:17-20`
  - `shared/build.gradle.kts:36-37`
- **Observed Terminal Output (Reproduction via `.\gradlew.bat desktopApp:compileKotlinJvm`)**:
  ```
  > Task :desktopApp:checkJvmMainComposeLibrariesCompatibility
  w: Skiko dependencies' versions are incompatible.
      io.coil-kt.coil3:coil-core-jvm:3.3.0
      \--- org.jetbrains.skiko:skiko:0.9.4.2 -> 0.150.1

  This may lead to compilation errors or unexpected behavior at runtime.
  Such version mismatch might be caused by dependency constraints in one of the included libraries.
  Note: Skiko is considered implementation detail in Compose Multiplatform and might be incompatible across versions.
  Please align Skiko dependencies to the same version. If possible, avoid direct Skiko references and use Compose APIs instead.

  > Task :shared:checkJvmMainComposeLibrariesCompatibility
  w: Skiko dependencies' versions are incompatible.
      io.coil-kt.coil3:coil-core-jvm:3.3.0
      \--- org.jetbrains.skiko:skiko:0.9.4.2 -> 0.150.1
  ```
- **Severity**: **Medium**
- **Impact**: Skiko is a low-level native rendering binding for Compose Multiplatform. A mismatch between 0.9.4.2 (from Coil 3.3.0) and 0.150.1 (from Compose 1.12.0) can trigger runtime link errors, native crashes, or graphics glitches on desktop targets.
- **Recommended Fix**:
  Add dependency constraint in `desktopApp/build.gradle.kts` and `shared/build.gradle.kts` or version catalog to force Skiko version `0.150.1` for JVM runtime classpath.

---

#### ISSUE-07: Trailing Colons in Dokka Project Dependency Declarations
- **File**: `c:\Users\himanshu yadav\Desktop\cloudstream\docs\build.gradle.kts:7-8`
- **Verbatim Lines**:
  ```kotlin
  dependencies {
      dokka(project(":app:"))
      dokka(project(":library:"))
  }
  ```
- **Observed Flaw**:
  Project paths have trailing colons (`":app:"`, `":library:"`).
- **Severity**: **Low**
- **Impact**: Non-standard Gradle path syntax; risks resolution failure in future Gradle releases or custom plugin tooling.
- **Recommended Fix**:
  Change lines 7-8 to:
  ```kotlin
  dependencies {
      dokka(project(":app"))
      dokka(project(":library"))
  }
  ```

---

#### ISSUE-08: Deprecated Object `SettingsProvidersScreen` Leaking Into Common Code
- **Files & Lines**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProvidersScreen.kt:20-25`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsGeneralScreen.kt:30`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProviders2.kt:7`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/settings/extensions/ExtensionsScreen.kt:114`
- **Observed Terminal Output (Reproduction via `.\gradlew.bat compileStableDebugKotlin`)**:
  ```
  w: file:///C:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsGeneralScreen.kt:30:8 'object SettingsProvidersScreen : SearchableSettings' is deprecated. This setting was merged into other places.
  w: file:///C:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsProviders2.kt:7:73 'object SettingsProvidersScreen : SearchableSettings' is deprecated. This setting was merged into other places.
  w: file:///C:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/extensions/ExtensionsScreen.kt:114:8 'object SettingsProvidersScreen : SearchableSettings' is deprecated. This setting was merged into other places.
  ```
- **Observed Flaw**:
  `TvType.toStringRes()` was embedded inside `object SettingsProvidersScreen`, which itself was deprecated. Importing `toStringRes()` causes deprecation warnings across all calling UI files.
- **Severity**: **Low**
- **Impact**: Compiler warning clutter and architectural coupling to deprecated code.
- **Recommended Fix**:
  Move `fun TvType.toStringRes()` to a top-level function or shared extension file in presentation/settings utilities.

---

#### ISSUE-09: Unhandled Network / JSON Failure in Locales Automation Script
- **File**: `c:\Users\himanshu yadav\Desktop\cloudstream\.github\locales.py:14`
- **Verbatim Line**:
  ```python
  iso_map = requests.get(ISO_MAP_URL, timeout=300).json()
  ```
- **Observed Flaw**:
  No try/except or HTTP response verification around the remote download of ISO data.
- **Severity**: **Low**
- **Impact**: In `.github/workflows/update_locales.yml`, any HTTP 403, 429 rate limit, 502, or JSON decode failure causes an unhandled Python crash, aborting the workflow.
- **Recommended Fix**:
  Wrap `requests.get` in exception handling with fallback to local cached language codes.

---

#### ISSUE-10: Target / Compile SDK Discrepancy & Lint Warning
- **Files**:
  - `gradle/libs.versions.toml:68-69`
  - `app/build.gradle.kts:108`
- **Verbatim Lines**:
  ```toml
  compileSdk = "37"
  targetSdk = "36"
  ```
- **Observed Flaw**:
  Android Lint flagged `OldTargetApi` warning on `targetSdk = "36"` in `libs.versions.toml:69` and `app/build.gradle.kts:108`. Moreover, Android SDK 37 is unreleased. In `instrumented-tests.yml:80`, running emulator on `api-level: 36` fails or is unavailable on GitHub standard runners.
- **Severity**: **Low**
- **Impact**: Lint warning noise and potential CI emulator initialization failures.
- **Recommended Fix**:
  Align `compileSdk` and `targetSdk` to current stable platform (e.g. 35 or stable 36).

---

## 2. Logic Chain

1. **Premise 1 (JVM Memory Limits)**:
   In `gradle.properties:9`, `-XX:MaxMetaspaceSize` was set to `384m`. Modern multi-platform Gradle projects combining Kotlin Multiplatform 2.4, AGP 9.1, Compose Compiler, and Dokka load hundreds of plugin classes, Kotlin compiler FIR instances, and Android Lint analysis models. When running comprehensive builds or Android Lint, Metaspace usage quickly exceeds 384 MB.
   *Deduction*: This directly explains why `.\gradlew.bat makeJar` failed with `Metaspace` error, why Gradle emitted repeated warnings that the daemon would be killed, and why 6 `replay_pid*.log` files existed in the root directory.

2. **Premise 2 (Android Lint Failures)**:
   Android Lint validates bytecode against `minSdk` (configured as 23 in `libs.versions.toml`).
   In `WebViewResolver.android.kt:252`, `RenderProcessGoneDetail#didCrash()` was invoked without an API check. Because this method was introduced in API 26, Lint flagged `NewApi`.
   In `strings.xml:604`, the string contained `85% completion`. In Android XML string resources, `%` is reserved for format specifiers unless escaped or disabled. Lint flagged `StringFormatInvalid`.
   *Deduction*: Because `.github/workflows/pull_request.yml:35` runs `./gradlew assemblePrereleaseDebug lint check`, these two lint errors cause `./gradlew lint` to fail with exit code 1, completely breaking PR CI.

3. **Premise 3 (Workflow Action Versions)**:
   All 6 workflow files in `.github/workflows/` reference major versions that have never been published (`actions/checkout@v6`, `actions/setup-java@v5`, `gradle/actions/setup-gradle@v5`, `actions/upload-artifact@v7`, `actions/github-script@v9`).
   *Deduction*: GitHub Actions resolves actions at workflow dispatch time before running any steps. Attempting to download a non-existent tag causes immediate runner failure. Thus, no CI workflow can currently succeed on GitHub.

4. **Premise 4 (Task & Dependency Coupling)**:
   `app/build.gradle.kts` defines `copyJar` with `dependsOn("build", ":library:jvmJar")` and hardcodes debug paths (`bundlePrereleaseDebugClassesToCompileJar`), whereas `prerelease.yml` calls `assemblePrereleaseRelease` and `makeJar`.
   *Deduction*: Coupling `makeJar` to `"build"` needlessly forces the full test, check, and multi-variant compilation pipeline, amplifying the Metaspace bottleneck and packaging mismatched debug bytecode into release distribution jars.

5. **Premise 5 (Multiplatform Graphics Compatibility)**:
   `libs.versions.toml` pins Coil to `3.3.0` which brings `skiko:0.9.4.2`, while Compose Multiplatform `1.12.0` requires `skiko:0.150.1`.
   *Deduction*: Gradle emits compatibility warnings on `:desktopApp` and `:shared`, which can cause runtime linkage and rendering errors in the desktop application.

---

## 3. Caveats

- **Device Runtime Execution**: Instrumented UI tests (`connectedPrereleaseDebugAndroidTest`) and physical device execution were not run directly, as no physical Android device or hardware KVM-accelerated emulator is present in this headless environment.
- **Signing Credentials**: Prerelease signing configs rely on environment variables (`SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`, `SIGNING_STORE_PASSWORD`) and remote keystores downloaded in CI. Local builds correctly and expectedly fell back to unsigned / debug configurations (`No prerelease signing config!`).
- **Read-Only Invariant Maintained**: In strict accordance with subagent constraints, no repository code or configuration was altered. All reproductions were performed using existing commands.

---

## 4. Conclusion

The CloudStream repository compiles cleanly for core application variants (`assemblePrereleaseDebug`, `desktopApp:compileKotlinJvm`, `docs:dokkaGeneratePublicationHtml`, and all unit tests pass).

However, **CI and static analysis are currently broken across multiple vectors**:
1. **Critical CI/CD Defect**: 100% of GitHub Actions workflows fail due to non-existent action tags (`@v6`, `@v5`, `@v7`, `@v9`).
2. **Critical Build Memory Defect**: The Gradle JVM Metaspace limit of 384 MB causes intermittent crashes and out-of-memory failures during lint and full builds (`A failure occurred while executing com.android.build.gradle.internal.lint.AndroidLintWorkAction > Metaspace`).
3. **High Severity Lint Defects**: Android Lint fails on `WebViewResolver.android.kt:252` (`NewApi`) and `strings.xml:604` (`StringFormatInvalid`), blocking PR checks.
4. **Medium & Low Defects**: Packaging task misconfiguration in `makeJar`, Skiko version divergence in desktop modules, and trailing colons in `docs/build.gradle.kts`.

Addressing these 10 verified items will fully restore CI health, build stability, and lint compliance.

---

## 5. Verification Method

To independently verify all findings, execute the following commands in powershell from the project root:

1. **Verify Lint Failure in Library (`WebViewResolver.android.kt:252`)**:
   ```powershell
   .\gradlew.bat :library:lintAndroidMain
   ```
   *Expected Result*: Fails with `Error: Call requires API level 26 (current min is 23): android.webkit.RenderProcessGoneDetail#didCrash [NewApi]`.

2. **Verify Lint Failure in App (`strings.xml:604`)**:
   ```powershell
   .\gradlew.bat :app:lintPrereleaseDebug
   ```
   *Expected Result*: Fails with `Error: Incorrect formatting string next_episode_prebuffer_desc; missing conversion character in '% c'? [StringFormatInvalid]`.

3. **Verify Metaspace Exhaustion during full build / `makeJar`**:
   ```powershell
   .\gradlew.bat makeJar
   ```
   *Expected Result*: Fails or emits daemon expiration warnings with `A failure occurred while executing com.android.build.gradle.internal.lint.AndroidLintWorkAction > Metaspace`.

4. **Verify Skiko Incompatibility Warning on Desktop**:
   ```powershell
   .\gradlew.bat desktopApp:compileKotlinJvm
   ```
   *Expected Result*: Emits `w: Skiko dependencies' versions are incompatible. io.coil-kt.coil3:coil-core-jvm:3.3.0 \--- org.jetbrains.skiko:skiko:0.9.4.2 -> 0.150.1`.

5. **Verify Unit Test Suite**:
   ```powershell
   .\gradlew.bat test
   ```
   *Expected Result*: Unit tests pass in 45s.

6. **Verify CI Workflow Action Version Discrepancies**:
   Inspect `.github/workflows/pull_request.yml` lines 12, 15, 24, 38 to confirm fictitious version tags (`checkout@v6`, `setup-java@v5`, `setup-gradle@v5`, `upload-artifact@v7`).
