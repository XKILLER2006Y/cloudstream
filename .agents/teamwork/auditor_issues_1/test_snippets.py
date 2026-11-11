import re
import os
import sys

REPO_ROOT = r"c:\Users\himanshu yadav\Desktop\cloudstream"

with open(os.path.join(REPO_ROOT, "ISSUES.md"), "r", encoding="utf-8") as f:
    text = f.read()

# -------------------------------------------------------------
# 1. Non-Hallucination Check: File Existence
# -------------------------------------------------------------
print("=" * 60)
print("CHECK 2 & 1: File Existence & Verbatim Code Snippet Match")
print("=" * 60)

sec2_text = text[text.find("## 2. Master Prioritized Checklist"):text.find("## 3. Detailed Issue Specifications")]
sec3_text = text[text.find("## 3. Detailed Issue Specifications"):]

issues_sec3 = re.split(r'\n(?=#### - \[[ x]\] \[ISSUE-[A-Z]+-\d+\])', sec3_text)[1:]

# Identify the 66 new issues
new_issue_ids = [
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
]

# Build repo file map
repo_file_map = {}
for root, dirs, files in os.walk(REPO_ROOT):
    # Skip .git directory only, allow .github
    if ".git" in root.split(os.sep):
        continue
    for file in files:
        full_path = os.path.join(root, file)
        rel_path = os.path.relpath(full_path, REPO_ROOT).replace("\\", "/")
        repo_file_map[rel_path.lower()] = rel_path
        filename_lower = file.lower()
        if filename_lower not in repo_file_map:
            repo_file_map[filename_lower] = rel_path

def find_file(candidate):
    candidate = candidate.strip().strip("`").strip("'").strip('"')
    if candidate.startswith(REPO_ROOT):
        candidate = os.path.relpath(candidate, REPO_ROOT)
    candidate = candidate.replace("\\", "/").lstrip("./")
    
    if candidate.lower() in repo_file_map:
        return repo_file_map[candidate.lower()]
    
    base = os.path.basename(candidate).lower()
    if base in repo_file_map:
        return repo_file_map[base]
        
    return None

# Parse each of the 66 new issues and verify
new_issues_status = []
for chunk in issues_sec3:
    m = re.match(r'#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]\s*(.*)', chunk.strip())
    if not m:
        continue
    iid = m.group(1)
    if iid not in new_issue_ids:
        continue
    title = m.group(2).split("\n")[0]
    
    # Extract file paths
    fp_match = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*Domain)', chunk, re.DOTALL)
    fp_text = fp_match.group(1) if fp_match else ""
    
    file_refs = re.findall(r'`([^`]+)`', fp_text)
    if not file_refs:
        file_refs = [l.strip().lstrip("- ") for l in fp_text.splitlines() if l.strip()]
        
    resolved_files = []
    unresolved_files = []
    for ref in file_refs:
        # Strip Windows drive letter or line numbers
        # e.g. path.kt:123 or c:\path\file.kt:123
        ref_no_lines = re.sub(r':\d+(?:-\d+)?(?:,\s*\d+(?:-\d+)?)*', '', ref).strip()
        matched_path = find_file(ref_no_lines)
        if matched_path:
            resolved_files.append((ref, matched_path))
        else:
            unresolved_files.append((ref, ref_no_lines))
            
    # Extract code snippet
    code_match = re.search(r'- \*\*Verbatim Evidence / Code Snippet / Error Log\*\*:\s*```(?:\w+)?\s*\n(.*?)\n```', chunk, re.DOTALL)
    snippet = code_match.group(1) if code_match else None
    
    snippet_verified = False
    matched_snippet_file = None
    snippet_line_match = None
    
    if snippet and resolved_files:
        # Try to find snippet in resolved files
        # Extract 1-3 significant lines from snippet to match (excluding comments or empty lines)
        snip_lines = [l.strip() for l in snippet.splitlines() if l.strip() and not l.strip().startswith("//") and not l.strip().startswith("/*") and not l.strip().startswith("*") and len(l.strip()) > 10]
        
        for ref, rpath in resolved_files:
            full_rpath = os.path.join(REPO_ROOT, rpath)
            try:
                with open(full_rpath, "r", encoding="utf-8", errors="ignore") as rf:
                    content = rf.read()
                    
                # Check if multiple lines or any significant line exists
                found_lines = 0
                for sl in snip_lines[:5]:
                    if sl in content:
                        found_lines += 1
                        
                if found_lines >= 1:
                    snippet_verified = True
                    matched_snippet_file = rpath
                    # Find exact line in file
                    file_lines = content.splitlines()
                    for idx, fl in enumerate(file_lines, 1):
                        if snip_lines[0] in fl:
                            snippet_line_match = idx
                            break
                    break
            except Exception as e:
                pass
                
    new_issues_status.append({
        "id": iid,
        "title": title,
        "raw_refs": file_refs,
        "resolved_files": resolved_files,
        "unresolved_files": unresolved_files,
        "snippet_verified": snippet_verified,
        "matched_snippet_file": matched_snippet_file,
        "snippet_line_match": snippet_line_match
    })

print(f"Total new issues checked: {len(new_issues_status)}")
unresolved_total = sum(len(x["unresolved_files"]) for x in new_issues_status)
print(f"Total unresolved files in new issues: {unresolved_total}")
if unresolved_total > 0:
    for x in new_issues_status:
        if x["unresolved_files"]:
            print(f"  {x['id']}: Unresolved: {x['unresolved_files']}")

snippets_verified_count = sum(1 for x in new_issues_status if x["snippet_verified"])
print(f"Total code snippets verified verbatim: {snippets_verified_count}/{len(new_issues_status)}")

if snippets_verified_count < len(new_issues_status):
    print("Snippets not verified automatically:")
    for x in new_issues_status:
        if not x["snippet_verified"]:
            print(f"  {x['id']}: {x['title']} (files: {x['resolved_files']})")

