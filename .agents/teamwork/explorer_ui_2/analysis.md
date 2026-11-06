# UI/UX Forensic Analysis: Video Player & Media Overlays
**CloudStream v4 Android Application**  
**Auditor**: `explorer_ui_2` (Player & Media Overlays Explorer)  
**Date**: 2026-11-05  
**Scope**: Video Player controls/overlays, Subtitle dialogs / styling customizer, Track selectors (Audio / Subtitles / Quality / Sources), Aspect ratio selector, Speed dialog, Sleep timer, PiP controls, and playback gesture HUDs across Portrait, Landscape, Tablet transitions, and Android TV.

---

## 1. Executive Summary

A comprehensive, forensic source-code and layout investigation was conducted across the CloudStream v4 player subsystem (`ui/player`, `ui/subtitles`, and associated layout XML resources). A total of **30 verified UI/UX defects** were discovered spanning:
1. **Cutout/Notch & System Navigation Overlaps**: Zero window insets or notch handling in player overlay XMLs; system gesture nav pill and 3-button navigation occluding player seekbars; and complete omission of bottom/side insets on Android < 11 (API < 30).
2. **Touch Target Violations (HIG < 44pt / Material < 48dp)**: 12 player controls and dialog interactive targets ranging from 25dp to 44dp.
3. **Gesture & Touch Detection Flaws**: A 300ms dead zone between tap and speedup where touches are silently dropped; a state leak causing the first tap after any swipe to be discarded; unhandled nullable `rootWindowInsets` causing NPE; and an astronomical square-duration swipe seek jump.
4. **Seekbar Scrubbing Bugs & Overlay Flickering**: Auto-hide timer firing and dismissing controls while actively dragging the seekbar scrubber; subtitles jumping 50-80px vertically during control show/hide transitions; and single-frame white flickering from legacy `AlphaAnimation.fillAfter`.
5. **Subtitle Dialog Rendering Glitches**: `OutlineSpan` being a complete placebo (setting stroke width on a `FILL` Paint); live elevation changes having zero effect on the customizer preview; and in-draw `StaticLayout` allocations causing GC churn.
6. **Dialog Usability & Form Factor Flaws**: Subtitle offset dialog hardcoded to 410dp horizontal width, breaking in phone portrait; speed dialog hardcoded to 500dp width with squashed, illegible buttons; quality profile renaming field triggering username autofill prompts; and missing Sleep Timer functionality.
7. **PiP, Orientation & TV Navigation Traps**: PiP play button labeled "Pause" for TalkBack; unsafe `activity.display!!` crash on Android 11+; and a lethal D-pad focus trap in `player_custom_layout_tv.xml` where users cannot navigate away from `player_pause_play`.

---

## 2. Comprehensive Issue Matrix

