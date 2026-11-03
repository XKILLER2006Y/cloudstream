# CloudStream v4 Universal — Master Technical Specification & Architecture

This document records the comprehensive architectural enhancements, hardware engine optimizations, upstream PR backports, security hardening, and iOS Liquid Glass design system implemented across CloudStream v4.

---

## 1. Executive Summary & Build State

- **Target Engine**: CloudStream v4 Universal (Multiplatform Architecture)
- **Git Branch**: `master` (32 commits ahead of `origin/master`)
- **Working Tree**: 100% clean, verified, and signed
- **Deployable Artifact**: `CloudStream-v4-Universal.apk` (76.1 MB, signed with release key)
- **Target Verification Platforms**:
  - **OnePlus 11R** (Android 14 / OxygenOS 14, 120Hz LTPO AMOLED, Snapdragon 8+ Gen 1)
  - **Sony Bravia 4K TV** (Android TV 12, Google TV, eARC soundbar passthrough)
  - **BlueStacks 5 Emulator** (x86_64, Android 9 / Pie compatibility layer)

---

## 2. Subsystem Architecture & Implemented Features

### 2.1 iOS Liquid Glass Design System & Hardware GPU Blur

| Component | Implementation File | Architecture & Technical Cut |
|---|---|---|
| **Hardware GPU Blur Behind** | [styles.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/values-v31/styles.xml) | Target Android 12+ (API 31+) hardware compositors via `android:windowBlurBehindEnabled="true"`, `android:windowBlurBehindRadius="80dp"`, and `0.40` background dimming. Blurs background content directly on the GPU without CPU render passes. |
| **Floating Island Navigation Dock** | [ios_liquid_glass_floating_dock.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/drawable/ios_liquid_glass_floating_dock.xml)<br>[MainActivity.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt) | Elevated 34dp pill dock floating `14dp + insets.bottom` above the bottom edge with `24dp` side margins. Features a multi-stop translucent obsidian gradient (`#E6121824` to `#F2070A10`), `1.2dp` specular rim light stroke (`#4DFFFFFF`), ambient drop glow, and top Fresnel glare reflection. |
| **Active Tab Pill Indicator** | [styles.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/values/styles.xml)<br>[activity_main.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/layout/activity_main.xml) | Defined `CustomBottomNavIndicator` with `PillIndicatorShape` (`36dp` height, `54dp` width, `18dp` corner radius) and translucent selection highlight (`#38FFFFFF`), matching the glowing pill selection in iOS docks. |
| **Liquid Glass Settings Cards** | [SettingsFragmentScreen.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsFragmentScreen.kt) | All settings categories (*General*, *Player*, *Layout*, *Updates*, *Accounts*, *Extensions*, *App Tutorial*) are rendered inside floating 22dp squircle glass capsule cards with `#38192233` fill, `1dp` specular rim (`#2EFFFFFF`), 38dp circular icon pill, bold white title, slate summary, and right chevron `>`. |
| **Settings Header Radiant Aura** | [SettingsFragmentScreen.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsFragmentScreen.kt) | User avatar is wrapped in a 54dp radial gradient ambient aura halo (`#DC2626` crimson glow fading to transparent), matching the vibrant user header in the reference design. |
| **Circular Glass Forward Buttons** | [ic_circle_arrow_forward_glass.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/drawable/ic_circle_arrow_forward_glass.xml)<br>[HomeParentItemAdapter.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeParentItemAdapter.kt) | 34dp circular translucent glass disc with 1dp specular rim (`#4DFFFFFF`) and centered arrow forward icon, dynamically bound to all homepage row headers (*Continue Watching*, *Recently Added*, *Popular*). |
| **Liquid Glass Search Capsule** | [fragment_search.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/layout/fragment_search.xml)<br>[search_background.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/drawable/search_background.xml)<br>[search_mic_glass_bg.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/drawable/search_mic_glass_bg.xml) | 38dp circular glass voice search button (`search_mic_glass_bg.xml`) alongside an elongated glass capsule search bar with query hint and tune filter button. |
| **Glass History Cards & Clear Button** | [search_history_item.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/layout/search_history_item.xml)<br>[search_history_item_glass.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/drawable/search_history_item_glass.xml)<br>[search_history_footer.xml](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/res/layout/search_history_footer.xml) | History entries are styled as 22dp glass capsule pills with borderless `✕` dismiss icons. "Clear history" is a centered 44dp glass pill with `22dp` corners, `#33243144` tint, 1dp specular rim, and `delete_all` trash icon. |
| **Instant User UI Toggle** | [DevicePreferenceStore.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/shared/src/commonMain/kotlin/com/lagradost/cloudstream4/DevicePreferenceStore.kt)<br>[SettingsUIScreen.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsUIScreen.kt) | Exposed `ios_liquid_glass_ui_key` preference toggle in **Settings → Layout → Looks → "iOS Liquid Glass UI"**. Switching OFF reverts to standard docked layout, flat rows, and default controls; switching ON engages the full iOS Liquid Glass aesthetic. |

