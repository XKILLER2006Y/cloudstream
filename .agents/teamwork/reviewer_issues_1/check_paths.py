import re

with open('ISSUES.md', 'r', encoding='utf-8') as f:
    text = f.read()

specs = re.split(r'\n#### - \[[ x]\] \[ISSUE-([A-Z0-9-]+)\] ', text)
issues = {}
for i in range(1, len(specs), 2):
    issues[specs[i]] = specs[i+1]

check_ids = ['COR-25', 'COR-30', 'SEC-22', 'PRP-01', 'PRP-07', 'CON-01', 'CON-02', 'CON-08', 'NAV-01', 'NAV-02']
for cid in check_ids:
    body = issues[cid]
    m_file = re.search(r'- \*\*(?:Exact )?File Path & Line Number\(s\)\*\*:(.*?)(?=\n- \*\*|\n###|\Z)', body, re.DOTALL)
    val = m_file.group(1).strip() if m_file else "NONE"
    print(f"{cid}: {val}")