| Issue ID | Component / Area | Exact Location | Severity | Category |
|---|---|---|:---:|---|
| **[UI-NOTCH-01]** | Player Overlay Layout | `player_custom_layout.xml:211, 293, 710, 1128`, `PlayerView.kt:436` | **High** | Notch & Insets |
| **[UI-NOTCH-02]** | System Bar Insets Helper | `UIHelper.kt:438-444` | **High** | Notch & Insets |
| **[UI-TOUCH-01]** | Player Controls Touch Targets | `player_custom_layout.xml:344, 377, 634, 730, 791, 916, 927, 937` | **Medium** | Accessibility |
| **[UI-TOUCH-02]** | Dialog Controls Touch Targets | `subtitle_offset.xml:76, 91, 116, 129`, `dialog_online_subtitles.xml:83, 91` | **Medium** | Accessibility |
| **[UI-GEST-01]** | Tap vs Hold Detection | `PlayerGestureHelper.kt:75, 1112, 1205-1215` | **High** | Gestures |
| **[UI-GEST-02]** | Post-Swipe Touch Reset | `PlayerGestureHelper.kt:1206-1208, 1226-1227` | **High** | Gestures |
| **[UI-GEST-03]** | WindowInsets Null Safety | `PlayerGestureHelper.kt:1069` | **Medium** | Gestures / Stability |
| **[UI-GEST-04]** | Horizontal Swipe Seek Math | `PlayerGestureHelper.kt:1037-1039` | **Medium** | Gestures |
| **[UI-GEST-05]** | Gesture HUD Bottom Margin | `player_custom_layout.xml:992, 1051`, `player_custom_layout_tv.xml:168, 228` | **Medium** | Gestures / Layout |
| **[UI-SCRUB-01]** | Seekbar Scrubbing Auto-Hide | `PlayerView.kt:301-325, 818-822, 879-888` | **High** | Scrubbing & Timers |
| **[UI-SCRUB-02]** | Subtitle Vertical Shift | `FullScreenPlayer.kt:270-285` | **Medium** | Subtitles & Layout |
| **[UI-FLICK-01]** | Legacy Animation White Flash | `PlayerGestureHelper.kt:890-898`, `FullScreenPlayer.kt:335-350` | **Medium** | Visual Polish |
| **[UI-FLICK-02]** | Uncanceled Delayed Runnables | `FullScreenPlayer.kt:311` | **Medium** | State & Flickering |
| **[UI-FLICK-03]** | Metadata Scrim Stray Animate | `FullScreenPlayer.kt:326` | **Low** | Visual Polish |
| **[UI-SUB-01]** | OutlineSpan Placebo Width | `OutlineSpan.kt:8-10` | **High** | Subtitles Customizer |
| **[UI-SUB-02]** | Live Subtitle Elevation Preview | `SubtitlesFragment.kt:168-172, 395` | **Medium** | Subtitles Customizer |
| **[UI-SUB-03]** | Rounded Span GC Churn & RTL | `RoundedBackgroundColorSpan.kt:63-81, 89` | **Medium** | Subtitles & Performance |
| **[UI-SUB-04]** | Subtitle Dialog Focus Stealing | `subtitle_settings.xml:301`, `subtitle_offset.xml:164` | **Medium** | TV & Focus |
| **[UI-SUB-05]** | 75sp Layout Height & D-Pad | `subtitle_settings.xml:34, 310` | **Low** | Layout & Focus |
| **[UI-DLG-01]** | Subtitle Offset Portrait Overflow | `subtitle_offset.xml:8, 45` | **High** | Dialog Usability |
| **[UI-DLG-02]** | Speed Dialog 500dp Overflow | `speed_dialog.xml:5, 74-80`, `FullScreenPlayer.kt:639, 706` | **Medium** | Dialog Usability |
| **[UI-DLG-03]** | Missing Sleep Timer Feature | `ui/player/` | **Medium** | Missing Feature |
| **[UI-DLG-04]** | Username Autofill on Profile | `player_select_source_priority.xml:146` | **Medium** | UX Flaw |
| **[UI-DLG-05]** | 5-Button Row Overflow in Dialog | `player_quality_profile_dialog.xml:56-108` | **Medium** | Dialog Usability |
| **[UI-DLG-06]** | Broken D-Pad Target IDs | `player_select_source_and_subs.xml:171`, `dialog_online_subtitles.xml:98-100`, `player_select_tracks.xml:110, 137` | **High** | TV & Focus |
| **[UI-DLG-07]** | Detached View performClick Crash | `GeneratorPlayer.kt:1321, 1342-1343` | **High** | TV & Stability |
| **[UI-PIP-01]** | PiP Play Button Labeled "Pause" | `PlayerPipHelper.kt:160` | **Medium** | PiP & Accessibility |
| **[UI-PIP-02]** | PiP Silent Failure on Android 8/9 | `PlayerPipHelper.kt:183-185, 201` | **Medium** | PiP & Compatibility |
| **[UI-TV-01]** | Android TV Lethal Focus Trap | `player_custom_layout_tv.xml:336, 884-901, 1024-1070` | **Critical** | TV Navigation |
| **[UI-ORIENT-01]** | `activity.display!!` Crash | `FullScreenPlayer.kt:402` | **High** | Orientation / Crash |

---

## 3. Detailed Forensic Issue Specifications

### Section 3.1: Notch, Cutouts & Navigation Insets

