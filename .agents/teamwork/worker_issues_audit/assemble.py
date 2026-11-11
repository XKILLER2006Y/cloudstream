# assemble.py - Assemble updated ISSUES.md
import os
import re
import sys

# Add current directory to path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from data_critical import CRITICAL_CHECKLIST, CRITICAL_SPECS
from data_high_part1 import HIGH_CHECKLIST_PART1, HIGH_SPECS_PART1
from data_high_part2 import HIGH_CHECKLIST_PART2, HIGH_SPECS_PART2
from data_medium_part1 import MEDIUM_CHECKLIST_PART1, MEDIUM_SPECS_PART1
from data_medium_part2 import MEDIUM_CHECKLIST_PART2, MEDIUM_SPECS_PART2
from data_low import LOW_CHECKLIST, LOW_SPECS

# Read original ISSUES.md
with open("ISSUES.md", "r", encoding="utf-8") as f:
    content = f.read()

# Define the updated Section 1
UPDATED_HEADER_AND_SECTION_1 = """# CloudStream Master Codebase Audit Report & Issue Tracker

**Target Repository**: `c:\\Users\\himanshu yadav\\Desktop\\cloudstream`  
**Generated Date**: 2026-11-05 (Updated: 2026-11-11)  
**Audit Scope**: Build Systems, CI/CD, Static Analysis, Core Architecture, Coroutine Scoping, Concurrency, State Management, Resource Leaks, Memory Management, Performance, Security Vulnerabilities, Network/Transport Security, Input Sanitization, Authentication, Client Robustness, Android TV D-Pad Focus Traversal, ExoPlayer & MediaCodec Lifecycle Leaks, and Kotlin Multiplatform (KMP) Runtime Safety across `app/`, `library/`, and `shared/`.  
**Auditing Subagents**: `explorer_1` (Build, Test, Lint, Tooling), `explorer_2` (Core Logic, Concurrency, State, Performance), `explorer_3` (Security, Network, Input Sanitization, Client Robustness), `explorer_audit_app_ui` (UI Components, Activities, Fragments, TV Navigation & Leaks), `explorer_audit_app_core` (Core Services, Persistence, Concurrency, Playback), `explorer_audit_lib_shared` (Library, Shared, KMP Runtime, Network, Gradle).  
**Synthesis Agent**: `worker_issues` & `worker_issues_audit`

---

## 1. Executive Overview & Summary

This comprehensive audit synthesized forensic inspections across the entire CloudStream repository (`app`, `library`, `shared`, `desktopApp`, `docs`, and `.github/workflows`). A total of **117 verified issues** (51 baseline + 66 newly verified audit defects) were uncovered across build systems, runtime stability, TV navigation, media playback, concurrency, memory management, and security architecture.

### Summary Matrix by Domain and Severity

| Domain / Category | Critical | High | Medium | Low | Total |
|---|:---:|:---:|:---:|:---:|:---:|
| **Build Systems, CI/CD & Tooling** (BLD-01..13) | 2 | 3 | 4 | 4 | **13** |
| **UI Components, TV Navigation & Leaks** (NAV-01..06, MEM-01..06, UI-01..06) | 1 | 8 | 8 | 1 | **18** |
| **Media Playback, ExoPlayer & Audio Focus** (PLY-01..06) | 0 | 5 | 1 | 0 | **6** |
| **Core Services, Persistence & Concurrency** (COR-01..30) | 2 | 13 | 13 | 2 | **30** |
| **Multiplatform, Runtime & Parsing** (PRP-01..15) | 1 | 8 | 6 | 0 | **15** |
| **Shared Concurrency & State Management** (CON-01..08) | 1 | 3 | 4 | 0 | **8** |
| **Security, Network & Transport Robustness** (SEC-01..22, NET-01..05) | 6 | 9 | 9 | 3 | **27** |
| **Total** | **13** | **49** | **45** | **10** | **117** |

### Key Systemic Themes

1. **Catastrophic CI/CD & Build Failures**: All GitHub Actions workflows fail at runner initialization due to non-existent major action versions (e.g., `checkout@v6`), while Gradle JVM Metaspace exhaustion (384MB ceiling) and in-process Kotlin compilation cause fatal build crashes during Android Lint analysis. Furthermore, wall-clock timestamps in build scripts invalidate Gradle's configuration cache on every invocation.
2. **Global Process-Wide TLS / Security Bypasses & Unpinned Remote Keys**: Playing any video stream permanently strips SSL/TLS certificate and hostname verification process-wide across the JVM; top-level public mutable HTTP clients (`var app`, `var insecureApp`) allow arbitrary plugins to swap in insecure, sniffing interceptors; and cryptographic decryption keys are downloaded unauthenticated from personal third-party GitHub repositories without commit pinning or signature verification.
3. **Drive-By Remote Code Execution & Supply-Chain Exposure**: Web navigation inside WebView allows drive-by installation of plugin repositories without user consent; dynamic code is loaded from world-writable external storage (`/sdcard`); default third-party personal repositories are bundled without signature validation; and unscoped `mavenLocal()` resolution enables local dependency poisoning.
4. **Android TV D-Pad Focus Traps & Focus Black Holes**: Critical navigation black holes prevent TV users from navigating when home headers, watch histories, or search histories are empty. Position 0 references non-existent view IDs (`R.id.tvtypes_chips`), focus search terminates with null on empty collections, and linear layout managers drop focus completely out of lists during off-screen scrolling or nested child clicks.
5. **Severe Concurrency, Resource Leaking & ExoPlayer/MediaCodec Lifecycle Leaks**: `AbstractPlayerFragment` view destruction keeps background ExoPlayer decoding alive, causing hardware decoder exhaustion (`MediaCodec.CodecException: ERROR_INSUFFICIENT_RESOURCE`) upon navigation back; `FullScreenPlayer` subtitle sync dialog triggers `ConcurrentModificationException` during background cue decoding; audio focus loss is completely unobserved and audio focus is leaked permanently; `BiometricAuthenticator` leaks Activity contexts permanently via static properties; and `StateFlow` and `DownloadQueueManager` update blocks execute unmanaged concurrent collectors causing duplicate downloads.
6. **Multiplatform Desktop Runtime Stubs, Regular Expression Denial of Service (ReDoS) & Force-Unwrap Crashes**: Desktop Multiplatform execution throws `NotImplementedError` stubs; nested alternation regular expressions (`((.|\n)*?)`) cause catastrophic exponential backtracking ($O(2^n)$) freezing threads on malformed HTML; and pervasive use of Kotlin non-null assertion operators (`!!`) across scrapers and extractors triggers runtime crashes on unexpected or localized payloads.
7. **Data Loss, Silent Backup Failures & Premature Completion**: Subtitle deletion uses bare string prefix matching, deleting subtitles for episodes 10-19 when episode 1 is deleted; `BackupUtils` uses `PrintWriter` which swallows all `IOException`s, falsely displaying "Backup Success" when 0 bytes are written to storage; and `BackupWorkManager` signals `Result.success()` immediately while backup files are written asynchronously on an unmanaged coroutine.
"""

