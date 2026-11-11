import os
import re
import sys

def audit_all_66():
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

    print(f"Auditing {len(new_issue_ids)} new issues...")

    # Load all files in repo
    repo_files = {}
    for root, dirs, files in os.walk('.'):
        if any(skip in root for skip in ['.git', '.gradle', 'build', '.agents']):
            continue
        for f in files:
            rel = os.path.normpath(os.path.join(root, f)).replace('\\', '/')
            repo_files[f] = rel
            repo_files[rel] = rel

    required_sections = [
        ('File Path', r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:'),
        ('Domain/Category', r'- \*\*Domain / Category\*\*:'),
        ('Severity/Priority', r'- \*\*Severity & Priority\*\*:'),
        ('Description', r'- \*\*Description\*\*:'),
        ('Verbatim Evidence', r'- \*\*Verbatim Evidence[^\n]*\*\*:'),
        ('Reproduction/Trigger', r'- \*\*(?:Reproduction / Trigger|Failure Trigger[^\n]*)\*\*:'),
        ('Impact Analysis', r'- \*\*Impact Analysis\*\*:'),
        ('Recommended Fix', r'- \*\*Recommended Fix[^\n]*\*\*:'),
        ('Verification Method', r'- \*\*Verification Method[^\n]*\*\*:')
    ]

    issue_audit = []

    for issue_id in new_issue_ids:
        body = issues[issue_id]
        
        # Check required sections
        missing_sections = []
        for s_name, s_regex in required_sections:
            if not re.search(s_regex, body):
                missing_sections.append(s_name)

        # Extract cited file paths
        m_file_section = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*|\n###|\Z)', body, re.DOTALL)
        raw_paths = re.findall(r'`([^`]+)`', m_file_section.group(1)) if m_file_section else []
        
        file_statuses = []
        for rp in raw_paths:
            rp = rp.strip()
            # Handle multiple comma separated files
            subparts = [sp.strip() for sp in rp.split(',') if '.' in sp]
            if not subparts:
                subparts = [rp]
            for sp in subparts:
                m_p = re.search(r'([a-zA-Z0-9_\-\.\/\\]+\.[a-zA-Z0-9]+)(?:\:([0-9\-, ]+))?', sp)
                if not m_p:
                    continue
                c_path, c_lines = m_p.group(1), m_p.group(2)
                clean_path = c_path.replace('c:\\Users\\himanshu yadav\\Desktop\\cloudstream\\', '')
                clean_path = clean_path.replace('c:/Users/himanshu yadav/Desktop/cloudstream/', '')
                clean_path = clean_path.replace('\\', '/').strip('` ')

                real_path = None
                if os.path.exists(clean_path):
                    real_path = clean_path
                elif os.path.basename(clean_path) in repo_files:
                    real_path = repo_files[os.path.basename(clean_path)]

                if not real_path:
                    file_statuses.append((c_path, 'NOT_FOUND', None, None))
                else:
                    with open(real_path, 'r', encoding='utf-8', errors='ignore') as f:
                        f_lines = f.readlines()
                    file_len = len(f_lines)
                    line_ok = True
                    if c_lines:
                        nums = [int(n) for n in re.findall(r'\d+', c_lines)]
                        if nums and nums[0] > file_len:
                            line_ok = False
                    file_statuses.append((real_path, 'EXISTS', line_ok, file_len))

        # Check code blocks
        code_blocks = re.findall(r'```(?:[a-zA-Z0-9_-]+)?\n(.*?)```', body, re.DOTALL)

        issue_audit.append({
            'id': issue_id,
            'missing_sections': missing_sections,
            'files': file_statuses,
            'code_blocks_count': len(code_blocks),
            'body_length': len(body)
        })

    # Summary
    print(f"\n--- AUDIT RESULTS FOR {len(issue_audit)} NEW ISSUES ---")
    missing_sec_count = sum(1 for a in issue_audit if a['missing_sections'])
    print(f"Issues missing required sections: {missing_sec_count}")
    for a in issue_audit:
        if a['missing_sections']:
            print(f"  {a['id']} missing: {a['missing_sections']}")

    missing_files = []
    line_errors = []
    for a in issue_audit:
        for f in a['files']:
            if f[1] == 'NOT_FOUND':
                missing_files.append((a['id'], f[0]))
            elif f[2] is False:
                line_errors.append((a['id'], f[0], f[3]))

    print(f"Files not found: {len(missing_files)}")
    for mf in missing_files:
        print(f"  {mf[0]}: {mf[1]}")

    print(f"Line number errors (start line > file length): {len(line_errors)}")
    for le in line_errors:
        print(f"  {le[0]}: {le[1]} (length {le[2]})")

    min_blocks = min(a['code_blocks_count'] for a in issue_audit)
    avg_len = sum(a['body_length'] for a in issue_audit) // len(issue_audit)
    print(f"Min code blocks per issue: {min_blocks}")
    print(f"Average issue body length: {avg_len} characters")
    print(f"ALL 66 NEW ISSUES AUDITED.")

if __name__ == '__main__':
    audit_all_66()