#### [UI-NOTCH-01] Missing WindowInsets and DisplayCutout Handling in Player Layout
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/player_custom_layout.xml:211-276, 293-300, 710-717, 1128-1150`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:436-440`
- **Domain / Category**: Cutout/Notch & System Navigation
- **Severity**: **High**
- **Description**: In `PlayerView.enterFullscreen()`, the window attributes are updated to `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`, extending the view under camera notches. However, `player_custom_layout.xml` has zero `WindowInsets` or `DisplayCutout` handling:
  - `player_go_back_holder` is placed at top-left with `android:layout_margin="5dp"`. In landscape mode on devices with display cutout on the left, the back button is occluded by the notch.
  - `player_episodes_button_root` is placed at `end|center_vertical` without gesture exclusion zones, conflicting with Android system back-swipe gestures.
  - `bottom_player_bar` has `android:layout_marginBottom="10dp"`. In landscape or 3-button navigation modes, the seekbar (`exo_progress`) and controls sit directly in the navigation bar zone, overlapping buttons or triggering home navigation.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerView.kt:436-440
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && fullscreenNotch) {
      val params = activity?.window?.attributes
      params?.layoutInDisplayCutoutMode = LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      activity?.window?.attributes = params
  }
  ```
  ```xml
  <!-- player_custom_layout.xml:293-296 -->
  <LinearLayout
      android:id="@+id/player_go_back_holder"
      android:layout_width="70dp"
      android:layout_height="70dp"
      android:layout_margin="5dp"
  ```
- **Remediation Strategy**:
  Attach a `ViewCompat.setOnApplyWindowInsetsListener` to `player_holder` or `player_video_holder`. Dynamically apply cutout left/right insets as padding to `player_go_back_holder` and `player_episodes_button_root`, and apply system navigation bar bottom insets to `bottom_player_bar`.

---

#### [UI-NOTCH-02] Incomplete System Bar Inset Support on Android < 11 (API < 30) Affecting All Player Dialogs & Emulator
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt:438-444`
- **Domain / Category**: System Navigation & Insets
- **Severity**: **High**
- **Description**: In `UIHelper.fixSystemBarsPadding()`, if `Build.VERSION.SDK_INT < Build.VERSION_CODES.R`, the function only applies `top = ctx.getStatusBarHeight()` and immediately returns. On Android 9 Pie (API 28, the target BlueStacks test emulator!), `padBottom`, `padLeft`, `padRight`, and cutout handling are completely bypassed. All bottom sheets and dialogs (Subtitles, Tracks, Sources, Speed) lack navigation bar padding in landscape mode, causing system navigation buttons to overlay action buttons.
- **Evidence / Code Snippet**:
  ```kotlin
  // UIHelper.kt:438-444
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      if (padTop) {
          val ctx = v.context ?: return
          v.updatePadding(top = ctx.getStatusBarHeight())
      }
      return // Drops padBottom, padLeft, padRight on Android 9/10!
  }
  ```
- **Remediation Strategy**:
  Use `ViewCompat.setOnApplyWindowInsetsListener(v)` on all API levels, falling back to window insets compat methods (`windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())`), ensuring `padBottom`, `padLeft`, and `padRight` are honored on API 26-29.

---

### Section 3.2: Touch Targets & Accessibility

#### [UI-TOUCH-01] Player Controls Touch Target Violations (< 48dp)
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/player_custom_layout.xml:344, 377, 634, 730, 791, 916, 927, 937`
- **Domain / Category**: Accessibility & Touch Targets
- **Severity**: **Medium**
- **Description**: W3C WCAG 2.5.5 and Android Material accessibility guidelines mandate minimum touch targets of 48x48dp (or 44x44pt on iOS HIG). In `player_custom_layout.xml`:
  - `player_restart` and `player_go_forward` are `30dp x 30dp`.
  - `player_fullscreen` is `30dp x 30dp`.
  - `skip_chapter_button` has `layout_height="40dp"`.
  - `player_sources_btt`, `player_tracks_btt`, and `player_compressor_btt` explicitly declare `android:layout_height="40dp"`.
  - `exo_position`, `exo_duration`, `time_live`, `time_left` declare `layout_height="30dp"`.
- **Evidence / Code Snippet**:
  ```xml
  <!-- player_custom_layout.xml:344-345 -->
  <ImageView
      android:id="@+id/player_restart"
      android:layout_width="30dp"
      android:layout_height="30dp"
  ```
- **Remediation Strategy**:
  Ensure all clickable views have at least `minWidth="48dp"` and `minHeight="48dp"` or use touch delegate hit expansion.

---

#### [UI-TOUCH-02] Subtitle Offset & Online Subtitles Touch Target Violations
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/subtitle_offset.xml:76, 91, 116, 129`
  - `app/src/main/res/layout/dialog_online_subtitles.xml:83, 91`
