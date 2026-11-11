import os
import re

ISSUES_PATH = r"c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md"
REPO_ROOT = r"c:\Users\himanshu yadav\Desktop\cloudstream"

with open(ISSUES_PATH, "r", encoding="utf-8") as f:
    content = f.read()
    lines = content.splitlines()

# Map all repo files
repo_files = {}
for root, dirs, files in os.walk(REPO_ROOT):
    if ".git" in root or ".agents" in root:
        continue
    for f in files:
        full_path = os.path.join(root, f)
        rel_path = os.path.relpath(full_path, REPO_ROOT).replace("\\", "/")
        repo_files[rel_path.lower()] = full_path
        base_lower = f.lower()
        if base_lower not in repo_files:
            repo_files[base_lower] = full_path

sec3_pattern = re.compile(r'^#### - \[(?:x| )\] \[(ISSUE-[A-Z0-9]+-[0-9]+)\]:? (.*)$')
sec3_headers = []
for idx, line in enumerate(lines, 1):
    m = sec3_pattern.match(line)
    if m:
        sec3_headers.append((m.group(1), m.group(2).strip(), idx, "- [x]" in line))

print(f"Total Section 3 headers: {len(sec3_headers)}")

open_issues = []
for i in range(len(sec3_headers)):
    iid, title, start_idx, is_resolved = sec3_headers[i]
    end_idx = sec3_headers[i+1][2] - 1 if i + 1 < len(sec3_headers) else len(lines)
    block = "\n".join(lines[start_idx-1:end_idx])
    open_issues.append({
        "id": iid,
        "title": title,
        "is_resolved": is_resolved,
        "text": block
    })

print(f"Parsed {len(open_issues)} issues ({sum(1 for x in open_issues if not x['is_resolved'])} open, {sum(1 for x in open_issues if x['is_resolved'])} resolved).")

matched = 0
partial = 0
not_found = 0
missing_files = []

for item in open_issues:
    # only check open issues for verbatim code in repo
    if item['is_resolved']:
        continue
    
    iid = item['id']
    text = item['text']
    
    # Extract file candidates
    file_candidates = re.findall(r'([a-zA-Z0-9_\-\.\/\\]+\.(?:kts|kt|xml|gradle|properties|toml|yml|yaml|java|json|md|pro))', text)
    code_blocks = re.findall(r'```(?:[a-zA-Z0-9_\-]+)?\n(.*?)```', text, re.DOTALL)
    
    resolved_paths = []
    for fc in file_candidates:
        clean_fc = fc.split(":")[0].strip()
        if "cloudstream" in clean_fc:
            clean_fc = clean_fc.split("cloudstream")[-1].lstrip("\\/")
        clean_lower = clean_fc.replace("\\", "/").lower()
        if clean_lower in repo_files:
            resolved_paths.append(repo_files[clean_lower])
        else:
            base_lower = os.path.basename(clean_fc).lower()
            if base_lower in repo_files:
                resolved_paths.append(repo_files[base_lower])

    if not resolved_paths:
        missing_files.append((iid, file_candidates))
        continue

    # Verify first code block (evidence) in any resolved file
    snippet_found = False
    if code_blocks:
        evidence_snippet = code_blocks[0].strip()
        s_lines = [l.strip() for l in evidence_snippet.splitlines() if len(l.strip()) > 5 and not l.strip().startswith("//") and not l.strip().startswith("#")]
        
        for rpath in resolved_paths:
            with open(rpath, "r", encoding="utf-8", errors="ignore") as f_in:
                real_code = f_in.read()
            
            # Count matching lines
            hits = sum(1 for sl in s_lines if sl in real_code)
            if s_lines and hits / len(s_lines) >= 0.3:
                snippet_found = True
                matched += 1
                break
            elif hits > 0:
                snippet_found = True
                partial += 1
                break
    
    if not snippet_found:
        not_found += 1
        # print first 5 not found
        if not_found <= 5:
            print(f"DEBUG Snippet not found for {iid} in {[os.path.basename(p) for p in resolved_paths]}")

print("\n--- RESULTS FOR ALL 89 UNRESOLVED ISSUES ---")
print(f"Missing files: {len(missing_files)}")
print(f"Matched verbatim snippets: {matched}")
print(f"Partial snippet matches: {partial}")
print(f"Not found snippet matches: {not_found}")
