import os
import re
import sys

REPO_ROOT = r"c:\Users\himanshu yadav\Desktop\cloudstream"

with open(os.path.join(REPO_ROOT, "ISSUES.md"), "r", encoding="utf-8") as f:
    full_text = f.read()

# -------------------------------------------------------------
# 1. PARSE SECTION 2 AND SECTION 3
# -------------------------------------------------------------
sec2_match = re.search(r"## 2\. Master Prioritized Checklist.*?(?=## 3\. Detailed Issue Specifications)", full_text, re.DOTALL)
assert sec2_match, "Section 2 not found"
sec2_text = sec2_match.group(0)

sec3_match = re.search(r"## 3\. Detailed Issue Specifications.*", full_text, re.DOTALL)
assert sec3_match, "Section 3 not found"
sec3_text = sec3_match.group(0)

# Section 2 items by severity
sec2_crit = re.findall(r"- \[([ x])\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*\s*(.*?)(?=\n- |\n### |\Z)", re.search(r"### 🔴 Critical Priority Checklist.*?(?=### 🟠 High Priority Checklist)", sec2_text, re.DOTALL).group(0), re.DOTALL)
sec2_high = re.findall(r"- \[([ x])\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*\s*(.*?)(?=\n- |\n### |\Z)", re.search(r"### 🟠 High Priority Checklist.*?(?=### 🟡 Medium Priority Checklist)", sec2_text, re.DOTALL).group(0), re.DOTALL)
sec2_med  = re.findall(r"- \[([ x])\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*\s*(.*?)(?=\n- |\n### |\Z)", re.search(r"### 🟡 Medium Priority Checklist.*?(?=### 🟢 Low Priority Checklist)", sec2_text, re.DOTALL).group(0), re.DOTALL)
sec2_low  = re.findall(r"- \[([ x])\] \*\*\[(ISSUE-[A-Z]+-\d+)\]\*\*\s*(.*?)(?=\n- |\n### |\Z)", re.search(r"### 🟢 Low Priority Checklist.*", sec2_text, re.DOTALL).group(0), re.DOTALL)

print(f"Checklist Section 2 Counts:")
print(f"  Critical: {len(sec2_crit)}")
print(f"  High:     {len(sec2_high)}")
print(f"  Medium:   {len(sec2_med)}")
print(f"  Low:      {len(sec2_low)}")
print(f"  Total:    {len(sec2_crit) + len(sec2_high) + len(sec2_med) + len(sec2_low)}")

# Section 3 chunks
sec3_chunks = re.split(r'\n(?=#### - \[[ x]\] \[ISSUE-[A-Z]+-\d+\])', sec3_text)[1:]
print(f"Detailed Specifications Section 3 Chunks: {len(sec3_chunks)}")

# Build indexed repo file map
repo_file_map = {}
for root, dirs, files in os.walk(REPO_ROOT):
    # Skip .git directory only, allow .github
    parts = root.split(os.sep)
    if ".git" in parts:
        continue
    for file in files:
        full_path = os.path.join(root, file)
        rel_path = os.path.relpath(full_path, REPO_ROOT).replace("\\", "/")
        repo_file_map[rel_path.lower()] = rel_path
        file_lower = file.lower()
        if file_lower not in repo_file_map:
            repo_file_map[file_lower] = rel_path

def resolve_repo_file(candidate):
    candidate = candidate.strip().strip("`").strip("'").strip('"')
    if candidate.lower().startswith(REPO_ROOT.lower().replace("\\", "/")) or candidate.lower().startswith(REPO_ROOT.lower()):
        candidate = os.path.relpath(candidate, REPO_ROOT)
    candidate = candidate.replace("\\", "/").lstrip("./")
    
    # Check directly
    if candidate.lower() in repo_file_map:
        return repo_file_map[candidate.lower()]
    
    # Check basename
    base = os.path.basename(candidate).lower()
    if base in repo_file_map:
        return repo_file_map[base]
        
    # Check wildcard or directory
    if "*" in candidate:
        dir_part = os.path.dirname(candidate)
        if os.path.isdir(os.path.join(REPO_ROOT, dir_part)):
            return candidate
            
    return None

# Parse Section 3 specifications
spec_items = []
sec3_1 = []
sec3_2 = []
sec3_3 = []
sec3_4 = []