- **Domain / Category**: Accessibility & Touch Targets
- **Severity**: **Medium**
- **Description**: Stepper buttons in `subtitle_offset.xml` (`subtitle_offset_subtract_more`, `subtract`, `add`, `add_more`) are `44dp x 44dp`. In `dialog_online_subtitles.xml`, `search_filter` is `25dp x 25dp` and `year_btt` is `layout_height="30dp"`.
- **Remediation Strategy**:
  Increase touch bounds to `minWidth="48dp"` and `minHeight="48dp"`.

---

### Section 3.3: Gestures & Touch Detection Flaws

#### [UI-GEST-01] 300ms Dead Zone in Tap Detection Discards Valid Taps
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt:75, 1112, 1205-1215`
- **Domain / Category**: Playback Gestures
- **Severity**: **High**
- **Description**: In `PlayerGestureHelper.kt`, `DOUBLE_TAP_MAXIMUM_HOLD_TIME` is set to `200L` ms. Tap detection in ACTION_UP requires `holdTime < DOUBLE_TAP_MAXIMUM_HOLD_TIME`. However, long-press speedup does not trigger until `500L` ms (`holdHandler.postDelayed(holdRunnable, 500)`). Any touch held between 201ms and 499ms is rejected as a tap and never triggers hold-speedup, resulting in a 300ms dead zone where user taps are completely swallowed.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerGestureHelper.kt:75, 1112, 1208
  const val DOUBLE_TAP_MAXIMUM_HOLD_TIME = 200L
  holdHandler.postDelayed(holdRunnable, 500)
  if (...) && (holdTime == null || holdTime < DOUBLE_TAP_MAXIMUM_HOLD_TIME)) {
      onTapDetected(...) // Any tap between 200ms and 500ms does NOTHING!
  }
  ```
- **Remediation Strategy**:
  Align `DOUBLE_TAP_MAXIMUM_HOLD_TIME` with `ViewConfiguration.getTapTimeout()` or allow taps up to the 500ms speedup threshold (`holdTime < 500L`).

---

#### [UI-GEST-02] Stale Last-Action Guard Silently Drops First Tap After Any Swipe Gesture
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt:1206-1208, 1226-1227`
- **Domain / Category**: Playback Gestures
- **Severity**: **High**
- **Description**: When completing a swipe gesture (brightness, volume, time), ACTION_UP sets `currentLastTouchAction = currentTouchAction`. On the subsequent tap to show player controls, ACTION_UP checks:
  `if (currentTouchAction == null && currentLastTouchAction == null ...)`.
  Because `currentLastTouchAction` still holds the action from the previous swipe, the condition evaluates to `false`, and `onTapDetected` is never invoked. The user's first tap after any swipe is silently dropped.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerGestureHelper.kt:1206, 1226
  if (currentTouchAction == null && currentLastTouchAction == null // Fails on first tap!
      && !hasTriggeredSpeedUp && (holdTime == null || holdTime < DOUBLE_TAP_MAXIMUM_HOLD_TIME)) {
      onTapDetected(...)
  }
  currentLastTouchAction = currentTouchAction // Only clears after second touch!
  ```
- **Remediation Strategy**:
  Reset `currentLastTouchAction = null` in ACTION_DOWN of the next touch sequence, or clear it if touch movement does not exceed swipe thresholds.

---

#### [UI-GEST-03] NullPointer Risk in WindowInsets on Unattached Player Holder
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt:1069`
- **Domain / Category**: Playback Gestures / Stability
- **Severity**: **Medium**
- **Description**: In `isValidTouch()`, `holder.rootWindowInsets` is accessed directly without null-safety:
  `val insets = holder.rootWindowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())`.
  If the view is not yet attached to window, `rootWindowInsets` returns null, throwing `NullPointerException`. Furthermore, checking `rawY < screenHeightWithOrientation - insets.bottom` marks any touches in the bottom inset area as invalid, preventing scrubber and bottom control touches from registering.
- **Remediation Strategy**:
  Use safe call: `holder.rootWindowInsets?.getInsetsIgnoringVisibility(...) ?: return true`.

---

#### [UI-GEST-04] Extreme Nonlinear Horizontal Swipe Seek Jump
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt:1037-1039`
- **Domain / Category**: Playback Gestures
- **Severity**: **Medium**
- **Description**: `calculateNewTime()` uses `(duration * (diffX * diffX))`. Because `diffX` is squared and multiplied by total video duration, swiping 50% across the screen on a 2-hour movie seeks 2 full hours. Precision horizontal scrubbing via gesture is impossible.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerGestureHelper.kt:1037-1039
  val diffX = (touchEnd.x - touchStart.x) * HORIZONTAL_MULTIPLIER / screenWidthWithOrientation.toFloat()
  val duration = playerView.player.getDuration() ?: return null
  return max(min(startTime + ((duration * (diffX * diffX)) * (if (diffX < 0) -1 else 1)).toLong(), duration), 0)
  ```
- **Remediation Strategy**:
  Cap horizontal swipe seek distance to a reasonable maximum (e.g., maximum 90 seconds per full-screen swipe) or use linear scrub scaling.

---

#### [UI-GEST-05] Hardcoded 220dp Bottom Margin Clips Volume/Brightness HUD on Mobile
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/player_custom_layout.xml:992, 1051`
  - `app/src/main/res/layout/player_custom_layout_tv.xml:168, 228`
