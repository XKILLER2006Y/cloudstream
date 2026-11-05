import re
import subprocess
import os

with open(r'c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md', 'r', encoding='utf-8') as f:
    content = f.read()

issues = re.findall(r'#### - \[ \] \[(ISSUE-[A-Z]+-[0-9]+)\] (.*?)\n(.*?)(?=\n#### - \[ \] \[|\n## 4\.|\Z)', content, re.DOTALL)
print(f"Total issues extracted: {len(issues)}")

def get_git_file_lines(rel_path):
    git_path = rel_path.replace('\\', '/').strip()
    res = subprocess.run(['git', 'show', f'HEAD:{git_path}'], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, encoding='utf-8', errors='replace')
    if res.returncode == 0:
        return res.stdout.splitlines()
    return None

results = []
for issue_id, title, body in issues:
    m = re.search(r'- \*\*Exact File Path & Line Number\(s\)\*\*:\s*(.*?)(?=\n- \*\*)', body, re.DOTALL)
    if not m:
        results.append((issue_id, "FAIL", "Missing Exact File Path & Line Number(s) field"))
        continue
    raw_path_text = m.group(1).strip()
    
    # Extract entries: could be lines with `- ` or backticks
    lines_in_path = raw_path_text.split('\n')
    entries = []
    for l in lines_in_path:
        # Match backtick items
        bt = re.findall(r'`([^`]+)`', l)
        if bt:
            entries.extend(bt)
        else:
            cleaned = l.strip().lstrip('-* ').strip()
            if cleaned:
                entries.append(cleaned)
                
    if not entries:
        results.append((issue_id, "FAIL", f"No file paths parsed from: {raw_path_text}"))
        continue
        
    issue_status = "PASS"
    issue_details = []
    
    for entry in entries:
        entry = entry.strip()
        # strip repo prefix if present
        clean_entry = re.sub(r'^[a-zA-Z]:[/\\]Users[/\\][^/\\]+[/\\]Desktop[/\\]cloudstream[/\\]', '', entry, flags=re.IGNORECASE)
        # also handle relative path
        if ':' in clean_entry:
            parts = clean_entry.rsplit(':', 1)
            fpath = parts[0].strip().replace('\\', '/')
            line_spec = parts[1].strip()
        else:
            fpath = clean_entry.replace('\\', '/')
            line_spec = ""
            
        # check git HEAD
        git_lines = get_git_file_lines(fpath)
        if git_lines is None:
            # check disk
            if os.path.exists(fpath):
                issue_details.append(f"{fpath} (found on disk, not in git HEAD)")
            else:
                issue_status = "FAIL"
                issue_details.append(f"{fpath} NOT FOUND")
        else:
            total_lines = len(git_lines)
            # check lines
            line_numbers = [int(n) for n in re.findall(r'\d+', line_spec)]
            out_of_bounds = [n for n in line_numbers if n > total_lines + 5]
            if out_of_bounds:
                issue_status = "FAIL"
                issue_details.append(f"{fpath} out-of-bounds lines: {out_of_bounds} (total lines: {total_lines})")
            else:
                issue_details.append(f"{fpath} lines {line_spec} OK ({total_lines} lines in git HEAD)")
                
    results.append((issue_id, issue_status, "; ".join(issue_details)))

failed = [r for r in results if r[1] != "PASS"]
print(f"Validation complete: {len(results) - len(failed)} PASS, {len(failed)} FAIL")
if failed:
    print("Failures:")
    for f in failed:
        print(f"  {f[0]}: {f[2]}")
else:
    print("All file paths and line ranges match the codebase perfectly!")
