# Progress — challenger_issues_2

- Last visited: 2026-11-11T13:28:00Z
- Status: Verification of all 5 issues complete. Drafting challenge report and handoff.
- Verified Items:
  1. [ISSUE-MEM-01]: CONFIRMED. BiometricAuthenticator is a Kotlin singleton object with static vars `biometricPrompt`, `authCallback`, and `promptInfo`. Retains FragmentActivity context permanently without any cleanup method.
  2. [ISSUE-MEM-02]: CONFIRMED. SubtitlesFragment and ChromecastSubtitlesFragment register `onDialogDismissedEvent += ::onDialogDismissed` with singleton CommonActivity, but fail to unregister via `-=` in `onDestroy()`.
  3. [ISSUE-PLY-03]: CONFIRMED. AbstractPlayerFragment does not implement `onDestroyView()`. BaseFragment only nulls `_binding`. FullScreenPlayer overrides `onDestroyView()` without calling `playerHostView?.release()`. ExoPlayer and hardware decoders are leaked across backstack transitions.
  4. [ISSUE-PLY-04] / [ISSUE-PLY-02]: CONFIRMED. Entire codebase search verifies `onAudioFocusEvent` has zero listeners and `abandonAudioFocus` is never called. Noted issue ID discrepancy in ISSUES.md (documented under ISSUE-PLY-02).
  5. [ISSUE-CON-01]: CONFIRMED. MultiActiveQuery in Viewmodel.kt:176-184 executes `mutex.withLock { queries.remove(label) }` inside `finally` without `withContext(NonCancellable)`. A cancelled coroutine throws `CancellationException` on suspending `mutex.lock()`, permanently leaking cancelled jobs in `queries`.