- **Domain / Category**: Playback Gestures / Layout
- **Severity**: **Medium**
- **Description**: `player_progressbar_left_icon` and `player_progressbar_right_icon` hardcode `android:layout_marginBottom="220dp"`, with an adjacent 150dp vertical progress bar. On mobile screens in landscape orientation (where height is typically 360-412dp), the icon is pushed off-screen and clipped.
- **Remediation Strategy**:
  Position the icon relative to the progress bar (e.g. `layout_above="@id/player_progressbar_left_level1"`) with a compact margin (e.g. 12dp).

---

### Section 3.4: Seekbar Scrubbing & Auto-Hide Race Conditions

#### [UI-SCRUB-01] Auto-Hide Timer Hides Controls While User is Actively Scrubbing Seekbar
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerView.kt:301-325, 818-822, 879-888`
- **Domain / Category**: Seekbar Scrubbing & Auto-Hide
- **Severity**: **High**
- **Description**: When the user touches the seekbar, `PreviewBar.OnScrubListener.onScrubStart` triggers `player.handleEvent(CSPlayerEvent.Pause)`. This emits `StatusEvent`, which immediately executes `scheduleAutoHide(3000L)`. Because timebar touch events are consumed by `TimeBar` rather than `player_holder`, `gestureHelper.isCurrentTouchValid` remains `false`. If the user scrubs for more than 3 seconds, `onAutoHideUI()` fires and hides the entire control overlay from under their dragging finger.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerView.kt:820
  is StatusEvent -> {
      updateIsPlaying(...)
      scheduleAutoHide() // Triggered on scrub start!
  }
  // PlayerView.kt:884
  if (gestureHelper.isCurrentTouchValid) return@postDelayed // False during seekbar scrub!
  callbacks?.onAutoHideUI()
  ```
- **Remediation Strategy**:
  Add `cancelAutoHide()` in `onScrubStart()` and reschedule `scheduleAutoHide()` only in `onScrubStop()`.

---

#### [UI-SCRUB-02] Subtitles Physically Jump Up and Down During Control Transitions
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:270-285`
- **Domain / Category**: Subtitle Overlays & Layout
- **Severity**: **Medium**
- **Description**: `animateLayoutChangesForSubtitles()` animates `sView.animateY(move)` by `previewFrameLayout.height - bottomPlayerBar.height` every time controls show or hide. As a result, subtitle text shifts vertically by 50-80px whenever controls appear or auto-hide.
- **Remediation Strategy**:
  Keep subtitle elevation anchored to video bounds or adjust subtitle bottom padding smoothly without displacing the text baseline across control transitions.

---

#### [UI-FLICK-01] Single-Frame White Flash and Desync from Legacy AlphaAnimation fillAfter
- **Exact File Path & Line Number(s)**:
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGestureHelper.kt:890-898`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:335-350`
- **Domain / Category**: Visual Polish / Flickering
- **Severity**: **Medium**
- **Description**: In `PlayerGestureHelper.animateCenterControls()`, legacy `AlphaAnimation` with `fillAfter = true` is used. To bypass stale animation state, the code forces `it.alpha = 1f` before starting the fade-out animation. This causes an instantaneous 1-frame white flash of the center controls before fading. Furthermore, `AlphaAnimation` modifies only the draw matrix, desynchronizing `view.alpha` property state.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerGestureHelper.kt:895
  playerView.playerRewHolder?.let { it.alpha = 1f; it.startAnimation(makeAnim()) }
  ```
- **Remediation Strategy**:
  Replace `AlphaAnimation` with `ViewPropertyAnimator`: `view.animate().alpha(fadeTo).setDuration(150).start()`.