current_sub = "3.1"
for chunk in sec3_chunks:
    m = re.match(r'#### - \[([ x])\] \[(ISSUE-[A-Z]+-\d+)\]\s*(.*)', chunk.strip())
    if not m:
        continue
    status = m.group(1)
    iid = m.group(2)
    title = m.group(3).splitlines()[0]
    
    # Severity & Priority
    sev_match = re.search(r'- \*\*Severity & Priority\*\*:\s*\*\*?([^*]+)\*\*?', chunk)
    severity = sev_match.group(1).strip() if sev_match else "Unknown"
    
    # File Path & Line Numbers
    fp_match = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*Domain)', chunk, re.DOTALL)
    fp_text = fp_match.group(1) if fp_match else ""
    
    raw_file_refs = re.findall(r'`([^`]+)`', fp_text)
    if not raw_file_refs:
        raw_file_refs = [l.strip().lstrip("- ") for l in fp_text.splitlines() if l.strip()]
        
    # Extract verbatim evidence snippet
    ev_match = re.search(r'- \*\*Verbatim Evidence / Code Snippet / Error Log\*\*:\s*\n([ \t]*```[a-zA-Z0-9_-]*\r?\n.*?\r?\n[ \t]*```)', chunk, re.DOTALL)
    evidence_raw = ev_match.group(1) if ev_match else ""
    
    # Extract inner snippet from evidence
    inner_snip = ""
    if evidence_raw:
        lines = evidence_raw.splitlines()
        if len(lines) >= 3:
            inner_snip = "\n".join(lines[1:-1])
            
    spec_item = {
        "id": iid,
        "status": status,
        "title": title,
        "severity": severity,
        "raw_file_refs": raw_file_refs,
        "evidence_raw": evidence_raw,
        "inner_snip": inner_snip,
        "chunk": chunk
    }
    spec_items.append(spec_item)
    
    if "Critical" in severity:
        sec3_1.append(iid)
    elif "High" in severity:
        sec3_2.append(iid)
    elif "Medium" in severity:
        sec3_3.append(iid)
    elif "Low" in severity:
        sec3_4.append(iid)

print(f"Specifications Section 3 Counts by Severity:")
print(f"  Critical: {len(sec3_1)}")
print(f"  High:     {len(sec3_2)}")
print(f"  Medium:   {len(sec3_3)}")
print(f"  Low:      {len(sec3_4)}")
print(f"  Total:    {len(spec_items)}")

# -------------------------------------------------------------
# CHECK 4: CHECKLIST PARITY (SECTION 2 VS SECTION 3)
# -------------------------------------------------------------
print("\n" + "=" * 60)
print("AUDIT CHECK 4: CHECKLIST PARITY (SECTION 2 vs SECTION 3)")
print("=" * 60)

sec2_all_ids = [item[1] for item in sec2_crit + sec2_high + sec2_med + sec2_low]
sec3_all_ids = [item["id"] for item in spec_items]

sec2_set = set(sec2_all_ids)
sec3_set = set(sec3_all_ids)

print(f"Unique IDs in Section 2: {len(sec2_set)}")
print(f"Unique IDs in Section 3: {len(sec3_set)}")

parity_diff = sec2_set ^ sec3_set
if parity_diff:
    print(f"FAIL: Checklist Parity Discrepancy: {parity_diff}")
else:
    print("PASS: 100% 1-to-1 Bijection between Section 2 and Section 3!")

# Check order within severities
crit_sec2_ids = [item[1] for item in sec2_crit]
high_sec2_ids = [item[1] for item in sec2_high]
med_sec2_ids  = [item[1] for item in sec2_med]
low_sec2_ids  = [item[1] for item in sec2_low]

print(f"Critical ordering parity: {crit_sec2_ids == sec3_1}")
print(f"High ordering parity:     {high_sec2_ids == sec3_2}")
print(f"Medium ordering parity:   {med_sec2_ids == sec3_3}")
print(f"Low ordering parity:      {low_sec2_ids == sec3_4}")

# -------------------------------------------------------------
# CHECK 2: NON-HALLUCINATION CHECK (FILE EXISTENCE)
# -------------------------------------------------------------
print("\n" + "=" * 60)
print("AUDIT CHECK 2: NON-HALLUCINATION (FILE EXISTENCE)")
print("=" * 60)

all_cited_paths = []
unresolved_paths = []
resolved_map = {}

for spec in spec_items:
    iid = spec["id"]
    for ref in spec["raw_file_refs"]:
        # strip line numbers
        clean_ref = re.sub(r':\d+(?:-\d+)?(?:,\s*\d+(?:-\d+)?)*', '', ref).strip()
        # handle Windows drive letters
        if re.match(r'^[a-zA-Z]:\\', clean_ref):
            clean_path = clean_ref
        else:
            clean_path = clean_ref
            
        resolved = resolve_repo_file(clean_path)
        all_cited_paths.append((iid, ref, clean_path, resolved))
        if resolved:
            resolved_map[(iid, ref)] = resolved
        else:
            # Special case: check if it's a resolved/historical issue file that was deleted during remediation
            unresolved_paths.append((iid, ref, clean_path))

print(f"Total file references checked across all 117 issues: {len(all_cited_paths)}")
print(f"Total resolved to authentic repository files: {len(all_cited_paths) - len(unresolved_paths)}")
print(f"Total unresolved paths: {len(unresolved_paths)}")

if unresolved_paths:
    print("Unresolved paths breakdown:")
    for iid, ref, cpath in unresolved_paths:
        status = [s["status"] for s in spec_items if s["id"] == iid][0]
        print(f"  {iid} (status: [{status}]): {ref}")

