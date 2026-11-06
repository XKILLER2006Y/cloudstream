## 2026-11-05T20:44:05Z
You are worker_m3, assigned to Milestone 3: Video Player Controls, Gestures, Overlays & Subtitles for CloudStream v4 on Android.
Working directory: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m3
Workspace root: c:\Users\himanshu yadav\Desktop\cloudstream
Branch: master

MANDATORY INTEGRITY WARNING:
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

First, read:
1. c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md
2. c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\PROJECT.md
3. c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_2\handoff.md
4. c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m3\DISPATCH.md

Your tasks for Milestone 3 (implement production-ready changes directly on master):
1. **Player WindowInsets & Display Cutout Handling**:
   - In `app/src/main/res/layout/player_custom_layout.xml` and `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt`: ensure player controls, top bar (`player_go_back_holder`), and `bottom_player_bar` dynamically respect display cutouts and system navigation bars without clipping behind camera holes or navigation bars in landscape/portrait.
2. **Player Gestures & Tap Dead-Zone Fix**:
   - In `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt`:
     - Standardize tap hold thresholds around line 75, 1112, 1208 (`DOUBLE_TAP_MAXIMUM_HOLD_TIME`) so the 200ms-500ms dead zone is eliminated.
     - Lines 1206, 1226: fix post-swipe dropped first tap (`currentLastTouchAction = null` when resetting so first tap is registered).
     - Line 1069: add null-check on `holder.rootWindowInsets` before calling `getInsetsIgnoringVisibility`.
     - Line 1039: calibrate horizontal swipe seek multiplier so a 50% screen swipe does not jump 2 hours.
   - In `player_custom_layout.xml:992, 1051`: fix HUD icons having `android:layout_marginBottom="220dp"` pushing them off-screen in landscape.
3. **Seekbar Scrubbing Auto-Hide Race Condition & Overlay Flickering**:
   - In `PlayerView.kt:301-325, 820, 884`: ensure active seekbar dragging disables auto-hide timer until touch release.
   - In `FullScreenPlayer.kt:270-285`: fix subtitle jump during controls toggle (`animateLayoutChangesForSubtitles`).
   - In `PlayerGestureHelper.kt:895`: eliminate white flash on overlay hide.
   - In `FullScreenPlayer.kt:311`: properly manage postDelayed `updateUIVisibility()`.
   - In `FullScreenPlayer.kt:326`: fix stray `playerMetadataScrim.animateY(1f)`.
4. **Subtitle Styling Customizer**:
   - In `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/OutlineSpan.kt`: set `tp?.style = Paint.Style.STROKE` and edge color so outline width changes render visibly.
   - In `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt:395`: pass `applyElevation = true` so elevation preview card reflects live adjustments.
   - In `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/RoundedBackgroundColorSpan.kt`: eliminate StaticLayout allocations in draw loop and fix RTL horizontal bounds.
   - In `app/src/main/res/layout/subtitle_settings.xml`: remove `<requestFocus />` on `apply_btt` that forced auto-scroll to bottom.
5. **Subtitle & Speed Dialogs Layout Fixes**:
   - In `app/src/main/res/layout/subtitle_offset.xml`: fix hardcoded 410dp horizontal overflow in portrait (use responsive layout or ScrollView).
   - In `app/src/main/res/layout/speed_dialog.xml`: fix squished buttons, active preset highlighting, and formatting.
   - In `app/src/main/res/layout/player_select_source_priority.xml:146`: remove `autofillHints="username"`.
   - In `GeneratorPlayer.kt:1321, 1342-1343`: fix detached view `performClick()` and `IndexOutOfBoundsException` on empty option lists.
6. **Android TV Player Focus Trap & PiP Fixes**:
   - In `app/src/main/res/layout/player_custom_layout_tv.xml:336, 884-901, 1024`: fix `player_pause_play` `nextFocusUp` and `nextFocusDown` to prevent focus entrapment.
   - In `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerPipHelper.kt:160, 201`: fix PiP play button TalkBack string label (`R.string.play` instead of pause); prevent null aspect ratio crash.
   - In `FullScreenPlayer.kt:402`: replace unsafe `activity.display!!` with null-safe call.
   - In `player_select_source_and_subs.xml:171`, `dialog_online_subtitles.xml:98-100`, `player_select_tracks.xml:110, 137`: fix non-existent IDs and typos.
7. **Player Sleep Timer**:
   - Implement user-facing player sleep timer with presets (15m, 30m, 45m, 60m, end of episode) and integrate cleanly in player options.

Verification:
- Run Kotlin compile: `.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline`
- Run unit tests: `.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`
Both MUST succeed with 0 errors.