---

#### [UI-FLICK-02] Uncanceled Delayed Visibility Callbacks Cause Overlay Flickering
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:311`
- **Domain / Category**: State & Overlay Flickering
- **Severity**: **Medium**
- **Description**: In `animateLayoutChanges()`, hiding controls executes `playerHolder.postDelayed({ updateUIVisibility() }, 200)`. If the user taps again within 200ms, controls are set visible immediately, but the delayed runnable still fires and resets visibility properties, causing blinking and flickering overlays.
- **Remediation Strategy**:
  Maintain a `layoutVisibilityToken` and verify `token == currentToken` in the delayed lambda before modifying visibility.

---

#### [UI-FLICK-03] Stray 1px Translation on playerMetadataScrim
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:326`
- **Domain / Category**: Visual Polish
- **Severity**: **Low**
- **Description**: `playerMetadataScrim.animateY(1f)` is invoked on every layout transition without ever resetting to 0f, creating an unintended translation.
- **Remediation Strategy**: Remove `playerMetadataScrim.animateY(1f)`.

---

### Section 3.5: Subtitle Styling & Customizer Glitches

#### [UI-SUB-01] OutlineSpan Stroke Width Does Nothing (Placebo Outline Width)
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/OutlineSpan.kt:8-10`
- **Domain / Category**: Subtitle Customizer
- **Severity**: **High**
- **Description**: In `OutlineSpan.kt`, `updateDrawState(tp: TextPaint?)` only executes `tp?.strokeWidth = outlineWidth`. In Android, `TextPaint.style` defaults to `Paint.Style.FILL`. Setting `strokeWidth` on a `FILL` paint has zero visual effect in Skia text rendering. Furthermore, it does not set the stroke color to the configured outline color. As a result, the Subtitle Edge Size setting is completely non-functional.
- **Evidence / Code Snippet**:
  ```kotlin
  // OutlineSpan.kt:8-10
  class OutlineSpan(@Px val outlineWidth : Float) : CharacterStyle() {
      override fun updateDrawState(tp: TextPaint?) { tp?.strokeWidth = outlineWidth }
  }
  ```
- **Remediation Strategy**:
  Implement custom edge drawing by overriding `SubtitleView` painter or configuring `CaptionStyleCompat.edgeType` and `edgeColor` directly through Media3's native text stroke capabilities.

---

#### [UI-SUB-02] Live Subtitle Elevation Preview Broken in Settings Dialog
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/SubtitlesFragment.kt:168-172, 395`
- **Domain / Category**: Subtitle Customizer
- **Severity**: **Medium**
- **Description**: In `SubtitlesFragment.updateState()`, `setSubtitleViewStyle(binding?.subtitleText, state, false)` passes `applyElevation = false`. When the user adjusts subtitle elevation from 0dp to 400dp, the live preview card in the dialog never updates its position, giving the user no visual feedback.
- **Remediation Strategy**: Pass `applyElevation = true` in `updateState()`.

---

#### [UI-SUB-03] In-Draw Allocation and RTL Alignment Bug in RoundedBackgroundColorSpan
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/RoundedBackgroundColorSpan.kt:63-81, 89`
- **Domain / Category**: Subtitles & Performance
- **Severity**: **Medium**
- **Description**: In `RoundedBackgroundColorSpan.drawBackground()`, a new `StaticLayout` is allocated on every text line on every frame. In addition, `ALIGN_NORMAL` hardcodes `textLeft = 0.0f` regardless of the canvas bounds, breaking RTL mirroring and padding alignment.
- **Remediation Strategy**:
  Cache `StaticLayout` measurements and calculate `textLeft` from the line's actual start offset.

---

#### [UI-SUB-04] Subtitle Dialog Focus Stealing to Apply Button via `<requestFocus />`
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/subtitle_settings.xml:301`
  - `app/src/main/res/layout/subtitle_offset.xml:164`
- **Domain / Category**: TV & Focus Navigation
- **Severity**: **Medium**
- **Description**: In `subtitle_settings.xml` and `subtitle_offset.xml`, `<requestFocus />` is placed inside `apply_btt`. When the dialog opens, focus is forcibly stolen to the bottom button, scrolling the dialog to the bottom and hiding the preview and settings from the user.
- **Remediation Strategy**: Remove `<requestFocus />` from `apply_btt` in both layouts.

---

