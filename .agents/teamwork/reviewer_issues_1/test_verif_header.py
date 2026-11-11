import re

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

matches = 0
for i_id in new_issue_ids:
    body = issues[i_id]
    if re.search(r'- \*\*Verification (?:Command / )?Method', body):
        matches += 1
    else:
        print(f"{i_id} does NOT match Verification header")

print(f"Total new issues matching Verification header: {matches} / {len(new_issue_ids)}")