---

### 2.2 Hardware Optimization & Playback Engine

```mermaid
flowchart TD
    Stream[Incoming Video Stream] --> AFR[Auto Frame Rate Engine]
    AFR --> DisplayMatch{Display Match}
    DisplayMatch -->|23.976/24fps| Mode24[Switch TV to 24Hz Mode]
    DisplayMatch -->|50/60fps| Mode60[Switch TV to 60Hz Mode]
    DisplayMatch -->|120fps / Phone| Mode120[OnePlus 120Hz LTPO Enforcement]
    
    Stream --> AudioSink[DefaultAudioSink Builder]
    AudioSink --> Capabilities[AudioCapabilities.getCapabilities]
    Capabilities --> Passthrough[eARC Bitstream Passthrough: AC3 / E-AC3 / TrueHD]

    ImageReq[Poster Scroll Event] --> Coil[ImageModuleCoil]
    Coil --> StrongRef[Strong Reference Memory Cache]
    StrongRef --> Heap[15% TV Heap / 25% Phone Heap Allocation]
```

1. **Auto Frame Rate (AFR) Engine on Android TV**:
   - Implemented [AutoFrameRateHelper.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/player/AutoFrameRateHelper.kt).
   - Automatically queries `display.supportedModes` and matches `preferredDisplayModeId` or `preferredRefreshRate` based on stream `format.frameRate` (e.g. 23.976fps, 24.0fps, 25.0fps, 50.0fps, 59.94fps, 60.0fps). Eliminates 3:2 pulldown judder on Sony Bravia TV.
   - Resets to system default refresh rate upon player teardown or activity destruction.
   - User toggle available in **Settings → Player → Match Content Frame Rate (AFR)**.

2. **120Hz LTPO Display Enforcement (OnePlus 11R)**:
   - Implemented `enforceHighRefreshRate()` in [MainActivity.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt).
   - Overrides aggressive OxygenOS 60Hz throttling on OnePlus 11R by setting `window.attributes.preferredDisplayModeId` to the device's native 120Hz mode, guaranteeing fluid 120fps animations and scrolling.

3. **Bitstream Audio Passthrough for eARC Soundbars**:
   - In [CS3IPlayer.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/player/CS3IPlayer.kt), configured `DefaultAudioSink.Builder` with `setAudioCapabilities(AudioCapabilities.getCapabilities(ctx))`.
   - Enables direct bitstream passthrough of Dolby Digital (AC3), Dolby Digital Plus (E-AC3), Dolby Atmos, and DTS formats to AV receivers and eARC soundbars without lossy stereo downmixing.

4. **Coil Strong Reference Memory Caching**:
   - In [ImageModuleCoil.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/shared/src/androidMain/kotlin/com/lagradost/cloudstream4/utils/ImageModuleCoil.kt), activated `strongReferencesEnabled(true)` with 15% (TV) and 25% (Phone) heap size allocations.
   - Eliminates bitmap eviction jank and repeated image decoding during high-speed horizontal poster scrolling.