#### [UI-SUB-05] `75sp` Layout Height & Broken D-Pad Chain in Subtitle Settings
- **Exact File Path & Line Number(s)**: `app/src/main/res/layout/subtitle_settings.xml:34, 310`
- **Domain / Category**: Layout & TV Focus
- **Severity**: **Low**
- **Description**: Preview container uses `layout_height="75sp"` instead of `dp`. `cancel_btt` declares `android:nextFocusUp="@id/subtitles_remove_captions"`, skipping 5 options on TV D-pad.
- **Remediation Strategy**: Change to `75dp` and correct `nextFocusUp` to `@id/subtitles_italic`.

---

### Section 3.6: Dialog Usability & Orientation Edge Cases

#### [UI-DLG-01] Subtitle Offset Dialog Layout Overflows Screen in Portrait
- **Exact File Path & Line Number(s)**: `app/src/main/res/layout/subtitle_offset.xml:8, 45`
- **Domain / Category**: Dialog Usability & Form Factor
- **Severity**: **High**
- **Description**: `subtitle_offset.xml` defines `orientation="horizontal"` with a left list (`layout_weight="1"`) and a right control container hardcoded to `android:layout_width="410dp"`. On phones in portrait mode (360-400dp wide), the 410dp pane overflows the screen width, completely compressing the cue list and clipping offset controls.
- **Remediation Strategy**:
  Provide an alternative portrait layout `layout-port/subtitle_offset.xml` with vertical orientation and responsive column widths.

---

#### [UI-DLG-02] Speed Dialog Hardcoded 500dp Width & Truncated Preset Buttons
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/speed_dialog.xml:5, 74-80, 147-154`
  - `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:639, 706`
- **Domain / Category**: Dialog Usability & Polish
- **Severity**: **Medium**
- **Description**: `speed_dialog.xml` has `android:layout_width="500dp"` and places 5 preset buttons per row. In an `AlertDialog` on portrait phones, buttons are severely squashed with text like "0.25x" and "1.25x" truncating with ellipses. Furthermore, speed preset buttons never highlight when selected, and speed text formatting uses `.replace(".0x", "x")` which fails on "1.00x".
- **Remediation Strategy**:
  Use `wrap_content` width, highlight active presets using `R.style.WhiteButton` (matching compressor dialog), and format speed via `PlaybackSpeeds.format(speed)`.

---

#### [UI-DLG-03] Missing Sleep Timer Feature in Video Player
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/`
- **Domain / Category**: Missing Feature
- **Severity**: **Medium**
- **Description**: The video player controls and menus have no Sleep Timer functionality (no countdown timer, dialog selector, or auto-pause trigger).
- **Remediation Strategy**:
  Implement a Sleep Timer dialog and coroutine countdown timer that dispatches `CSPlayerEvent.Pause` upon expiration.

---

#### [UI-DLG-04] Username Autofill Prompt on Video Quality Profile Rename
- **Exact File Path & Line Number(s)**: `app/src/main/res/layout/player_select_source_priority.xml:146`
- **Domain / Category**: UX Flaw
- **Severity**: **Medium**
- **Description**: `profile_text_editable` declares `android:autofillHints="username"`. When tapping to edit a profile name, password managers display credential autofill prompts.
- **Remediation Strategy**: Remove `autofillHints="username"`.

---

#### [UI-DLG-05] 5-Button Single Row Overflow in Quality Profile Dialog
- **Exact File Path & Line Number(s)**: `app/src/main/res/layout/player_quality_profile_dialog.xml:56-108`
- **Domain / Category**: Dialog Usability
- **Severity**: **Medium**
- **Description**: The bottom action bar packs Edit, Set Default, Use, Apply, and Cancel buttons on a single row, overflowing narrow phone screens.
- **Remediation Strategy**:
  Stack actions or group into primary and secondary toolbars.

---

#### [UI-DLG-06] Broken TV D-Pad Focus IDs and Missing Elements in Source / Track / Online Subs Dialogs
- **Exact File Path & Line Number(s)**:
  - `app/src/main/res/layout/player_select_source_and_subs.xml:171`
  - `app/src/main/res/layout/dialog_online_subtitles.xml:98-100`
  - `app/src/main/res/layout/player_select_tracks.xml:110, 137`
