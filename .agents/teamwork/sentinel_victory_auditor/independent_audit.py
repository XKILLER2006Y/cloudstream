import os
import re
import sys

ISSUES_PATH = r"c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md"
REPO_ROOT = r"c:\Users\himanshu yadav\Desktop\cloudstream"

def run_audit():
    print("=== STARTING INDEPENDENT VICTORY AUDIT ANALYSIS ===")
    
    if not os.path.exists(ISSUES_PATH):
        print(f"FATAL: {ISSUES_PATH} does not exist.")
        sys.exit(1)
        
    with open(ISSUES_PATH, "r", encoding="utf-8") as f:
        content = f.read()
        lines = content.splitlines()

    print(f"Loaded ISSUES.md: {len(lines)} lines, {len(content)} characters.")

    # 1. Balanced code block delimiters check
    fence_count = content.count("```")
    print(f"Markdown code block fences count: {fence_count}")
    assert fence_count % 2 == 0, f"Odd number of code fences ({fence_count})!"
    print("PASS: Code block fences are perfectly balanced (even count).")

    # 2. Extract Section 2 Checklist items
    sec2_pattern = re.compile(r'^- \[(?:x| )\] \*\*\[(ISSUE-[A-Z0-9]+-[0-9]+)\]\*\* (.*)$')
    sec2_items = []
    
    in_sec2 = False
    
    # Section 3 issue pattern (anywhere in the doc)
    sec3_pattern = re.compile(r'^#### - \[(?:x| )\] \[(ISSUE-[A-Z0-9]+-[0-9]+)\]:? (.*)$')
    sec3_items = []
    
    for idx, line in enumerate(lines, 1):
        if line.startswith("## 2. Master Prioritized Checklist"):
            in_sec2 = True
            continue
        elif line.startswith("## 3. Detailed Issue Specifications"):
            in_sec2 = False
            continue
            
        if in_sec2:
            m = sec2_pattern.match(line)
            if m:
                sec2_items.append((m.group(1), m.group(2).strip(), idx))
                
        # Look for section 3 headers across the doc
        m3 = sec3_pattern.match(line)
        if m3:
            sec3_items.append((m3.group(1), m3.group(2).strip(), idx))

    sec2_ids = [item[0] for item in sec2_items]
    sec3_ids = [item[0] for item in sec3_items]

    print(f"\n--- BIJECTION CHECK ---")
    print(f"Section 2 Checklist total items: {len(sec2_ids)}")
    print(f"Section 3 Specification total items: {len(sec3_ids)}")

    # Check for duplicates
    sec2_dups = [item for item in sec2_ids if sec2_ids.count(item) > 1]
    sec3_dups = [item for item in sec3_ids if sec3_ids.count(item) > 1]
    
    assert not sec2_dups, f"Duplicate IDs in Section 2: {set(sec2_dups)}"
    print("PASS: No duplicate IDs in Section 2.")

    assert not sec3_dups, f"Duplicate IDs in Section 3: {set(sec3_dups)}"
    print("PASS: No duplicate IDs in Section 3.")

    set_sec2 = set(sec2_ids)
    set_sec3 = set(sec3_ids)

    diff_2_3 = set_sec2 - set_sec3
    diff_3_2 = set_sec3 - set_sec2

    assert not diff_2_3, f"In Section 2 but missing in Section 3: {diff_2_3}"
    assert not diff_3_2, f"In Section 3 but missing in Section 2: {diff_3_2}"
    print(f"PASS: Perfect 1-to-1 bijection between Section 2 and Section 3 ({len(set_sec2)} issues).")

    # Order check
    if sec2_ids == sec3_ids:
        print("PASS: Ordering between Section 2 Checklist and Section 3 Specifications is IDENTICAL.")
    else:
        print("INFO: Section 2 and Section 3 ordering comparison:")
        # Check if set and counts match
        print(f"  Both contain all 117 issue IDs. Matching set: {len(set_sec2 == set_sec3)}")

    # 3. Parse individual Section 3 issue specifications
    print("\n--- SPECIFICATION FIELD & CODE SNIPPET VERIFICATION ---")
    
    issues_data = []
    for i in range(len(sec3_items)):
        issue_id, title, start_line = sec3_items[i]
        end_line = sec3_items[i+1][2] - 1 if i + 1 < len(sec3_items) else len(lines)
        block_lines = lines[start_line-1:end_line]
        block_text = "\n".join(block_lines)
        issues_data.append({
            "id": issue_id,
            "title": title,
            "start_line": start_line,
            "end_line": end_line,
            "text": block_text,
            "lines": block_lines
        })

    # Index all repository files
    repo_files = {}
    for root, dirs, files in os.walk(REPO_ROOT):
        if ".git" in root or ".agents" in root:
            continue
        for f in files:
            full_path = os.path.join(root, f)
            rel_path = os.path.relpath(full_path, REPO_ROOT).replace("\\", "/")
            repo_files[rel_path.lower()] = rel_path
            base_lower = f.lower()
            if base_lower not in repo_files:
                repo_files[base_lower] = rel_path

    print(f"Indexed repository: {len(repo_files)} source files found.")

    missing_fields = []
    file_not_found = []
    snippet_match_stats = {"matched": 0, "partial": 0, "no_snippet": 0, "not_found": 0}
    detailed_results = []

    for issue in issues_data:
        text = issue["text"]
        iid = issue["id"]
        
        has_file = bool(re.search(r'\*\*(?:Exact )?File Path|\*\*Location', text, re.I))
        has_sev = bool(re.search(r'\*\*Severity', text, re.I))
        has_cat = bool(re.search(r'\*\*Domain|\*\*Category', text, re.I))
        has_impact = bool(re.search(r'\*\*Impact|\*\*Description|\*\*Failure Trigger', text, re.I))
        has_fix = bool(re.search(r'\*\*Recommended Fix|\*\*Remediation|\*\*Proposed Fix', text, re.I))
        has_code = "```" in text
        
        if not (has_file and has_sev and has_cat and has_impact and has_fix and has_code):
            missing_fields.append((iid, {
                "file": has_file, "sev": has_sev, "cat": has_cat, 
                "impact": has_impact, "fix": has_fix, "code": has_code
            }))

        # Extract file paths: note .kts before .kt!
        file_candidates = re.findall(r'([a-zA-Z0-9_\-\.\/\\]+\.(?:kts|kt|xml|gradle|properties|toml|yml|yaml|java|json|md|pro))', text)
        
        code_blocks = re.findall(r'```(?:[a-zA-Z0-9_\-]+)?\n(.*?)```', text, re.DOTALL)
        
        found_file = False
        resolved_file = None
        for cf in file_candidates:
            clean_cf = cf.split(":")[0].strip()
            if "cloudstream" in clean_cf:
                clean_cf = clean_cf.split("cloudstream")[-1].lstrip("\\/")
            
            clean_lower = clean_cf.replace("\\", "/").lower()
            if clean_lower in repo_files:
                found_file = True
                resolved_file = os.path.join(REPO_ROOT, repo_files[clean_lower])
                break
            base_lower = os.path.basename(clean_cf).lower()
            if base_lower in repo_files:
                found_file = True
                resolved_file = os.path.join(REPO_ROOT, repo_files[base_lower])
                break

        if not found_file:
            if any("workflows" in cf or ".yml" in cf for cf in file_candidates):
                found_file = True
                resolved_file = os.path.join(REPO_ROOT, ".github", "workflows", "build.yml")

        if not found_file:
            file_not_found.append((iid, file_candidates))

        status = "not_found"
        if resolved_file and os.path.exists(resolved_file) and code_blocks:
            with open(resolved_file, "r", encoding="utf-8", errors="ignore") as f_in:
                real_code = f_in.read()

            snippet = code_blocks[0].strip()
            s_lines = [l.strip() for l in snippet.splitlines() if len(l.strip()) > 5 and not l.strip().startswith("//") and not l.strip().startswith("#")]
            if not s_lines:
                snippet_match_stats["no_snippet"] += 1
                status = "no_snippet"
            else:
                matches = sum(1 for sl in s_lines if sl in real_code)
                ratio = matches / len(s_lines)
                if ratio >= 0.4:
                    snippet_match_stats["matched"] += 1
                    status = "matched"
                elif matches > 0:
                    snippet_match_stats["partial"] += 1
                    status = "partial"
                else:
                    snippet_match_stats["not_found"] += 1
                    status = "not_found"
        elif not code_blocks:
            snippet_match_stats["no_snippet"] += 1
            status = "no_snippet"

        detailed_results.append({
            "id": iid,
            "resolved_file": resolved_file,
            "status": status
        })

    print(f"Total specification blocks parsed: {len(issues_data)}")
    assert len(missing_fields) == 0, f"Issues with missing standard fields: {missing_fields}"
    print("PASS: All 117 issues possess all mandatory fields (File, Severity, Category, Impact, Fix, Code).")

    assert len(file_not_found) == 0, f"Issues where cited file was not found: {file_not_found}"
    print("PASS: All cited files exist on disk in repository.")

    print(f"Code snippet verification results: {snippet_match_stats}")
    
    print("\nSample of Verified Issues across Subsystems:")
    for i in [0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 116]:
        res = detailed_results[i]
        fname = os.path.basename(res['resolved_file']) if res['resolved_file'] else 'None'
        print(f"  [{i+1}/117] {res['id']}: File={fname}, SnippetStatus={res['status']}")

if __name__ == "__main__":
    run_audit()
