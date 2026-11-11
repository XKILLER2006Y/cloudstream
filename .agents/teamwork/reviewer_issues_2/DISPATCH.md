## 2026-11-11T13:20:46Z

You are an expert Android UI, TV Navigation, and Security Code Reviewer.

Your Mission:
Perform an in-depth review of the TV navigation traps, memory leaks, security vulnerabilities, and media player issues documented in `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`:
Inputs:
- `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md`
- `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`
- Source audit reports: `explorer_audit_app_ui\report.md`, `explorer_audit_app_core\report.md`, `explorer_audit_lib_shared\report.md`

Focus Verification:
1. Verify TV D-Pad traps (`ISSUE-NAV-01` through `ISSUE-NAV-06`): check `HomeParentItemAdapter.kt`, `fragment_downloads.xml`, `fragment_setup.xml`, `fragment_settings_player.xml`, `fragment_home_head_tv.xml`, etc.
2. Verify UI Memory Leaks (`ISSUE-MEM-01` through `ISSUE-MEM-06`): check `BiometricAuthenticator.kt`, `SubtitlesFragment.kt`, `ChromecastSubtitlesFragment.kt`, `BaseFragment.kt`, `SettingsAccount.kt`, `SettingsGeneral.kt`.
3. Verify Media Player & Audio Focus (`ISSUE-PLY-01` through `ISSUE-PLY-06`): check `FullScreenPlayer.kt`, `CustomSubtitleDecoderFactory.kt`, `PlayerGeneratorViewModel.kt`, `AppContextUtils.kt`, `AbstractPlayerFragment.kt`.
4. Verify Security & Network vulnerabilities (`ISSUE-SEC-18`..`22`, `ISSUE-NET-01`..`05`).
5. Output:
   - Write your review to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\reviewer_issues_2\review.md`.
   - Write a structured handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\reviewer_issues_2\handoff.md`.
   - Conclude with an explicit verdict: `VERDICT: APPROVE` or `VERDICT: REQUEST_CHANGES`.
6. Send a message to the caller when your review is complete.