# Let's locate Section 2 in original content
# Starts at "## 2. Master Prioritized Checklist"
sec2_start = content.find("## 2. Master Prioritized Checklist")
assert sec2_start != -1, "Could not find Section 2 start"

# Section 2 checklists:
# Critical Priority Checklist
crit_checklist_header = "### 🔴 Critical Priority Checklist (`- [ ]`)"
crit_idx = content.find(crit_checklist_header, sec2_start)
assert crit_idx != -1, "Could not find Critical Priority Checklist"

high_checklist_header = "### 🟠 High Priority Checklist (`- [ ]`)"
high_idx = content.find(high_checklist_header, crit_idx)
assert high_idx != -1, "Could not find High Priority Checklist"

med_checklist_header = "### 🟡 Medium Priority Checklist (`- [ ]`)"
med_idx = content.find(med_checklist_header, high_idx)
assert med_idx != -1, "Could not find Medium Priority Checklist"

low_checklist_header = "### 🟢 Low Priority Checklist (`- [ ]`)"
low_idx = content.find(low_checklist_header, med_idx)
assert low_idx != -1, "Could not find Low Priority Checklist"

sec3_start = content.find("## 3. Detailed Issue Specifications", low_idx)
assert sec3_start != -1, "Could not find Section 3 start"

# Original checklist contents
crit_checklist_orig = content[crit_idx + len(crit_checklist_header):high_idx].strip()
high_checklist_orig = content[high_idx + len(high_checklist_header):med_idx].strip()
med_checklist_orig = content[med_idx + len(med_checklist_header):low_idx].strip()
low_checklist_orig = content[low_idx + len(low_checklist_header):sec3_start].strip()

# Clean up trailing separators in low_checklist_orig (it may end with ---)
if low_checklist_orig.endswith("---"):
    low_checklist_orig = low_checklist_orig[:-3].strip()

# Construct updated Section 2
updated_sec2 = f"""## 2. Master Prioritized Checklist

This checklist organizes all 117 issues by severity to facilitate systematic, one-by-one remediation by engineering teams.

### 🔴 Critical Priority Checklist (`- [ ]`)
{crit_checklist_orig}
""" + "\n".join(CRITICAL_CHECKLIST) + f"""

### 🟠 High Priority Checklist (`- [ ]`)
{high_checklist_orig}
""" + "\n".join(HIGH_CHECKLIST_PART1) + "\n" + "\n".join(HIGH_CHECKLIST_PART2) + f"""

### 🟡 Medium Priority Checklist (`- [ ]`)
{med_checklist_orig}
""" + "\n".join(MEDIUM_CHECKLIST_PART1) + "\n" + "\n".join(MEDIUM_CHECKLIST_PART2) + f"""

### 🟢 Low Priority Checklist (`- [ ]`)
{low_checklist_orig}
""" + "\n".join(LOW_CHECKLIST) + "\n"