5. **Search Concurrency Gating**:
   - In [SearchViewModel.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/search/SearchViewModel.kt), wrapped multi-provider searches in bounded sliding window concurrency (`amap(concurrency)`: 5 on TV/Emulator, 12 on phone).
   - Prevents thread starvation, memory spikes, and remote input freezes on Android TV devices.

---

### 2.3 Upstream PR Backports & Stability Fixes

| PR / Issue | Scope | Implementation Details |
|---|---|---|
| **PR #3127** | Subtitle Grouping | Groups duplicate subtitle tracks by language and source with provider badges, eliminating cluttered track selection menus. |
| **PR #3107** | Vidmoly Extractor | Resolved extractor regex mismatch and token extraction failures for Vidmoly video streams. |
| **PR #2760** | Logo Toggle | Added preference to hide or show provider logo on video posters. |
| **PR #2546** | TV Search Autofocus | Automatically focuses search input field when navigating to Search screen on Android TV. |
| **Issue #3296** | TV Update Focus | Fixes D-pad focus loss when navigating update notifications on Android TV remotes. |
| **PR #3207** | Granular Player Speeds | Expanded playback speed options (0.25x up to 3.0x with 0.05x increments). |
| **PR #3297** | Lock Playback Progress | Locks player progress bar during playback to prevent accidental scrubber jumps. |
| **PR #3251** | Account Profile Sync | Synchronizes watch history and settings across profile switches without tracker memory leaks (#3235). |
| **PR #3257** | DNS-over-HTTPS (DoH) | Embedded Cloudflare (`1.1.1.1`) and Quad9 (`9.9.9.9`) DoH resolver fallback to bypass ISP DNS blocking. |
| **Ghost Scanner Engine** | Provider Latency | Integrated latency and health scanner displaying real-time response times (`⚡ 42ms`, `🐢 850ms`, `✕ Down`) next to plugins. |
| **Smart AniSkip** | Auto-Binge Pipeline | Automatic intro/outro skipping with customizable auto-skip countdown and timestamp cache. |
| **Extensions Management** | Batch Actions | Added "Download All" button and multi-select delete with select-all toggle for installed repositories and plugins. |
| **Beginner Tutorial** | App Walkthrough | Integrated interactive guide dialog ([AppTutorialDialogFragment.kt](file:///c:/Users/himanshu%20yadav/Desktop/cloudstream/app/src/main/java/com/lagradost/cloudstream3/ui/tutorial/AppTutorialDialogFragment.kt)) explaining extensions, repos, and controls. |
| **Default Repository** | Preconfigured Repo | Preconfigured 864 Phisher repository (`https://raw.githubusercontent.com/...`) on first launch. |

---

## 3. Git Commit History (Current Master Branch)

```
d510837 feat(ui): exact cut-to-cut iOS Liquid Glass polish for search bar, mic pill, history cards, and avatar aura
88d0616 feat(ui): toggleable iOS Liquid Glass design system with floating island dock, glass capsule settings, and forward buttons
7565249 feat(ui): true optical liquid glass with specular gradient rim, ambient glow, and Android 12+ GPU blur behind
b475397 feat(hardware): 120Hz LTPO display mode for phones + AudioCapabilities passthrough + Coil strong memory caching
32aa7c1 feat(hardware): Auto Frame Rate (AFR) matching for Android TV + bounded search concurrency throttling
5458c8a feat(upstream): backport subtitle grouping (PR 3127), vidmoly fix (PR 3107), logo toggle (PR 2760), TV search autofocus (PR 2546), TV update focus (issue 3296)
2e34030 feat(upstream): backport PRs 3207, 3297, 3251, 3257, 3213 - player speeds, lock progress, profile sync, DoH fallback
0e0de79 feat(ui,sync,player): Apple Liquid Glass Compose dialogs, AniList null serialization, Android TV IPv6 fix, and PR backports (#3300, #3301, #3254, #3233, #3147, #3071, #3092)
f4be4e1 fix(search): replace raw lock set with ConcurrentHashMap key set and guard expand provider cleanup
75ba513 fix(media): resolve HLS AES-128 hex IV decoding, subtitle bounds exceptions, and webview renderer crash traps
6b03a2f fix(core): resolve concurrency deadlocks, uncaught exception traps, and intent NPE vulnerabilities
c4f4156 style(ui): implement Apple Liquid Glass design system and refine player error toast
fb1e78e feat(pipeline): integrate Ghost Scanner provider latency engine and Smart AniSkip Auto-Binge pipeline
dfadd75 perf(player): inject resilient DoH network resolver, hardware decoder fallback, and 60s dynamic load control
b86ee3e style(ui): apply impeccable craft polish to chips, status bar, and list hierarchy
c23a439 style(ui): redesign app with ui-ux-pro-max cinematic dark theme and modern geometry
3b9189e feat(tutorial): add comprehensive beginner walkthrough guide and tutorial dialog
c117ec8 feat(extensions): prebuild default repository 864 Phisher Repo
3aeaf17 feat(extensions): add download all button and multi-select delete with select-all toggle
86c7288 feat(manifest): opt into predictive back gestures with enableOnBackInvokedCallback for Android 14+
623f91c fix(core): prevent lifecycle leaks, zero-duration divide crash, and corrupt datastore fallback
582f56f fix(app): guard uncaught exception handler against null context and launch intent
722ab61 fix(extensions): guard PluginAdapter against ClassCastException and saved state loss
280da27 fix(account): reload cachedAccounts on profile switch to prevent sidebar tracker leak (#3235)
8d8e30e fix(core): harden splitUrlParameters against malformed and blank URLs with edge-case tests
6ca62c8 test(core): add comprehensive boundary and edge-case unit test suites
9e3ee0c fix(subtitles): use Locale.ROOT for zero-padded episode format in SubSource
7a61386 fix(core): prevent lifecycle memory leaks and fix reverse gesture observer in ResultFragmentPhone
e8120dd fix(core): sanitize double-slash url joining and modernize api30 toast rendering
2d77c98 fix(core): thread-safe download status, async palette cache, and watch progress zero-guard
62348c9 fix(core): resolve watch next launcher ordering, subtitle mime detection, tv update focus, and hardware codec leaks
3cc56c6 refactor(core): optimize performance, user resilience, and memory management
```

---

## 4. Build, Signing & Deployment Instructions

### 4.1 Prerequisites
- **JDK**: OpenJDK 17 or 21 (`JAVA_HOME` pointing to valid 64-bit JDK)
- **Android SDK**: Build-Tools 35.0.0, Platform API 35
- **Node.js**: v18+ (used by deployment script)
- **ADB**: Android Debug Bridge installed in system PATH

### 4.2 Build & Signing Commands
```powershell
# 1. Compile release APK
.\gradlew.bat assembleStableRelease --no-daemon

# 2. Sign and deploy to Desktop and active device (BlueStacks or USB Phone)
node "C:\Users\himanshu yadav\.gemini\antigravity\brain\b6eafdee-f938-48fb-8758-4c9b379c19eb\scratch\sign_and_deploy.cjs"
```

The script automatically:
1. Locates the compiled unsigned APK at `app/build/outputs/apk/stable/release/app-stable-release-unsigned.apk`.
2. Signs it using `apksigner` with `scratch/cloudstream.keystore` (Key alias: `cloudstream`, Pass: `cloudstream`).
3. Verifies v1, v2, and v3 signature validity.
4. Copies the output to `C:\Users\himanshu yadav\Desktop\CloudStream-v4-Universal.apk`.
5. Connects via ADB (`127.0.0.1:5555`) and executes a streamed install to your active emulator or phone.

### 11. Concurrency, Universal Subtitle Charset & PiP Engine Hardening (Commit `91f5cd9`)
- **Suspend-First Notification & Artwork Fetching**:
  - Re-engineered `DownloadUtils.getImageBitmapFromUrl` to eliminate `runBlocking`. Leverages native non-blocking coroutine dispatching across `DownloadManager`, `SubscriptionWorkManager`, and `GeneratorPlayer`.
- **Thread-Safe Cookie Persistence**:
  - Replaced mutable map implementations in `CloudflareKiller` and `DdosGuardKiller` with lock-free `ConcurrentHashMap<String, Map<String, String>>` to eliminate concurrent modification collisions during parallel extractor resolution.
- **Universal Subtitle Charset Detection**:
  - Wired `UniversalDetector` fallback into `CustomSubripParser.detectUtfCharset`. Automatically identifies and decodes non-BOM, non-UTF8 subtitles (Arabic Windows-1256, Cyrillic Windows-1251, Hebrew Windows-1255, Japanese Shift-JIS) without corrupt replacement glyphs.
- **Aspect-Ratio Guided PiP Transitions**:
  - Coupled `PlayerPipHelper.lastFixedAspectRatio` into `CommonActivity.enterPIPMode`, ensuring picture-in-picture mode matches exact media aspect ratio without letterboxing.
- **Collection API Modernization**:
  - Migrated `PlayerGeneratorViewModel` to non-deprecated immutable collections API (`adding()` and `addingAll()`).

### 12. Buffer Optimization, Edge-to-Edge Floating Flow & Updater Protection (Commit `7290dac`)
- **Upstream Auto-Update Shielding**:
  - Set default `showAppUpdates` and `autoUpdateEnabled` to `false` across `DevicePreferenceStore` and `InAppUpdater`. Prevents upstream GitHub release tags from prompting to overwrite our custom build with generic stock APKs.
- **ExoPlayer 4K / High-Bitrate Buffer Tuning**:
  - Expanded `targetBufferBytes` from 64MB to 128MB (32MB on low-RAM devices).
  - Increased `maxBuffer` from 60s to 120s and steady-state `minBuffer` to 45s.
  - Set `backBuffer` to 45s (allowing instantaneous 10–30s rewinds with zero network roundtrips).
  - Lowered initial start buffer to 1000ms for instantaneous playback start.
  - Switched `setPrioritizeTimeOverSizeThresholds(false)` so high-bandwidth connections preload up to full 128MB capacity.
- **Edge-to-Edge Floating Dock Flow**:
  - Re-anchored `navHostFragment` to `ConstraintLayout.LayoutParams.PARENT_ID` when iOS Liquid Glass is active, letting scrollable content glide seamlessly underneath the translucent floating dock.
  - Added `clipToPadding="false"` and `paddingBottom="100dp"` to `home_master_recycler`, ensuring the lowest cards scroll completely clear of the floating navigation bar.

### 4. Shared Element Transitions & Obsidian Shimmer Skeleton Suite ($100M UI Architecture)
- **Zero-Latency Metadata Pre-population**:
  - `ResultFragment.newInstance`: Serializes `card.posterUrl` and `card.posterHeaders` directly into the navigation Bundle.
  - `ResultFragmentPhone.onBindingCreated`: Instantly binds the poster image and title name at 0ms from Coil's in-memory bitmap cache before the scraper network coroutines initiate. Eliminates blank screens, white flashes, and layout pops.
  - `resultFinishLoading` remains visible during initial page fetch if pre-populated data is present; the full-screen `resultLoading` shimmer is superseded by inline episode/meta skeleton placeholders.
- **Hardware Shared-Element Transition Mechanics**:
  - `SearchResultBuilder` passes the clicked card's `ImageView` through `SearchClickCallback.view`.
  - `AppContextUtils.loadSearchResult` attaches dynamic `poster_{url.hashCode()}` transition names and injects `FragmentNavigatorExtras`.
  - `ResultFragmentPhone`: Registers Android native `TransitionSet` (`ChangeBounds`, `ChangeTransform`, `ChangeImageTransform`) with a 320ms `DecelerateInterpolator` enter curve and 280ms return curve.
  - `UIHelper.navigate`: Extended with `navigatorExtras: Navigator.Extras? = null` parameter across FragmentActivity navigation calls.
- **Obsidian Shimmer Skeleton Architecture**:
  - `CardView` Shimmer Fix: Corrected `android:background` misconfigurations to `app:cardBackgroundColor="@color/grayShimmer"` and `app:cardElevation="0dp"` across all loading layouts (`loading_poster`, `loading_line`, `loading_line_short`, `loading_line_short_center`, `loading_episode`, `loading_poster_dynamic`).
  - Shimmer Palette: Upgraded `grayShimmer` from harsh blue-gray (`#222D3E`) to cinematic obsidian slate (`#151B28`) with specular highlight (`#28344D`).
  - Loading Sweep Speed: Optimized `loading_time` from sluggish 2000ms down to a fluid 1200ms sweep.
- **Cubic-Bezier Navigation Interpolation**:
  - `enter_anim.xml`, `exit_anim.xml`, `pop_enter.xml`, `pop_exit.xml`: Replaced robotic `linear_interpolator` with `@android:interpolator/fast_out_slow_in` (cubic-bezier 0.4, 0.0, 0.2, 1.0) and refined 0.96 scale boundaries.


### 13. Official Apple HIG Design System & 44pt Touch Geometry (Commits `74731f6` & `611b6d1`)
- **Apple Dark Mode Color Tokens**:
  - `primaryBlackBackground`: `#000000` (Apple Pure OLED Black canvas).
  - `primaryGrayBackground`: `#121214` (Apple Dark Mode Secondary Canvas).
  - `boxItemBackground`: `#1C1C1E` (Apple Tertiary Grouped Card Surface).
  - `iconGrayBackground`: `#2C2C2E` (Apple Quaternary System Fill).
  - `colorSearch`: `#1C1C1E` (Apple Search Field Grouped Fill).
  - `grayTextColor`: `#8E8E93` (Official Apple Secondary System Gray Label).
  - `colorAccent`: `#0A84FF` (Official Apple System Blue).
- **AmoledMode Elevation Separation**:
  - Fixed legacy `AmoledMode` where `primaryGrayBackground`, `primaryBlackBackground`, `iconGrayBackground`, and `boxItemBackground` were all set to `@color/black`, collapsing card contrast.
  - Refactored `AmoledMode` to standard Apple OLED palette: pure `#000000` base, `#121214` secondary canvas, `#1C1C1E` card surfaces, and `#2C2C2E` elevated fills.
- **Apple 44pt Touch & Pill Geometry**:
  - `NiceButton`: `44dp` height (Apple 44pt minimum touch standard), `22dp` corner radius (continuous squircle pill), `16dp` horizontal padding.
  - `WhiteButton`: Solid `#FFFFFF` fill with `#000000` icon and text, 1dp `#33FFFFFF` specular rim (Apple TV+ signature primary action pill).
  - `BlackButton`: `#1C1C1E` fill with `#FFFFFF` text, 1dp `#26FFFFFF` translucent border (Apple TV+ secondary action pill).
  - `MultiSelectButton`: `36dp` height, `18dp` corner radius, 1dp `#26FFFFFF` stroke, `?attr/iconGrayBackground` fill.
  - `SmallBlackButton` / `SmallWhiteButton`: `24dp` height, `12dp` micro-pill radius, 8dp horizontal padding.
  - `rounded_button_radius`: Set to `22dp` across `dimens.xml`.
- **Search Capsule & Sidebar Docking**:
  - `search_background.xml`: Upgraded to Apple Spotlight capsule with `#26787880` translucent fill, 0.8dp `#1AFFFFFF` stroke, and 22dp pill radius.
  - `fragment_search.xml`: Upgraded search bar and voice button heights to Apple 44dp standard.
  - `liquid_glass_nav_bg.xml`: Converted navigation sidebar to Apple iPadOS / macOS docked sidebar: flush left edge (`topLeftRadius="0dp"`, `bottomLeftRadius="0dp"`), rounded squircle right edge (`topRightRadius="24dp"`, `bottomRightRadius="24dp"`), `#F20D1117` obsidian tint with 1dp `#26FFFFFF` specular rim.
- **Episode Thumbnail Squircle**:
  - `result_episode_large.xml`: Injected `app:cardCornerRadius="10dp"`, `app:cardElevation="0dp"`, and `app:cardBackgroundColor="@color/grayShimmer"` onto inner thumbnail `CardView`, eliminating sharp interior 90-degree corners.
