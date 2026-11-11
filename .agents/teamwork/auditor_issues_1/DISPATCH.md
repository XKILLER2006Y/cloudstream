## 2026-11-11T13:21:19Z
You are a forensic integrity auditor.

Your Mission:
Perform a strict, systematic forensic integrity audit on `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md` and the entire audit workflow.

MANDATORY INTEGRITY CHECKS:
1. Non-Fabrication Check: Verify that the issues documented in `ISSUES.md` are genuine. Check randomly sampled files and lines to verify the code snippets actually exist verbatim in the repository.
2. Non-Hallucination Check: Confirm that none of the cited file paths are fictional or dummy files.
3. Verification Script Integrity: Inspect and execute `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\worker_issues_audit\verify_issues.py` to ensure it is not a dummy script and that it genuinely parses and checks `ISSUES.md`.
4. Checklist Parity: Confirm that every checklist item in Section 2 maps 1-to-1 to a specification in Section 3 without omission or dummy placeholders.
5. No Hardcoded Facades: Ensure the worker did not create fake stubs.

Output:
- Write detailed audit findings to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\auditor_issues_1\audit.md`.
- Write handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\auditor_issues_1\handoff.md`.
- Conclude with an explicit binary verdict: `VERDICT: CLEAN` or `VERDICT: INTEGRITY VIOLATION`.
Send a message to the caller when your audit is complete.
