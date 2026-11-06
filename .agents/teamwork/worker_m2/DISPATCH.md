# Task Assignment: worker_m2 (Milestone 2 Implementation)

## Objective
Implement all remediations for **Milestone 2: Primary App Screens, Navigation & Layout Flaws** directly on the active `master` branch:

1. **Fix Download Queue Button Occlusion** (`app/src/main/res/layout/fragment_downloads.xml`):
   - In `fragment_downloads.xml:319-324`, `download_queue_button` has height 50dp with `layout_gravity="bottom"` and 0 margin, causing it to be 100% occluded by the 72dp bottom navigation bar on phones.
   - Add appropriate bottom margin or anchor it above the bottom navigation bar (e.g. `android:layout_marginBottom="76dp"` or coordinate with layout padding) so the queue button is fully visible and clickable.
2. **Remove Orphaned Library Tab Layout** (`app/src/main/res/layout/fragment_library.xml`):
   - In `fragment_library.xml:191-211`, `library_tab_layout` is an unlinked 40dp bar with 0 references in `LibraryFragment.kt`, rendering as an empty floating rectangle. Remove this orphaned component.
3. **Eliminate Negative Margin Hacks in Episode Items** (`app/src/main/res/layout/result_episode.xml`, `app/src/main/res/layout/result_episode_large.xml`):
   - In `result_episode.xml:85, 106` and `result_episode_large.xml:88, 155`, remove `android:layout_marginStart="-60dp"` / `-50dp`.
   - Refactor the horizontal layout so the episode text/info container has `android:layout_width="0dp"` and `android:layout_weight="1"`, with `download_button` (`PieFetchButton`) positioned cleanly to the end without negative margins, preserving RTL mirroring.
4. **Fix Setup Wizard Button Hierarchy & D-Pad Navigation** (`app/src/main/res/layout/fragment_setup_layout.xml`, `app/src/main/res/layout/fragment_setup_extensions.xml`):
   - In `fragment_setup_layout.xml:33-34, 48-62`, reorder the buttons so `prev_btt` (Previous) is on the left and `next_btt` (Next/Done) is on the right in LTR.
   - Fix `nextFocusLeft` and `nextFocusRight` references in `listview1` and between `prev_btt` and `next_btt`.
5. **Fix Dead Focus References and D-Pad Dead Ends**:
   - In `app/src/main/res/layout/fragment_result.xml:433, 495, 686, 714`: Remove or fix dead references to `@id/result_bookmark_Button` (point to `@id/result_bookmark_fab` or the next valid focusable element).
   - In `app/src/main/res/layout/fragment_result_tv.xml`: Fix dead focus reference to non-existent `@id/background_poster_watermark_badge_holder`.
   - In `app/src/main/res/layout/main_settings.xml:99-108`: Add `android:nextFocusDown="@id/settings_extensions"` to `settings_credits`.
   - In `app/src/main/res/layout/fragment_home.xml:129`: Fix `home_switch_account` focus link.
   - In `app/src/main/res/layout/fragment_library.xml:79`: Fix `main_search` focus link.

## Mandatory Integrity Warning
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

## Verification Requirements
You MUST run the following build and test commands in offline mode:
- Compile Kotlin: `.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline`
- Unit tests: `.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`
Both commands MUST succeed with 0 errors.

## Deliverables
Write changes log to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2\changes.md` and complete handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2\handoff.md`.
Notify orchestrator via send_message when complete.

## 2026-11-05T20:03:01Z
You are worker_m2 (Screens & Layout Worker).
Your working directory is: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2
Authoritative request is at: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md
Your detailed assignment is in: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2\DISPATCH.md
References:
- PROJECT.md: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\PROJECT.md
- Explorer 1 Handoff: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_1\handoff.md
- Explorer 1 Analysis: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_1\analysis.md

Read ORIGINAL_REQUEST.md and DISPATCH.md before starting.
Implement all Milestone 2 fixes directly on master:
1. Fix download_queue_button occlusion in fragment_downloads.xml by positioning it above the 72dp bottom nav bar.
2. Remove orphaned unlinked library_tab_layout in fragment_library.xml.
3. Eliminate negative margin hacks in result_episode.xml and result_episode_large.xml using clean layout weights.
4. Fix Setup Wizard button order (Previous on left, Next/Done on right) and D-pad pointers in fragment_setup_layout.xml and fragment_setup_extensions.xml.
5. Fix dead focus ID references (@id/result_bookmark_Button in fragment_result.xml, @id/background_poster_watermark_badge_holder in fragment_result_tv.xml, settings_credits nextFocusDown in main_settings.xml, and focus pointers in fragment_home.xml, fragment_library.xml).

MANDATORY INTEGRITY WARNING:
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

Run verification:
.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline
.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline
Document your changes in changes.md and handoff.md, then notify orchestrator with send_message.
