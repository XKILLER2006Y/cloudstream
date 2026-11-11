# verify_issues.py - Comprehensive verification of updated ISSUES.md
import re
import sys

with open("ISSUES.md", "r", encoding="utf-8") as f:
    text = f.read()

lines = text.splitlines()
print(f"Total lines in ISSUES.md: {len(lines)}")

# 1. Check Section 2 checklist counts
sec2_match = re.search(r"## 2\. Master Prioritized Checklist.*?(?=## 3\. Detailed Issue Specifications)", text, re.DOTALL)
assert sec2_match, "Section 2 not found"
sec2_text = sec2_match.group(0)

crit_items = re.findall(r"- \[[ x]\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*", re.search(r"### 🔴 Critical Priority Checklist.*?(?=### 🟠 High Priority Checklist)", sec2_text, re.DOTALL).group(0))
high_items = re.findall(r"- \[[ x]\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*", re.search(r"### 🟠 High Priority Checklist.*?(?=### 🟡 Medium Priority Checklist)", sec2_text, re.DOTALL).group(0))
med_items = re.findall(r"- \[[ x]\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*", re.search(r"### 🟡 Medium Priority Checklist.*?(?=### 🟢 Low Priority Checklist)", sec2_text, re.DOTALL).group(0))
low_items = re.findall(r"- \[[ x]\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*", re.search(r"### 🟢 Low Priority Checklist.*", sec2_text, re.DOTALL).group(0))

print(f"Checklist - Critical: {len(crit_items)} (expected 13)")
print(f"Checklist - High: {len(high_items)} (expected 49)")
print(f"Checklist - Medium: {len(med_items)} (expected 45)")
print(f"Checklist - Low: {len(low_items)} (expected 10)")
total_checklist = len(crit_items) + len(high_items) + len(med_items) + len(low_items)
print(f"Total checklist items: {total_checklist} (expected 117)")

assert len(crit_items) == 13, f"Critical checklist count mismatch: {len(crit_items)}"
assert len(high_items) == 49, f"High checklist count mismatch: {len(high_items)}"
assert len(med_items) == 45, f"Medium checklist count mismatch: {len(med_items)}"
assert len(low_items) == 10, f"Low checklist count mismatch: {len(low_items)}"
assert total_checklist == 117, f"Total checklist mismatch: {total_checklist}"

# 2. Check Section 3 specification counts
sec3_match = re.search(r"## 3\. Detailed Issue Specifications.*", text, re.DOTALL)
assert sec3_match, "Section 3 not found"
sec3_text = sec3_match.group(0)

sec3_1_items = re.findall(r"#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]", re.search(r"### Section 3\.1: Critical Severity Issues.*?(?=### Section 3\.2: High Severity Issues)", sec3_text, re.DOTALL).group(0))
sec3_2_items = re.findall(r"#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]", re.search(r"### Section 3\.2: High Severity Issues.*?(?=### Section 3\.3: Medium Severity Issues)", sec3_text, re.DOTALL).group(0))
sec3_3_items = re.findall(r"#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]", re.search(r"### Section 3\.3: Medium Severity Issues.*?(?=### Section 3\.4: Low Severity Issues)", sec3_text, re.DOTALL).group(0))
sec3_4_items = re.findall(r"#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]", re.search(r"### Section 3\.4: Low Severity Issues.*", sec3_text, re.DOTALL).group(0))

print(f"Specifications - Section 3.1 Critical: {len(sec3_1_items)} (expected 13)")
print(f"Specifications - Section 3.2 High: {len(sec3_2_items)} (expected 49)")
print(f"Specifications - Section 3.3 Medium: {len(sec3_3_items)} (expected 45)")
print(f"Specifications - Section 3.4 Low: {len(sec3_4_items)} (expected 10)")
total_specs = len(sec3_1_items) + len(sec3_2_items) + len(sec3_3_items) + len(sec3_4_items)
print(f"Total detailed issue specifications: {total_specs} (expected 117)")

