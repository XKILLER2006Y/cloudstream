import re
import os
import sys

REPO_ROOT = r"c:\Users\himanshu yadav\Desktop\cloudstream"

with open(os.path.join(REPO_ROOT, "ISSUES.md"), "r", encoding="utf-8") as f:
    text = f.read()

sec3 = text[text.find("## 3. Detailed Issue Specifications"):]
issues = re.split(r'\n(?=#### - \[[ x]\] \[ISSUE-[A-Z]+-\d+\])', sec3)[1:]

print(f"Total issues parsed in Section 3: {len(issues)}")

# Collect all files in repository
all_repo_files = {}
for root, dirs, files in os.walk(REPO_ROOT):
    # Skip .git and .gradle build caches if needed, but keep source
    if ".git" in root or ".gradle" in root:
        continue
    for file in files:
        full_path = os.path.join(root, file)
        rel_path = os.path.relpath(full_path, REPO_ROOT).replace("\\", "/")
        filename = file
        all_repo_files[rel_path.lower()] = rel_path
        if filename.lower() not in all_repo_files:
            all_repo_files[filename.lower()] = rel_path

print(f"Total indexed repo files: {len(all_repo_files)}")

def resolve_file(path_str):
    clean = path_str.strip().strip("`").strip("'").strip('"')
    # If it's a full path
    if clean.lower().startswith(REPO_ROOT.lower().replace("\\", "/")) or clean.lower().startswith(REPO_ROOT.lower()):
        clean = os.path.relpath(clean, REPO_ROOT)
    clean = clean.replace("\\", "/").lstrip("./")
    
    # Direct match
    if clean.lower() in all_repo_files:
        return all_repo_files[clean.lower()]
    
    # Try just filename
    fname = os.path.basename(clean).lower()
    if fname in all_repo_files:
        return all_repo_files[fname]
        
    # Check if wildcard like .github/workflows/*.yml
    if "*" in clean:
        dir_part = os.path.dirname(clean)
        if os.path.isdir(os.path.join(REPO_ROOT, dir_part)):
            return clean

    return None

results = []
missing_files = []
snippet_checks = []

for chunk in issues:
    m = re.match(r'#### - \[[ x]\] \[(ISSUE-[A-Z]+-\d+)\]\s*(.*)', chunk.strip())
    if not m:
        continue
    iid = m.group(1)
    title = m.group(2).split("\n")[0]
    
    # Extract file path section
    fp_match = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*Domain)', chunk, re.DOTALL)
    if not fp_match:
        results.append({"id": iid, "status": "ERROR_NO_FP_SECTION"})
        continue
    fp_text = fp_match.group(1)
    
    raw_refs = re.findall(r'`([^`]+)`', fp_text)
    if not raw_refs:
        raw_refs = [l.strip().lstrip("- ") for l in fp_text.splitlines() if l.strip()]
        
    resolved_paths = []
    for ref in raw_refs:
        # separate line numbers if present e.g. path.kt:123 or path.kt:123-145
        parts = ref.split(":")
        path_candidate = parts[0].strip()
        lines_candidate = parts[1].strip() if len(parts) > 1 else ""
        resolved = resolve_file(path_candidate)
        if resolved:
            resolved_paths.append((ref, resolved, lines_candidate))
        else:
            missing_files.append((iid, ref, path_candidate))
            
    # Extract verbatim code snippets
    # Find code blocks ```...```
    code_blocks = re.findall(r'```(?:kotlin|properties|groovy|xml|yaml|bash|json|java)?\s*\n(.*?)\n```', chunk, re.DOTALL)
    
    results.append({
        "id": iid,
        "title": title,
        "raw_refs": raw_refs,
        "resolved_paths": resolved_paths,
        "code_blocks": code_blocks
    })

print(f"Total evaluated issues: {len(results)}")
print(f"Total missing / unresolved files: {len(missing_files)}")
if missing_files:
    print("Missing files:", missing_files)
else:
    print("SUCCESS: 100% of cited files resolved to real files in the repository!")