- **Domain / Category**: TV & Focus Navigation
- **Severity**: **High**
- **Description**: `player_select_source_and_subs.xml` references non-existent ID `@id/subtitles_click_settings`. `dialog_online_subtitles.xml` references non-existent IDs `@id/main_search`, `@id/nav_rail_view`, `@id/search_autofit_results`. `player_select_tracks.xml` has a typo `@id/auto_tracks_list` and references non-focusable `@id/audio_tracks_holder`. These cause focus traps on Android TV.
- **Remediation Strategy**: Fix typo to `@id/audio_tracks_list` and point `nextFocus` to valid focusable elements.

---

#### [UI-DLG-07] Detached View performClick Crash in GeneratorPlayer
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt:1321, 1342-1343`
- **Domain / Category**: TV & Stability
- **Severity**: **High**
- **Description**: Calling `subtitleOptionList.adapter.getView(which, null, subtitleList)` when `which >= -1` throws `IndexOutOfBoundsException` on empty option lists.
- **Remediation Strategy**: Add bounds check: `if (which in 0 until adapter.count)`.

---

### Section 3.7: PiP, TV Player & Orientation

#### [UI-PIP-01] PiP Play Remote Action Button Labeled as "Pause"
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerPipHelper.kt:160`
- **Domain / Category**: PiP & Accessibility
- **Severity**: **Medium**
- **Description**: In `PlayerPipHelper.updatePIPModeActions()`, when the player is paused, the play button is constructed with title string `R.string.pause`. TalkBack screen readers and Android system PiP UI announce "Pause" for the play button.
- **Evidence / Code Snippet**:
  ```kotlin
  // PlayerPipHelper.kt:156-164
  actions.add(
      getRemoteAction(
          activity,
          R.drawable.ic_baseline_play_arrow_24,
          R.string.pause, // BUG: Should be R.string.play!
          CSPlayerEvent.Play
      )
  )
  ```
- **Remediation Strategy**: Change to `R.string.play`.

---

#### [UI-PIP-02] PiP Silent Failure on Android 8/9 with Null Aspect Ratio
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerPipHelper.kt:183-185, 201`
- **Domain / Category**: PiP & Compatibility
- **Severity**: **Medium**
- **Description**: On Android 8/9 (API 26-28), passing null to `setAspectRatio()` throws `IllegalArgumentException`, swallowed by `safe {}`. PiP actions are not updated until dimensions are known.
- **Remediation Strategy**: Only invoke `.setAspectRatio(fixedRational)` when `fixedRational != null`.

---

#### [UI-TV-01] Android TV Player Severe Focus Trap on Pause/Play Button
- **Exact File Path & Line Number(s)**: `app/src/main/res/layout/player_custom_layout_tv.xml:336, 884-901, 1024-1070`
- **Domain / Category**: TV Navigation
- **Severity**: **Critical**
- **Description**: In `player_custom_layout_tv.xml`, all top bar buttons have `nextFocusDown="@id/player_pause_play"`. However, `player_pause_play` has:
  `android:nextFocusUp="@id/skip_chapter_button"` (which is `android:visibility="gone"`) and
  `android:nextFocusDown="@id/player_lock_holder"` (which is a non-focusable `LinearLayout`).
  Once focus lands on `player_pause_play`, the user cannot navigate UP or DOWN, permanently trapping focus on Android TV.
- **Evidence / Code Snippet**:
  ```xml
  <!-- player_custom_layout_tv.xml:893-894 -->
  android:nextFocusUp="@id/skip_chapter_button" <!-- GONE! -->
  android:nextFocusDown="@id/player_lock_holder" <!-- Non-focusable LinearLayout! -->
  ```
- **Remediation Strategy**:
  Point `nextFocusUp` to `@id/player_go_back` and `nextFocusDown` to the first focusable button inside the bottom bar (e.g. `@id/player_skip_op` or `@id/player_resize_btt`).

---

#### [UI-ORIENT-01] Unsafe `activity.display!!` Assertion Causes Crash on Display State Changes
- **Exact File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/ui/player/FullScreenPlayer.kt:402`
- **Domain / Category**: Orientation & Stability
- **Severity**: **High**
- **Description**: `lockOrientation()` asserts `activity.display!!`. In Android 11+ (API 30+), `activity.display` is nullable and can return null during activity transitions, causing `NullPointerException`.
- **Evidence / Code Snippet**:
  ```kotlin
  // FullScreenPlayer.kt:402
  else activity.display!!
  ```
- **Remediation Strategy**:
  Safely unwrap: `val display = (if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) ... else activity.display) ?: return`.
