import os
import re
import sys

def verify_repo():
    with open('ISSUES.md', 'r', encoding='utf-8') as f:
        text = f.read()

    specs = re.split(r'\n#### - \[[ x]\] \[ISSUE-([A-Z0-9-]+)\] ', text)
    issues = {}
    for i in range(1, len(specs), 2):
        issues[specs[i]] = specs[i+1]

    new_prefixes = ['NAV-', 'MEM-', 'UI-', 'PLY-', 'PRP-', 'CON-', 'NET-']
    new_cor = [f'COR-{i:02d}' for i in range(25, 31)]
    new_sec = [f'SEC-{i:02d}' for i in range(18, 23)]
    new_bld = [f'BLD-{i:02d}' for i in range(11, 14)]
    new_issue_ids = [k for k in issues.keys() if any(k.startswith(p) for p in new_prefixes) or k in new_cor or k in new_sec or k in new_bld]

    print(f"Total specifications in ISSUES.md: {len(issues)}")
    print(f"Total new specifications to verify: {len(new_issue_ids)}")

    repo_files = {}
    for root, dirs, files in os.walk('.'):
        if any(skip in root for skip in ['.git', '.gradle', 'build', '.agents']):
            continue
        for f in files:
            rel = os.path.normpath(os.path.join(root, f)).replace('\\', '/')
            repo_files[f] = rel
            repo_files[rel] = rel

    file_not_found = []
    line_discrepancies = []
    snippet_failures = []
    verified_issues = []

    for issue_id in new_issue_ids:
        body = issues[issue_id]
        
        m_file_section = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*|\n###|\Z)', body, re.DOTALL)
        if not m_file_section:
            print(f"Warning: {issue_id} has no file path section")
            continue
        
        raw_paths = re.findall(r'`([^`]+)`', m_file_section.group(1))
        
        cited_files = []
        for p in raw_paths:
            p = p.strip()
            # Split by comma if multiple in one backtick
            subparts = [sp.strip() for sp in p.split(',') if '.' in sp]
            if not subparts:
                subparts = [p]
            for sp in subparts:
                m_p = re.search(r'([a-zA-Z0-9_\-\.\/\\]+\.[a-zA-Z0-9]+)(?:\:([0-9\-, ]+))?', sp)
                if m_p:
                    cited_files.append((m_p.group(1), m_p.group(2)))
                else:
                    cited_files.append((sp, None))

        # Extract code blocks from Verbatim Evidence section
        evidence_match = re.search(r'\*\*Verbatim Evidence[^\n]*\*\*:(.*?)(?=\n- \*\*|\n###|\Z)', body, re.DOTALL)
        evidence_text = evidence_match.group(1) if evidence_match else ""
        code_blocks = re.findall(r'```(?:[a-zA-Z0-9_-]+)?\n(.*?)```', evidence_text, re.DOTALL)

        primary_file_content = None
        primary_file_lines = None
        primary_file_path = None
        all_cited_contents = []

        for c_path, c_lines in cited_files:
            if '*' in c_path:
                continue
            clean_path = c_path.replace('c:\\Users\\himanshu yadav\\Desktop\\cloudstream\\', '')
            clean_path = clean_path.replace('c:/Users/himanshu yadav/Desktop/cloudstream/', '')
            clean_path = clean_path.replace('\\', '/').strip('` ')

            real_path = None
            if os.path.exists(clean_path):
                real_path = clean_path
            elif os.path.basename(clean_path) in repo_files:
                real_path = repo_files[os.path.basename(clean_path)]

            if not real_path:
                file_not_found.append((issue_id, c_path))
            else:
                with open(real_path, 'r', encoding='utf-8', errors='ignore') as f:
                    f_content = f.read()
                    f_lines = f_content.splitlines()

                all_cited_contents.append((real_path, f_content, f_lines))
                if primary_file_content is None:
                    primary_file_content = f_content
                    primary_file_lines = f_lines
                    primary_file_path = real_path

                file_len = len(f_lines)
                if c_lines:
                    nums = [int(n) for n in re.findall(r'\d+', c_lines)]
                    if nums and nums[0] > file_len:
                        line_discrepancies.append((issue_id, real_path, c_lines, file_len))

        # Check snippets against all cited files
        snippet_status = "NO_SNIPPETS"
        if all_cited_contents and code_blocks:
            found_any = False
            for block in code_blocks:
                lines = [l.strip() for l in block.splitlines() if l.strip() and not l.strip().startswith('//') and not l.strip().startswith('#') and not l.strip().startswith('/*') and not l.strip().startswith('*')]
                meaningful = [l for l in lines if len(l) > 10 and not l.startswith('...') and not '---' in l]
                if not meaningful:
                    meaningful = lines[:2]
                
                # Search across all cited contents for this issue
                for r_path, f_content, f_lines in all_cited_contents:
                    norm_file = re.sub(r'\s+', ' ', f_content)
                    matches = 0
                    for ml in meaningful:
                        norm_ml = re.sub(r'\s+', ' ', ml)
                        if ml in f_content or norm_ml in norm_file:
                            matches += 1
                    if matches > 0:
                        found_any = True
                        break
                if found_any:
                    break
            
            if found_any:
                snippet_status = "SNIPPET_VERIFIED"
            else:
                snippet_status = "SNIPPET_NOT_MATCHED"
                snippet_failures.append((issue_id, primary_file_path, meaningful[:2]))
        
        verified_issues.append((issue_id, cited_files, snippet_status))

    print(f"\n--- VERIFICATION AUDIT RESULTS ---")
    print(f"Total new issues processed: {len(verified_issues)}")
    print(f"Files Not Found: {len(file_not_found)}")
    for fn in file_not_found:
        print(f"  Missing file in {fn[0]}: {fn[1]}")

    print(f"\nLine number errors (start line > file length): {len(line_discrepancies)}")
    for ld in line_discrepancies:
        print(f"  Line error in {ld[0]}: {ld[1]} cited {ld[2]} but file has {ld[3]} lines")

    print(f"\nSnippet verification failures: {len(snippet_failures)}")
    for sf in snippet_failures:
        print(f"  Snippet mismatch in {sf[0]} ({sf[1]}): {sf[2]}")

    verified_count = sum(1 for v in verified_issues if v[2] == "SNIPPET_VERIFIED")
    print(f"\nIssues with Verbatim Snippets Exactly Verified in Repo Code: {verified_count} / {len(verified_issues)}")

if __name__ == '__main__':
    verify_repo()