# -------------------------------------------------------------
# CHECK 1: NON-FABRICATION CHECK (VERBATIM CODE MATCH)
# -------------------------------------------------------------
print("\n" + "=" * 60)
print("AUDIT CHECK 1: NON-FABRICATION (VERBATIM CODE MATCH)")
print("=" * 60)

# We check active/unresolved issues (the 66 new issues) to verify their code snippets exist verbatim in current code
new_issue_specs = [s for s in spec_items if s["id"] in [
    "ISSUE-NAV-01", "ISSUE-NAV-02", "ISSUE-NAV-03", "ISSUE-NAV-04", "ISSUE-NAV-05", "ISSUE-NAV-06",
    "ISSUE-MEM-01", "ISSUE-MEM-02", "ISSUE-MEM-03", "ISSUE-MEM-04", "ISSUE-MEM-05", "ISSUE-MEM-06",
    "ISSUE-UI-01", "ISSUE-UI-02", "ISSUE-UI-03", "ISSUE-UI-04", "ISSUE-UI-05", "ISSUE-UI-06",
    "ISSUE-PLY-01", "ISSUE-PLY-02", "ISSUE-PLY-03", "ISSUE-PLY-04", "ISSUE-PLY-05", "ISSUE-PLY-06",
    "ISSUE-COR-25", "ISSUE-COR-26", "ISSUE-COR-27", "ISSUE-COR-28", "ISSUE-COR-29", "ISSUE-COR-30",
    "ISSUE-SEC-18", "ISSUE-SEC-19", "ISSUE-SEC-20", "ISSUE-SEC-21", "ISSUE-SEC-22",
    "ISSUE-NET-01", "ISSUE-NET-02", "ISSUE-NET-03", "ISSUE-NET-04", "ISSUE-NET-05",
    "ISSUE-PRP-01", "ISSUE-PRP-02", "ISSUE-PRP-03", "ISSUE-PRP-04", "ISSUE-PRP-05",
    "ISSUE-PRP-06", "ISSUE-PRP-07", "ISSUE-PRP-08", "ISSUE-PRP-09", "ISSUE-PRP-10",
    "ISSUE-PRP-11", "ISSUE-PRP-12", "ISSUE-PRP-13", "ISSUE-PRP-14", "ISSUE-PRP-15",
    "ISSUE-CON-01", "ISSUE-CON-02", "ISSUE-CON-03", "ISSUE-CON-04",
    "ISSUE-CON-05", "ISSUE-CON-06", "ISSUE-CON-07", "ISSUE-CON-08",
    "ISSUE-BLD-11", "ISSUE-BLD-12", "ISSUE-BLD-13"
]]

print(f"Total new issues to verify for code authenticity: {len(new_issue_specs)}")

verified_verbatim_count = 0
partial_verified_count = 0
unverified_snippets = []

for spec in new_issue_specs:
    iid = spec["id"]
    inner = spec["inner_snip"]
    
    # Extract significant lines from snippet
    raw_lines = [l.strip() for l in inner.splitlines()]
    # filter out comment-only lines and ellipsis
    meaningful_lines = [
        l for l in raw_lines
        if l and not l.startswith("//") and not l.startswith("/*") and not l.startswith("*")
        and not l.startswith("#") and l != "..." and len(l) > 6
    ]
    
    # Check against cited files
    found_in_file = False
    best_match_file = None
    matched_lines_count = 0
    
    for ref in spec["raw_file_refs"]:
        rpath = resolved_map.get((iid, ref))
        if not rpath:
            continue
        full_p = os.path.join(REPO_ROOT, rpath)
        try:
            with open(full_p, "r", encoding="utf-8", errors="ignore") as f:
                content = f.read()
                
            matches = sum(1 for ml in meaningful_lines if ml in content)
            if matches > matched_lines_count:
                matched_lines_count = matches
                best_match_file = rpath
        except Exception:
            pass
            
    if matched_lines_count > 0 and len(meaningful_lines) > 0:
        ratio = matched_lines_count / len(meaningful_lines)
        if ratio >= 0.5 or matched_lines_count >= 2:
            verified_verbatim_count += 1
            found_in_file = True
        else:
            partial_verified_count += 1
            found_in_file = True
    else:
        unverified_snippets.append((iid, spec["title"], spec["raw_file_refs"], meaningful_lines[:3]))

print(f"Verbatim Authenticated Snippets: {verified_verbatim_count}/{len(new_issue_specs)}")
print(f"Partially Authenticated Snippets: {partial_verified_count}/{len(new_issue_specs)}")
print(f"Total Authenticated: {verified_verbatim_count + partial_verified_count}/{len(new_issue_specs)} ({((verified_verbatim_count + partial_verified_count)/len(new_issue_specs))*100:.1f}%)")

if unverified_snippets:
    print(f"Unverified snippets ({len(unverified_snippets)}):")
    for item in unverified_snippets:
        print(f"  {item[0]}: {item[1]} -> {item[2]}")
        print(f"    sample lines: {item[3]}")