# Now Section 3
# Section 3.1
sec3_1_header = "### Section 3.1: Critical Severity Issues"
sec3_1_idx = content.find(sec3_1_header, sec3_start)
assert sec3_1_idx != -1, "Could not find Section 3.1"

# Section 3.2
sec3_2_header = "### Section 3.2: High Severity Issues"
sec3_2_idx = content.find(sec3_2_header, sec3_1_idx)
assert sec3_2_idx != -1, "Could not find Section 3.2"

# Section 3.3
sec3_3_header = "### Section 3.3: Medium Severity Issues"
sec3_3_idx = content.find(sec3_3_header, sec3_2_idx)
assert sec3_3_idx != -1, "Could not find Section 3.3"

# Section 3.4
sec3_4_header = "### Section 3.4: Low Severity Issues"
sec3_4_idx = content.find(sec3_4_header, sec3_3_idx)
assert sec3_4_idx != -1, "Could not find Section 3.4"

# Original section 3 specs
# Section 3.1 original text (between 3.1 header and 3.2 header)
sec3_1_orig = content[sec3_1_idx + len(sec3_1_header):sec3_2_idx].rstrip()
# If it ends with ---, we can strip that or append before it
if sec3_1_orig.endswith("---"):
    sec3_1_orig = sec3_1_orig[:-3].rstrip()

# Section 3.2 original text (between 3.2 header and 3.3 header)
sec3_2_orig = content[sec3_2_idx + len(sec3_2_header):sec3_3_idx].rstrip()
if sec3_2_orig.endswith("---"):
    sec3_2_orig = sec3_2_orig[:-3].rstrip()

# Section 3.3 original text (between 3.3 header and 3.4 header)
sec3_3_orig = content[sec3_3_idx + len(sec3_3_header):sec3_4_idx].rstrip()
if sec3_3_orig.endswith("---"):
    sec3_3_orig = sec3_3_orig[:-3].rstrip()

# Section 3.4 original text (from 3.4 header to end of file)
sec3_4_orig = content[sec3_4_idx + len(sec3_4_header):].rstrip()

# Construct updated Section 3
updated_sec3 = f"""## 3. Detailed Issue Specifications

---

### Section 3.1: Critical Severity Issues
{sec3_1_orig}
{CRITICAL_SPECS}

---

### Section 3.2: High Severity Issues
{sec3_2_orig}
{HIGH_SPECS_PART1}
{HIGH_SPECS_PART2}

---

### Section 3.3: Medium Severity Issues
{sec3_3_orig}
{MEDIUM_SPECS_PART1}
{MEDIUM_SPECS_PART2}

---

### Section 3.4: Low Severity Issues
{sec3_4_orig}
{LOW_SPECS}
"""

# Combine everything
final_document = UPDATED_HEADER_AND_SECTION_1.strip() + "\n\n---\n\n" + updated_sec2.strip() + "\n\n---\n\n" + updated_sec3.strip() + "\n"

# Verification
all_issue_headers = re.findall(r"#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]", final_document)
all_checklist_items = re.findall(r"- \[[ x]\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*", final_document)

print(f"Total issue specification headers found: {len(all_issue_headers)}")
print(f"Total checklist items found: {len(all_checklist_items)}")

assert len(all_issue_headers) == 117, f"Expected 117 specification headers, got {len(all_issue_headers)}"
assert len(all_checklist_items) == 117, f"Expected 117 checklist items, got {len(all_checklist_items)}"

# Check for duplicate IDs
header_counts = {}
for h in all_issue_headers:
    header_counts[h] = header_counts.get(h, 0) + 1
duplicates = [k for k, v in header_counts.items() if v > 1]
assert not duplicates, f"Duplicate issue headers detected: {duplicates}"

checklist_counts = {}
for c in all_checklist_items:
    checklist_counts[c] = checklist_counts.get(c, 0) + 1
chk_duplicates = [k for k, v in checklist_counts.items() if v > 1]
assert not chk_duplicates, f"Duplicate checklist items detected: {chk_duplicates}"

# Check set equivalence
set_headers = set(all_issue_headers)
set_checklists = set(all_checklist_items)
assert set_headers == set_checklists, f"Mismatch between headers and checklists: {set_headers ^ set_checklists}"

# Write final document to ISSUES.md
with open("ISSUES.md", "w", encoding="utf-8") as f:
    f.write(final_document)

print("SUCCESS: ISSUES.md successfully updated and validated!")
