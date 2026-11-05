# Original User Request

## Initial Request — 2026-11-05T16:57:01Z

Dispatch a team of everything possible to find issues across the codebase and document them in an audit report, so they can be fixed one by one.

Integrity mode: development

## Requirements

### R1. Comprehensive Issue Discovery
Audit all areas across the codebase to identify issues, including runtime bugs, logic errors, security vulnerabilities, performance bottlenecks, build/test failures, and code quality defects.

### R2. Structured Documentation in ISSUES.md
Document all discovered issues in a single structured audit report in the repository at `ISSUES.md`.

## Acceptance Criteria

### Audit Completeness and Actionability
- [ ] Each documented issue in `ISSUES.md` includes the exact file path and line number(s).
- [ ] Each documented issue includes an issue description, severity/priority rating, reproduction or impact details, and a recommended fix.
- [ ] Documented issues are verified using the repository's existing build, test, and static analysis tooling where available.
- [ ] `ISSUES.md` organizes issues as a clear, prioritized checklist ready for systematic resolution.
