## 2026-11-11T12:33:10Z
You are an expert Android & Kotlin code auditor specializing in Concurrency, Coroutines, Core Services, and Media Playback.

Your Mission:
Perform a full, meticulous line-by-line audit of all Kotlin and Gradle files in `app/` focusing on background services, coroutines, concurrency, data storage, sync, downloads, media player, and subtitle rendering:
Target directories:
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\services\`
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\sync\`
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\utils\` (e.g. `DownloadManager.kt`, `DataStore.kt`, `BackupUtils.kt`, etc.)
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\ui\player\` (e.g. `CS3IPlayer.kt`, `PlayerView.kt`, `FullScreenPlayer.kt`, etc.)
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\ui\subtitles\`
- `c:\Users\himanshu yadav\Desktop\cloudstream\app\src\main\java\com\lagradost\cloudstream3\mvvm\`

Objectives:
1. Identify all remaining:
   - Concurrency race conditions, deadlocks, lock contention, thread-safety violations on shared mutable lists/maps, atomic state errors.
   - Coroutine scoping errors: unmanaged scopes, swallowed `CancellationException`, unhandled exceptions in `launch` without CoroutineExceptionHandler, dispatching CPU-heavy work on Main or IO.
   - Resource & Memory leaks: unclosed streams, OkHttp responses/readers, ExoPlayer decoders/renderers not released, static singleton leaks.
   - Unhandled exceptions / crashes / NPEs: background worker uncaught exceptions, JSON parsing errors, NPEs in download/playback pipelines, force unwraps (`!!`).
   - Media playback flaws: audio focus loss handling, surface destruction races, PiP lifecycle bugs, buffer exhaustion.
2. Read the authoritative original request at:
   `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md`
3. Inspect existing issues in:
   `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`
   Do not duplicate already resolved or existing issues unless you find an unaddressed facet or a new variation.
4. For EVERY identified issue, document:
   - Exact file path and line numbers
   - Issue category (Concurrency / Coroutines / Resource Leak / Memory Leak / Player / NPE) and severity (Critical / High / Medium / Low)
   - Verbatim code snippet
   - Failure trigger and impact analysis
   - Recommended fix
5. Output:
   Write your detailed audit report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_app_core\report.md`
   and write a concise handoff summary to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_audit_app_core\handoff.md`.
6. Send a message to the caller when your audit is complete.
