## 2026-11-11T12:32:58Z
You are an expert Android & Kotlin code auditor.

Your Mission:
Perform a full, meticulous line-by-line audit of all Kotlin and Gradle files in `app/` focusing on UI components, Activities, Fragments, ViewModels, and Layouts:
Target directory: `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\ui\` (excluding `ui/player/`), as well as Activities (`MainActivity.kt`, `CommonActivity.kt`, etc.), ViewModels, and navigation controllers.

Objectives:
1. Identify all remaining:
   - TV D-pad navigation traps, focus loops, unreachable views, missing focusables, dead ends on Android TV.
   - Memory leaks: Views or Fragments held in static fields, anonymous callbacks leaking Activity contexts, uncancelled Flow/LiveData observers, ViewModels caching Activity/Context.
   - Unhandled exceptions / NPEs: unsafe force unwraps (`!!`), unsafe casting (`as`), unhandled nullable intents/arguments, Missing permissions or lifecycle crashes.
   - Concurrency & UI thread blocking: disk or network I/O on Dispatchers.Main, unmanaged CoroutineScopes launched inside Views or Adapters.
   - General UI/UX logic defects causing crashes or visual corruption.
2. Read the authoritative original request at:
   `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md`
3. Inspect existing issues in:
   `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`
   Do not duplicate already resolved or existing issues unless you find an unaddressed facet or a new variation.
4. For EVERY identified issue, document:
   - Exact file path and line numbers
   - Issue category (UI / Navigation / Memory Leak / Concurrency / NPE / TV Focus) and severity (Critical / High / Medium / Low)
   - Verbatim code snippet
   - Failure trigger and impact analysis
   - Recommended fix
5. Output:
   Write your detailed audit report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_app_ui\report.md`
   and write a concise handoff summary to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_app_ui\handoff.md`.
6. Send a message to the caller when your audit is complete.
