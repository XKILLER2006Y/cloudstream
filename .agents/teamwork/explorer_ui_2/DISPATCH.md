# Task Assignment: explorer_ui_2

## Objective
Conduct a deep, forensic UI/UX audit of the Video Player, Interactive Overlays, Subtitle Dialogs, and Media Gestures in CloudStream v4:
- Screens & Views: Video Player controls/overlays (`PlayerFragment`, `PlayerView`, `CS3IPlayer`, `DownloadedPlayerActivity`), Subtitle dialogs / styling customizer, Track selectors (Audio / Subtitles / Quality / Sources), Aspect ratio selector, Speed dialog, Sleep timer, PiP controls, and playback gesture HUDs.
- Form factors & Orientation: Portrait, Landscape, Tablet transitions, TV player vs Phone player controls.
- Look for: Cutout/notch clipping, system navigation bar overlapping player controls, touch target violations, subtitle dialog rendering glitches, broken gesture hitboxes (seek, brightness, volume), seekbar scrubbing bugs, auto-hide timer race conditions, overlay flickering.

## References & Inputs
- Authoritative User Request: `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md`
- Working Directory: `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_2`
- Repository Root: `c:\Users\himanshu yadav\Desktop\cloudstream`
- Existing Issues tracker (reference only): `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`

## Instructions
1. Read `ORIGINAL_REQUEST.md` first.
2. Investigate player layouts (`player_custom_layout.xml`, subtitle dialogs, track selection bottom sheets, etc.) and player logic in `app/src/main/java/com/lagradost/cloudstream3/ui/player/` and `subtitles/`.
3. Check:
   - Controls visibility and touch responsiveness (play/pause, forward/rewind 10s, next episode, lock screen button, aspect ratio cycle).
   - Cutout and system bar insets handling during fullscreen playback.
   - Subtitle dialog UI: font size, colors, background opacity, outline preview, offset adjusters.
   - Quality / source selector dialog usability and scrolling when there are many links.
   - Player gesture overlays (brightness slider, volume slider, horizontal seek preview with thumbnail/time).
   - Handling of screen rotation while playing (portrait to landscape and vice-versa) and PiP transitions.
4. For each discovered issue, document:
   - Exact file path and line number(s)
   - Component affected
   - Specific UI/UX defect and impact
   - Recommended remediation strategy
5. Write your detailed analysis to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_2\analysis.md` and complete handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_2\handoff.md`.
6. Send a message to orchestrator when complete.


## 2026-11-05T19:14:42Z
**Context**: UI/UX Survey Phase
**Content**: 10-minute check-in. What is your current progress on the Player & Media Overlays audit? Please update your progress.md with your latest findings and timestamp.
**Action**: Report current status and estimated time to complete analysis.md and handoff.md.