assert len(sec3_1_items) == 13, f"Section 3.1 count mismatch: {len(sec3_1_items)}"
assert len(sec3_2_items) == 49, f"Section 3.2 count mismatch: {len(sec3_2_items)}"
assert len(sec3_3_items) == 45, f"Section 3.3 count mismatch: {len(sec3_3_items)}"
assert len(sec3_4_items) == 10, f"Section 3.4 count mismatch: {len(sec3_4_items)}"
assert total_specs == 117, f"Total specifications mismatch: {total_specs}"

# 3. Check 1-to-1 correspondence between checklist and specs
assert crit_items == sec3_1_items, f"Critical list mismatch: {set(crit_items) ^ set(sec3_1_items)}"
assert high_items == sec3_2_items, f"High list mismatch: {set(high_items) ^ set(sec3_2_items)}"
assert med_items == sec3_3_items, f"Medium list mismatch: {set(med_items) ^ set(sec3_3_items)}"
assert low_items == sec3_4_items, f"Low list mismatch: {set(low_items) ^ set(sec3_4_items)}"

# 4. Check all 66 new issue IDs are present
new_ids = [
    # NAV
    "ISSUE-NAV-01", "ISSUE-NAV-02", "ISSUE-NAV-03", "ISSUE-NAV-04", "ISSUE-NAV-05", "ISSUE-NAV-06",
    # MEM
    "ISSUE-MEM-01", "ISSUE-MEM-02", "ISSUE-MEM-03", "ISSUE-MEM-04", "ISSUE-MEM-05", "ISSUE-MEM-06",
    # UI
    "ISSUE-UI-01", "ISSUE-UI-02", "ISSUE-UI-03", "ISSUE-UI-04", "ISSUE-UI-05", "ISSUE-UI-06",
    # PLY
    "ISSUE-PLY-01", "ISSUE-PLY-02", "ISSUE-PLY-03", "ISSUE-PLY-04", "ISSUE-PLY-05", "ISSUE-PLY-06",
    # COR
    "ISSUE-COR-25", "ISSUE-COR-26", "ISSUE-COR-27", "ISSUE-COR-28", "ISSUE-COR-29", "ISSUE-COR-30",
    # SEC
    "ISSUE-SEC-18", "ISSUE-SEC-19", "ISSUE-SEC-20", "ISSUE-SEC-21", "ISSUE-SEC-22",
    # NET
    "ISSUE-NET-01", "ISSUE-NET-02", "ISSUE-NET-03", "ISSUE-NET-04", "ISSUE-NET-05",
    # PRP
    "ISSUE-PRP-01", "ISSUE-PRP-02", "ISSUE-PRP-03", "ISSUE-PRP-04", "ISSUE-PRP-05",
    "ISSUE-PRP-06", "ISSUE-PRP-07", "ISSUE-PRP-08", "ISSUE-PRP-09", "ISSUE-PRP-10",
    "ISSUE-PRP-11", "ISSUE-PRP-12", "ISSUE-PRP-13", "ISSUE-PRP-14", "ISSUE-PRP-15",
    # CON
    "ISSUE-CON-01", "ISSUE-CON-02", "ISSUE-CON-03", "ISSUE-CON-04",
    "ISSUE-CON-05", "ISSUE-CON-06", "ISSUE-CON-07", "ISSUE-CON-08",
    # BLD
    "ISSUE-BLD-11", "ISSUE-BLD-12", "ISSUE-BLD-13"
]

print(f"Verifying {len(new_ids)} new issues...")
assert len(new_ids) == 66, f"Expected 66 new issue IDs, got {len(new_ids)}"
all_specs = crit_items + high_items + med_items + low_items
for nid in new_ids:
    assert nid in all_specs, f"Missing new issue ID: {nid}"

# 5. Check markdown code fences are properly balanced
fence_count = text.count("```")
print(f"Total markdown code fences (```): {fence_count}")
assert fence_count % 2 == 0, f"Unbalanced code fences! Total count is odd: {fence_count}"

print("ALL VERIFICATION CHECKS PASSED PERFECTLY!")
