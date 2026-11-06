# Task Assignment: worker_m2_remediation

## Objective
Remediate the exact dead focus target references identified by `reviewer_m2_2`, `challenger_m2_1`, and `challenger_m2_2` in Milestone 2:

1. **`app/src/main/res/layout/fragment_home.xml`**:
   - Lines 98 and 114: `home_preview_reload_provider` and `home_preview_search_button` define `android:nextFocusDown="@id/home_preview_info_btt"`. `@id/home_preview_info_btt` does not exist in `fragment_home.xml` (it only exists in `fragment_home_head_tv.xml`).
   - Retarget `android:nextFocusDown` to `@id/home_master_recycler` on both views.
2. **`app/src/main/res/layout/fragment_result.xml`**:
   - Line 432: `result_description` has `android:nextFocusUp="@id/result_back"`. But `result_back` is commented out at line 186. Remove this dead attribute or retarget to `@id/result_cast_items`.
   - Line 687: `result_next_series_button` has `android:nextFocusDown="@id/result_download_movie"`. But `result_download_movie` is commented out at line 729. Retarget to `@id/download_button`.
   - Line 715: `result_play_movie` has `android:nextFocusDown="@id/result_download_movie"`. But `result_download_movie` is commented out at line 729. Retarget to `@id/download_button`.

## Mandatory Integrity Warning
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

## Verification Requirements
You MUST run the following build and test commands in offline mode:
- Compile Kotlin: `.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline`
- Unit tests: `.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`
Both commands MUST succeed with 0 errors.

## Deliverables
Write changes log to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2_remediation\changes.md` and complete handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2_remediation\handoff.md`.
Notify orchestrator via send_message when complete.

## 2026-11-05T20:32:55Z
You are worker_m2_remediation (Focus Targets Fix Worker).
Your working directory is: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2_remediation
Authoritative request is at: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md
Your detailed assignment is in: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_m2_remediation\DISPATCH.md
References:
- Reviewer 2 Handoff: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\reviewer_m2_2\handoff.md
- Challenger 1 Handoff: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\challenger_m2_1\handoff.md
- Challenger 2 Handoff: c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\challenger_m2_2\handoff.md

Read ORIGINAL_REQUEST.md and DISPATCH.md before starting.
Apply the exact fixes directly on master:
1. In `app/src/main/res/layout/fragment_home.xml:98, 114`:
   Retarget `android:nextFocusDown="@id/home_preview_info_btt"` on `home_preview_reload_provider` and `home_preview_search_button` to `@id/home_master_recycler`.
2. In `app/src/main/res/layout/fragment_result.xml`:
   - Line 432: On `result_description`, remove dead `android:nextFocusUp="@id/result_back"`.
   - Lines 687 and 715: On `result_next_series_button` and `result_play_movie`, change `android:nextFocusDown="@id/result_download_movie"` to `android:nextFocusDown="@id/download_button"`.

MANDATORY INTEGRITY WARNING:
DO NOT CHEAT. All implementations must be genuine. DO NOT hardcode test results, create dummy/facade implementations, or circumvent the intended task. A teamwork_auditor will independently verify your work. Integrity violations WILL be detected and your work WILL be rejected.

Run verification:
.\gradlew.bat :app:compilePrereleaseDebugKotlin --offline
.\gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline
Document your changes in changes.md and handoff.md, then notify orchestrator with send_message.
