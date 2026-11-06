# Progress: Milestone 3 - Video Player Controls, Gestures, Overlays & Subtitles

Last visited: 2026-11-05T21:20:00Z

## Status
- [x] 1. Player WindowInsets & Display Cutout Handling (Dynamic insets listener on player controls, top bar, and bottom player bar; cutout mode handling; clipToPadding disabled)
- [x] 2. Player Gestures & Tap Dead-Zone Fix (Standardized hold threshold 500ms, calibrated seek multiplier preventing 2h jumps, null-safe rootWindowInsets, currentLastTouchAction reset, HUD icons repositioned above progress bar)
- [x] 3. Seekbar Scrubbing Auto-Hide Race Condition & Overlay Flickering (isScrubbing tracking on both PreviewBar and DefaultTimeBar, subtitle layout jump fix in FullScreenPlayer, removed white flash on center controls, managed updateUIVisibility callbacks, removed stray scrim animateY)
- [x] 4. Subtitle Styling Customizer (OutlineSpan stroke styling with edge color, applyElevation=true live preview in SubtitlesFragment, static layout allocation elimination and RTL Bidi bounds in RoundedBackgroundColorSpan, removed requestFocus from apply_btt)
- [x] 5. Subtitle & Speed Dialogs Layout Fixes (Subtitle offset responsive layout with ScrollView, speed dialog padding/insets/highlighting, removed bogus autofillHints, GeneratorPlayer adapter bounds and detached child clicks guarded)
- [x] 6. Android TV Player Focus Trap & PiP Fixes (Eliminated player_pause_play trap in player_custom_layout_tv, PiP Play TalkBack string fix, null-safe aspect ratio in PlayerPipHelper, null-safe activity.display in FullScreenPlayer, fixed track IDs and typos)
- [x] 7. Player Sleep Timer (Added strings, layout buttons on phone & TV, FullScreenPlayer sleep timer dialog with 15m/30m/45m/60m and End-of-Episode handling in PlayerView VideoEndedEvent)
- [x] 8. Compilation and Unit Test Verification (compilePrereleaseDebugKotlin: BUILD SUCCESSFUL; :library:jvmTest :app:testPrereleaseDebugUnitTest: BUILD SUCCESSFUL; Milestone3PlayerTest: 5/5 PASSED)
- [x] 9. Handoff report and parent message
